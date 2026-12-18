package com.lockguard.protector.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.UserManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class ThemeMode(val key: String, val label: String) {
    AMOLED("amoled", "AMOLED Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: AMOLED
    }
}

enum class BlockMethod(val value: String, val title: String, val subtitle: String) {
    ACTIVE_WINDOW("1", "Method 1 · Active Window", "Inspects active window root (recommended for Android 16+)"),
    EVENT_SOURCE("2", "Method 2 · Event Source", "Fallback mode inspecting the direct accessibility event source");

    companion object {
        fun fromValue(value: String?): BlockMethod = entries.firstOrNull { it.value == value } ?: ACTIVE_WINDOW
    }
}

enum class LogEventType(val code: String, val title: String) {
    POWER_MENU("POWER_MENU", "Power Menu Blocked"),
    QUICK_SETTINGS("QUICK_SETTINGS", "Quick Settings Blocked"),
    REMOTE_LOCATE("REMOTE_LOCATE", "Remote Locate (Telegram)"),
    REMOTE_LOCK("REMOTE_LOCK", "Remote Lock (Telegram)");

    companion object {
        fun fromCode(code: String?): LogEventType = entries.firstOrNull { it.code == code } ?: POWER_MENU
    }
}

data class ProtectionLogEntry(
    val id: Long,
    val timestampMs: Long,
    val type: LogEventType,
    val triggerDetail: String,
    val actionTaken: String
)

data class LockGuardSettings(
    val powerBlockEnabled: Boolean = true,
    val quickSettingsBlockEnabled: Boolean = true,
    val customPowerOffText: String = "",
    val blockMethod: BlockMethod = BlockMethod.ACTIVE_WINDOW,
    val dismissGestureEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val autoPromptPermissions: Boolean = true,
    val powerBlockCount: Int = 0,
    val qsBlockCount: Int = 0,
    val telegramEnabled: Boolean = false,
    val telegramBotToken: String = "",
    val telegramChatId: String = "",
    val telegramAlertOnTamper: Boolean = true,
    val telegramRemoteCommandsEnabled: Boolean = true,
    val telegramLastUpdateId: Long = 0L
) {
    val hasValidTelegramConfig: Boolean
        get() = telegramEnabled && telegramBotToken.isNotBlank() && telegramChatId.isNotBlank()
}

object LockGuardPrefs {
    private const val PREFS_NAME = "lockguard_preferences"
    private const val KEY_POWER_BLOCK = "powerblock"
    private const val KEY_STATUS_BLOCK = "statusblock"
    private const val KEY_POWER_OFF_TEXT = "powerofftext"
    private const val KEY_BLOCK_METHOD = "blockmethod"
    private const val KEY_DISMISS_GESTURE = "dismiss_gesture"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_AUTO_PROMPT = "auto_prompt_permissions"
    private const val KEY_POWER_COUNT = "power_block_count"
    private const val KEY_QS_COUNT = "qs_block_count"
    private const val KEY_TG_ENABLED = "tg_enabled"
    private const val KEY_TG_TOKEN = "tg_bot_token"
    private const val KEY_TG_CHAT_ID = "tg_chat_id"
    private const val KEY_TG_ALERT_TAMPER = "tg_alert_tamper"
    private const val KEY_TG_REMOTE_CMD = "tg_remote_commands"
    private const val KEY_TG_LAST_UPDATE = "tg_last_update_id"
    private const val KEY_LOGS_JSON = "activity_logs_json"
    private const val MAX_LOGS = 100

    private val _settings = MutableStateFlow(LockGuardSettings())
    val settings: StateFlow<LockGuardSettings> = _settings.asStateFlow()

    private val _logs = MutableStateFlow<List<ProtectionLogEntry>>(emptyList())
    val logs: StateFlow<List<ProtectionLogEntry>> = _logs.asStateFlow()

    @Volatile
    private var initialized = false

    fun activePrefs(context: Context): SharedPreferences {
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        val isUnlocked = userManager?.isUserUnlocked != false
        val targetContext = if (isUnlocked) context else context.createDeviceProtectedStorageContext()
        return targetContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun deviceProtectedPrefs(context: Context): SharedPreferences {
        return context.createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun standardPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun ensureLoaded(context: Context) {
        val prefs = activePrefs(context)
        val loaded = readFrom(prefs)
        val loadedLogs = readLogsFrom(prefs)
        _settings.value = loaded
        _logs.value = loadedLogs
        if (!initialized) {
            initialized = true
            syncToDeviceProtected(context, prefs)
        }
    }

    fun resolveSystemPowerOffLabel(context: Context): String {
        val manufacturer = Build.MANUFACTURER.lowercase(Locale.ENGLISH)
        val resName = if (manufacturer.contains("samsung") && Build.VERSION.SDK_INT >= 29) {
            "global_action_restart"
        } else {
            "global_action_power_off"
        }
        val id = context.resources.getIdentifier(resName, "string", "android")
        return if (id != 0) context.resources.getString(id) else "Power off"
    }

    fun updateSettings(context: Context, transform: (LockGuardSettings) -> LockGuardSettings) {
        val current = readFrom(activePrefs(context))
        val updated = transform(current)
        _settings.value = updated
        writeSettingsToAll(context, updated)
    }

    fun recordBlockedEvent(
        context: Context,
        type: LogEventType,
        triggerDetail: String,
        actionTaken: String
    ) {
        val prefs = activePrefs(context)
        val current = readFrom(prefs)
        val updated = when (type) {
            LogEventType.POWER_MENU -> current.copy(powerBlockCount = current.powerBlockCount + 1)
            LogEventType.QUICK_SETTINGS -> current.copy(qsBlockCount = current.qsBlockCount + 1)
            LogEventType.REMOTE_LOCATE, LogEventType.REMOTE_LOCK -> current
        }
        val now = System.currentTimeMillis()
        val newEntry = ProtectionLogEntry(
            id = now,
            timestampMs = now,
            type = type,
            triggerDetail = triggerDetail,
            actionTaken = actionTaken
        )
        val updatedLogs = (listOf(newEntry) + readLogsFrom(prefs)).take(MAX_LOGS)
        _settings.value = updated
        _logs.value = updatedLogs

        val json = serializeLogs(updatedLogs)
        writeBoth(context) { editor ->
            applySettings(editor, updated)
            editor.putString(KEY_LOGS_JSON, json)
        }
    }

    fun clearLogs(context: Context) {
        _logs.value = emptyList()
        writeBoth(context) { editor ->
            editor.putString(KEY_LOGS_JSON, "[]")
        }
    }

    fun resetCounters(context: Context) {
        updateSettings(context) { it.copy(powerBlockCount = 0, qsBlockCount = 0) }
    }

    fun syncToDeviceProtected(context: Context, source: SharedPreferences = standardPrefs(context)) {
        val dp = deviceProtectedPrefs(context)
        val editor = dp.edit()
        for ((key, value) in source.all) {
            when (value) {
                is String -> editor.putString(key, value)
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Float -> editor.putFloat(key, value)
                is Set<*> -> {
                    @Suppress("UNCHECKED_CAST")
                    editor.putStringSet(key, value as Set<String>)
                }
            }
        }
        editor.apply()
    }

    private fun readFrom(prefs: SharedPreferences): LockGuardSettings {
        return LockGuardSettings(
            powerBlockEnabled = prefs.getBoolean(KEY_POWER_BLOCK, true),
            quickSettingsBlockEnabled = prefs.getBoolean(KEY_STATUS_BLOCK, true),
            customPowerOffText = prefs.getString(KEY_POWER_OFF_TEXT, "") ?: "",
            blockMethod = BlockMethod.fromValue(prefs.getString(KEY_BLOCK_METHOD, "1")),
            dismissGestureEnabled = prefs.getBoolean(KEY_DISMISS_GESTURE, true),
            themeMode = ThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, ThemeMode.AMOLED.key)),
            autoPromptPermissions = prefs.getBoolean(KEY_AUTO_PROMPT, true),
            powerBlockCount = prefs.getInt(KEY_POWER_COUNT, 0),
            qsBlockCount = prefs.getInt(KEY_QS_COUNT, 0),
            telegramEnabled = prefs.getBoolean(KEY_TG_ENABLED, false),
            telegramBotToken = prefs.getString(KEY_TG_TOKEN, "") ?: "",
            telegramChatId = prefs.getString(KEY_TG_CHAT_ID, "") ?: "",
            telegramAlertOnTamper = prefs.getBoolean(KEY_TG_ALERT_TAMPER, true),
            telegramRemoteCommandsEnabled = prefs.getBoolean(KEY_TG_REMOTE_CMD, true),
            telegramLastUpdateId = prefs.getLong(KEY_TG_LAST_UPDATE, 0L)
        )
    }

    private fun writeSettingsToAll(context: Context, settings: LockGuardSettings) {
        writeBoth(context) { editor ->
            applySettings(editor, settings)
        }
    }

    private fun applySettings(editor: SharedPreferences.Editor, settings: LockGuardSettings) {
        editor.putBoolean(KEY_POWER_BLOCK, settings.powerBlockEnabled)
        editor.putBoolean(KEY_STATUS_BLOCK, settings.quickSettingsBlockEnabled)
        editor.putString(KEY_POWER_OFF_TEXT, settings.customPowerOffText)
        editor.putString(KEY_BLOCK_METHOD, settings.blockMethod.value)
        editor.putBoolean(KEY_DISMISS_GESTURE, settings.dismissGestureEnabled)
        editor.putString(KEY_THEME_MODE, settings.themeMode.key)
        editor.putBoolean(KEY_AUTO_PROMPT, settings.autoPromptPermissions)
        editor.putInt(KEY_POWER_COUNT, settings.powerBlockCount)
        editor.putInt(KEY_QS_COUNT, settings.qsBlockCount)
        editor.putBoolean(KEY_TG_ENABLED, settings.telegramEnabled)
        editor.putString(KEY_TG_TOKEN, settings.telegramBotToken)
        editor.putString(KEY_TG_CHAT_ID, settings.telegramChatId)
        editor.putBoolean(KEY_TG_ALERT_TAMPER, settings.telegramAlertOnTamper)
        editor.putBoolean(KEY_TG_REMOTE_CMD, settings.telegramRemoteCommandsEnabled)
        editor.putLong(KEY_TG_LAST_UPDATE, settings.telegramLastUpdateId)
    }

    private inline fun writeBoth(context: Context, block: (SharedPreferences.Editor) -> Unit) {
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        if (userManager?.isUserUnlocked != false) {
            standardPrefs(context).edit().apply(block).apply()
        }
        deviceProtectedPrefs(context).edit().apply(block).apply()
    }

    private fun readLogsFrom(prefs: SharedPreferences): List<ProtectionLogEntry> {
        val raw = prefs.getString(KEY_LOGS_JSON, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        ProtectionLogEntry(
                            id = obj.optLong("id", i.toLong()),
                            timestampMs = obj.optLong("ts", 0L),
                            type = LogEventType.fromCode(obj.optString("type")),
                            triggerDetail = obj.optString("detail", ""),
                            actionTaken = obj.optString("action", "")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeLogs(entries: List<ProtectionLogEntry>): String {
        val array = JSONArray()
        for (entry in entries) {
            val obj = JSONObject().apply {
                put("id", entry.id)
                put("ts", entry.timestampMs)
                put("type", entry.type.code)
                put("detail", entry.triggerDetail)
                put("action", entry.actionTaken)
            }
            array.put(obj)
        }
        return array.toString()
    }
}
