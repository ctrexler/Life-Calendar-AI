package com.ctrexler.lifecalendarai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8B84FF),
    onPrimary = Color(0xFF141133),
    primaryContainer = Color(0xFF2B275C),
    onPrimaryContainer = Color(0xFFE5E2FF),
    secondary = Color(0xFF4DD0E1),
    background = Color(0xFF0F101A),
    surface = Color(0xFF181A28),
    surfaceVariant = Color(0xFF23263A),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B52E8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E4FF),
    onPrimaryContainer = Color(0xFF181354),
    secondary = Color(0xFF00838F),
    background = Color(0xFFF6F7FC),
    surface = Color.White,
    surfaceVariant = Color(0xFFECEEF8),
)

@Composable
fun LifeCalendarAITheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
