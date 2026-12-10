package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val BiasharaLightColorScheme = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = PureWhite,
    primaryContainer = PrimaryBlueLight,
    onPrimaryContainer = DeepNavy,
    secondary = EmeraldGreen,
    onSecondary = PureWhite,
    secondaryContainer = EmeraldGreenLight,
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = WarningAmber,
    onTertiary = DeepNavy,
    tertiaryContainer = WarningAmberLight,
    onTertiaryContainer = Color(0xFF78350F),
    background = LightBackground,
    onBackground = MainText,
    surface = PureWhite,
    onSurface = MainText,
    surfaceVariant = SoftSurfaceVariant,
    onSurfaceVariant = SecondaryText,
    outline = BorderOutline,
    outlineVariant = Color(0xFFE2E8F0),
    error = ErrorRed,
    onError = PureWhite,
    errorContainer = ErrorRedLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val BiasharaDarkColorScheme = darkColorScheme(
    primary = Color(0xFF5B8DEF),
    onPrimary = DeepNavy,
    primaryContainer = Color(0xFF1D3B7A),
    onPrimaryContainer = PrimaryBlueLight,
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF052E21),
    secondaryContainer = Color(0xFF0E4F38),
    onSecondaryContainer = EmeraldGreenLight,
    tertiary = WarningAmber,
    onTertiary = DeepNavy,
    tertiaryContainer = Color(0xFF533608),
    onTertiaryContainer = WarningAmberLight,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = Color(0xFF2B3D5E),
    outlineVariant = Color(0xFF1F2F4C),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = ErrorRedLight
)

val BiasharaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BiasharaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) BiasharaDarkColorScheme else BiasharaLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = BiasharaTypography,
        shapes = BiasharaShapes,
        content = content
    )
}
