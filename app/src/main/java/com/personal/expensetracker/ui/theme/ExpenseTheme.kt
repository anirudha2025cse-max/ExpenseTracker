package com.personal.expensetracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val White = Color(0xFFFFFFFF)
private val Ink = Color(0xFF171717)
private val NearWhite = Color(0xFFFAFAFA)

private val LightColors = lightColorScheme(
    primary = Ink,
    onPrimary = White,
    secondary = Ink,
    onSecondary = White,
    secondaryContainer = Color(0xFFE5E5E5),
    onSecondaryContainer = Ink,
    background = White,
    onBackground = Ink,
    surface = White,
    surfaceVariant = Color(0xFFF5F5F5),
    surfaceContainer = Color(0xFFF5F5F5),
    onSurface = Ink,
    onSurfaceVariant = Color(0xFF737373),
    outline = Color(0xFF737373),
    outlineVariant = Color(0xFFE5E5E5),
    error = Color(0xFFB91C1C),
)

private val DarkColors = darkColorScheme(
    primary = NearWhite,
    onPrimary = Ink,
    secondary = NearWhite,
    onSecondary = Ink,
    secondaryContainer = Color(0xFF333333),
    onSecondaryContainer = NearWhite,
    background = Color(0xFF121212),
    onBackground = NearWhite,
    surface = Color(0xFF121212),
    surfaceVariant = Color(0xFF1E1E1E),
    surfaceContainer = Color(0xFF1E1E1E),
    onSurface = NearWhite,
    onSurfaceVariant = Color(0xFFA3A3A3),
    outline = Color(0xFFA3A3A3),
    outlineVariant = Color(0xFF333333),
    error = Color(0xFFF87171),
)

fun incomingColor(dark: Boolean): Color =
    if (dark) Color(0xFF4ADE80) else Color(0xFF15803D)

@Composable
fun ExpenseTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
