package com.lockguard.protector.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.lockguard.protector.data.ThemeMode

@Immutable
data class LockGuardColors(
    val isAmoledDark: Boolean,
    val pageBackground: Color,
    val cardSurface: Color,
    val cardElevated: Color,
    val cardBorder: Color,
    val dockSurface: Color,
    val dockBorder: Color,
    val dockPillActive: Color,
    val protectedAccent: Color,
    val protectedContainer: Color,
    val warningAccent: Color,
    val warningContainer: Color,
    val dangerAccent: Color,
    val dangerContainer: Color,
    val primaryAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

private val AmoledGuardColors = LockGuardColors(
    isAmoledDark = true,
    pageBackground = Color(0xFF000000),
    cardSurface = Color(0xFF0B0D12),
    cardElevated = Color(0xFF131722),
    cardBorder = Color(0xFF1E2432),
    dockSurface = Color(0xF010131B),
    dockBorder = Color(0xFF242B3A),
    dockPillActive = Color(0xFF182A27),
    protectedAccent = Color(0xFF00E5A3),
    protectedContainer = Color(0xFF07291E),
    warningAccent = Color(0xFFFFB74D),
    warningContainer = Color(0xFF2C1E08),
    dangerAccent = Color(0xFFFF5C6C),
    dangerContainer = Color(0xFF2E0D14),
    primaryAccent = Color(0xFF56B4FF),
    textPrimary = Color(0xFFF5F7FA),
    textSecondary = Color(0xFF9AA4B8)
)

private val LightGuardColors = LockGuardColors(
    isAmoledDark = false,
    pageBackground = Color(0xFFF5F7FB),
    cardSurface = Color(0xFFFFFFFF),
    cardElevated = Color(0xFFEEF2F8),
    cardBorder = Color(0xFFE1E6F0),
    dockSurface = Color(0xF5FFFFFF),
    dockBorder = Color(0xFFD8E0EE),
    dockPillActive = Color(0xFFE0F7EF),
    protectedAccent = Color(0xFF008F62),
    protectedContainer = Color(0xFFDFF8EE),
    warningAccent = Color(0xFFC77700),
    warningContainer = Color(0xFFFFF2DB),
    dangerAccent = Color(0xFFD32F46),
    dangerContainer = Color(0xFFFFE5E8),
    primaryAccent = Color(0xFF0064C8),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF5E6A80)
)

private val AmoledColorScheme = darkColorScheme(
    primary = Color(0xFF00E5A3),
    onPrimary = Color(0xFF002116),
    primaryContainer = Color(0xFF07291E),
    onPrimaryContainer = Color(0xFF6FFFD0),
    secondary = Color(0xFF56B4FF),
    onSecondary = Color(0xFF001E36),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF5F7FA),
    surface = Color(0xFF0B0D12),
    onSurface = Color(0xFFF5F7FA),
    surfaceVariant = Color(0xFF131722),
    onSurfaceVariant = Color(0xFF9AA4B8),
    outline = Color(0xFF242B3A),
    error = Color(0xFFFF5C6C),
    onError = Color(0xFF2A0006)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF008F62),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDFF8EE),
    onPrimaryContainer = Color(0xFF00291B),
    secondary = Color(0xFF0064C8),
    onSecondary = Color.White,
    background = Color(0xFFF5F7FB),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEEF2F8),
    onSurfaceVariant = Color(0xFF5E6A80),
    outline = Color(0xFFD8E0EE),
    error = Color(0xFFD32F46),
    onError = Color.White
)

val LocalLockGuardColors = staticCompositionLocalOf { AmoledGuardColors }

object LockGuardTheme {
    val colors: LockGuardColors
        @Composable
        get() = LocalLockGuardColors.current
}

@Composable
fun LockGuardTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.AMOLED -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val guardColors = if (useDark) AmoledGuardColors else LightGuardColors
    val materialScheme = if (useDark) AmoledColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(LocalLockGuardColors provides guardColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            content = content
        )
    }
}
