package com.example.ui.wellbeing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.util.DateGridHelper
import com.example.util.DateKey
import com.example.util.MonthKey
import com.example.wellbeing.UsageDateRange
import com.example.wellbeing.UsageRangeMath

private enum class RangePickerMode(val titleAr: String) {
    FREE_RANGE("مدى حر"),
    WEEK_IN_MONTH("أسبوع في شهر"),
    MONTHS("شهر أو عدة شهور")
}

/**
 * Open-ended Arabic RTL Date Range Picker with NO locked presets:
 * - Free From → To calendar selection across any months/years
 * - Specific week (Week 1..5/6) inside any chosen month
 * - 1, 2, 3, or any contiguous range of months
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomDateRangePickerSheet(
    initialRange: UsageDateRange,
    onDismiss: () -> Unit,
    onApplyRange: (UsageDateRange) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { DateKey.today() }

    var mode by remember { mutableStateOf(RangePickerMode.FREE_RANGE) }
    var draftRange by remember { mutableStateOf(initialRange) }
    var anchorStart by remember { mutableStateOf<DateKey?>(initialRange.startDate) }
    var waitingForEnd by remember { mutableStateOf(false) }

    var visibleMonth by remember {
        mutableStateOf(MonthKey(initialRange.endDate.year, initialRange.endDate.month))
    }

    var selectedYear by remember { mutableIntStateOf(initialRange.endDate.year) }
    var monthStartSelection by remember {
        mutableStateOf<MonthKey?>(MonthKey(initialRange.startDate.year, initialRange.startDate.month))
    }
    var monthEndSelection by remember {
        mutableStateOf<MonthKey?>(MonthKey(initialRange.endDate.year, initialRange.endDate.month))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "اختيار فترة التحليل",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_date_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "إغلاق"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Mode Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RangePickerMode.entries.forEach { tab ->
                        val selected = mode == tab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { mode = tab }
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.titleAr,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                when (mode) {
                    RangePickerMode.FREE_RANGE -> {
                        FreeRangeCalendarSection(
                            visibleMonth = visibleMonth,
                            draftRange = draftRange,
                            waitingForEnd = waitingForEnd,
                            today = today,
                            onChangeMonth = { delta -> visibleMonth = visibleMonth.plusMonths(delta) },
                            onDayClicked = { clicked ->
                                if (!waitingForEnd) {
                                    anchorStart = clicked
                                    draftRange = UsageDateRange.singleDay(clicked)
                                    waitingForEnd = true
                                } else {
                                    val start = anchorStart ?: clicked
                                    draftRange = UsageDateRange.normalized(start, clicked)
                                    waitingForEnd = false
                                }
                            }
                        )
                    }

                    RangePickerMode.WEEK_IN_MONTH -> {
                        WeekInMonthSection(
                            visibleMonth = visibleMonth,
                            draftRange = draftRange,
                            onChangeMonth = { delta -> visibleMonth = visibleMonth.plusMonths(delta) },
                            onSelectWeek = { slice ->
                                draftRange = slice.range
                                anchorStart = slice.range.startDate
                                waitingForEnd = false
                            }
                        )
                    }

                    RangePickerMode.MONTHS -> {
                        MultiMonthPickerSection(
                            selectedYear = selectedYear,
                            startMonth = monthStartSelection,
                            endMonth = monthEndSelection,
                            onChangeYear = { delta -> selectedYear += delta },
                            onMonthClicked = { mk ->
                                val s = monthStartSelection
                                val e = monthEndSelection
                                if (s == null || (e != null && s != e)) {
                                    monthStartSelection = mk
                                    monthEndSelection = mk
                                    draftRange = UsageDateRange.forMonth(mk)
                                } else if (mk == s) {
                                    monthStartSelection = mk
                                    monthEndSelection = mk
                                    draftRange = UsageDateRange.forMonth(mk)
                                } else {
                                    val first = if (mk < s) mk else s
                                    val last = if (mk < s) s else mk
                                    monthStartSelection = first
                                    monthEndSelection = last
                                    draftRange = UsageDateRange(first.firstDate(), last.lastDate())
                                }
                                anchorStart = draftRange.startDate
                                waitingForEnd = false
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Selected summary + automatic equal comparison period preview
                val prevRange = draftRange.previousEqualPeriod()
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = draftRange.labelArabic(),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${draftRange.dayCount} يوم",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "تُقارَن تلقائياً بـ: ${prevRange.labelArabic()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = { onApplyRange(draftRange) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("apply_date_range_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "تطبيق الفترة",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun FreeRangeCalendarSection(
    visibleMonth: MonthKey,
    draftRange: UsageDateRange,
    waitingForEnd: Boolean,
    today: DateKey,
    onChangeMonth: (Int) -> Unit,
    onDayClicked: (DateKey) -> Unit
) {
    val weeks = remember(visibleMonth) {
        DateGridHelper.buildMonthGrid(visibleMonth, startIsoDay = 6)
    }
    val dayHeaders = remember { listOf("سب", "أح", "إث", "ثل", "أر", "خم", "جم") }

    Column(modifier = Modifier.fillMaxWidth()) {
        // From/To helper chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RangeEndpointPill(
                label = "من تاريخ",
                value = "${draftRange.startDate.day} ${UsageRangeMath.arabicMonthName(draftRange.startDate.month)} ${draftRange.startDate.year}",
                highlighted = !waitingForEnd,
                modifier = Modifier.weight(1f)
            )
            RangeEndpointPill(
                label = "إلى تاريخ",
                value = if (waitingForEnd) "اختر النهاية..." else "${draftRange.endDate.day} ${UsageRangeMath.arabicMonthName(draftRange.endDate.month)} ${draftRange.endDate.year}",
                highlighted = waitingForEnd,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Month navigation row
        MonthStepHeader(
            title = "${UsageRangeMath.arabicMonthName(visibleMonth.month)} ${visibleMonth.year}",
            onPrev = { onChangeMonth(-1) },
            onNext = { onChangeMonth(1) }
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            dayHeaders.forEach { d ->
                Text(
                    text = d,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))

        weeks.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.days.forEach { day ->
                    val inMonth = day.month == visibleMonth.month && day.year == visibleMonth.year
                    val isStart = day == draftRange.startDate
                    val isEnd = day == draftRange.endDate
                    val inRange = draftRange.contains(day)
                    val isToday = day == today

                    val bg = when {
                        isStart || isEnd -> MaterialTheme.colorScheme.primary
                        inRange -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val fg = when {
                        isStart || isEnd -> MaterialTheme.colorScheme.onPrimary
                        inRange -> MaterialTheme.colorScheme.onPrimaryContainer
                        inMonth -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(bg)
                            .then(
                                if (isToday && !isStart && !isEnd) {
                                    Modifier.border(1.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                } else Modifier
                            )
                            .clickable { onDayClicked(day) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day.day.toString(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isStart || isEnd || isToday) FontWeight.Bold else FontWeight.Normal,
                            color = fg
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekInMonthSection(
    visibleMonth: MonthKey,
    draftRange: UsageDateRange,
    onChangeMonth: (Int) -> Unit,
    onSelectWeek: (com.example.wellbeing.MonthWeekSlice) -> Unit
) {
    val weeks = remember(visibleMonth) { UsageRangeMath.weeksInMonth(visibleMonth, startIsoDay = 6) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "اختر الشهر ثم اضغط على الأسبوع المطلوب داخل ذلك الشهر:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        MonthStepHeader(
            title = "${UsageRangeMath.arabicMonthName(visibleMonth.month)} ${visibleMonth.year}",
            onPrev = { onChangeMonth(-1) },
            onNext = { onChangeMonth(1) }
        )

        weeks.forEach { slice ->
            val selected = draftRange == slice.range
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectWeek(slice) },
                shape = RoundedCornerShape(14.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = slice.labelArabic,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${slice.range.dayCount} أيام",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiMonthPickerSection(
    selectedYear: Int,
    startMonth: MonthKey?,
    endMonth: MonthKey?,
    onChangeYear: (Int) -> Unit,
    onMonthClicked: (MonthKey) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "اضغط على شهر واحد، أو اضغط على شهرين لتحديد شهرين أو ثلاثة أشهر أو أي مدى متواصل:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        MonthStepHeader(
            title = "سنة $selectedYear",
            onPrev = { onChangeYear(-1) },
            onNext = { onChangeYear(1) }
        )

        val rows = remember { (1..12).chunked(3) }
        rows.forEach { rowMonths ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowMonths.forEach { m ->
                    val mk = MonthKey(selectedYear, m)
                    val isEdge = mk == startMonth || mk == endMonth
                    val isInRange = startMonth != null && endMonth != null && mk >= startMonth && mk <= endMonth
                    val bg = when {
                        isEdge -> MaterialTheme.colorScheme.primary
                        isInRange -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    val fg = when {
                        isEdge -> MaterialTheme.colorScheme.onPrimary
                        isInRange -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(bg)
                            .clickable { onMonthClicked(mk) }
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = UsageRangeMath.arabicMonthName(m),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isEdge || isInRange) FontWeight.Bold else FontWeight.Medium,
                            color = fg
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthStepHeader(
    title: String,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onPrev) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "السابق"
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        IconButton(onClick = onNext) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "التالي"
            )
        }
    }
}

@Composable
private fun RangeEndpointPill(
    label: String,
    value: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
