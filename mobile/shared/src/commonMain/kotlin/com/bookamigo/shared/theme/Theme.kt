package com.bookamigo.shared.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color
import com.bookamigo.shared.platform.AppearanceMode

object BookAmigoColors {
    val WarmBeigeSurface = Color(0xFFEDE4D3)
    val WarmBeigeBackground = Color(0xFFFAF6EE)
    val NightNavyPrimary = Color(0xFF0B1739)
    val NightNavySecondary = Color(0xFF132352)
    val GoldenYellowAccent = Color(0xFFF4B624)
    val GoldenYellowHighlight = Color(0xFFFFD25A)
    val ErrorRed = Color(0xFFB3261E)
    val OnDark = Color(0xFFFAF6EE)
    val OnLight = Color(0xFF0B1739)
}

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

private val BookAmigoDarkScheme = darkColorScheme(
    primary = BookAmigoColors.GoldenYellowHighlight,
    onPrimary = BookAmigoColors.NightNavyPrimary,
    secondary = BookAmigoColors.WarmBeigeSurface,
    onSecondary = BookAmigoColors.NightNavyPrimary,
    tertiary = BookAmigoColors.GoldenYellowAccent,
    onTertiary = BookAmigoColors.NightNavyPrimary,
    background = BookAmigoColors.NightNavyPrimary,
    onBackground = BookAmigoColors.WarmBeigeBackground,
    surface = BookAmigoColors.NightNavySecondary,
    onSurface = BookAmigoColors.WarmBeigeBackground,
    error = Color(0xFFFFB4AB),
)

@Composable
fun BookAmigoTheme(appearance: AppearanceMode = AppearanceMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (appearance) {
        AppearanceMode.SYSTEM -> isSystemInDarkTheme()
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (dark) BookAmigoDarkScheme else BookAmigoLightScheme,
        content = content,
    )
}
