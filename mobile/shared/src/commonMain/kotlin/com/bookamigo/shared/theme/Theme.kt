package com.bookamigo.shared.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Centralized official BookAmigo brand palette tokens derived directly from the
 * official BookAmigo emblem and classic mobile design (White + Dark-Shade Golden
 * Yellow + Deep Brand Navy).
 */
object BookAmigoBrandColors {
    val PrimaryNavy = Color(0xFF002248)
    val SecondaryGold = Color(0xFFE5A400)
    val GoldenYellowHighlight = Color(0xFFFFC93C)
    val GoldTintSurface = Color(0xFFFFF8E6)
    val White = Color(0xFFFFFFFF)
    val LightBackground = Color(0xFFFAF6EE)
    val PrimaryText = Color(0xFF0B1739)
    val SecondaryText = Color(0xFF5A657D)
    val Success = Color(0xFF168253)
    val Error = Color(0xFFD64545)
    val BorderSubtle = Color(0xFFE8DEC8)
}

/**
 * Legacy-compatible palette tokens aligned with the official White, Dark-Shade
 * Golden Yellow, and Deep Navy BookAmigo visual system across Customer & Agent UI.
 */
object BookAmigoColors {
    val WarmBeigeSurface = Color(0xFFEDE4D3)
    val WarmBeigeBackground = Color(0xFFFAF6EE)
    val NightNavyPrimary = Color(0xFF002248)
    val NightNavySecondary = Color(0xFF132352)
    val GoldenYellowAccent = Color(0xFFE5A400)
    val GoldenYellowHighlight = Color(0xFFFFC93C)
    val ErrorRed = Color(0xFFB3261E)
    val OnDark = Color(0xFFFAF6EE)
    val OnLight = Color(0xFF0B1739)
}

val BookAmigoTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
)

private val BookAmigoLightScheme = lightColorScheme(
    primary = BookAmigoColors.NightNavyPrimary,
    onPrimary = BookAmigoColors.OnDark,
    secondary = BookAmigoColors.NightNavySecondary,
    onSecondary = BookAmigoColors.OnDark,
    tertiary = BookAmigoColors.GoldenYellowAccent,
    onTertiary = BookAmigoColors.NightNavyPrimary,
    background = BookAmigoColors.WarmBeigeBackground,
    onBackground = BookAmigoColors.OnLight,
    surface = BookAmigoColors.WarmBeigeSurface,
    onSurface = BookAmigoColors.OnLight,
    error = BookAmigoColors.ErrorRed,
)

@Composable
fun BookAmigoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BookAmigoLightScheme,
        typography = BookAmigoTypography,
        content = content,
    )
}
