package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = AmberSecondary,
    onSecondary = AmberOnSecondary,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberOnContainer,
    tertiary = SlateTertiary,
    onTertiary = EmeraldOnPrimary,
    tertiaryContainer = SlateContainer,
    onTertiaryContainer = InkText,
    background = AlabasterBackground,
    onBackground = InkText,
    surface = AlabasterSurface,
    onSurface = InkText,
    surfaceVariant = AlabasterSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = AlabasterOutline,
    error = ErrorCrimson,
    onError = EmeraldOnPrimary,
    errorContainer = ErrorContainerLight,
    onErrorContainer = InkText
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = EmeraldOnPrimaryDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldOnContainerDark,
    secondary = AmberSecondaryDark,
    onSecondary = AmberOnSecondaryDark,
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = AmberOnContainerDark,
    tertiary = SlateTertiaryDark,
    onTertiary = NightBackground,
    tertiaryContainer = SlateContainerDark,
    onTertiaryContainer = NightText,
    background = NightBackground,
    onBackground = NightText,
    surface = NightSurface,
    onSurface = NightText,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightSecondaryText,
    outline = NightOutline,
    error = ErrorCrimsonDark,
    onError = NightBackground,
    errorContainer = ErrorContainerDark,
    onErrorContainer = NightText
)

val CrediGestorShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CrediGestorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CrediGestorTypography,
        shapes = CrediGestorShapes,
        content = content
    )
}
