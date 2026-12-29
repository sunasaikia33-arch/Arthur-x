package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.LocalBatterySaver
import com.example.ui.theme.PrismViolet
import com.example.ui.theme.SoftAmethyst
import kotlin.math.cos
import kotlin.math.sin

enum class OrbState { IDLE, LISTENING, THINKING, SPEAKING, OFFLINE }

/**
 * Animated refractive fluid orb driven by voice amplitude and assistant state.
 * Gracefully disables continuous orbital animations when Battery Saver mode is enabled.
 */
@Composable
fun LiveOrb(
    state: OrbState,
    amplitude: Float = 0f,
    size: Dp = 200.dp,
    modifier: Modifier = Modifier
) {
    val batterySaver = LocalBatterySaver.current
    val orbCd = stringResource(R.string.cd_arthur_orb)

    val phase: Float
    val pulse: Float
    if (batterySaver) {
        phase = 0f
        pulse = 1f
    } else {
        val transition = rememberInfiniteTransition(label = "live_orb_transition")
        val animPhase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (state) {
                        OrbState.THINKING -> 2600
                        OrbState.SPEAKING -> 3200
                        OrbState.LISTENING -> 4200
                        else -> 8000
                    },
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_phase"
        )
        val animPulse by transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb_pulse"
        )
        phase = animPhase
        pulse = animPulse
    }

    val coreColor = when (state) {
        OrbState.LISTENING -> EmeraldSafe
        OrbState.THINKING -> PrismViolet
        OrbState.SPEAKING -> ElectricCyan
        OrbState.OFFLINE -> Color(0xFF64748B)
        OrbState.IDLE -> ElectricCyan
    }
    val secondaryColor = when (state) {
        OrbState.LISTENING -> CyanGlow
        OrbState.THINKING -> SoftAmethyst
        OrbState.SPEAKING -> SoftAmethyst
        OrbState.OFFLINE -> Color(0xFF334155)
        OrbState.IDLE -> PrismViolet
    }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = orbCd }
    ) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val minDim = this.size.minDimension
        val audioBoost = amplitude.coerceIn(0f, 1f) * 0.14f
        val baseRadius = minDim * 0.31f * pulse * (1f + audioBoost)

        // Outer ambient halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    coreColor.copy(alpha = if (batterySaver) 0.18f else 0.38f),
                    secondaryColor.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = center,
                radius = minDim * 0.5f
            ),
            radius = minDim * 0.5f,
            center = center
        )

        // Orbital glass rings (skip rapid rotation in Battery Saver)
        if (!batterySaver) {
            for (i in 0..2) {
                val angle = phase + i * 52f
                val rx = baseRadius * (1.16f + i * 0.08f)
                val ry = baseRadius * (0.86f + (2 - i) * 0.06f)
                rotate(degrees = angle, pivot = center) {
                    drawOval(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                CyanGlow.copy(alpha = 0.55f),
                                SoftAmethyst.copy(alpha = 0.45f),
                                Color.Transparent
                            ),
                            center = center
                        ),
                        topLeft = Offset(center.x - rx, center.y - ry),
                        size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f),
                        style = Stroke(width = (2.6f - i * 0.6f).dp.toPx())
                    )
                }
            }
        }

        // Translucent liquid core sphere
        val rad = Math.toRadians(phase.toDouble())
        val highlightOffset = Offset(
            center.x + (cos(rad) * baseRadius * 0.24f).toFloat(),
            center.y - (sin(rad) * baseRadius * 0.22f).toFloat()
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.90f),
                    coreColor.copy(alpha = 0.85f),
                    secondaryColor.copy(alpha = 0.72f),
                    Color(0xFF0A1428).copy(alpha = 0.92f)
                ),
                center = highlightOffset,
                radius = baseRadius * 1.15f
            ),
            radius = baseRadius,
            center = center
        )

        // Crisp specular crescent reflection
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.58f),
                    Color.Transparent
                ),
                center = Offset(center.x - baseRadius * 0.28f, center.y - baseRadius * 0.30f),
                radius = baseRadius * 0.48f
            ),
            radius = baseRadius * 0.42f,
            center = Offset(center.x - baseRadius * 0.28f, center.y - baseRadius * 0.30f)
        )

        // Glass rim border
        drawCircle(
            brush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.68f),
                    CyanGlow.copy(alpha = 0.42f),
                    SoftAmethyst.copy(alpha = 0.38f)
                )
            ),
            radius = baseRadius,
            center = center,
            style = Stroke(width = 1.6.dp.toPx())
        )
    }
}
