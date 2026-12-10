package dev.clipbridge.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Status colors that Material's scheme has no slot for. */
@Immutable
data class StatusColors(val success: Color, val warning: Color, val neutral: Color)

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

private val LightStatus = StatusColors(success = Color(0xFF34C759), warning = Color(0xFFFF9500), neutral = Color(0xFF8E8E93))
private val DarkStatus = StatusColors(success = Color(0xFF30D158), warning = Color(0xFFFF9F0A), neutral = Color(0xFF8E8E93))

// macOS / iOS system colors: grouped background, white cards, system blue, hairline separators.
private val LightColors = lightColorScheme(
    primary = Color(0xFF007AFF),
    onPrimary = Color.White,
    background = Color(0xFFF2F2F7),
    onBackground = Color(0xFF1C1C1E),
    surface = Color.White,
    onSurface = Color(0xFF1C1C1E),
    onSurfaceVariant = Color(0xFF6E6E73),
    surfaceVariant = Color(0xFFE9E9EE),
    outlineVariant = Color(0xFFD1D1D6),
    error = Color(0xFFFF3B30),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF1C1C1E),
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFF98989F),
    surfaceVariant = Color(0xFF2C2C2E),
    outlineVariant = Color(0xFF38383A),
    error = Color(0xFFFF453A),
)

private val MacTypography = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = (-0.4).sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = (-0.2).sp),
    labelSmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = (-0.1).sp),
)

@Composable
fun ClipBridgeTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalStatusColors provides if (dark) DarkStatus else LightStatus) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = MacTypography,
            content = content,
        )
    }
}
