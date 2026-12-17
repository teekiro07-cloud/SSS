package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.domain.model.ThemeMode

data class StatusColors(
    val success: Color,
    val successBg: Color,
    val info: Color,
    val infoBg: Color,
    val warn: Color,
    val warnBg: Color,
    val error: Color,
    val errorBg: Color
)

val LocalStatusColors = staticCompositionLocalOf {
    StatusColors(
        success = StatusSuccessLight,
        successBg = StatusSuccessBgLight,
        info = StatusInfoLight,
        infoBg = StatusInfoBgLight,
        warn = StatusWarnLight,
        warnBg = StatusWarnBgLight,
        error = StatusErrorLight,
        errorBg = StatusErrorBgLight
    )
}

private val LightColors = lightColorScheme(
    primary = StudioPrimary,
    onPrimary = StudioOnPrimary,
    primaryContainer = StudioPrimaryContainer,
    onPrimaryContainer = StudioOnPrimaryContainer,
    secondary = StudioSecondary,
    onSecondary = StudioOnSecondary,
    secondaryContainer = StudioSecondaryContainer,
    onSecondaryContainer = StudioOnSecondaryContainer,
    tertiary = StudioTertiary,
    onTertiary = StudioOnTertiary,
    background = StudioPaperBg,
    onBackground = StudioOnSurface,
    surface = StudioSurface,
    onSurface = StudioOnSurface,
    surfaceVariant = StudioSurfaceVariant,
    onSurfaceVariant = StudioOnSurfaceVariant,
    outline = StudioOutline,
    outlineVariant = StudioOutline
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    background = DarkInkBg,
    onBackground = DarkOnSurface,
    surface = DarkInkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkInkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutline
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun YaseenPrintTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val statusColors = if (isDark) {
        StatusColors(
            success = StatusSuccessDark,
            successBg = StatusSuccessBgDark,
            info = StatusInfoDark,
            infoBg = StatusInfoBgDark,
            warn = StatusWarnDark,
            warnBg = StatusWarnBgDark,
            error = StatusErrorDark,
            errorBg = StatusErrorBgDark
        )
    } else {
        StatusColors(
            success = StatusSuccessLight,
            successBg = StatusSuccessBgLight,
            info = StatusInfoLight,
            infoBg = StatusInfoBgLight,
            warn = StatusWarnLight,
            warnBg = StatusWarnBgLight,
            error = StatusErrorLight,
            errorBg = StatusErrorBgLight
        )
    }

    CompositionLocalProvider(LocalStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = if (isDark) DarkColors else LightColors,
            typography = Typography,
            shapes = StudioShapes,
            content = content
        )
    }
}
