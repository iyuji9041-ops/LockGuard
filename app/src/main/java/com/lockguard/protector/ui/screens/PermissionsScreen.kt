package com.lockguard.protector.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockguard.protector.ui.theme.LockGuardTheme
import com.lockguard.protector.util.AutostartState
import com.lockguard.protector.util.PermissionStatus

@Composable
fun PermissionsScreen(
    status: PermissionStatus,
    onRefresh: () -> Unit,
    onRequestDeviceAdmin: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onOpenAutostart: () -> Unit,
    onRequestLocation: () -> Unit,
    onUninstallApp: () -> Unit
) {
    val colors = LockGuardTheme.colors

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Permissions",
                        color = colors.textPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "System access, location & OEM survival",
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh status",
                        tint = colors.primaryAccent
                    )
                }
            }
        }

        item(key = "admin") {
            PermissionDetailCard(
                icon = Icons.Rounded.AdminPanelSettings,
                title = "Device Administrator",
                badgeText = if (status.isDeviceAdminActive) "Active" else "Required",
                badgeColor = if (status.isDeviceAdminActive) colors.protectedAccent else colors.dangerAccent,
                badgeBg = if (status.isDeviceAdminActive) colors.protectedContainer else colors.dangerContainer,
                description = "Grants force-lock permission so LockGuard can turn off and lock the screen immediately when triggered.",
                buttonLabel = if (status.isDeviceAdminActive) "Active" else "Enable Device Admin",
                buttonEnabled = !status.isDeviceAdminActive,
                onClick = onRequestDeviceAdmin
            )
        }

        item(key = "accessibility") {
            PermissionDetailCard(
                icon = Icons.Rounded.AccessibilityNew,
                title = "Accessibility Service",
                badgeText = if (status.isAccessibilityEnabled) "Running" else "Required",
                badgeColor = if (status.isAccessibilityEnabled) colors.protectedAccent else colors.dangerAccent,
                badgeBg = if (status.isAccessibilityEnabled) colors.protectedContainer else colors.dangerContainer,
                description = "Monitors lock-screen window state & Quick Settings nodes while locked. Zero personal data is collected.",
                buttonLabel = if (status.isAccessibilityEnabled) "Manage in Settings" else "Enable Accessibility",
                buttonEnabled = true,
                onClick = onOpenAccessibility
            )
        }

        item(key = "location") {
            val allGranted = status.hasLocationPermission && status.hasBackgroundLocation
            val badgeText = when {
                allGranted -> "Always Allowed"
                status.hasLocationPermission -> "While In Use"
                else -> "For Tracking"
            }
            val badgeColor = when {
                allGranted -> colors.protectedAccent
                status.hasLocationPermission -> colors.warningAccent
                else -> colors.primaryAccent
            }
            val badgeBg = when {
                allGranted -> colors.protectedContainer
                status.hasLocationPermission -> colors.warningContainer
                else -> colors.cardElevated
            }
            PermissionDetailCard(
                icon = Icons.Rounded.MyLocation,
                title = "Location (Background GPS)",
                badgeText = badgeText,
                badgeColor = badgeColor,
                badgeBg = badgeBg,
                description = "Required for Telegram Bot /locate and lock-screen tamper GPS pins. Set to 'Allow all the time' so it works while locked.",
                buttonLabel = when {
                    allGranted -> "Location Configured"
                    status.hasLocationPermission -> "Allow All The Time"
                    else -> "Grant Location"
                },
                buttonEnabled = !allGranted,
                onClick = onRequestLocation
            )
        }

        item(key = "autostart") {
            val badgeText = when (status.autostartState) {
                AutostartState.ENABLED -> "Allowed"
                AutostartState.DISABLED -> "Blocked"
                AutostartState.OEM_MANUAL -> "Check ${status.oemLabel}"
                AutostartState.NOT_APPLICABLE -> "Standard OS"
            }
            val badgeColor = when (status.autostartState) {
                AutostartState.ENABLED -> colors.protectedAccent
                AutostartState.DISABLED -> colors.dangerAccent
                AutostartState.OEM_MANUAL -> colors.warningAccent
                AutostartState.NOT_APPLICABLE -> colors.primaryAccent
            }
            val badgeBg = when (status.autostartState) {
                AutostartState.ENABLED -> colors.protectedContainer
                AutostartState.DISABLED -> colors.dangerContainer
                AutostartState.OEM_MANUAL -> colors.warningContainer
                AutostartState.NOT_APPLICABLE -> colors.cardElevated
            }

            PermissionDetailCard(
                icon = Icons.Rounded.PowerSettingsNew,
                title = "${status.oemLabel} Autostart",
                badgeText = badgeText,
                badgeColor = badgeColor,
                badgeBg = badgeBg,
                description = "Allows LockGuard to auto-launch after reboot on Xiaomi/MIUI, Oppo, Realme, OnePlus, Vivo, Huawei, or Samsung devices.",
                buttonLabel = "Open Autostart Settings",
                buttonEnabled = true,
                onClick = onOpenAutostart
            )
        }

        item(key = "battery") {
            PermissionDetailCard(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "Battery Optimization",
                badgeText = if (status.isBatteryOptimizationIgnored) "Unrestricted" else "Recommended",
                badgeColor = if (status.isBatteryOptimizationIgnored) colors.protectedAccent else colors.warningAccent,
                badgeBg = if (status.isBatteryOptimizationIgnored) colors.protectedContainer else colors.warningContainer,
                description = "Exempts LockGuard from Doze & aggressive background killing so protection & Telegram listener stay alive.",
                buttonLabel = if (status.isBatteryOptimizationIgnored) "Exempted" else "Allow Unrestricted",
                buttonEnabled = !status.isBatteryOptimizationIgnored,
                onClick = onRequestBatteryOptimization
            )
        }

        item(key = "uninstall") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, colors.dangerAccent.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = null,
                            tint = colors.dangerAccent
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Uninstall LockGuard",
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Android prevents uninstalling active Device Admins. Tap below to deactivate Device Admin and launch uninstall.",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onUninstallApp,
                        border = BorderStroke(1.dp, colors.dangerAccent.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Deactivate Admin & Uninstall",
                            color = colors.dangerAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionDetailCard(
    icon: ImageVector,
    title: String,
    badgeText: String,
    badgeColor: Color,
    badgeBg: Color,
    description: String,
    buttonLabel: String,
    buttonEnabled: Boolean,
    onClick: () -> Unit
) {
    val colors = LockGuardTheme.colors
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.cardElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.primaryAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeBg
                ) {
                    Text(
                        text = badgeText,
                        color = badgeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = description,
                color = colors.textSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onClick,
                enabled = buttonEnabled,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.protectedAccent,
                    contentColor = colors.pageBackground,
                    disabledContainerColor = colors.cardElevated,
                    disabledContentColor = colors.textSecondary
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(buttonLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
