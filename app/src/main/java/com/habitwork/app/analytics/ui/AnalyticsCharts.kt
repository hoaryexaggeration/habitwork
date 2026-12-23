package com.habitwork.app.analytics.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Draws a simple bar chart from daily values. Negative values are ignored. */
@Composable
fun AnalyticsBarChart(
    values: List<Float>,
    barColor: Color,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp)
            .semantics { this.contentDescription = contentDescription }
    ) {
        val baseline = size.height - 2.dp.toPx()
        drawLine(
            color = barColor.copy(alpha = 0.25f),
            start = Offset(0f, baseline),
            end = Offset(size.width, baseline),
            strokeWidth = 1.dp.toPx(),
        )
        if (values.isEmpty()) return@Canvas
        val max = values.maxOrNull() ?: 0f
        if (max <= 0f) return@Canvas

        val slot = size.width / values.size
        val barWidth = (slot * 0.62f).coerceAtLeast(2f)
        val chartHeight = size.height - 8.dp.toPx()
        values.forEachIndexed { index, raw ->
            val value = raw.coerceAtLeast(0f)
            if (value <= 0f) return@forEachIndexed
            val ratio = (value / max).coerceIn(0f, 1f)
            val height = (chartHeight * ratio).coerceAtLeast(3.dp.toPx())
            val left = index * slot + (slot - barWidth) / 2f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, baseline - height),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2.5f, barWidth / 2.5f),
            )
        }
    }
}

/**
 * Draws a line with dots. Null values are gaps and are never connected, so
 * missing days do not get made-up values.
 */
@Composable
fun AnalyticsLineChart(
    values: List<Float?>,
    minValue: Float,
    maxValue: Float,
    lineColor: Color,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(130.dp)
            .semantics { this.contentDescription = contentDescription }
    ) {
        val padding = 8.dp.toPx()
        val chartHeight = (size.height - padding * 2f).coerceAtLeast(1f)
        val chartWidth = (size.width - padding * 2f).coerceAtLeast(1f)
        val span = (maxValue - minValue).coerceAtLeast(1f)

        // Two soft guide lines.
        listOf(0f, 0.5f, 1f).forEach { fraction ->
            val y = padding + chartHeight * fraction
            drawLine(
                color = lineColor.copy(alpha = 0.14f),
                start = Offset(padding, y),
                end = Offset(size.width - padding, y),
                strokeWidth = 1.dp.toPx(),
            )
        }

        if (values.isEmpty()) return@Canvas
        fun xFor(index: Int): Float = if (values.size == 1) {
            size.width / 2f
        } else {
            padding + chartWidth * (index.toFloat() / (values.size - 1).toFloat())
        }
        fun yFor(value: Float): Float {
            val ratio = ((value - minValue) / span).coerceIn(0f, 1f)
            return padding + chartHeight * (1f - ratio)
        }

        val path = Path()
        var hasOpenSegment = false
        values.forEachIndexed { index, value ->
            if (value == null) {
                hasOpenSegment = false
                return@forEachIndexed
            }
            val x = xFor(index)
            val y = yFor(value)
            if (hasOpenSegment) {
                path.lineTo(x, y)
            } else {
                path.moveTo(x, y)
                hasOpenSegment = true
            }
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
        )
        values.forEachIndexed { index, value ->
            if (value == null) return@forEachIndexed
            drawCircle(
                color = lineColor,
                radius = 3.2.dp.toPx(),
                center = Offset(xFor(index), yFor(value)),
            )
        }
    }
}
