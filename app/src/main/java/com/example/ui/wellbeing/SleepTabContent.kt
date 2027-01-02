package com.example.ui.wellbeing

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.wellbeing.SleepAnalyticsMath
import com.example.wellbeing.SleepAnalyticsSummary
import com.example.wellbeing.SleepNightRecord
import com.example.wellbeing.SleepNightStatus
import com.example.wellbeing.UsageRangeMath
import kotlin.math.abs

@Composable
fun SleepTabContent(
    sleep: SleepAnalyticsSummary,
    onUpdateSleepSchedule: (sleepMinutes: Int, wakeMinutes: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val wp = LocalWellbeingPalette.current
    val context = LocalContext.current

    val openScheduleEditor: () -> Unit = {
        val initSleepH = ((sleep.defaultBedtimeMinutes % 1440) + 1440) % 1440 / 60
        val initSleepM = ((sleep.defaultBedtimeMinutes % 1440) + 1440) % 1440 % 60
        val initWakeH = ((sleep.defaultWakeMinutes % 1440) + 1440) % 1440 / 60
        val initWakeM = ((sleep.defaultWakeMinutes % 1440) + 1440) % 1440 % 60

        TimePickerDialog(
            context,
            { _, pickedSleepH, pickedSleepM ->
                val newSleepMin = pickedSleepH * 60 + pickedSleepM
                TimePickerDialog(
                    context,
                    { _, pickedWakeH, pickedWakeM ->
                        val newWakeMin = pickedWakeH * 60 + pickedWakeM
                        onUpdateSleepSchedule(newSleepMin, newWakeMin)
                    },
                    initWakeH,
                    initWakeM,
                    false
                ).apply {
                    setTitle("وقت الاستيقاظ المستهدف")
                }.show()
            },
            initSleepH,
            initSleepM,
            false
        ).apply {
            setTitle("وقت النوم المستهدف")
        }.show()
    }

    val attainmentFraction = if (sleep.targetDurationMs > 0L) {
        (sleep.averageDurationMs.toFloat() / sleep.targetDurationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val chronologicalNights = remember(sleep.nights) {
        sleep.nights.sortedBy { it.wakeDateIso }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Sleep Hero Summary Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sleep_hero_card"),
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, wp.heroText.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    wp.heroStart,
                                    wp.heroEnd
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(wp.heroChipBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NightsStay,
                                        contentDescription = null,
                                        tint = wp.heroText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "متوسط وقت النوم",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = wp.heroTextMuted
                                )
                            }
                            if (sleep.durationDelta.percentChange != null) {
                                val pct = sleep.durationDelta.percentChange
                                val arrow = if (pct > 0) "↑" else if (pct < 0) "↓" else "•"
                                val sign = if (pct > 0) "+" else if (pct < 0) "-" else ""
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = wp.heroChipBg
                                ) {
                                    Text(
                                        text = "$arrow $sign${abs(pct)}%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = wp.heroText,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = if (sleep.averageDurationMs > 0L) {
                                UsageRangeMath.formatDurationArabic(sleep.averageDurationMs)
                            } else {
                                "لا توجد بيانات"
                            },
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.Bold,
                            color = wp.heroText
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "الهدف اليومي: ${UsageRangeMath.formatDurationArabic(sleep.targetDurationMs)}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = wp.heroTextMuted
                                )
                                Text(
                                    text = "${(attainmentFraction * 100f).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = wp.heroText
                                )
                            }
                            LinearProgressIndicator(
                                progress = { attainmentFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = wp.tealAccent,
                                trackColor = wp.heroText.copy(alpha = 0.16f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SleepHeroStatPill(
                                title = "متوسط النوم",
                                value = sleep.avgBedtimeMinutes?.let {
                                    SleepAnalyticsMath.formatMinutesClockArabic(it)
                                } ?: "—",
                                modifier = Modifier.weight(1f)
                            )
                            SleepHeroStatPill(
                                title = "الاستيقاظ",
                                value = sleep.avgWakeMinutes?.let {
                                    SleepAnalyticsMath.formatMinutesClockArabic(it)
                                } ?: "—",
                                modifier = Modifier.weight(1f)
                            )
                            SleepHeroStatPill(
                                title = "الانتظام",
                                value = if (sleep.nights.isNotEmpty()) "${sleep.consistencyScore}%" else "—",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Target Sleep Schedule Editor Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sleep_schedule_card"),
                shape = RoundedCornerShape(16.dp),
                color = wp.surface,
                border = BorderStroke(1.dp, wp.borderAccent.copy(alpha = if (wp.isDark) 0.5f else 0.7f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(wp.blueContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = wp.onBlueContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "جدول النوم المستهدف",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = wp.textPrimary
                        )
                        Text(
                            text = "النوم ${SleepAnalyticsMath.formatMinutesClockArabic(sleep.defaultBedtimeMinutes)} • الاستيقاظ ${SleepAnalyticsMath.formatMinutesClockArabic(sleep.defaultWakeMinutes)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = wp.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = openScheduleEditor,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sleep_schedule_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = wp.bluePrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "تعديل",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = wp.bluePrimary
                        )
                    }
                }
            }
        }

        // Nightly Sleep Bars Chart
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = wp.surface,
                border = BorderStroke(1.dp, wp.border.copy(alpha = 0.75f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ساعات النوم الليلية",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = wp.textPrimary
                        )
                        Text(
                            text = "${chronologicalNights.size} ليلة",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = wp.textSecondary
                        )
                    }

                    if (chronologicalNights.isEmpty()) {
                        Text(
                            text = "لم تُرصد فترات نوم كافية في هذه الفترة بعد. يُستنتج النوم تلقائياً من فترات إغلاق الشاشة الطويلة ليلاً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = wp.textSecondary,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        SleepDurationBarsChart(
                            nights = chronologicalNights,
                            targetDurationMs = sleep.targetDurationMs
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SleepLegendDot(color = wp.tealAccent, label = "مثالي")
                            SleepLegendDot(color = wp.bluePrimary, label = "مناسب")
                            SleepLegendDot(color = wp.warningFg, label = "قصير / سهر")
                        }
                    }
                }
            }
        }

        // Late-Night Screen & Consistency + Insight Card
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SleepKpiTile(
                    icon = Icons.Rounded.PhoneAndroid,
                    iconTint = if (sleep.avgLateNightScreenMs >= 30L * 60_000L) wp.warningFg else wp.bluePrimary,
                    title = "سهر بعد الموعد",
                    value = UsageRangeMath.formatDurationCompact(sleep.avgLateNightScreenMs),
                    subtitle = "متوسط/ليلة",
                    modifier = Modifier.weight(1f)
                )
                SleepKpiTile(
                    icon = Icons.Rounded.CheckCircle,
                    iconTint = wp.tealAccent,
                    title = "ليالٍ منتظمة",
                    value = if (sleep.nights.isNotEmpty()) "${sleep.nightsOnSchedule}/${sleep.nights.size}" else "0/0",
                    subtitle = if (sleep.longestSleepMs > 0L) {
                        "أطول: ${UsageRangeMath.formatDurationCompact(sleep.longestSleepMs)}"
                    } else {
                        "ملتزمة بالجدول"
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (sleep.insightArabic.isNotBlank()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = wp.blueContainer.copy(alpha = if (wp.isDark) 0.55f else 0.7f),
                    border = BorderStroke(1.dp, wp.borderAccent.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = wp.bluePrimary,
                            modifier = Modifier
                                .size(19.dp)
                                .padding(top = 1.dp)
                        )
                        Text(
                            text = sleep.insightArabic,
                            style = MaterialTheme.typography.bodySmall,
                            color = wp.textPrimary,
                            lineHeight = 19.sp
                        )
                    }
                }
            }
        }

        // Night-by-night detailed timeline
        if (sleep.nights.isNotEmpty()) {
            item {
                Text(
                    text = "سجل الليالي (${sleep.nights.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = wp.textPrimary,
                    modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                )
            }
            items(sleep.nights, key = { it.wakeDateIso }) { night ->
                SleepNightCard(night = night)
            }
        }

        item { Spacer(modifier = Modifier.height(10.dp)) }
    }
}

@Composable
private fun SleepHeroStatPill(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val wp = LocalWellbeingPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(wp.heroChipBg)
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = wp.heroTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Bold,
                color = wp.heroText,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun SleepKpiTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val wp = LocalWellbeingPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = wp.surface,
        border = BorderStroke(1.dp, wp.border.copy(alpha = 0.75f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = wp.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = wp.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = iconTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SleepLegendDot(color: Color, label: String) {
    val wp = LocalWellbeingPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = wp.textSecondary
        )
    }
}

@Composable
private fun SleepDurationBarsChart(
    nights: List<SleepNightRecord>,
    targetDurationMs: Long
) {
    val wp = LocalWellbeingPalette.current
    val gridColor = wp.border.copy(alpha = 0.5f)
    val maxHours = remember(nights, targetDurationMs) {
        val peakMs = maxOf(
            nights.maxOfOrNull { it.estimatedDurationMs } ?: 0L,
            targetDurationMs,
            8L * 3_600_000L
        )
        ((peakMs / 3_600_000.0) * 1.12).coerceAtLeast(8.0)
    }

    val labelStep = when {
        nights.size <= 8 -> 1
        nights.size <= 16 -> 2
        else -> 4
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
                .semantics { contentDescription = "رسم بياني لساعات النوم لكل ليلة" }
        ) {
            if (nights.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            val topPad = 10.dp.toPx()
            val bottomPad = 4.dp.toPx()
            val chartH = h - topPad - bottomPad

            for (i in 0..2) {
                val y = topPad + chartH * (i / 2f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Target sleep dashed line
            val targetHours = targetDurationMs / 3_600_000.0
            val targetRatio = (targetHours / maxHours).toFloat().coerceIn(0f, 1f)
            val targetY = topPad + chartH * (1f - targetRatio)
            drawLine(
                color = wp.tealAccent.copy(alpha = 0.85f),
                start = Offset(0f, targetY),
                end = Offset(w, targetY),
                strokeWidth = 1.6.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f))
            )

            val slotW = w / nights.size.toFloat()
            val barW = (slotW * 0.56f).coerceIn(5.dp.toPx(), 28.dp.toPx())
            val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

            nights.forEachIndexed { idx, night ->
                val hrs = night.estimatedDurationMs / 3_600_000.0
                val ratio = (hrs / maxHours).toFloat().coerceIn(0f, 1f)
                val barH = (chartH * ratio).coerceAtLeast(4.dp.toPx())
                val x = idx * slotW + (slotW - barW) / 2f
                val y = topPad + (chartH - barH)
                val color = when (night.status) {
                    SleepNightStatus.OPTIMAL -> wp.tealAccent
                    SleepNightStatus.GOOD -> wp.bluePrimary
                    SleepNightStatus.SHORT, SleepNightStatus.LATE_SCREEN -> wp.warningFg
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(color, color.copy(alpha = 0.65f)),
                        startY = y,
                        endY = y + barH
                    ),
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = radius
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            nights.forEachIndexed { idx, night ->
                val show = idx % labelStep == 0 || idx == nights.lastIndex
                val dayPart = night.wakeDateIso.takeLast(2).trimStart('0').ifEmpty { "0" }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    if (show) {
                        Text(
                            text = dayPart,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = wp.textSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepNightCard(night: SleepNightRecord) {
    val wp = LocalWellbeingPalette.current
    val statusColor = when (night.status) {
        SleepNightStatus.OPTIMAL -> wp.tealAccent
        SleepNightStatus.GOOD -> wp.bluePrimary
        SleepNightStatus.SHORT, SleepNightStatus.LATE_SCREEN -> wp.warningFg
    }
    val statusBg = when (night.status) {
        SleepNightStatus.OPTIMAL -> wp.positiveBg
        SleepNightStatus.GOOD -> wp.blueContainer
        SleepNightStatus.SHORT, SleepNightStatus.LATE_SCREEN -> wp.warningBg
    }

    // Visual sleep span mapped onto an 18:00 (0m) -> 13:00 (1140m) overnight track
    val trackStartFrac = remember(night.bedtimeMinutesOfDay) {
        val rel = if (night.bedtimeMinutesOfDay >= 18 * 60) {
            night.bedtimeMinutesOfDay - 18 * 60
        } else {
            (night.bedtimeMinutesOfDay + 6 * 60).coerceAtMost(19 * 60)
        }
        (rel.toFloat() / (19f * 60f)).coerceIn(0f, 0.92f)
    }
    val trackEndFrac = remember(night.wakeMinutesOfDay, trackStartFrac) {
        val rel = if (night.wakeMinutesOfDay >= 18 * 60) {
            night.wakeMinutesOfDay - 18 * 60
        } else {
            (night.wakeMinutesOfDay + 6 * 60).coerceAtMost(19 * 60)
        }
        (rel.toFloat() / (19f * 60f)).coerceIn(trackStartFrac + 0.06f, 1f)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = wp.surface,
        border = BorderStroke(1.dp, wp.border.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = night.wakeDateLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = wp.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusBg
                ) {
                    Text(
                        text = "${night.status.labelAr} • ${night.qualityScore}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            // Visual overnight window bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(wp.surfaceSubtle)
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(8.dp)) {
                    val startX = size.width * trackStartFrac
                    val barW = (size.width * (trackEndFrac - trackStartFrac)).coerceAtLeast(8.dp.toPx())
                    drawRoundRect(
                        color = statusColor,
                        topLeft = Offset(startX, 0f),
                        size = Size(barW, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = null,
                        tint = wp.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = SleepAnalyticsMath.formatMinutesClockArabic(night.bedtimeMinutesOfDay),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = wp.textSecondary
                    )
                    Text(
                        text = "←",
                        style = MaterialTheme.typography.labelSmall,
                        color = wp.textSecondary
                    )
                    Icon(
                        imageVector = Icons.Rounded.WbSunny,
                        contentDescription = null,
                        tint = wp.warningFg,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = SleepAnalyticsMath.formatMinutesClockArabic(night.wakeMinutesOfDay),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = wp.textSecondary
                    )
                }

                Text(
                    text = UsageRangeMath.formatDurationArabic(night.estimatedDurationMs),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = wp.bluePrimary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = SleepAnalyticsMath.formatDeviationArabic(night.bedtimeDeviationMinutes),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (abs(night.bedtimeDeviationMinutes) <= 20) wp.tealAccent else wp.textSecondary
                )
                val latePart = if (night.lateNightScreenMs >= 60_000L) {
                    "سهر: ${UsageRangeMath.formatDurationCompact(night.lateNightScreenMs)}"
                } else {
                    "بلا سهر"
                }
                val hint = if (night.isFromSessions) latePart else "$latePart • تقدير من النشاط"
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (night.lateNightScreenMs >= 30L * 60_000L) wp.warningFg else wp.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Compact sleep peek card displayed inside the Screen Time overview tab
 * so users immediately spot sleep patterns and can jump into the full Sleep tab.
 */
@Composable
fun SleepQuickPeekCard(
    sleep: SleepAnalyticsSummary,
    onOpenSleepTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val wp = LocalWellbeingPalette.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onOpenSleepTab() }
            .testTag("screen_time_sleep_peek_card"),
        shape = RoundedCornerShape(16.dp),
        color = wp.surface,
        border = BorderStroke(1.dp, wp.borderAccent.copy(alpha = if (wp.isDark) 0.5f else 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(wp.blueContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.NightsStay,
                    contentDescription = null,
                    tint = wp.onBlueContainer,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "تحليل وقت النوم",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = wp.textPrimary
                    )
                    if (sleep.nights.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = wp.positiveBg
                        ) {
                            Text(
                                text = "انتظام ${sleep.consistencyScore}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.Bold,
                                color = wp.positiveFg,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                Text(
                    text = if (sleep.averageDurationMs > 0L) {
                        val bedStr = sleep.avgBedtimeMinutes?.let { SleepAnalyticsMath.formatMinutesClockArabic(it) } ?: "—"
                        "متوسط ${UsageRangeMath.formatDurationArabic(sleep.averageDurationMs)} • النوم $bedStr"
                    } else {
                        "اضغط لعرض تحليل النوم وضبط موعدك المستهدف"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = wp.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "التفاصيل",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = wp.bluePrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
