package com.aethertune.optimizer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Ink = Color(0xFF05060A)
val Ink2 = Color(0xFF0C0E16)
val Panel = Color(0xFF141824)
val Violet = Color(0xFFA855F7)
val VioletDeep = Color(0xFF7C3AED)
val Cyan = Color(0xFF22D3EE)
val TextMain = Color(0xFFF8FAFC)
val TextDim = Color(0xFF9AA3B5)
val Ok = Color(0xFF22C55E)
val Alert = Color(0xFFEF4444)

private val Colors = darkColorScheme(
    primary = Violet,
    secondary = Cyan,
    tertiary = Ok,
    background = Ink,
    surface = Ink2,
    surfaceVariant = Panel,
    onPrimary = Color.White,
    onSecondary = Ink,
    onBackground = TextMain,
    onSurface = TextMain,
    onSurfaceVariant = TextDim,
    error = Alert,
    outline = Color(0x55A855F7),
)

private val Type = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, letterSpacing = 0.4.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, color = TextDim),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 1.1.sp),
)

@Composable
fun AetherTuneTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Type, content = content)
}
