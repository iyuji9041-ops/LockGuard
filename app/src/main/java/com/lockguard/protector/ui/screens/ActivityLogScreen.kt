package com.lockguard.protector.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockguard.protector.data.LogEventType
import com.lockguard.protector.data.ProtectionLogEntry
import com.lockguard.protector.ui.theme.LockGuardTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LogFilter(val label: String) {
    ALL("All"),
    POWER("Power Menu"),
    QS("Quick Settings"),
    TELEGRAM("Telegram")
}

@Composable
fun ActivityLogScreen(
    logs: List<ProtectionLogEntry>,
    onClearLogs: () -> Unit
) {
    val colors = LockGuardTheme.colors
    var filter by remember { mutableStateOf(LogFilter.ALL) }
    val dateFormatter = remember { SimpleDateFormat("dd MMM, HH:mm:ss", Locale.getDefault()) }

    val filteredLogs = remember(logs, filter) {
        when (filter) {
            LogFilter.ALL -> logs
            LogFilter.POWER -> logs.filter { it.type == LogEventType.POWER_MENU }
            LogFilter.QS -> logs.filter { it.type == LogEventType.QUICK_SETTINGS }
            LogFilter.TELEGRAM -> logs.filter {
                it.type == LogEventType.REMOTE_LOCATE || it.type == LogEventType.REMOTE_LOCK
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Activity Log",
                        color = colors.textPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Blocked attempts & Telegram remote events",
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                }
                if (logs.isNotEmpty()) {
                    IconButton(onClick = onClearLogs) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear logs",
                            tint = colors.dangerAccent
                        )
                    }
                }
            }
        }

        item(key = "filters") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                LogFilter.entries.forEach { itemFilter ->
                    val selected = filter == itemFilter
                    FilterChip(
                        selected = selected,
                        onClick = { filter = itemFilter },
                        label = {
                            Text(
                                text = itemFilter.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.protectedContainer,
                            selectedLabelColor = colors.protectedAccent,
                            containerColor = colors.cardSurface,
                            labelColor = colors.textSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = colors.cardBorder,
                            selectedBorderColor = colors.protectedAccent.copy(alpha = 0.4f)
                        ),
                        shape = RoundedCornerShape(50)
                    )
                }
            }
        }

        if (filteredLogs.isEmpty()) {
            item(key = "empty") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(colors.cardElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No Activity Recorded Yet",
                            color = colors.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Lock screen blocks and Telegram /locate or /lock actions will appear here.",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        } else {
            items(filteredLogs, key = { "${it.id}_${it.timestampMs}_${it.type.code}" }) { entry ->
                val icon = when (entry.type) {
                    LogEventType.POWER_MENU -> Icons.Rounded.PowerSettingsNew
                    LogEventType.QUICK_SETTINGS -> Icons.Rounded.NotificationsOff
                    LogEventType.REMOTE_LOCATE -> Icons.Rounded.MyLocation
                    LogEventType.REMOTE_LOCK -> Icons.Rounded.Lock
                }
                val accent = when (entry.type) {
                    LogEventType.POWER_MENU -> colors.protectedAccent
                    LogEventType.QUICK_SETTINGS -> colors.primaryAccent
                    LogEventType.REMOTE_LOCATE -> colors.warningAccent
                    LogEventType.REMOTE_LOCK -> colors.dangerAccent
                }
                val bg = when (entry.type) {
                    LogEventType.POWER_MENU -> colors.protectedContainer
                    LogEventType.QUICK_SETTINGS -> colors.cardElevated
                    LogEventType.REMOTE_LOCATE -> colors.warningContainer
                    LogEventType.REMOTE_LOCK -> colors.dangerContainer
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.cardBorder),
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
                                .background(bg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = entry.type.title,
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = dateFormatter.format(Date(entry.timestampMs)),
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "${entry.triggerDetail} · ${entry.actionTaken}",
                                color = colors.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
