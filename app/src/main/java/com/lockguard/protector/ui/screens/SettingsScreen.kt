package com.lockguard.protector.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockguard.protector.BuildConfig
import com.lockguard.protector.data.BlockMethod
import com.lockguard.protector.data.LockGuardSettings
import com.lockguard.protector.data.ThemeMode
import com.lockguard.protector.ui.theme.LockGuardTheme
import com.lockguard.protector.util.TelegramClient
import com.lockguard.protector.util.TelegramResult
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: LockGuardSettings,
    systemDefaultPowerLabel: String,
    onSelectTheme: (ThemeMode) -> Unit,
    onSavePowerKeywords: (String) -> Unit,
    onSelectBlockMethod: (BlockMethod) -> Unit,
    onToggleDismissGesture: (Boolean) -> Unit,
    onToggleAutoPromptPermissions: (Boolean) -> Unit,
    onToggleTelegramEnabled: (Boolean) -> Unit,
    onSaveTelegramCredentials: (token: String, chatId: String) -> Unit,
    onToggleTelegramTamperAlert: (Boolean) -> Unit,
    onToggleTelegramRemoteCommands: (Boolean) -> Unit,
    onResetCounters: () -> Unit
) {
    val colors = LockGuardTheme.colors
    val scope = rememberCoroutineScope()
    var showKeywordDialog by remember { mutableStateOf(false) }

    var tokenDraft by remember(settings.telegramBotToken) { mutableStateOf(settings.telegramBotToken) }
    var chatIdDraft by remember(settings.telegramChatId) { mutableStateOf(settings.telegramChatId) }
    var showToken by remember { mutableStateOf(false) }
    var isTestingBot by remember { mutableStateOf(false) }
    var botStatusMessage by remember { mutableStateOf<String?>(null) }
    var botStatusSuccess by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Column {
                Text(
                    text = "Settings",
                    color = colors.textPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Appearance, Telegram tracking & detection rules",
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
            }
        }

        item(key = "telegram") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.cardSurface,
                border = BorderStroke(
                    1.dp,
                    if (settings.hasValidTelegramConfig) colors.protectedAccent.copy(alpha = 0.35f) else colors.cardBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Send,
                            contentDescription = null,
                            tint = colors.primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Telegram Bot Tracking",
                                color = colors.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Send tamper GPS alerts & control /locate, /lock from another device",
                                color = colors.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Switch(
                            checked = settings.telegramEnabled,
                            onCheckedChange = onToggleTelegramEnabled,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.pageBackground,
                                checkedTrackColor = colors.protectedAccent,
                                uncheckedThumbColor = colors.textSecondary,
                                uncheckedTrackColor = colors.cardElevated,
                                uncheckedBorderColor = colors.cardBorder
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "1. Create a bot with @BotFather on Telegram\n2. Get your Chat ID from @userinfobot and send /start to your bot",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = tokenDraft,
                        onValueChange = { tokenDraft = it },
                        label = { Text("Bot Token") },
                        placeholder = { Text("123456:ABC-DEF...") },
                        singleLine = true,
                        visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showToken = !showToken }) {
                                Icon(
                                    imageVector = if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle token visibility"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = chatIdDraft,
                        onValueChange = { chatIdDraft = it },
                        label = { Text("Authorized Chat ID") },
                        placeholder = { Text("e.g. 987654321") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onSaveTelegramCredentials(tokenDraft.trim(), chatIdDraft.trim())
                                botStatusSuccess = true
                                botStatusMessage = "Credentials saved locally."
                            },
                            border = BorderStroke(1.dp, colors.cardBorder),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            enabled = !isTestingBot,
                            onClick = {
                                val cleanToken = tokenDraft.trim()
                                val cleanChat = chatIdDraft.trim()
                                onSaveTelegramCredentials(cleanToken, cleanChat)
                                isTestingBot = true
                                botStatusMessage = null
                                scope.launch {
                                    when (val botRes = TelegramClient.verifyBot(cleanToken)) {
                                        is TelegramResult.Error -> {
                                            botStatusSuccess = false
                                            botStatusMessage = "Bot check failed: ${botRes.message}"
                                        }
                                        is TelegramResult.Success -> {
                                            when (val msgRes = TelegramClient.sendMessage(
                                                cleanToken,
                                                cleanChat,
                                                "✅ LockGuard connected to ${botRes.data}! Send /help for commands."
                                            )) {
                                                is TelegramResult.Success -> {
                                                    botStatusSuccess = true
                                                    botStatusMessage = "Connected (${botRes.data}) & test message sent!"
                                                }
                                                is TelegramResult.Error -> {
                                                    botStatusSuccess = false
                                                    botStatusMessage = "Bot ${botRes.data} valid, but chat failed: ${msgRes.message}"
                                                }
                                            }
                                        }
                                    }
                                    isTestingBot = false
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.protectedAccent,
                                contentColor = colors.pageBackground
                            ),
                            modifier = Modifier.weight(1.3f)
                        ) {
                            if (isTestingBot) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.pageBackground
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text("Save & Test Bot", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (botStatusMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = botStatusMessage.orEmpty(),
                            color = if (botStatusSuccess) colors.protectedAccent else colors.dangerAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    SettingToggleRow(
                        icon = Icons.Rounded.Security,
                        title = "Alert + GPS on Tamper",
                        subtitle = "Sends lock-screen block alert & GPS map pin to Telegram automatically.",
                        checked = settings.telegramAlertOnTamper,
                        onCheckedChange = onToggleTelegramTamperAlert
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingToggleRow(
                        icon = Icons.Rounded.Tune,
                        title = "Remote Commands (/locate, /lock)",
                        subtitle = "Runs a quiet background listener so you can locate or lock from Telegram anytime.",
                        checked = settings.telegramRemoteCommandsEnabled,
                        onCheckedChange = onToggleTelegramRemoteCommands
                    )
                }
            }
        }

        item(key = "theme") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = colors.protectedAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Theme",
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.cardElevated)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = settings.themeMode == mode
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) colors.protectedContainer else colors.cardElevated,
                                border = if (selected) BorderStroke(1.dp, colors.protectedAccent.copy(alpha = 0.45f)) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectTheme(mode) }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.label,
                                        color = if (selected) colors.protectedAccent else colors.textSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "keywords") {
            val activeText = settings.customPowerOffText.ifBlank { "$systemDefaultPowerLabel (Auto)" }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { showKeywordDialog = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Power Off Menu Text",
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Current: $activeText",
                            color = colors.protectedAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Separate multiple keywords with commas if your ROM uses custom shutdown labels.",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit keywords",
                        tint = colors.primaryAccent
                    )
                }
            }
        }

        item(key = "method") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = colors.primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Quick Settings Detection Method",
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    BlockMethod.entries.forEach { method ->
                        val selected = settings.blockMethod == method
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectBlockMethod(method) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelectBlockMethod(method) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = colors.protectedAccent,
                                    unselectedColor = colors.textSecondary
                                )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = method.title,
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = method.subtitle,
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "toggles") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    SettingToggleRow(
                        icon = Icons.Rounded.Gesture,
                        title = "Swipe-Up Dismiss Gesture",
                        subtitle = "Dispatches an upward swipe gesture to collapse Quick Settings automatically.",
                        checked = settings.dismissGestureEnabled,
                        onCheckedChange = onToggleDismissGesture
                    )
                    SettingToggleRow(
                        icon = Icons.Rounded.Security,
                        title = "Prompt Missing Permissions on Launch",
                        subtitle = "Opens the quick setup checklist on launch whenever required permissions are missing.",
                        checked = settings.autoPromptPermissions,
                        onCheckedChange = onToggleAutoPromptPermissions
                    )
                }
            }
        }

        item(key = "reset") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onResetCounters)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = colors.warningAccent
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Reset Block Counters",
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Resets Power & Quick Settings counters on Home tab to 0.",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        item(key = "about") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.cardElevated,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = colors.primaryAccent
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "LockGuard v${BuildConfig.VERSION_NAME}",
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Direct Boot aware · Material 3 · Zero Analytics · Optional Telegram Bot Guard",
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }

    if (showKeywordDialog) {
        var draft by remember(settings.customPowerOffText) { mutableStateOf(settings.customPowerOffText) }
        AlertDialog(
            onDismissRequest = { showKeywordDialog = false },
            containerColor = colors.cardSurface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("Power Off Menu Text", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Leave blank to auto-detect device default (\"$systemDefaultPowerLabel\"). Or enter comma-separated labels:",
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        placeholder = { Text(systemDefaultPowerLabel) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSavePowerKeywords(draft.trim())
                        showKeywordDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.protectedAccent,
                        contentColor = colors.pageBackground
                    )
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showKeywordDialog = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LockGuardTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primaryAccent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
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
