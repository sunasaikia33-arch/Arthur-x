package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BatterySaverBorder
import com.example.ui.theme.BatterySaverCard
import com.example.ui.theme.LocalBatterySaver

/**
 * Translucent Liquid Glass container featuring a chromatic rim highlight, specular top edge,
 * optional spring press feedback, and automatic flat-OLED degradation in Battery Saver mode.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    accentTint: Color? = null,
    elevated: Boolean = false,
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val batterySaver = LocalBatterySaver.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed && !batterySaver) 0.985f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "glass_card_scale"
    )

    val backgroundModifier = if (batterySaver) {
        Modifier
            .background(color = BatterySaverCard, shape = shape)
            .border(width = 1.dp, color = BatterySaverBorder, shape = shape)
    } else {
        Modifier
            .background(brush = glassFillBrush(accentTint = accentTint, elevated = elevated), shape = shape)
            .border(
                width = 1.dp,
                brush = refractiveRimBrush(
                    topAlpha = if (elevated) 0.48f else 0.36f,
                    cyanAlpha = if (accentTint != null) 0.45f else 0.28f,
                    violetAlpha = 0.24f
                ),
                shape = shape
            )
            .drawWithContent {
                drawContent()
                // Crisp specular highlight sweep across top edge for genuine glass optics
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.26f),
                            Color(0xFF7DD3FC).copy(alpha = 0.18f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(size.width * 0.12f, 1.5f),
                    end = Offset(size.width * 0.88f, 1.5f),
                    strokeWidth = 2f
                )
            }
    }

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = Color(0xFF7DD3FC).copy(alpha = 0.22f)),
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .then(backgroundModifier)
            .then(clickableModifier)
            .padding(contentPadding),
        content = content
    )
}
