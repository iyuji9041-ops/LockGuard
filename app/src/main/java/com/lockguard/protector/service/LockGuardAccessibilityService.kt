package com.lockguard.protector.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.lockguard.protector.data.BlockMethod
import com.lockguard.protector.data.LockGuardPrefs
import com.lockguard.protector.data.LogEventType
import java.util.Locale

class LockGuardAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var dpm: DevicePolicyManager? = null
    private var qsCooldownActive = false
    private var lastQsNodeTimeMs = 0L
    private var lastLogTimeMs = 0L

    private val resetCooldownRunnable = Runnable {
        qsCooldownActive = false
    }

    private val retryLockRunnable = Runnable {
        try {
            dpm?.lockNow()
        } catch (_: Exception) {
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return
        @Suppress("DEPRECATION")
        val isLocked = keyguardManager.isKeyguardLocked || keyguardManager.inKeyguardRestrictedInputMode()
        if (!isLocked) return

        LockGuardPrefs.ensureLoaded(this)
        val settings = LockGuardPrefs.settings.value

        val shouldBlockQs = settings.quickSettingsBlockEnabled && !qsCooldownActive
        val shouldBlockPower = settings.powerBlockEnabled
        if (!shouldBlockPower && !shouldBlockQs) return

        val isAndroid16OrNewer = Build.VERSION.SDK_INT >= 36 || Build.VERSION.CODENAME == "Baklava"
        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (!isAndroid16OrNewer || eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
                return
            }
        }

        val rootNode: AccessibilityNodeInfo? = try {
            if (isAndroid16OrNewer && settings.blockMethod == BlockMethod.ACTIVE_WINDOW) {
                rootInActiveWindow
            } else {
                event.source
            }
        } catch (_: Exception) {
            null
        }

        val eventClassName = event.className?.toString()
        val manufacturer = Build.MANUFACTURER.lowercase(Locale.ENGLISH)

        // Check Power Off Menu
        if (shouldBlockPower && (!isAndroid16OrNewer || eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)) {
            val powerMatchReason = detectPowerMenu(rootNode, eventClassName, manufacturer, settings.customPowerOffText)
            if (powerMatchReason != null) {
                enforceLockAndClose(LogEventType.POWER_MENU, powerMatchReason, performSwipe = false, settings.dismissGestureEnabled)
                return
            }
        }

        // Check Quick Settings
        if (shouldBlockQs && rootNode != null) {
            val qsMatchReason = detectQuickSettings(rootNode, manufacturer)
            if (qsMatchReason != null && !qsCooldownActive) {
                enforceLockAndClose(LogEventType.QUICK_SETTINGS, qsMatchReason, performSwipe = true, settings.dismissGestureEnabled)
            }
        }
    }

    override fun onInterrupt() {
        mainHandler.removeCallbacks(resetCooldownRunnable)
        mainHandler.removeCallbacks(retryLockRunnable)
    }

    private fun detectPowerMenu(
        rootNode: AccessibilityNodeInfo?,
        eventClassName: String?,
        manufacturer: String,
        customKeywordsRaw: String
    ): String? {
        if (rootNode == null && eventClassName?.startsWith("com.android.systemui.globalactions") == true) {
            return "SystemUI GlobalActions"
        }
        if (eventClassName?.startsWith("com.android.systemui.globalactions.GlobalActionsDialog") == true) {
            return "GlobalActionsDialog"
        }
        if (manufacturer.contains("samsung") &&
            eventClassName?.startsWith("com.samsung.android.globalactions") == true
        ) {
            return "Samsung GlobalActions"
        }
        if ((manufacturer.contains("oneplus") || manufacturer.contains("oppo") || manufacturer.contains("realme")) &&
            eventClassName?.startsWith("com.oplus.systemui.shutdown") == true
        ) {
            return "Oplus Shutdown UI"
        }

        if (rootNode == null) return null

        val keywords = buildList {
            val customParts = customKeywordsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            if (customParts.isNotEmpty()) {
                addAll(customParts)
            } else {
                add(LockGuardPrefs.resolveSystemPowerOffLabel(this@LockGuardAccessibilityService))
            }
        }

        return findPowerKeywordInTree(rootNode, keywords, manufacturer, depth = 0)
    }

    private fun findPowerKeywordInTree(
        node: AccessibilityNodeInfo?,
        keywords: List<String>,
        manufacturer: String,
        depth: Int
    ): String? {
        if (node == null || depth > 5) return null

        val text = node.text?.toString()
        val desc = node.contentDescription?.toString()
        for (keyword in keywords) {
            if (text != null && text.equals(keyword, ignoreCase = true)) {
                return "Matched label \"$keyword\""
            }
            if (desc != null && desc.equals(keyword, ignoreCase = true)) {
                return "Matched description \"$keyword\""
            }
        }

        // Oplus Android 14+ shutdown layout heuristic (matches 3-button shutdown container)
        if (depth == 3 && Build.VERSION.SDK_INT >= 34 &&
            (manufacturer.contains("oneplus") || manufacturer.contains("oppo") || manufacturer.contains("realme"))
        ) {
            try {
                val parent = node.parent
                if (parent != null && parent.childCount >= 3 &&
                    node.className == "android.widget.Button" &&
                    parent.getChild(0)?.className == "android.widget.Button" &&
                    parent.getChild(1)?.className == "android.widget.Button"
                ) {
                    return "Oplus button cluster"
                }
            } catch (_: Exception) {
            }
        }

        val count = try {
            node.childCount
        } catch (_: Exception) {
            0
        }
        for (i in 0 until count) {
            val child = try {
                node.getChild(i)
            } catch (_: Exception) {
                null
            }
            val hit = findPowerKeywordInTree(child, keywords, manufacturer, depth + 1)
            if (hit != null) return hit
        }
        return null
    }

    private fun detectQuickSettings(rootNode: AccessibilityNodeInfo, manufacturer: String): String? {
        val interactive = (getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isInteractive == true
        if (!interactive) return null

        if (hasQsSystemUiNode(rootNode, depth = 0)) {
            return "SystemUI Quick Settings"
        }

        val count = try {
            rootNode.childCount
        } catch (_: Exception) {
            0
        }
        for (i in 0 until count) {
            val child = try {
                rootNode.getChild(i)
            } catch (_: Exception) {
                null
            } ?: continue

            // Guard against false positives on Oplus API 34+ lock screen widgets
            if (i == 0 && Build.VERSION.SDK_INT >= 34 &&
                (manufacturer.contains("oneplus") || manufacturer.contains("oppo") || manufacturer.contains("realme"))
            ) {
                val cls = child.className?.toString()
                if (cls == "android.widget.FrameLayout" || cls == "android.widget.Switch") {
                    return null
                }
            }

            val hit = findQsSeekBarInTree(child, depth = 1)
            if (hit != null) return hit
        }
        return null
    }

    private fun hasQsSystemUiNode(node: AccessibilityNodeInfo?, depth: Int): Boolean {
        if (node == null || depth > 6) return false

        val viewId = node.viewIdResourceName
        if (viewId != null) {
            if (viewId.startsWith("com.android.systemui:id/expanded_qs") ||
                viewId.startsWith("com.android.systemui:id/settings_button")
            ) {
                if (node.isVisibleToUser) {
                    val now = System.currentTimeMillis()
                    if (now - lastQsNodeTimeMs < 100L) {
                        qsCooldownActive = true
                        mainHandler.removeCallbacks(resetCooldownRunnable)
                        mainHandler.postDelayed(resetCooldownRunnable, 30_000L)
                    }
                    lastQsNodeTimeMs = now
                    return true
                }
            } else if (viewId.startsWith("com.android.systemui:id/brightness")) {
                if (node.isVisibleToUser) {
                    return true
                }
            }
        }

        val count = try {
            node.childCount
        } catch (_: Exception) {
            0
        }
        for (i in 0 until count) {
            val child = try {
                node.getChild(i)
            } catch (_: Exception) {
                null
            }
            if (hasQsSystemUiNode(child, depth + 1)) return true
        }
        return false
    }

    private fun findQsSeekBarInTree(node: AccessibilityNodeInfo?, depth: Int): String? {
        if (node == null || depth > 4) return null

        val cls = node.className?.toString()
        if (cls != null) {
            if (cls.contains("COUISeekBar") || cls.contains("COUIVerticalSeekBar")) {
                return "Oplus Brightness Slider"
            }
            if (cls.contains("SeekBar") && node.text != null) {
                return "Brightness SeekBar"
            }
        }

        val count = try {
            node.childCount
        } catch (_: Exception) {
            0
        }
        for (i in 0 until count) {
            val child = try {
                node.getChild(i)
            } catch (_: Exception) {
                null
            }
            val hit = findQsSeekBarInTree(child, depth + 1)
            if (hit != null) return hit
        }
        return null
    }

    private fun enforceLockAndClose(
        type: LogEventType,
        detail: String,
        performSwipe: Boolean,
        dismissGestureEnabled: Boolean
    ) {
        if (dpm == null) {
            dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        }

        mainHandler.postDelayed(retryLockRunnable, 200L)
        try {
            dpm?.lockNow()
        } catch (_: Exception) {
        }

        val actions = mutableListOf("lockNow")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (runCatching { performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE) }.getOrDefault(false)) {
                actions.add("dismissShade")
            }
        }

        @Suppress("DEPRECATION")
        try {
            sendBroadcast(
                Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS).putExtra("reason", "lockguard")
            )
            actions.add("closeDialogs")
        } catch (_: Exception) {
        }

        val manufacturer = Build.MANUFACTURER.lowercase(Locale.ENGLISH)
        if (type == LogEventType.POWER_MENU &&
            (manufacturer.contains("huawei") || manufacturer.contains("honor") || Build.PRODUCT == "ocean_t")
        ) {
            try {
                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                @Suppress("DEPRECATION")
                val wl = pm?.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                    "lockguard:acc"
                )
                wl?.acquire(1000L)
                if (wl?.isHeld == true) wl.release()
            } catch (_: Exception) {
            }
        }

        if (performSwipe && dismissGestureEnabled) {
            dispatchUpwardCollapseGesture()
            actions.add("swipeCollapse")
        }

        val now = System.currentTimeMillis()
        if (now - lastLogTimeMs > 600L) {
            lastLogTimeMs = now
            LockGuardPrefs.recordBlockedEvent(
                context = this,
                type = type,
                triggerDetail = detail,
                actionTaken = actions.joinToString(" + ")
            )
            TelegramAlertDispatcher.sendTamperAlert(this, type, detail)
        }
    }

    private fun dispatchUpwardCollapseGesture() {
        try {
            val metrics = resources.displayMetrics
            val x = metrics.widthPixels / 2f
            val startY = metrics.heightPixels.toFloat()
            val endY = (metrics.heightPixels * 0.78).toFloat()
            val path = Path().apply {
                moveTo(x, startY)
                lineTo(x, endY)
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, 100L))
                .build()
            dispatchGesture(gesture, null, null)
        } catch (_: Exception) {
        }
    }
}
