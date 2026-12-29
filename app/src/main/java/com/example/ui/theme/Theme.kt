package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp

val LocalBatterySaver = compositionLocalOf { false }

private val ArthurDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = DeepCyanContainer,
    onPrimaryContainer = CyanGlow,
    secondary = PrismViolet,
    onSecondary = ObsidianVoid,
    secondaryContainer = DeepVioletContainer,
    onSecondaryContainer = IcePearl,
    tertiary = EmeraldSafe,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = IcePearl,
    surface = DeepSlateSurface,
    onSurface = IcePearl,
    surfaceVariant = ElevatedGlassBase,
    onSurfaceVariant = MistText,
    outline = GlassRimSubtle,
    outlineVariant = BatterySaverBorder,
    error = RoseAlert,
    onError = ObsidianVoid
)

private val ArthurShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun ArthurTheme(
    batterySaver: Boolean = false,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalBatterySaver provides batterySaver) {
        MaterialTheme(
            colorScheme = ArthurDarkColorScheme,
            typography = Typography,
            shapes = ArthurShapes,
            content = content
        )
    }
}
