package com.moneyview.fintech.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Moneyview-inspired brand palette
val ForestGreen = Color(0xFF1A4F3A)
val ForestGreenDark = Color(0xFF123A2A)
val ForestGreenLight = Color(0xFF23664B)
val EmeraldPrimary = Color(0xFF1A5E42)
val EmeraldDark = Color(0xFF123F2C)
val EmeraldContainer = Color(0xFFE3F2EB)

val BrandPurple = Color(0xFF6B3F8A)
val BrandPurpleDark = Color(0xFF532F6D)
val BrandOrange = Color(0xFFC9653B)
val BrandOrangeDark = Color(0xFFA84F2A)
val BrandAmberBg = Color(0xFFFEF4DC)
val BrandAmberText = Color(0xFFB4690E)

val SlateInk = Color(0xFF121C26)
val SlateMuted = Color(0xFF647280)
val SurfaceBg = Color(0xFFF3F6F4)
val CardWhite = Color(0xFFFFFFFF)
val SoftTileGrey = Color(0xFFF4F6F5)
val GoldAccent = Color(0xFFC57B14)
val GoldContainer = Color(0xFFFEF3C7)
val DangerRed = Color(0xFFDC2626)
val WarningAmber = Color(0xFFD97706)
val CardBorder = Color(0xFFE5EBE7)

val FintechFontFamily = FontFamily.SansSerif

private val FintechColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldDark,
    secondary = ForestGreen,
    onSecondary = Color.White,
    background = SurfaceBg,
    onBackground = SlateInk,
    surface = CardWhite,
    onSurface = SlateInk,
    surfaceVariant = Color(0xFFE5EAE7),
    onSurfaceVariant = SlateMuted,
    error = DangerRed
)

private val FintechTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FintechFontFamily,
        fontSize = 30.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.8).sp,
        lineHeight = 34.sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = FintechFontFamily,
        fontSize = 24.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.6).sp,
        lineHeight = 28.sp,
        fontFeatureSettings = "tnum"
    ),
    headlineSmall = TextStyle(
        fontFamily = FintechFontFamily,
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.35).sp,
        lineHeight = 24.sp,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = FintechFontFamily,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.15).sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FintechFontFamily,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 19.sp,
        letterSpacing = 0.05.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FintechFontFamily,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.25.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FintechFontFamily,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp
    )
)

@Composable
fun MoneyviewTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FintechColors,
        typography = FintechTypography,
        content = content
    )
}
