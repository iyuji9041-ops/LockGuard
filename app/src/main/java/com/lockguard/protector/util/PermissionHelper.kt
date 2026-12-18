package com.lockguard.protector.util

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import com.lockguard.protector.service.LockGuardAccessibilityService
import com.lockguard.protector.service.LockGuardAdminReceiver
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale

enum class AutostartState {
    ENABLED,
    DISABLED,
    OEM_MANUAL,
    NOT_APPLICABLE
}

data class PermissionStatus(
    val isDeviceAdminActive: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
    val isBatteryOptimizationIgnored: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val hasBackgroundLocation: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val autostartState: AutostartState = AutostartState.NOT_APPLICABLE,
    val oemLabel: String = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
) {
    val allCoreGranted: Boolean
        get() = isDeviceAdminActive && isAccessibilityEnabled

    val hasAnyPendingAction: Boolean
        get() = !isDeviceAdminActive ||
            !isAccessibilityEnabled ||
            !isBatteryOptimizationIgnored ||
            autostartState == AutostartState.DISABLED ||
            autostartState == AutostartState.OEM_MANUAL
}

object PermissionHelper {

    fun checkAll(context: Context): PermissionStatus {
        val adminActive = isDeviceAdminActive(context)
        val accessibilityActive = isAccessibilityEnabled(context)
        val batteryIgnored = isIgnoringBatteryOptimizations(context)
        val locationGranted = LocationHelper.hasLocationPermission(context)
        val bgLocationGranted = hasBackgroundLocation(context)
        val notificationGranted = hasNotificationPermission(context)
        val autostart = checkAutostartState(context)
        return PermissionStatus(
            isDeviceAdminActive = adminActive,
            isAccessibilityEnabled = accessibilityActive,
            isBatteryOptimizationIgnored = batteryIgnored,
            hasLocationPermission = locationGranted,
            hasBackgroundLocation = bgLocationGranted,
            hasNotificationPermission = notificationGranted,
            autostartState = autostart,
            oemLabel = Build.MANUFACTURER.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
            }
        )
    }

    fun hasBackgroundLocation(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return LocationHelper.hasLocationPermission(context)
        }
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isDeviceAdminActive(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager ?: return false
        return dpm.isAdminActive(ComponentName(context, LockGuardAdminReceiver::class.java))
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val listHit = am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            ?.any { it.id.contains(context.packageName) } == true
        if (listHit) return true

        return try {
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
            val expected = "${context.packageName}/${LockGuardAccessibilityService::class.java.name}"
            enabledServices?.contains(expected) == true
        } catch (_: Exception) {
            false
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    @SuppressLint("PrivateApi")
    fun checkAutostartState(context: Context): AutostartState {
        if (isMiuiDevice()) {
            return try {
                val cls = Class.forName("android.miui.AppOpsUtils")
                val method = cls.getDeclaredMethod("getApplicationAutoStart", Context::class.java, String::class.java)
                method.isAccessible = true
                val result = method.invoke(null, context, context.packageName) as? Int
                when (result) {
                    0 -> AutostartState.ENABLED
                    1 -> AutostartState.DISABLED
                    else -> AutostartState.OEM_MANUAL
                }
            } catch (_: Exception) {
                AutostartState.OEM_MANUAL
            }
        }

        val mfr = Build.MANUFACTURER.lowercase(Locale.ENGLISH)
        return if (mfr.contains("oppo") || mfr.contains("realme") || mfr.contains("oneplus") ||
            mfr.contains("vivo") || mfr.contains("iqoo") || mfr.contains("huawei") || mfr.contains("honor")
        ) {
            AutostartState.OEM_MANUAL
        } else {
            AutostartState.NOT_APPLICABLE
        }
    }

    fun isMiuiDevice(): Boolean {
        return try {
            val process = Runtime.getRuntime().exec("getprop ro.miui.ui.version.name")
            BufferedReader(InputStreamReader(process.inputStream), 1024).use { reader ->
                !reader.readLine().isNullOrBlank()
            }
        } catch (_: Exception) {
            val mfr = Build.MANUFACTURER.lowercase(Locale.ENGLISH)
            mfr.contains("xiaomi") || mfr.contains("redmi") || mfr.contains("poco")
        }
    }

    fun createDeviceAdminIntent(context: Context): Intent {
        val adminComponent = ComponentName(context, LockGuardAdminReceiver::class.java)
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Allows LockGuard to instantly lock your screen if someone tries to power off or pull down Quick Settings while locked."
            )
        }
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    @SuppressLint("BatteryLife")
    fun requestBatteryOptimizationExemption(context: Context) {
        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(directIntent) }.isSuccess) return

        val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }

    fun openAutostartSettings(context: Context): Boolean {
        val candidates = listOf(
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            ComponentName("com.letv.android.letvsafe", "com.letv.android.letvsafe.AutobootManageActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
            ComponentName("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
            ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity")
        )

        for (component in candidates) {
            val intent = Intent().apply {
                this.component = component
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) {
                return true
            }
        }

        val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(appDetails) }.isSuccess
    }

    fun deactivateAdminAndUninstall(context: Context) {
        runCatching {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            dpm?.removeActiveAdmin(ComponentName(context, LockGuardAdminReceiver::class.java))
        }
        val uninstallIntent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(uninstallIntent) }
    }
}
