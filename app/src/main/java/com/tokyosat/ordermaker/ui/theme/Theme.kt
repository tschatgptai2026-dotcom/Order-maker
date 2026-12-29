package com.tokyosat.ordermaker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val NavyPrimary = Color(0xFF0E1E6B)
val NavyDark = Color(0xFF091347)
val NavyLight = Color(0xFFE8ECF8)
val GoldAccent = Color(0xFFC59B27)
val GoldLight = Color(0xFFFDF8E8)
val GreenCash = Color(0xFF15803D)
val GreenCashBg = Color(0xFFDCFCE7)
val OrangeCredit = Color(0xFFC2410C)
val OrangeCreditBg = Color(0xFFFFEDD5)
val BlueAdvance = Color(0xFF1D4ED8)
val BlueAdvanceBg = Color(0xFFDBEAFE)
val SurfaceBg = Color(0xFFF5F6FA)
val CardBorder = Color(0xFFE2E6F0)
val TextPrimary = Color(0xFF171C28)
val TextSecondary = Color(0xFF5C6478)
val DangerRed = Color(0xFFDC2626)

private val AppColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = NavyLight,
    onPrimaryContainer = NavyDark,
    secondary = GoldAccent,
    onSecondary = Color.White,
    secondaryContainer = GoldLight,
    onSecondaryContainer = Color(0xFF5B4300),
    background = SurfaceBg,
    onBackground = TextPrimary,
    surface = Color.White,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFFECEFF6),
    onSurfaceVariant = TextSecondary,
    outline = CardBorder,
    error = DangerRed
)

@Composable
fun OrderMakerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        content = content
    )
}
