package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SmartShopDarkColorScheme = darkColorScheme(
    primary = BrandTealDark,
    onPrimary = Color.White,
    primaryContainer = BrandTealContainer,
    onPrimaryContainer = BrandTealOnContainer,
    secondary = InkSecondary,
    onSecondary = BackgroundLight,
    secondaryContainer = SurfaceMuted,
    onSecondaryContainer = InkPrimary,
    tertiary = BrandTeal,
    onTertiary = Color.White,
    background = BackgroundLight,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = BackgroundLight,
    surfaceContainerLow = SurfaceWhite,
    surfaceContainer = SurfaceWhite,
    surfaceContainerHigh = SurfaceMuted,
    surfaceContainerHighest = BorderHairline,
    outline = BorderHairline,
    outlineVariant = BorderHairline,
    error = StatusDanger,
    onError = Color(0xFF2A070B),
    errorContainer = StatusDangerBg,
    onErrorContainer = StatusDanger
)

private val SmartShopShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun SmartShopTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SmartShopDarkColorScheme,
        typography = Typography,
        shapes = SmartShopShapes,
        content = content
    )
}
