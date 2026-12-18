package com.lockguard.protector

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lockguard.protector.data.LockGuardPrefs
import com.lockguard.protector.service.TelegramGuardService
import com.lockguard.protector.ui.components.FloatingPillDock
import com.lockguard.protector.ui.components.LockGuardTab
import com.lockguard.protector.ui.components.PermissionChecklistSheet
import com.lockguard.protector.ui.screens.ActivityLogScreen
import com.lockguard.protector.ui.screens.HomeScreen
import com.lockguard.protector.ui.screens.PermissionsScreen
import com.lockguard.protector.ui.screens.SettingsScreen
import com.lockguard.protector.ui.theme.LockGuardTheme
import com.lockguard.protector.util.AutostartState
import com.lockguard.protector.util.PermissionHelper
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        LockGuardPrefs.ensureLoaded(this)
        TelegramGuardService.syncState(this)

        setContent {
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            val settings by LockGuardPrefs.settings.collectAsStateWithLifecycle()
            val logs by LockGuardPrefs.logs.collectAsStateWithLifecycle()

            var permissionStatus by remember { mutableStateOf(PermissionHelper.checkAll(context)) }
            var showChecklistOnLaunch by rememberSaveable { mutableStateOf(false) }
            var didRunLaunchPrompt by rememberSaveable { mutableStateOf(false) }

            val systemPowerLabel = remember { LockGuardPrefs.resolveSystemPowerOffLabel(context) }

            val adminLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) {
                permissionStatus = PermissionHelper.checkAll(context)
            }

            val bgLocationLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) {
                permissionStatus = PermissionHelper.checkAll(context)
                TelegramGuardService.syncState(context)
            }

            val fgLocationLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) {
                val updated = PermissionHelper.checkAll(context)
                permissionStatus = updated
                if (updated.hasLocationPermission && !updated.hasBackgroundLocation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        PermissionHelper.openAppDetailsSettings(context)
                    } else {
                        bgLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    }
                }
                TelegramGuardService.syncState(context)
            }

            val requestLocationFlow = remember(context) {
                {
                    val current = PermissionHelper.checkAll(context)
                    if (!current.hasLocationPermission) {
                        val perms = buildList {
                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                        fgLocationLauncher.launch(perms.toTypedArray())
                    } else if (!current.hasBackgroundLocation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            PermissionHelper.openAppDetailsSettings(context)
                        } else {
                            bgLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                        }
                    }
                }
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        LockGuardPrefs.ensureLoaded(context)
                        permissionStatus = PermissionHelper.checkAll(context)
                        TelegramGuardService.syncState(context)
                    } else if (event == Lifecycle.Event.ON_PAUSE) {
                        LockGuardPrefs.syncToDeviceProtected(context)
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            LaunchedEffect(Unit) {
                if (!didRunLaunchPrompt) {
                    didRunLaunchPrompt = true
                    val current = PermissionHelper.checkAll(context)
                    permissionStatus = current
                    if (settings.autoPromptPermissions && current.hasAnyPendingAction) {
                        showChecklistOnLaunch = true
                    }
                }
            }

            val pendingCount = remember(permissionStatus) {
                var count = 0
                if (!permissionStatus.isDeviceAdminActive) count++
                if (!permissionStatus.isAccessibilityEnabled) count++
                if (!permissionStatus.isBatteryOptimizationIgnored) count++
                if (permissionStatus.autostartState == AutostartState.DISABLED ||
                    permissionStatus.autostartState == AutostartState.OEM_MANUAL
                ) {
                    count++
                }
                count
            }

            val pagerState = rememberPagerState(
                initialPage = 0,
                pageCount = { LockGuardTab.entries.size }
            )
            val scope = rememberCoroutineScope()

            LockGuardTheme(themeMode = settings.themeMode) {
                val colors = LockGuardTheme.colors
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.pageBackground)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        when (LockGuardTab.entries[page]) {
                            LockGuardTab.HOME -> HomeScreen(
                                settings = settings,
                                permissionStatus = permissionStatus,
                                resolvedPowerLabel = settings.customPowerOffText.ifBlank { systemPowerLabel },
                                onTogglePowerBlock = { enabled ->
                                    LockGuardPrefs.updateSettings(context) {
                                        it.copy(powerBlockEnabled = enabled)
                                    }
                                },
                                onToggleQsBlock = { enabled ->
                                    LockGuardPrefs.updateSettings(context) {
                                        it.copy(quickSettingsBlockEnabled = enabled)
                                    }
                                },
                                onOpenPermissionChecklist = {
                                    showChecklistOnLaunch = true
                                },
                                onNavigateToPermissions = {
                                    scope.launch { pagerState.animateScrollToPage(LockGuardTab.PERMISSIONS.ordinal) }
                                }
                            )

                            LockGuardTab.PERMISSIONS -> PermissionsScreen(
                                status = permissionStatus,
                                onRefresh = {
                                    permissionStatus = PermissionHelper.checkAll(context)
                                },
                                onRequestDeviceAdmin = {
                                    adminLauncher.launch(PermissionHelper.createDeviceAdminIntent(context))
                                },
                                onOpenAccessibility = {
                                    PermissionHelper.openAccessibilitySettings(context)
                                },
                                onRequestBatteryOptimization = {
                                    PermissionHelper.requestBatteryOptimizationExemption(context)
                                },
                                onOpenAutostart = {
                                    PermissionHelper.openAutostartSettings(context)
                                },
                                onRequestLocation = requestLocationFlow,
                                onUninstallApp = {
                                    PermissionHelper.deactivateAdminAndUninstall(context)
                                }
                            )

                            LockGuardTab.ACTIVITY -> ActivityLogScreen(
                                logs = logs,
                                onClearLogs = {
                                    LockGuardPrefs.clearLogs(context)
                                }
                            )

                            LockGuardTab.SETTINGS -> SettingsScreen(
                                settings = settings,
                                systemDefaultPowerLabel = systemPowerLabel,
                                onSelectTheme = { mode ->
                                    LockGuardPrefs.updateSettings(context) { it.copy(themeMode = mode) }
                                },
                                onSavePowerKeywords = { raw ->
                                    LockGuardPrefs.updateSettings(context) { it.copy(customPowerOffText = raw) }
                                },
                                onSelectBlockMethod = { method ->
                                    LockGuardPrefs.updateSettings(context) { it.copy(blockMethod = method) }
                                },
                                onToggleDismissGesture = { enabled ->
                                    LockGuardPrefs.updateSettings(context) { it.copy(dismissGestureEnabled = enabled) }
                                },
                                onToggleAutoPromptPermissions = { enabled ->
                                    LockGuardPrefs.updateSettings(context) { it.copy(autoPromptPermissions = enabled) }
                                },
                                onToggleTelegramEnabled = { enabled ->
                                    LockGuardPrefs.updateSettings(context) { it.copy(telegramEnabled = enabled) }
                                    TelegramGuardService.syncState(context)
                                    if (enabled && !permissionStatus.hasLocationPermission) {
                                        requestLocationFlow()
                                    }
                                },
                                onSaveTelegramCredentials = { token, chatId ->
                                    LockGuardPrefs.updateSettings(context) {
                                        it.copy(telegramBotToken = token, telegramChatId = chatId)
                                    }
                                    TelegramGuardService.syncState(context)
                                },
                                onToggleTelegramTamperAlert = { enabled ->
                                    LockGuardPrefs.updateSettings(context) { it.copy(telegramAlertOnTamper = enabled) }
                                },
                                onToggleTelegramRemoteCommands = { enabled ->
                                    LockGuardPrefs.updateSettings(context) { it.copy(telegramRemoteCommandsEnabled = enabled) }
                                    TelegramGuardService.syncState(context)
                                },
                                onResetCounters = {
                                    LockGuardPrefs.resetCounters(context)
                                }
                            )
                        }
                    }

                    FloatingPillDock(
                        selectedTabIndex = pagerState.currentPage,
                        pendingPermissionsCount = pendingCount,
                        onSelectTab = { targetIndex ->
                            scope.launch {
                                pagerState.animateScrollToPage(targetIndex)
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )

                    if (showChecklistOnLaunch) {
                        PermissionChecklistSheet(
                            status = permissionStatus,
                            onRequestDeviceAdmin = {
                                adminLauncher.launch(PermissionHelper.createDeviceAdminIntent(context))
                            },
                            onOpenAccessibility = {
                                PermissionHelper.openAccessibilitySettings(context)
                            },
                            onRequestBatteryOptimization = {
                                PermissionHelper.requestBatteryOptimizationExemption(context)
                            },
                            onOpenAutostart = {
                                PermissionHelper.openAutostartSettings(context)
                            },
                            onRequestLocation = requestLocationFlow,
                            onDismiss = {
                                showChecklistOnLaunch = false
                            }
                        )
                    }
                }
            }
        }
    }
}
