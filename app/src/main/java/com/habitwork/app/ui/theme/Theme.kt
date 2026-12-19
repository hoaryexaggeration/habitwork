package com.habitwork.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HabitWorkColorScheme = darkColorScheme(
    primary = HabitColors.Primary,
    onPrimary = HabitColors.OnPrimary,
    primaryContainer = HabitColors.PrimaryContainer,
    onPrimaryContainer = HabitColors.OnPrimaryContainer,
    secondary = HabitColors.Secondary,
    onSecondary = HabitColors.OnSecondary,
    secondaryContainer = HabitColors.SecondaryContainer,
    onSecondaryContainer = HabitColors.OnSecondaryContainer,
    tertiary = HabitColors.Tertiary,
    onTertiary = HabitColors.OnTertiary,
    tertiaryContainer = HabitColors.TertiaryContainer,
    onTertiaryContainer = HabitColors.OnTertiaryContainer,
    background = HabitColors.Background,
    onBackground = HabitColors.OnBackground,
    surface = HabitColors.Surface,
    onSurface = HabitColors.OnSurface,
    surfaceVariant = HabitColors.SurfaceVariant,
    onSurfaceVariant = HabitColors.OnSurfaceVariant,
    outline = HabitColors.Outline,
    outlineVariant = HabitColors.OutlineVariant,
    error = HabitColors.Error,
    onError = HabitColors.OnError,
    errorContainer = HabitColors.ErrorContainer,
    onErrorContainer = HabitColors.OnErrorContainer,
    surfaceBright = HabitColors.SurfaceBright,
    surfaceDim = HabitColors.SurfaceDim,
    surfaceContainerLowest = HabitColors.SurfaceContainerLowest,
    surfaceContainerLow = HabitColors.SurfaceContainerLow,
    surfaceContainer = HabitColors.SurfaceContainer,
    surfaceContainerHigh = HabitColors.SurfaceContainerHigh,
    surfaceContainerHighest = HabitColors.SurfaceContainerHighest,
)

private val HabitWorkShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun HabitWorkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HabitWorkColorScheme,
        shapes = HabitWorkShapes,
        content = content
    )
}
