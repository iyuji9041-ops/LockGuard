package com.lockguard.protector.ui.screens

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockguard.protector.data.LockGuardSettings
import com.lockguard.protector.ui.theme.LockGuardTheme
import com.lockguard.protector.util.PermissionStatus

@Composable
fun HomeScreen(
    settings: LockGuardSettings,
    permissionStatus: PermissionStatus,
    resolvedPowerLabel: String,
    onTogglePowerBlock: (Boolean) -> Unit,
    onToggleQsBlock: (Boolean) -> Unit,
    onOpenPermissionChecklist: () -> Unit,
    onNavigateToPermissions: () -> Unit
) {
    val colors = LockGuardTheme.colors
    val isProtected = permissionStatus.allCoreGranted &&
        (settings.powerBlockEnabled || settings.quickSettingsBlockEnabled)

    val heroAccent by animateColorAsState(
        targetValue = when {
            !permissionStatus.allCoreGranted -> colors.dangerAccent
            isProtected -> colors.protectedAccent
            else -> colors.warningAccent
        },
        label = "heroAccent"
    )

    val heroBg by animateColorAsState(
        targetValue = when {
            !permissionStatus.allCoreGranted -> colors.dangerContainer
            isProtected -> colors.protectedContainer
            else -> colors.warningContainer
        },
        label = "heroBg"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "LockGuard",
                        color = colors.textPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        text = "Lock Screen Anti-Tamper Engine",
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = heroBg,
                    border = BorderStroke(1.dp, heroAccent.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = when {
                            !permissionStatus.allCoreGranted -> "Setup Needed"
                            isProtected -> "Active"
                            else -> "Paused"
                        },
                        color = heroAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        item(key = "hero") {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, heroAccent.copy(alpha = 0.32f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(heroBg.copy(alpha = 0.65f), Color.Transparent)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(heroAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isProtected) Icons.Rounded.Shield else Icons.Rounded.GppBad,
                                    contentDescription = null,
                                    tint = heroAccent,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        !permissionStatus.allCoreGranted -> "Protection Incomplete"
                                        isProtected -> "Lock Screen Protected"
                                        else -> "All Guards Paused"
                                    },
                                    color = colors.textPrimary,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = when {
                                        !permissionStatus.allCoreGranted ->
                                            "Enable Device Admin & Accessibility Service to block shutdown and Quick Settings."
                                        isProtected ->
                                            "Power off menu & Quick Settings are locked down when screen is off or locked."
                                        else ->
                                            "Turn on at least one protection switch below."
                                    },
                                    color = colors.textSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }

                        if (!permissionStatus.allCoreGranted) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onOpenPermissionChecklist,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = heroAccent,
                                        contentColor = colors.pageBackground
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Fix Permissions Now", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "stats") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "Power Blocks",
                    value = settings.powerBlockCount.toString(),
                    icon = Icons.Rounded.PowerSettingsNew,
                    accent = colors.protectedAccent,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "QS Blocks",
                    value = settings.qsBlockCount.toString(),
                    icon = Icons.Rounded.NotificationsOff,
                    accent = colors.primaryAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "guards_label") {
            Text(
                text = "ACTIVE GUARDS",
                color = colors.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }

        item(key = "power_guard") {
            ProtectionSwitchCard(
                icon = Icons.Rounded.PowerSettingsNew,
                title = "Block Power Off Menu",
                subtitle = "Detects \"$resolvedPowerLabel\" & OEM shutdown dialogs on lock screen and forces immediate lock.",
                checked = settings.powerBlockEnabled,
                enabled = permissionStatus.allCoreGranted,
                onCheckedChange = {
                    if (!permissionStatus.allCoreGranted) {
                        onNavigateToPermissions()
                    } else {
                        onTogglePowerBlock(it)
                    }
                }
            )
        }

        item(key = "qs_guard") {
            ProtectionSwitchCard(
                icon = Icons.Rounded.NotificationsOff,
                title = "Block Quick Settings",
                subtitle = "Dismisses Quick Settings shade, brightness sliders, and swipes up when pulled down on lock screen.",
                checked = settings.quickSettingsBlockEnabled,
                enabled = permissionStatus.allCoreGranted,
                onCheckedChange = {
                    if (!permissionStatus.allCoreGranted) {
                        onNavigateToPermissions()
                    } else {
                        onToggleQsBlock(it)
                    }
                }
            )
        }

        item(key = "engine_note") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.cardElevated,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = colors.primaryAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = buildString {
                            append("Direct Boot Ready · ")
                            append(if (settings.hasValidTelegramConfig) "Telegram Guard Active" else "Telegram Not Set")
                            append(" · ")
                            append(settings.blockMethod.title)
                        },
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = LockGuardTheme.colors
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                color = colors.textPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun ProtectionSwitchCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LockGuardTheme.colors
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.cardSurface,
        border = BorderStroke(
            1.dp,
            if (checked && enabled) colors.protectedAccent.copy(alpha = 0.3f) else colors.cardBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (checked && enabled) colors.protectedContainer else colors.cardElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked && enabled) colors.protectedAccent else colors.textSecondary
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Switch(
                checked = checked && enabled,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.pageBackground,
                    checkedTrackColor = colors.protectedAccent,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.cardElevated,
                    uncheckedBorderColor = colors.cardBorder
                )
            )
        }
    }
}
