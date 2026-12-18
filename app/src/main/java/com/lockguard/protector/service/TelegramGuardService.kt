package com.lockguard.protector.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.lockguard.protector.MainActivity
import com.lockguard.protector.R
import com.lockguard.protector.data.LockGuardPrefs
import com.lockguard.protector.data.LogEventType
import com.lockguard.protector.util.LocationHelper
import com.lockguard.protector.util.PermissionHelper
import com.lockguard.protector.util.TelegramClient
import com.lockguard.protector.util.TelegramResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TelegramAlertDispatcher {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var lastTamperAlertMs = 0L

    fun sendTamperAlert(context: Context, type: LogEventType, detail: String) {
        LockGuardPrefs.ensureLoaded(context)
        val settings = LockGuardPrefs.settings.value
        if (!settings.hasValidTelegramConfig || !settings.telegramAlertOnTamper) return

        val now = System.currentTimeMillis()
        if (now - lastTamperAlertMs < 15_000L) return
        lastTamperAlertMs = now

        val appContext = context.applicationContext
        scope.launch {
            val token = settings.telegramBotToken
            val chatId = settings.telegramChatId
            val telemetry = LocationHelper.readTelemetry(appContext)
            val fix = LocationHelper.getBestLocation(appContext, allowFreshFix = true)
            val timeStr = SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.getDefault()).format(Date(now))

            val message = buildString {
                append("🚨 LockGuard Alert\n")
                append("Event: ${type.title}\n")
                append("Trigger: $detail\n")
                append("Time: $timeStr\n")
                append("Battery: ${if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "N/A"}")
                if (telemetry.isCharging) append(" (Charging)")
                append("\nNetwork: ${telemetry.networkLabel}")
                if (fix != null) {
                    append("\nLocation (${fix.provider}, ±${fix.accuracyMeters.toInt()}m): ${fix.mapsUrl}")
                } else {
                    append("\nLocation: Unavailable (grant 'Allow all the time' location permission)")
                }
            }

            if (fix != null) {
                TelegramClient.sendLocation(token, chatId, fix.latitude, fix.longitude)
            }
            TelegramClient.sendMessage(token, chatId, message)
        }
    }
}

class TelegramGuardService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        LockGuardPrefs.ensureLoaded(this)
        val settings = LockGuardPrefs.settings.value
        if (!settings.hasValidTelegramConfig || !settings.telegramRemoteCommandsEnabled) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundSafely()
        startPollingLoop()
        return START_STICKY
    }

    override fun onDestroy() {
        pollingJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundSafely() {
        val notification = buildNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (LocationHelper.hasLocationPermission(this)) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
        } else {
            0
        }

        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        } catch (_: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    ServiceCompat.startForeground(
                        this,
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } catch (_: Exception) {
                    stopSelf()
                }
            } else {
                stopSelf()
            }
        }
    }

    private fun startPollingLoop() {
        if (pollingJob?.isActive == true) return

        pollingJob = serviceScope.launch {
            var backoffMs = 3_000L
            while (isActive) {
                LockGuardPrefs.ensureLoaded(this@TelegramGuardService)
                val settings = LockGuardPrefs.settings.value
                if (!settings.hasValidTelegramConfig || !settings.telegramRemoteCommandsEnabled) {
                    stopSelf()
                    break
                }

                val nextOffset = if (settings.telegramLastUpdateId > 0L) {
                    settings.telegramLastUpdateId + 1L
                } else {
                    0L
                }

                when (val result = TelegramClient.getUpdates(settings.telegramBotToken, nextOffset, longPollSeconds = 25)) {
                    is TelegramResult.Success -> {
                        backoffMs = 3_000L
                        var maxUpdateId = settings.telegramLastUpdateId
                        for (update in result.data) {
                            if (update.updateId > maxUpdateId) {
                                maxUpdateId = update.updateId
                            }
                            if (update.chatId == settings.telegramChatId.trim()) {
                                handleAuthorizedCommand(
                                    token = settings.telegramBotToken,
                                    chatId = settings.telegramChatId.trim(),
                                    rawText = update.text
                                )
                            }
                        }
                        if (maxUpdateId > settings.telegramLastUpdateId) {
                            LockGuardPrefs.updateSettings(this@TelegramGuardService) {
                                it.copy(telegramLastUpdateId = maxUpdateId)
                            }
                        }
                    }

                    is TelegramResult.Error -> {
                        delay(backoffMs)
                        backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
                    }
                }
            }
        }
    }

    private suspend fun handleAuthorizedCommand(token: String, chatId: String, rawText: String) {
        val cmd = rawText.trim().split(" ", "@").firstOrNull()?.lowercase(Locale.ENGLISH).orEmpty()
        when (cmd) {
            "/start", "/help" -> {
                val help = buildString {
                    append("🛡️ LockGuard Remote Commands\n\n")
                    append("/locate - Fetch current GPS location & Google Maps link\n")
                    append("/lock - Immediately lock phone screen\n")
                    append("/status - Check battery, network & guard permissions\n")
                    append("/help - Show this menu")
                }
                TelegramClient.sendMessage(token, chatId, help)
            }

            "/locate" -> {
                val telemetry = LocationHelper.readTelemetry(this)
                val fix = LocationHelper.getBestLocation(this, allowFreshFix = true)
                if (fix != null) {
                    TelegramClient.sendLocation(token, chatId, fix.latitude, fix.longitude)
                    val reply = buildString {
                        append("📍 LockGuard Location\n")
                        append("Maps: ${fix.mapsUrl}\n")
                        append("Provider: ${fix.provider} (${if (fix.isFresh) "fresh fix" else "last known"})\n")
                        append("Accuracy: ±${fix.accuracyMeters.toInt()}m\n")
                        append("Battery: ${if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "N/A"}")
                        if (telemetry.isCharging) append(" (Charging)")
                        append("\nNetwork: ${telemetry.networkLabel}")
                    }
                    TelegramClient.sendMessage(token, chatId, reply)
                    LockGuardPrefs.recordBlockedEvent(
                        this,
                        LogEventType.REMOTE_LOCATE,
                        "Telegram /locate",
                        "Sent ${fix.provider} fix (±${fix.accuracyMeters.toInt()}m)"
                    )
                } else {
                    TelegramClient.sendMessage(
                        token,
                        chatId,
                        "⚠️ Location unavailable. Check GPS is enabled and Location ('Allow all the time') is granted to LockGuard."
                    )
                    LockGuardPrefs.recordBlockedEvent(
                        this,
                        LogEventType.REMOTE_LOCATE,
                        "Telegram /locate",
                        "Location unavailable"
                    )
                }
            }

            "/lock" -> {
                val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
                val locked = if (PermissionHelper.isDeviceAdminActive(this) && dpm != null) {
                    runCatching { dpm.lockNow() }.isSuccess
                } else {
                    false
                }
                val reply = if (locked) {
                    "🔒 Screen locked immediately via Device Admin."
                } else {
                    "⚠️ Could not lock screen: Device Admin is not active on LockGuard."
                }
                TelegramClient.sendMessage(token, chatId, reply)
                LockGuardPrefs.recordBlockedEvent(
                    this,
                    LogEventType.REMOTE_LOCK,
                    "Telegram /lock",
                    if (locked) "lockNow()" else "Device Admin inactive"
                )
            }

            "/status" -> {
                val perm = PermissionHelper.checkAll(this)
                val settings = LockGuardPrefs.settings.value
                val telemetry = LocationHelper.readTelemetry(this)
                val statusMsg = buildString {
                    append("🛡️ LockGuard Status\n")
                    append("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})\n")
                    append("Device Admin: ${if (perm.isDeviceAdminActive) "✅ Active" else "❌ Inactive"}\n")
                    append("Accessibility: ${if (perm.isAccessibilityEnabled) "✅ Running" else "❌ Stopped"}\n")
                    append("Location: ${if (perm.hasLocationPermission) (if (perm.hasBackgroundLocation) "✅ Always" else "⚠️ While in use") else "❌ Denied"}\n")
                    append("Power Menu Guard: ${if (settings.powerBlockEnabled) "ON" else "OFF"}\n")
                    append("Quick Settings Guard: ${if (settings.quickSettingsBlockEnabled) "ON" else "OFF"}\n")
                    append("Battery: ${if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "N/A"}")
                    if (telemetry.isCharging) append(" (Charging)")
                    append("\nNetwork: ${telemetry.networkLabel}")
                }
                TelegramClient.sendMessage(token, chatId, statusMsg)
            }
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Background Guard",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Keeps LockGuard remote Telegram listener active"
                lockscreenVisibility = Notification.VISIBILITY_SECRET
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("LockGuard")
            .setContentText("Remote guard active")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openAppIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "lockguard_telegram_channel"
        private const val NOTIFICATION_ID = 4041
        private const val ACTION_STOP = "com.lockguard.protector.STOP_TELEGRAM_SERVICE"

        fun syncState(context: Context) {
            LockGuardPrefs.ensureLoaded(context)
            val settings = LockGuardPrefs.settings.value
            if (settings.hasValidTelegramConfig && settings.telegramRemoteCommandsEnabled) {
                val intent = Intent(context, TelegramGuardService::class.java)
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(intent)
                    } else {
                        context.startService(intent)
                    }
                }
            } else {
                stop(context)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, TelegramGuardService::class.java))
            }
        }
    }
}
