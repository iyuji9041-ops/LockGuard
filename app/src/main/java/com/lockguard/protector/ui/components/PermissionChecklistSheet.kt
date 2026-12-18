package com.lockguard.protector.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockguard.protector.ui.theme.LockGuardTheme
import com.lockguard.protector.util.AutostartState
import com.lockguard.protector.util.PermissionStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionChecklistSheet(
    status: PermissionStatus,
    onRequestDeviceAdmin: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onOpenAutostart: () -> Unit,
    onRequestLocation: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LockGuardTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardSurface,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (status.allCoreGranted) colors.protectedContainer else colors.warningContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = if (status.allCoreGranted) colors.protectedAccent else colors.warningAccent
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Setup Required Permissions",
                        color = colors.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Grant access in 1 tap so LockGuard works reliably on your lock screen.",
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            ChecklistPermissionRow(
                icon = Icons.Rounded.AdminPanelSettings,
                title = "Device Administrator",
                description = "Required to instantly lock the screen when shutdown or Quick Settings is triggered.",
                isGranted = status.isDeviceAdminActive,
                actionLabel = "Enable",
                onAction = onRequestDeviceAdmin
            )

            Spacer(modifier = Modifier.height(10.dp))

            ChecklistPermissionRow(
                icon = Icons.Rounded.AccessibilityNew,
                title = "Accessibility Service",
                description = "Detects Power Menu & Quick Settings only while locked. No personal data is collected.",
                isGranted = status.isAccessibilityEnabled,
                actionLabel = "Open",
                onAction = onOpenAccessibility
            )

            if (status.autostartState != AutostartState.NOT_APPLICABLE) {
                Spacer(modifier = Modifier.height(10.dp))
                ChecklistPermissionRow(
                    icon = Icons.Rounded.PowerSettingsNew,
                    title = "${status.oemLabel} Autostart",
                    description = "Prevents ${status.oemLabel} battery killer from stopping protection after reboot.",
                    isGranted = status.autostartState == AutostartState.ENABLED,
                    actionLabel = "Allow",
                    onAction = onOpenAutostart
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            ChecklistPermissionRow(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "Unrestricted Battery",
                description = "Keeps LockGuard & Telegram remote commands active in background.",
                isGranted = status.isBatteryOptimizationIgnored,
                actionLabel = "Allow",
                onAction = onRequestBatteryOptimization
            )

            Spacer(modifier = Modifier.height(10.dp))

            ChecklistPermissionRow(
                icon = Icons.Rounded.MyLocation,
                title = "Location (For Telegram Tracking)",
                description = if (status.hasLocationPermission && !status.hasBackgroundLocation) {
                    "Tap Allow to set 'Allow all the time' so /locate works while locked."
                } else {
                    "Optional: Needed only if you enable Telegram Bot GPS tracking."
                },
                isGranted = status.hasLocationPermission && status.hasBackgroundLocation,
                actionLabel = if (!status.hasLocationPermission) "Grant" else "Always",
                onAction = onRequestLocation
            )

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = if (status.allCoreGranted) "Done" else "Later",
                        color = colors.textPrimary
                    )
                }

                if (!status.isDeviceAdminActive) {
                    Button(
                        onClick = onRequestDeviceAdmin,
                        modifier = Modifier.weight(1.4f),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.protectedAccent,
                            contentColor = colors.pageBackground
                        )
                    ) {
                        Text("Grant Device Admin", fontWeight = FontWeight.SemiBold)
                    }
                } else if (!status.isAccessibilityEnabled) {
                    Button(
                        onClick = onOpenAccessibility,
                        modifier = Modifier.weight(1.4f),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.protectedAccent,
                            contentColor = colors.pageBackground
                        )
                    ) {
                        Text("Open Accessibility", fontWeight = FontWeight.SemiBold)
                    }
                } else if (status.autostartState == AutostartState.DISABLED || status.autostartState == AutostartState.OEM_MANUAL) {
                    Button(
                        onClick = onOpenAutostart,
                        modifier = Modifier.weight(1.4f),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.protectedAccent,
                            contentColor = colors.pageBackground
                        )
                    ) {
                        Text("Open Autostart", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChecklistPermissionRow(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val colors = LockGuardTheme.colors
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.cardElevated,
        border = BorderStroke(
            1.dp,
            if (isGranted) colors.protectedAccent.copy(alpha = 0.35f) else colors.cardBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isGranted) colors.protectedContainer else colors.cardSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isGranted) colors.protectedAccent else colors.primaryAccent,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (isGranted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Granted",
                    tint = colors.protectedAccent,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                TextButton(onClick = onAction) {
                    Text(
                        text = actionLabel,
                        color = colors.protectedAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
