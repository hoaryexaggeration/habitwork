package com.habitwork.app.ui.components

import android.view.SoundEffectConstants
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habitwork.app.ui.theme.HabitAccents

/**
 * Tactile 3D button with a darker lip along the bottom edge.
 *
 * The colored face fills the full button size. On press the face moves down
 * over the lip and scales slightly, then springs back on release. The lip is
 * drawn only on the bottom edge, so no dark strip appears at the top.
 */
@Composable
fun DuolingoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    lipColor: Color = lipColorFor(containerColor),
    contentColor: Color = contentColorFor(containerColor),
    leadingIcon: ImageVector? = null,
    shape: Shape = RoundedCornerShape(16.dp),
    lipHeight: Dp = 4.dp,
    horizontalPadding: Dp = 18.dp,
    verticalPadding: Dp = 12.dp,
) {
    val view = LocalView.current
    val haptics = rememberAppHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (isPressed) lipHeight else 0.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 1200f),
        label = "buttonPressOffset",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 1200f),
        label = "buttonPressScale",
    )
    val faceTop = lerp(containerColor, HabitAccents.OnAccent, 0.08f)

    Box(
        modifier = modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptics.tap()
                    view.playSoundEffect(SoundEffectConstants.CLICK)
                    onClick()
                },
            ),
        propagateMinConstraints = true,
    ) {
        // Lip layer. Draw only the bottom strip so the pressed face does not
        // reveal a dark line at the top edge.
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    val lipPx = lipHeight.toPx()
                    if (lipPx > 0f) {
                        drawRect(
                            color = lipColor,
                            topLeft = Offset(0f, size.height - lipPx),
                            size = Size(size.width, lipPx),
                        )
                    }
                },
        )
        // Bottom padding reserves space for the lip under the face.
        // propagateMinConstraints makes fillMaxWidth and weight callers pass
        // their full width to the face, while wrap-content callers stay
        // compact around their label.
        Box(
            modifier = Modifier.padding(bottom = lipHeight),
            propagateMinConstraints = true,
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationY = pressOffset.toPx()
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .clip(shape)
                    .background(
                        brush = Brush.verticalGradient(colors = listOf(faceTop, containerColor)),
                        shape = shape,
                    )
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    leadingIcon?.let { icon ->
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = text,
                        color = contentColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 20.sp,
                        letterSpacing = 0.1.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun lipColorFor(color: Color): Color =
    lerp(color, HabitAccents.Ink, 0.32f).copy(alpha = 1f)

private fun contentColorFor(container: Color): Color =
    if (container.luminance() > 0.45f) HabitAccents.OnLightAccent else HabitAccents.OnAccent
