package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val VeloWayDarkColorScheme = darkColorScheme(
    primary = BrandOrange,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF4D2406),
    onPrimaryContainer = Color(0xFFFFDCC4),
    secondary = NeonMint,
    onSecondary = Color(0xFF002412),
    secondaryContainer = Color(0xFF004524),
    onSecondaryContainer = Color(0xFFAEFFD2),
    tertiary = AmberAlert,
    onTertiary = Color(0xFF2B1C00),
    error = HazardRed,
    onError = Color.White,
    background = NightBackground,
    onBackground = NightTextPrimary,
    surface = NightSurface,
    onSurface = NightTextPrimary,
    surfaceVariant = NightSurfaceElevated,
    onSurfaceVariant = NightTextSecondary,
    outline = NightOutline
)

private val VeloWayLightColorScheme = lightColorScheme(
    primary = BrandOrange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE3CE),
    onPrimaryContainer = Color(0xFF4A1E00),
    secondary = Color(0xFF00A859),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD4F8E4),
    onSecondaryContainer = Color(0xFF00331A),
    tertiary = BrandOrangeDeep,
    onTertiary = Color.White,
    error = HazardRed,
    onError = Color.White,
    background = DayBackground,
    onBackground = DayTextPrimary,
    surface = DaySurface,
    onSurface = DayTextPrimary,
    surfaceVariant = DaySurfaceElevated,
    onSurfaceVariant = DayTextSecondary,
    outline = DayOutline
)

val VeloWayShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

val LocalNavMapPalette = staticCompositionLocalOf { NightMapPalette }

object VeloWayTheme {
    val mapPalette: NavMapPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalNavMapPalette.current
}

@Composable
fun VeloWayTheme(
    nightMode: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (nightMode) VeloWayDarkColorScheme else VeloWayLightColorScheme
    val mapPalette = if (nightMode) NightMapPalette else DayMapPalette

    CompositionLocalProvider(LocalNavMapPalette provides mapPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VeloWayTypography,
            shapes = VeloWayShapes,
            content = content
        )
    }
}
