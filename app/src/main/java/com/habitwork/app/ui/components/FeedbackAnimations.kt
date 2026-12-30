package com.habitwork.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habitwork.app.ui.motion.Motion
import com.habitwork.app.ui.motion.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import com.habitwork.app.ui.theme.HabitAccents

/** One piece of a small canvas confetti burst. */
data class ConfettiParticle(
    val angleRad: Float,
    val speed: Float,
    val size: Float,
    val colorIndex: Int,
)

/**
 * Builds a deterministic confetti pattern. Positions use normalized units so
 * the burst fits any canvas size.
 */
fun confettiParticles(count: Int = 36, seed: Long = 7L): List<ConfettiParticle> {
    if (count <= 0) return emptyList()
    val random = Random(seed)
    return List(count) { index ->
        val angle = (-Math.PI / 2).toFloat() + (index.toFloat() / count.toFloat() - 0.5f) * 2.2f
        ConfettiParticle(
            angleRad = angle,
            speed = 0.28f + random.nextFloat() * 0.38f,
            size = 2.5f + random.nextFloat() * 3.5f,
            colorIndex = index,
        )
    }
}

/** Normalized offset (x, y) of a particle at [progress] from 0 to 1. */
fun confettiOffset(particle: ConfettiParticle, progress: Float): Pair<Float, Float> {
    val p = progress.coerceIn(0f, 1f)
    val spread = particle.speed * p
    val x = cos(particle.angleRad).toFloat() * spread
    val y = sin(particle.angleRad).toFloat() * spread + 0.35f * p * p
    return x to y
}

/** Fade-out alpha for a confetti particle from 0 to 1. */
fun confettiAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0f || p >= 1f) return 0f
    return (1f - p).coerceIn(0f, 1f)
}

/** True when a user-facing message reports a successful save, export or restore. */
fun isSuccessFeedbackMessage(message: String?): Boolean {
    val text = message?.trim()?.lowercase() ?: return false
    return text.startsWith("journal entry saved") ||
        text.startsWith("journal entry updated") ||
        text.startsWith("journal entry restored") ||
        text.startsWith("journal exported") ||
        text.startsWith("template applied") ||
        text.startsWith("template saved") ||
        text.startsWith("backup file exported") ||
        text.startsWith("backup file restored") ||
        text.startsWith("cloud copy deleted")
}

/** Expanding ring drawn on a Canvas. Rests at progress 0 when [trigger] is 0. */
@Composable
fun RingBurst(
    trigger: Int,
    color: Color,
    modifier: Modifier = Modifier,
    durationMillis: Int = 700,
) {
    val reduceMotion = rememberReduceMotion()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(trigger, reduceMotion) {
        if (trigger <= 0 || reduceMotion) {
            progress.snapTo(0f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis, easing = FastOutSlowInEasing))
    }
    Canvas(modifier = modifier) {
        val p = progress.value
        if (p <= 0f || p >= 1f) return@Canvas
        val maxRadius = size.minDimension * 0.48f
        val radius = maxRadius * p
        val alpha = (1f - p) * 0.85f
        drawCircle(
            color = color.copy(alpha = alpha),
            radius = radius,
            center = Offset(size.width / 2f, size.height / 2f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5.dp.toPx()),
        )
        drawCircle(
            color = color.copy(alpha = alpha * 0.45f),
            radius = radius * 0.62f,
            center = Offset(size.width / 2f, size.height / 2f),
        )
    }
}

/** Short confetti particle burst overlay. Skipped when reduced motion is on. */
@Composable
fun ConfettiOverlay(
    trigger: Any?,
    colors: List<Color>,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    val progress = remember { Animatable(0f) }
    val particles = remember { confettiParticles() }
    LaunchedEffect(trigger, reduceMotion) {
        if (trigger == null || reduceMotion) {
            progress.snapTo(0f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(Motion.CelebrationMillis, easing = FastOutSlowInEasing))
    }
    Canvas(modifier = modifier) {
        val p = progress.value
        if (p <= 0f || p >= 1f || colors.isEmpty()) return@Canvas
        val alpha = confettiAlpha(p)
        val minSide = size.minDimension
        val center = Offset(size.width / 2f, size.height / 2f)
        particles.forEach { particle ->
            val (dx, dy) = confettiOffset(particle, p)
            val position = Offset(
                x = center.x + dx * minSide,
                y = center.y + dy * minSide,
            )
            if (position.x in 0f..size.width && position.y in 0f..size.height) {
                val color = colors[particle.colorIndex % colors.size].copy(alpha = alpha)
                drawCircle(
                    color = color,
                    radius = particle.size.dp.toPx() * (1f - p * 0.45f),
                    center = position,
                )
            }
        }
    }
}

/** Scales its content with a spring when [trigger] becomes positive. */
@Composable
fun BounceOnTrigger(
    trigger: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    val scale = remember { Animatable(1f) }
    LaunchedEffect(trigger, reduceMotion) {
        if (trigger > 0 && !reduceMotion) {
            scale.snapTo(0.45f)
            scale.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 420f))
        } else {
            scale.snapTo(1f)
        }
    }
    Box(
        modifier = modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        },
        contentAlignment = Alignment.Center,
        content = { content() },
    )
}

/** Small green check badge that pops in and fades out for success feedback. */
@Composable
fun SuccessFlashBadge(
    trigger: Any?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.secondary,
) {
    val reduceMotion = rememberReduceMotion()
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(0.6f) }
    LaunchedEffect(trigger, reduceMotion) {
        if (trigger == null || reduceMotion) {
            alpha.snapTo(0f)
            return@LaunchedEffect
        }
        alpha.snapTo(1f)
        scale.snapTo(0.6f)
        scale.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 420f))
        delay(650)
        alpha.animateTo(0f, tween(220))
    }
    if (alpha.value > 0f) {
        Box(
            modifier = modifier
                .size(46.dp)
                .graphicsLayer {
                    this.alpha = alpha.value
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .background(color, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = HabitAccents.OnAccent,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

/** Number text that rolls up or down to [value] when it changes. */
@Composable
fun AnimatedStreakNumber(
    value: Long,
    modifier: Modifier = Modifier,
    suffix: String = "",
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontSize: TextUnit = 20.sp,
    fontWeight: FontWeight = FontWeight.ExtraBold,
) {
    val reduceMotion = rememberReduceMotion()
    val shown by animateIntAsState(
        targetValue = value.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt(),
        animationSpec = if (reduceMotion) {
            androidx.compose.animation.core.snap()
        } else {
            tween(durationMillis = 450, easing = FastOutSlowInEasing)
        },
        label = "streakNumber",
    )
    Text(
        text = "$shown$suffix",
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
    )
}
