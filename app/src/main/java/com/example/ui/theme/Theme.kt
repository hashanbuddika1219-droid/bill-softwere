package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SmartShopColorScheme = lightColorScheme(
    primary = BrandTeal,
    onPrimary = SurfaceWhite,
    primaryContainer = BrandTealContainer,
    onPrimaryContainer = BrandTealOnContainer,
    secondary = InkSecondary,
    onSecondary = SurfaceWhite,
    secondaryContainer = SurfaceMuted,
    onSecondaryContainer = InkPrimary,
    tertiary = BrandTealDark,
    onTertiary = SurfaceWhite,
    background = BackgroundLight,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = SurfaceWhite,
    surfaceContainer = BackgroundLight,
    surfaceContainerHigh = SurfaceMuted,
    surfaceContainerHighest = BorderHairline,
    outline = BorderHairline,
    outlineVariant = BorderHairline,
    error = StatusDanger,
    onError = SurfaceWhite,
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
        colorScheme = SmartShopColorScheme,
        typography = Typography,
        shapes = SmartShopShapes,
        content = content
    )
}
