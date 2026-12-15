package com.habitwork.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val HabitWorkColorScheme = darkColorScheme(
    primary = HabitColors.Primary,
    onPrimary = HabitColors.OnPrimary,
    primaryContainer = HabitColors.PrimaryContainer,
    onPrimaryContainer = HabitColors.OnPrimaryContainer,
    secondary = HabitColors.Secondary,
    onSecondary = HabitColors.OnSecondary,
    background = HabitColors.Background,
    onBackground = HabitColors.OnBackground,
    surface = HabitColors.Surface,
    onSurface = HabitColors.OnSurface,
    surfaceVariant = HabitColors.SurfaceVariant,
    onSurfaceVariant = HabitColors.OnSurfaceVariant,
    outline = HabitColors.Outline,
    error = HabitColors.Error,
    onError = HabitColors.OnError,
)

@Composable
fun HabitWorkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HabitWorkColorScheme,
        content = content
    )
}
