package com.knowra.core.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.knowra.core.designsystem.theme.AccentBlue
import com.knowra.core.designsystem.theme.AccentOrange
import com.knowra.core.designsystem.theme.AccentPink
import com.knowra.core.designsystem.theme.AccentViolet
import com.knowra.core.designsystem.theme.KnowraAccentBrush
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

/** Room at the end of a list, so the floating microphone button covers nothing. */
val MIC_BUTTON_SPACE = 104.dp

/** The round gradient button for talking to Knowra. It glows more while [isActive]. */
@Composable
fun KnowraMicButton(
    icon: ImageVector,
    description: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val glow = if (isActive) 0.6f else 0.28f
    Box(
        modifier = modifier
            .size(60.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .drawBehind {
                val radius = size.minDimension * 0.95f
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(AccentPink.copy(alpha = glow), Color.Transparent),
                        radius = radius
                    ),
                    radius = radius
                )
            }
            .clip(CircleShape)
            .background(KnowraAccentBrush)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = Color.White,
            modifier = Modifier.size(26.dp)
        )
    }
}

private class Ribbon(val color: Color, val cycles: Float, val offset: Float, val height: Float)

private val ribbons = listOf(
    Ribbon(AccentBlue, 1.5f, 0f, 1f),
    Ribbon(AccentViolet, 2f, 1.3f, 0.85f),
    Ribbon(AccentPink, 2.5f, 2.6f, 0.7f),
    Ribbon(AccentOrange, 3f, 4.1f, 0.4f)
)

/** Overlapping ribbons that move while listening. [level] is the loudness of the voice, 0 to 1. */
@Composable
fun VoiceWave(level: Float, modifier: Modifier = Modifier) {
    val phase by rememberInfiniteTransition(label = "wave").animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )
    val loudness by animateFloatAsState(level.coerceIn(0f, 1f), tween(140), label = "loudness")

    Canvas(modifier) {
        val middle = size.height / 2
        // An oval glow that fades out before the edges.
        scale(scaleX = 1f, scaleY = size.height / size.width) {
            val radius = size.width / 2
            drawCircle(
                Brush.radialGradient(listOf(AccentViolet.copy(alpha = 0.4f), Color.Transparent), radius = radius),
                radius = radius
            )
        }
        val steps = 72
        ribbons.forEach { ribbon ->
            val peak = middle * (0.3f + 0.65f * loudness) * ribbon.height
            fun swing(step: Int): Float {
                val x = step / steps.toFloat()
                val envelope = sin(PI * x).toFloat().pow(2)
                return abs(sin(x * ribbon.cycles * PI + phase + ribbon.offset)).toFloat() * envelope * peak
            }
            val path = Path().apply {
                moveTo(0f, middle)
                for (step in 0..steps) lineTo(size.width * step / steps, middle - swing(step))
                for (step in steps downTo 0) lineTo(size.width * step / steps, middle + swing(step))
                close()
            }
            drawPath(path, ribbon.color.copy(alpha = 0.5f), blendMode = BlendMode.Screen)
            drawPath(path, ribbon.color.copy(alpha = 0.85f), style = Stroke(1.dp.toPx()), blendMode = BlendMode.Screen)
        }
        drawLine(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.White, Color.Transparent)),
            start = Offset(0f, middle),
            end = Offset(size.width, middle),
            strokeWidth = 1.5.dp.toPx()
        )
    }
}
