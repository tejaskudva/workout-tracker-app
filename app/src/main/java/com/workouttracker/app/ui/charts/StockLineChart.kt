package com.workouttracker.app.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.workouttracker.app.domain.BodyMetricsCalculator
import com.workouttracker.app.domain.ChartPoint
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

private fun formatShortDate(iso: String): String =
    runCatching { LocalDate.parse(iso).format(shortDateFormatter) }.getOrDefault(iso)

@Composable
fun StockLineChart(
    points: List<ChartPoint>,
    unitSuffix: String,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary
) {
    if (points.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(210.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Not enough data yet",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val rawMin = points.minOf { it.value }
    val rawMax = points.maxOf { it.value }
    val span = (rawMax - rawMin).let { if (it < 0.001) maxOf(abs(rawMax) * 0.1, 2.0) else it }
    val minY = (rawMin - span * 0.12).coerceAtLeast(0.0)
    val maxY = rawMax + span * 0.12
    val yRange = (maxY - minY).coerceAtLeast(0.1)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Compact Y-axis labels
            Column(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .height(190.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = BodyMetricsCalculator.formatOneDecimal(maxY),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = BodyMetricsCalculator.formatOneDecimal((maxY + minY) / 2.0),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = BodyMetricsCalculator.formatOneDecimal(minY),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(190.dp)
                    .pointerInput(points) {
                        detectTapGestures(
                            onTap = { offset ->
                                val idx = indexForX(offset.x, size.width.toFloat(), points.size)
                                onSelectIndex(idx)
                            }
                        )
                    }
                    .pointerInput(points) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, _ ->
                                val idx = indexForX(change.position.x, size.width.toFloat(), points.size)
                                onSelectIndex(idx)
                            },
                            onDragEnd = { onSelectIndex(null) },
                            onDragCancel = { onSelectIndex(null) }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val topPad = 8.dp.toPx()
                    val bottomPad = 8.dp.toPx()
                    val plotH = (h - topPad - bottomPad).coerceAtLeast(1f)

                    // Horizontal dashed gridlines
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    listOf(0f, 0.5f, 1f).forEach { frac ->
                        val y = topPad + plotH * frac
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }

                    val coords = points.mapIndexed { idx, pt ->
                        val x = if (points.size == 1) w / 2f else (idx.toFloat() / (points.size - 1)) * w
                        val yFrac = ((pt.value - minY) / yRange).toFloat().coerceIn(0f, 1f)
                        val y = topPad + plotH * (1f - yFrac)
                        Offset(x, y)
                    }

                    if (coords.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(coords.first().x, coords.first().y)
                            for (i in 1 until coords.size) {
                                lineTo(coords[i].x, coords[i].y)
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(coords.last().x, topPad + plotH)
                            lineTo(coords.first().x, topPad + plotH)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    lineColor.copy(alpha = 0.28f),
                                    lineColor.copy(alpha = 0.02f)
                                ),
                                startY = topPad,
                                endY = topPad + plotH
                            )
                        )

                        drawPath(
                            path = linePath,
                            color = lineColor,
                            style = Stroke(
                                width = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // Show dots when sparse so individual sessions are crisp
                    if (coords.size <= 16) {
                        coords.forEach { pt ->
                            drawCircle(
                                color = surfaceColor,
                                radius = 4.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = lineColor,
                                radius = 3.dp.toPx(),
                                center = pt
                            )
                        }
                    }

                    // Scrub crosshair highlight
                    val highlightIdx = selectedIndex?.takeIf { it in coords.indices }
                    if (highlightIdx != null) {
                        val target = coords[highlightIdx]
                        drawLine(
                            color = lineColor.copy(alpha = 0.55f),
                            start = Offset(target.x, 0f),
                            end = Offset(target.x, h),
                            strokeWidth = 1.5.dp.toPx()
                        )
                        drawCircle(
                            color = surfaceColor,
                            radius = 7.dp.toPx(),
                            center = target
                        )
                        drawCircle(
                            color = lineColor,
                            radius = 5.dp.toPx(),
                            center = target
                        )
                    }
                }
            }
        }

        // X-axis labels (start / mid / end)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 36.dp, top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatShortDate(points.first().date),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (points.size >= 3) {
                Text(
                    text = formatShortDate(points[points.size / 2].date),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (points.size >= 2) {
                Text(
                    text = formatShortDate(points.last().date),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = unitSuffix,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun MiniSparkline(
    points: List<ChartPoint>,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary
) {
    Canvas(modifier = modifier) {
        if (points.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val pad = 2.dp.toPx()
        val plotH = (h - pad * 2).coerceAtLeast(1f)

        if (points.size == 1) {
            drawCircle(
                color = lineColor,
                radius = 2.5.dp.toPx(),
                center = Offset(w / 2f, h / 2f)
            )
            return@Canvas
        }

        val min = points.minOf { it.value }
        val max = points.maxOf { it.value }
        val range = (max - min).takeIf { it > 0.001 } ?: 1.0

        val path = Path()
        points.forEachIndexed { idx, pt ->
            val x = (idx.toFloat() / (points.size - 1)) * w
            val yFrac = ((pt.value - min) / range).toFloat().coerceIn(0f, 1f)
            val y = pad + plotH * (1f - yFrac)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

private fun indexForX(x: Float, width: Float, count: Int): Int {
    if (count <= 1 || width <= 0f) return 0
    val clamped = (x / width).coerceIn(0f, 1f)
    return (clamped * (count - 1)).roundToInt().coerceIn(0, count - 1)
}
