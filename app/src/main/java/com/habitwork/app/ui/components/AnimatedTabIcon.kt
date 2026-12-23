package com.habitwork.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * Duolingo-style colorful tab icon. The selected icon bounces, wiggles,
 * then keeps a gentle pulse while it stays selected.
 */
@Composable
fun AnimatedTabIcon(
    icon: ImageVector,
    colors: List<Color>,
    selected: Boolean,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val scale = remember { Animatable(1f) }
    val rotation = remember { Animatable(0f) }

    LaunchedEffect(selected) {
        if (selected) {
            scale.snapTo(0.82f)
            rotation.snapTo(-14f)
            scale.animateTo(
                targetValue = 1.18f,
                animationSpec = spring(dampingRatio = 0.32f, stiffness = 650f),
            )
            rotation.animateTo(targetValue = 10f, animationSpec = tween(110))
            rotation.animateTo(targetValue = -7f, animationSpec = tween(100))
            rotation.animateTo(targetValue = 0f, animationSpec = tween(90))
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.45f, stiffness = 420f),
            )
            while (true) {
                scale.animateTo(
                    targetValue = 1.09f,
                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                )
                scale.animateTo(
                    targetValue = 0.98f,
                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                )
            }
        } else {
            rotation.animateTo(targetValue = 0f, animationSpec = tween(120))
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 400f),
            )
        }
    }

    Box(
        modifier = modifier
            .size(44.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                rotationZ = rotation.value
            },
        contentAlignment = Alignment.Center,
    ) {
        val shape = RoundedCornerShape(15.dp)
        Box(
            modifier = Modifier
                .size(38.dp)
                .then(
                    if (selected) {
                        Modifier
                            .shadow(elevation = 5.dp, shape = shape)
                            .background(Brush.linearGradient(colors), shape)
                    } else {
                        Modifier.background(colors.first().copy(alpha = 0.12f), shape)
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (selected) Color.White else colors.first().copy(alpha = 0.88f),
                modifier = Modifier.size(25.dp),
            )
        }
    }
}
