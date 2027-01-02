package com.example.widget

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ClockFaceStyle
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class WallpaperBackdrop(val key: String, val labelAr: String) {
    OCEAN("ocean", "سماوي"),
    NIGHT("night", "ليلي"),
    LIGHT("light", "نهاري"),
    SUNSET("sunset", "غروب")
}

@Composable
fun WallpaperPreviewStage(
    backdrop: WallpaperBackdrop,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val brush = when (backdrop) {
        WallpaperBackdrop.OCEAN -> Brush.linearGradient(
            colors = listOf(
                Color(0xFF0C4A6E),
                Color(0xFF0284C7),
                Color(0xFF0D9488)
            )
        )
        WallpaperBackdrop.NIGHT -> Brush.linearGradient(
            colors = listOf(
                Color(0xFF060A14),
                Color(0xFF0F172A),
                Color(0xFF1E293B)
            )
        )
        WallpaperBackdrop.LIGHT -> Brush.linearGradient(
            colors = listOf(
                Color(0xFFE0F2FE),
                Color(0xFFF1F5F9),
                Color(0xFFCCFBF1)
            )
        )
        WallpaperBackdrop.SUNSET -> Brush.linearGradient(
            colors = listOf(
                Color(0xFF312E81),
                Color(0xFF0369A1),
                Color(0xFFD97706)
            )
        )
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(brush),
        contentAlignment = Alignment.Center
    ) {
        // Subtle ambient orbs so transparency differences stand out immediately
        Canvas(modifier = Modifier.fillMaxSize()) {
            val orbColor = when (backdrop) {
                WallpaperBackdrop.LIGHT -> Color.White.copy(alpha = 0.55f)
                WallpaperBackdrop.SUNSET -> Color(0xFFFDE68A).copy(alpha = 0.28f)
                else -> Color(0xFF38BDF8).copy(alpha = 0.20f)
            }
            drawCircle(
                color = orbColor,
                radius = size.minDimension * 0.42f,
                center = Offset(size.width * 0.18f, size.height * 0.22f)
            )
            drawCircle(
                color = Color.White.copy(alpha = if (backdrop == WallpaperBackdrop.LIGHT) 0.45f else 0.10f),
                radius = size.minDimension * 0.34f,
                center = Offset(size.width * 0.85f, size.height * 0.78f)
            )
        }
        Box(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}

@Composable
fun WidgetPreviewCard(
    kind: WidgetKind,
    style: WidgetCustomStyle,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val clean = style.clamped()
    val bgColor = Color(WidgetCardRenderer.withAlpha(clean.backgroundColor, clean.opacityPercent))
    val borderStroke = if (clean.borderEnabled && clean.borderOpacityPercent > 0) {
        BorderStroke(
            width = clean.borderWidthDp.dp,
            color = Color(WidgetCardRenderer.withAlpha(clean.borderColor, clean.borderOpacityPercent))
        )
    } else null
    val radius = clean.cornerRadiusDp.dp
    val pad: Dp = when {
        compact && clean.compactPadding -> 8.dp
        compact -> 10.dp
        clean.compactPadding -> 8.dp
        else -> 12.dp
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(radius))
            .background(bgColor)
            .then(
                if (borderStroke != null) {
                    Modifier.border(borderStroke, RoundedCornerShape(radius))
                } else Modifier
            )
            .padding(pad)
    ) {
        when (kind) {
            WidgetKind.CLOCK -> ClockWidgetPreviewBody(clean, compact)
            WidgetKind.MONTH_CALENDAR -> MonthCalendarPreviewBody(clean, compact)
            WidgetKind.TODAY_HABITS -> TodayHabitsPreviewBody(clean, compact)
            WidgetKind.MONTH_GOALS -> GoalsWidgetPreviewBody(clean, isMonth = true, compact = compact)
            WidgetKind.WEEK_GOALS -> GoalsWidgetPreviewBody(clean, isMonth = false, compact = compact)
            WidgetKind.PDF_READER -> PdfReaderPreviewBody(clean, compact = compact)
        }
    }
}

@Composable
private fun PdfReaderPreviewBody(style: WidgetCustomStyle, compact: Boolean) {
    val textScale = style.textScalePercent / 100f
    val primary = Color(style.textColor)
    val secondary = Color(style.secondaryTextColor)
    val accent = Color(style.accentColor)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        if (style.showHeader) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("‹", color = primary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = "كتابي المفضل.pdf",
                        color = primary,
                        fontSize = (11f * textScale).sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "صفحة 12 / 180 • علامة",
                        color = secondary,
                        fontSize = (9f * textScale).sp,
                        maxLines = 1
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("★", color = accent, fontSize = 12.sp)
                    Text("›", color = primary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("↗", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 76.dp else 112.dp)
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF0F172A).copy(alpha = 0.78f))
                )
                listOf(0.95f, 0.88f, 0.92f, 0.74f, 0.86f).forEach { fraction ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFF475569).copy(alpha = 0.35f))
                    )
                }
            }
        }
    }
}

@Composable
private fun ClockWidgetPreviewBody(style: WidgetCustomStyle, compact: Boolean) {
    val textScale = style.textScalePercent / 100f
    val primary = Color(style.textColor)
    val secondary = Color(style.secondaryTextColor)
    val accent = Color(style.accentColor)
    val pillBg = Color(WidgetCardRenderer.pillTintForCard(style))
    val face = style.effectiveClockStyle(ClockFaceStyle.DIGITAL_MODERN)
    val styleLabel = when (face) {
        ClockFaceStyle.DIGITAL_MODERN -> "رقمي"
        ClockFaceStyle.ANALOG_CLASSIC -> "عقارب"
        ClockFaceStyle.MINIMAL_CLEAN -> "هادئ"
        ClockFaceStyle.NEON_NIGHT -> "نيون"
    }
    val effectiveTimeColor = if (face == ClockFaceStyle.NEON_NIGHT) accent else primary

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
        ) {
            if (style.showHeader) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(pillBg)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = styleLabel,
                            color = primary,
                            fontSize = (9.5f * textScale).sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                    if (style.showQuickAdd) {
                        Box(
                            modifier = Modifier
                                .size(if (compact) 22.dp else 25.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.22f))
                                .border(1.dp, accent.copy(alpha = 0.65f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            if (face == ClockFaceStyle.ANALOG_CLASSIC) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = if (compact) 2.dp else 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Canvas(modifier = Modifier.size(if (compact) 48.dp else 62.dp)) {
                        val r = min(size.width, size.height) / 2f - 3f
                        val c = Offset(size.width / 2f, size.height / 2f)
                        drawCircle(color = pillBg, radius = r, center = c)
                        drawCircle(color = accent, radius = r, center = c, style = Stroke(width = 2.5f))
                        for (i in 0 until 12) {
                            val angle = Math.toRadians(i * 30.0 - 90.0)
                            val inner = if (i % 3 == 0) r * 0.72f else r * 0.84f
                            drawLine(
                                color = secondary,
                                start = Offset(
                                    c.x + (inner * cos(angle)).toFloat(),
                                    c.y + (inner * sin(angle)).toFloat()
                                ),
                                end = Offset(
                                    c.x + (r * 0.92f * cos(angle)).toFloat(),
                                    c.y + (r * 0.92f * sin(angle)).toFloat()
                                ),
                                strokeWidth = if (i % 3 == 0) 2.2f else 1.2f,
                                cap = StrokeCap.Round
                            )
                        }
                        // 10:10 iconic hands
                        val hr = Math.toRadians(305.0 - 90.0)
                        val mn = Math.toRadians(60.0 - 90.0)
                        drawLine(
                            color = primary,
                            start = c,
                            end = Offset(
                                c.x + (r * 0.48f * cos(hr)).toFloat(),
                                c.y + (r * 0.48f * sin(hr)).toFloat()
                            ),
                            strokeWidth = 3.5f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = accent,
                            start = c,
                            end = Offset(
                                c.x + (r * 0.72f * cos(mn)).toFloat(),
                                c.y + (r * 0.72f * sin(mn)).toFloat()
                            ),
                            strokeWidth = 2.4f,
                            cap = StrokeCap.Round
                        )
                        drawCircle(color = accent, radius = 3.2f, center = c)
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = "10:10 ص",
                        color = primary,
                        fontSize = ((if (compact) 18f else 22f) * textScale).sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(vertical = if (compact) 2.dp else 4.dp)
                ) {
                    Text(
                        text = "10:30",
                        color = effectiveTimeColor,
                        fontSize = ((if (compact) 32f else 42f) * textScale).sp,
                        fontWeight = if (face == ClockFaceStyle.MINIMAL_CLEAN) FontWeight.Medium else FontWeight.ExtraBold,
                        lineHeight = ((if (compact) 34f else 44f) * textScale).sp
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "ص",
                        color = secondary,
                        fontSize = ((if (compact) 11f else 13f) * textScale).sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }
            }

            if (style.showSecondaryInfo) {
                Text(
                    text = "الجمعة، 31 ديسمبر",
                    color = secondary,
                    fontSize = ((if (compact) 10f else 11.5f) * textScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MonthCalendarPreviewBody(style: WidgetCustomStyle, compact: Boolean) {
    val textScale = style.textScalePercent / 100f
    val primary = Color(style.textColor)
    val secondary = Color(style.secondaryTextColor)
    val accent = Color(style.accentColor)
    val pillBg = Color(WidgetCardRenderer.pillTintForCard(style))
    val onAccent = Color(WidgetCardRenderer.readableOnColor(style.accentColor))

    val headers = listOf("ج", "خ", "ر", "ث", "ن", "ح", "س")
    val rows = listOf(
        Pair("49", listOf("", "", "3", "2", "1", "", "")),
        Pair("50", listOf("10", "9", "8", "7", "6", "5", "4")),
        Pair("51", listOf("17", "16", "15", "14", "13", "12", "11")),
        Pair("52", listOf("24", "23", "22", "21", "20", "19", "18"))
    )
    val displayedRows = if (compact) rows.take(3) else rows

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp)
        ) {
            if (style.showHeader) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    MiniCircleChip("‹", primary, pillBg, 22.dp)
                    Text(
                        text = "ديسمبر 2026",
                        color = primary,
                        fontSize = ((if (compact) 11f else 12.5f) * textScale).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    MiniCircleChip("›", primary, pillBg, 22.dp)
                    if (style.showQuickAdd) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(accent.copy(alpha = 0.22f))
                                .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(7.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", color = primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (style.showSecondaryInfo) {
                    Text(
                        text = "W",
                        color = secondary,
                        fontSize = (8.5f * textScale).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(20.dp)
                    )
                }
                headers.forEachIndexed { idx, label ->
                    Text(
                        text = label,
                        color = if (idx == 0) primary else secondary,
                        fontSize = (9f * textScale).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            displayedRows.forEach { (weekNum, days) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (style.showSecondaryInfo) {
                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(pillBg)
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = weekNum,
                                color = secondary,
                                fontSize = (8.5f * textScale).sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    days.forEach { day ->
                        val n = day.toIntOrNull()
                        val isToday = n == 15
                        val isPast = n != null && n < 15
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 1.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    when {
                                        isToday -> accent
                                        n != null && !isPast -> pillBg
                                        else -> Color.Transparent
                                    }
                                )
                                .padding(vertical = if (compact) 2.5.dp else 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = day,
                                color = when {
                                    isToday -> onAccent
                                    isPast -> secondary.copy(alpha = 0.42f)
                                    else -> primary
                                },
                                fontSize = ((if (compact) 9.5f else 10.5f) * textScale).sp,
                                fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayHabitsPreviewBody(style: WidgetCustomStyle, compact: Boolean) {
    val textScale = style.textScalePercent / 100f
    val primary = Color(style.textColor)
    val secondary = Color(style.secondaryTextColor)
    val accent = Color(style.accentColor)
    val pillBg = Color(WidgetCardRenderer.pillTintForCard(style))
    val onAccent = Color(WidgetCardRenderer.readableOnColor(style.accentColor))

    data class SampleHabitPreview(val emoji: String, val title: String, val streak: String, val done: Boolean)
    val sampleHabits = listOf(
        SampleHabitPreview("📖", "قراءة 20 صفحة", "12", false),
        SampleHabitPreview("💧", "شرب الماء 4/8", "5", false),
        SampleHabitPreview("🕌", "صلاة الفجر", "21", true)
    )
    val shown = if (compact) sampleHabits.take(2) else sampleHabits

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
        ) {
            if (style.showHeader) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "الجمعة • 31 ديسمبر",
                        color = primary,
                        fontSize = ((if (compact) 11f else 12.5f) * textScale).sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (style.showSecondaryInfo) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(pillBg)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "3/6",
                                color = primary,
                                fontSize = (9.5f * textScale).sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (style.showQuickAdd) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.22f))
                                .border(1.dp, accent.copy(alpha = 0.65f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", color = primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (style.showSecondaryInfo) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "بداية اليوم",
                        color = accent,
                        fontSize = (9.5f * textScale).sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "07:00",
                        color = secondary,
                        fontSize = (9f * textScale).sp
                    )
                }
            }

            shown.forEach { (emoji, title, streak, done) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (done) accent else pillBg)
                        .padding(horizontal = 8.dp, vertical = if (compact) 5.dp else 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .border(
                                width = 1.4.dp,
                                color = if (done) onAccent else secondary,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (done) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = onAccent,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                    Text(
                        text = emoji,
                        fontSize = ((if (compact) 11.5f else 13f) * textScale).sp,
                        maxLines = 1
                    )
                    Text(
                        text = title,
                        color = if (done) onAccent else primary,
                        fontSize = ((if (compact) 10.5f else 11.5f) * textScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!done && style.showStreakBadges) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = streak,
                                color = accent,
                                fontSize = (9.5f * textScale).sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (!done) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = secondary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalsWidgetPreviewBody(
    style: WidgetCustomStyle,
    isMonth: Boolean,
    compact: Boolean
) {
    val textScale = style.textScalePercent / 100f
    val primary = Color(style.textColor)
    val secondary = Color(style.secondaryTextColor)
    val accent = Color(style.accentColor)
    val pillBg = Color(WidgetCardRenderer.pillTintForCard(style))
    val onAccent = Color(WidgetCardRenderer.readableOnColor(style.accentColor))

    val title = if (isMonth) "أهداف الشهر • ديسمبر" else "أهداف الأسبوع • أسبوع 53"
    val countText = if (isMonth) "2/4" else "3/4"
    val progress = if (isMonth) 0.50f else 0.75f

    data class SampleGoal(val text: String, val depth: Int, val done: Boolean, val badge: String? = null)
    val goals = if (isMonth) {
        listOf(
            SampleGoal("إنهاء مشروع التصميم", 0, false, "1/2"),
            SampleGoal("تحديث شاشة الودجت", 1, true),
            SampleGoal("اختبار الوضع الفاتح", 1, false),
            SampleGoal("قراءة كتاب واحد", 0, true)
        )
    } else {
        listOf(
            SampleGoal("تنظيم جدول النوم", 0, true),
            SampleGoal("ممارسة الرياضة 3 مرات", 0, false, "2/3"),
            SampleGoal("مراجعة خطة الشهر", 1, true)
        )
    }
    val shown = if (compact) goals.take(3) else goals

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp)
        ) {
            if (style.showHeader) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    MiniCircleChip("‹", secondary, pillBg, 20.dp)
                    Text(
                        text = title,
                        color = primary,
                        fontSize = ((if (compact) 10.5f else 11.5f) * textScale).sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    if (style.showSecondaryInfo) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(pillBg)
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = countText,
                                color = accent,
                                fontSize = (9f * textScale).sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    MiniCircleChip("›", secondary, pillBg, 20.dp)
                }
            }

            if (style.showSecondaryInfo) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(pillBg)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .background(accent)
                    )
                }
            }

            shown.forEach { goal ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (goal.done) accent.copy(alpha = 0.14f) else Color.Transparent)
                        .padding(vertical = if (compact) 2.5.dp else 3.5.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (goal.depth > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        if (style.showTreeLines) {
                            Box(
                                modifier = Modifier
                                    .width(10.dp)
                                    .height(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(1.5.dp)
                                        .height(12.dp)
                                        .background(secondary.copy(alpha = 0.55f))
                                        .align(Alignment.CenterStart)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(8.dp)
                                        .height(1.5.dp)
                                        .background(secondary.copy(alpha = 0.55f))
                                        .align(Alignment.CenterStart)
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (goal.done) accent else Color.Transparent)
                            .border(
                                width = 1.4.dp,
                                color = if (goal.done) accent else secondary,
                                shape = RoundedCornerShape(4.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (goal.done) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = onAccent,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = goal.text,
                        color = if (goal.done) secondary else primary,
                        fontSize = ((if (goal.depth == 0) 11f else 10.2f) * textScale).sp,
                        fontWeight = if (goal.depth == 0 && !goal.done) FontWeight.Bold else FontWeight.Medium,
                        textDecoration = if (goal.done) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (goal.badge != null && style.showSecondaryInfo) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(pillBg)
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = goal.badge,
                                color = secondary,
                                fontSize = (8.5f * textScale).sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniCircleChip(
    label: String,
    fg: Color,
    bg: Color,
    sizeDp: Dp
) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(6.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ColorSwatchRow(
    colors: List<Int>,
    selectedColor: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        colors.forEach { argb ->
            val isSelected = argb == selectedColor
            val swatchColor = Color(argb)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable { onSelect(argb) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isSelected) 34.dp else 28.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) Color(0xFF38BDF8) else Color(0x5594A3B8),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color(WidgetCardRenderer.readableOnColor(argb)),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
