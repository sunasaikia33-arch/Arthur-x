package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.LocalBatterySaver
import com.example.ui.theme.ObsidianVoid

/**
 * Full-bleed dark Liquid Glass backdrop using pre-bundled optical glass artwork.
 * When Battery Saver mode is active, switches to a pure OLED obsidian fill to reduce GPU overdraw.
 */
@Composable
fun LiquidBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val batterySaver = LocalBatterySaver.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        if (!batterySaver) {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_liquid_backdrop)
            } else {
                null
            }
            AsyncImage(
                model = R.drawable.img_liquid_backdrop,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                alpha = 0.88f,
                modifier = Modifier
                    .fillMaxSize()
                    .let { base ->
                        // Keep subtle hardware blur on Android 12+ for atmospheric smoothness
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) base.blur(0.dp) else base
                    }
            )
            // Subtle readability scrim keeps text contrast ultra-crisp across all screens
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x88050811),
                                Color(0xB8050811),
                                Color(0xDD050811)
                            )
                        )
                    )
            )
        }
        content()
    }
}

/**
 * Specular border brush that mimics chromatic dispersion along a translucent glass rim.
 */
fun refractiveRimBrush(
    topAlpha: Float = 0.42f,
    cyanAlpha: Float = 0.34f,
    violetAlpha: Float = 0.28f
): Brush = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = topAlpha),
        Color(0xFF7DD3FC).copy(alpha = cyanAlpha),
        Color(0xFFA78BFA).copy(alpha = violetAlpha),
        Color.White.copy(alpha = 0.14f)
    )
)

/**
 * Multi-stop frosted glass fill brush giving cards and pills subtle internal depth.
 */
fun glassFillBrush(
    accentTint: Color? = null,
    elevated: Boolean = false
): Brush {
    val top = if (elevated) Color(0xFF1A2844).copy(alpha = 0.72f) else Color(0xFF132038).copy(alpha = 0.56f)
    val bottom = if (elevated) Color(0xFF0C1426).copy(alpha = 0.78f) else Color(0xFF0A1222).copy(alpha = 0.62f)
    val mid = accentTint?.copy(alpha = 0.18f) ?: Color(0xFF1E3256).copy(alpha = 0.26f)
    return Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (elevated) 0.11f else 0.08f),
            mid,
            top,
            bottom
        )
    )
}
