package com.example.ui.wellbeing

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.wellbeing.UsageChartBucket
import com.example.wellbeing.UsageRangeMath
import kotlin.math.roundToInt

@Immutable
data class DonutSlice(
    val label: String,
    val valueMs: Long,
    val color: Color,
    val packageName: String? = null
)

@Composable
fun rememberWellbeingSeriesColors(): List<Color> {
    return LocalWellbeingPalette.current.chartSeries
}

@Composable
fun UsageDonutChart(
    slices: List<DonutSlice>,
    centerLabel: String,
    centerValue: String,
    modifier: Modifier = Modifier
) {
    val total = remember(slices) { slices.sumOf { it.valueMs.coerceAtLeast(0L) } }
    val wp = LocalWellbeingPalette.current
    val trackColor = wp.surfaceSubtle
    val summaryDescription = "$centerLabel: $centerValue"

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .size(148.dp)
                .align(Alignment.CenterHorizontally)
                .semantics { contentDescription = summaryDescription },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(148.dp)) {
                val strokeWidth = 16.dp.toPx()
                val diameter = minOf(size.width, size.height) - strokeWidth
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                )

                if (total > 0L) {
                    val gapDegrees = if (slices.count { it.valueMs > 0L } > 1) 2.5f else 0f
                    var currentAngle = -90f
                    slices.filter { it.valueMs > 0L }.forEach { slice ->
                        val rawSweep = (slice.valueMs.toFloat() / total.toFloat()) * 360f
                        val sweep = (rawSweep - gapDegrees).coerceAtLeast(1.2f)
                        drawArc(
                            color = slice.color,
                            startAngle = currentAngle + gapDegrees / 2f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                        currentAngle += rawSweep
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = centerLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = wp.textSecondary
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = centerValue,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = wp.textPrimary
                )
            }
        }

        if (slices.isNotEmpty() && total > 0L) {
            Spacer(modifier = Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                slices.forEach { slice ->
                    val pct = ((slice.valueMs.toDouble() / total.toDouble()) * 100.0).roundToInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(slice.color)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = slice.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = wp.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = wp.textSecondary,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.width(42.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = UsageRangeMath.formatDurationCompact(slice.valueMs),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = wp.textPrimary,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.width(56.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UsageBarChart(
    buckets: List<UsageChartBucket>,
    valueSelector: (UsageChartBucket) -> Long,
    peakFormatter: (Long) -> String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val values = remember(buckets) { buckets.map(valueSelector) }
    val maxVal = remember(values) { values.maxOrNull()?.coerceAtLeast(1L) ?: 1L }
    val labelStep = remember(buckets.size) {
        when {
            buckets.size <= 8 -> 1
            buckets.size <= 16 -> 2
            buckets.size <= 24 -> 4
            else -> 6
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "الذروة: ${peakFormatter(values.maxOrNull() ?: 0L)}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${buckets.size} فترة",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .semantics { contentDescription = "رسم بياني بالأعمدة" }
        ) {
            if (buckets.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            val bottomPad = 4.dp.toPx()
            val topPad = 8.dp.toPx()
            val chartH = h - bottomPad - topPad

            // 3 horizontal subtle grid lines
            for (i in 0..2) {
                val y = topPad + chartH * (i / 2f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (i < 2) PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) else null
                )
            }

            val count = buckets.size
            val slotW = w / count.toFloat()
            val barW = (slotW * 0.58f).coerceIn(4.dp.toPx(), 28.dp.toPx())
            val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            val peakValue = values.maxOrNull() ?: 0L

            values.forEachIndexed { idx, v ->
                val ratio = (v.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val barH = (chartH * ratio).coerceAtLeast(if (v > 0L) 3.dp.toPx() else 0f)
                val x = idx * slotW + (slotW - barW) / 2f
                val y = topPad + (chartH - barH)
                if (barH > 0f) {
                    val isPeak = v > 0L && v == peakValue
                    val topColor = if (isPeak) accentColor else accentColor.copy(alpha = 0.78f)
                    val bottomColor = if (isPeak) accentColor.copy(alpha = 0.72f) else accentColor.copy(alpha = 0.36f)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(topColor, bottomColor),
                            startY = y,
                            endY = y + barH
                        ),
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = radius
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            buckets.forEachIndexed { idx, bucket ->
                val show = idx % labelStep == 0 || idx == buckets.lastIndex
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    if (show) {
                        Text(
                            text = bucket.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                lineHeight = 12.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UsageLineChart(
    buckets: List<UsageChartBucket>,
    previousAverageMs: Long,
    accentColor: Color = LocalWellbeingPalette.current.tealAccent,
    comparisonColor: Color = LocalWellbeingPalette.current.border,
    showLegend: Boolean = true,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val values = remember(buckets) { buckets.map { it.totalForegroundMs } }
    val maxVal = remember(values, previousAverageMs) {
        maxOf(values.maxOrNull() ?: 0L, previousAverageMs, 1L)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (showLegend) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = 16.dp, height = 3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(accentColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "الفترة الحالية",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (previousAverageMs > 0L) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(width = 16.dp, height = 2.dp)
                                .background(comparisonColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "متوسط السابقة (${UsageRangeMath.formatDurationCompact(previousAverageMs)})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp)
                .semantics { contentDescription = "رسم بياني خطي لاتجاه وقت الشاشة" }
        ) {
            if (buckets.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            val padY = 10.dp.toPx()
            val padX = 8.dp.toPx()
            val plotW = (w - padX * 2).coerceAtLeast(1f)
            val plotH = (h - padY * 2).coerceAtLeast(1f)

            drawLine(
                color = gridColor,
                start = Offset(padX, h - padY),
                end = Offset(w - padX, h - padY),
                strokeWidth = 1.dp.toPx()
            )

            // Previous period average dashed baseline
            if (previousAverageMs > 0L) {
                val avgRatio = (previousAverageMs.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val avgY = padY + plotH * (1f - avgRatio)
                drawLine(
                    color = comparisonColor,
                    start = Offset(padX, avgY),
                    end = Offset(w - padX, avgY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            }

            val points = values.mapIndexed { idx, v ->
                val x = if (values.size == 1) {
                    w / 2f
                } else {
                    padX + (idx.toFloat() / (values.size - 1).toFloat()) * plotW
                }
                val ratio = (v.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val y = padY + plotH * (1f - ratio)
                Offset(x, y)
            }

            if (points.size >= 2) {
                val fillPath = Path().apply {
                    moveTo(points.first().x, h - padY)
                    points.forEach { lineTo(it.x, it.y) }
                    lineTo(points.last().x, h - padY)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(accentColor.copy(alpha = 0.28f), accentColor.copy(alpha = 0.02f)),
                        startY = padY,
                        endY = h - padY
                    )
                )

                val linePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) {
                        lineTo(points[i].x, points[i].y)
                    }
                }
                drawPath(
                    path = linePath,
                    color = accentColor,
                    style = Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            if (points.size <= 16) {
                points.forEach { pt ->
                    drawCircle(color = accentColor, radius = 3.5.dp.toPx(), center = pt)
                }
            }
        }
    }
}

/**
 * 24-hour x 7-day heatmap matrix.
 * Row order follows Arabic week: Saturday (0) ... Friday (6).
 */
@Composable
fun HourlyHeatmapChart(
    matrix: Array<LongArray>,
    modifier: Modifier = Modifier
) {
    val wp = LocalWellbeingPalette.current
    val baseColor = wp.heatmapBase
    val emptyColor = wp.heatmapEmpty
    val dayLabels = remember { listOf("سبت", "أحد", "إثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة") }
    val maxVal = remember(matrix) {
        var m = 0L
        matrix.forEach { row -> row.forEach { v -> if (v > m) m = v } }
        m.coerceAtLeast(1L)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "خريطة حرارية لاستخدام الهاتف حسب الساعة واليوم" },
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        matrix.forEachIndexed { rowIdx, hours ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dayLabels.getOrElse(rowIdx) { "" },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = wp.textSecondary,
                    modifier = Modifier.width(36.dp),
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(4.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (h in 0 until 24) {
                        val v = hours.getOrElse(h) { 0L }
                        val alpha = if (v <= 0L) 0f else (0.20f + 0.80f * (v.toFloat() / maxVal.toFloat())).coerceIn(0.20f, 1f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (v <= 0L) emptyColor else baseColor.copy(alpha = alpha))
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 42.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("0ص", "6ص", "12م", "6م", "11م").forEach { tick ->
                Text(
                    text = tick,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "أقل",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(6.dp))
            listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { lvl ->
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (lvl == 0f) emptyColor else baseColor.copy(alpha = lvl))
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(
                text = "أكثر",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AppHourlyBarChart(
    hourlyMs: LongArray,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val maxVal = remember(hourlyMs) { hourlyMs.maxOrNull()?.coerceAtLeast(1L) ?: 1L }
    val trackColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .semantics { contentDescription = "توزيع استخدام التطبيق على مدار 24 ساعة" }
        ) {
            val w = size.width
            val h = size.height
            val slotW = w / 24f
            val barW = (slotW * 0.65f).coerceAtLeast(3.dp.toPx())
            val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())

            drawLine(
                color = trackColor,
                start = Offset(0f, h - 1f),
                end = Offset(w, h - 1f),
                strokeWidth = 1.dp.toPx()
            )

            for (hour in 0 until 24) {
                val v = hourlyMs.getOrElse(hour) { 0L }
                if (v <= 0L) continue
                val ratio = (v.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val barH = ((h - 8.dp.toPx()) * ratio).coerceAtLeast(3.dp.toPx())
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(hour * slotW + (slotW - barW) / 2f, h - barH),
                    size = Size(barW, barH),
                    cornerRadius = radius
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("0ص", "6ص", "12م", "6م", "11م").forEach { tick ->
                Text(
                    text = tick,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
