package com.example.ui.wellbeing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.wellbeing.AppProductivityCategory
import com.example.wellbeing.ProductivityBreakdown
import com.example.wellbeing.ProductivityChartBucket
import com.example.wellbeing.ProductivityHabitCorrelation
import com.example.wellbeing.ProductivityHabitPoint
import com.example.wellbeing.ProductivityMath
import com.example.wellbeing.ProductivityTip
import com.example.wellbeing.UsageBucketGranularity
import com.example.wellbeing.UsageChartBucket
import com.example.wellbeing.UsageRangeMath
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
data class ClassifiedAppRow(
    val packageName: String,
    val appLabel: String,
    val totalForegroundMs: Long,
    val category: AppProductivityCategory
)

@Immutable
data class ProductivityUiState(
    val breakdown: ProductivityBreakdown = ProductivityBreakdown(0L, 0L, 0L),
    val previousScoreOrNull: Int? = null,
    val scoreBuckets: List<ProductivityChartBucket> = emptyList(),
    val correlation: ProductivityHabitCorrelation = ProductivityHabitCorrelation(
        pairedDays = 0,
        pearsonR = null,
        highProdDaysCount = 0,
        highProdAvgHabitPct = null,
        lowProdDaysCount = 0,
        lowProdAvgHabitPct = null,
        summaryArabic = "سجّل بيانات 3 أيام على الأقل (استخدام + عادات) لقياس الارتباط بدقة.",
        points = emptyList()
    ),
    val tips: List<ProductivityTip> = emptyList(),
    val apps: List<ClassifiedAppRow> = emptyList()
)

@Composable
fun ProductivityTabContent(
    productivity: ProductivityUiState,
    rangeDayCount: Int,
    loadAppIcon: (String) -> ImageBitmap?,
    onSetAppCategory: (packageName: String, appLabel: String, category: AppProductivityCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val wp = LocalWellbeingPalette.current
    val cs = MaterialTheme.colorScheme
    var searchQuery by remember { mutableStateOf("") }
    var filterCategory by remember { mutableStateOf<AppProductivityCategory?>(null) }

    val filteredApps = remember(productivity.apps, searchQuery, filterCategory) {
        val q = searchQuery.trim().lowercase()
        productivity.apps.filter { row ->
            val matchesCat = filterCategory == null || row.category == filterCategory
            val matchesQ = q.isEmpty() ||
                row.appLabel.lowercase().contains(q) ||
                row.packageName.lowercase().contains(q)
            matchesCat && matchesQ
        }
    }

    val score = productivity.breakdown.scoreOrNull
    val prevScore = productivity.previousScoreOrNull
    val totalMs = productivity.breakdown.totalMs
    val productiveColor = wp.tealAccent
    val neutralColor = wp.slateNeutral
    val distractingColor = wp.distractingMuted

    val donutSlices = remember(productivity.breakdown, productiveColor, neutralColor, distractingColor) {
        listOfNotNull(
            DonutSlice("منتج", productivity.breakdown.productiveMs, productiveColor)
                .takeIf { it.valueMs > 0L },
            DonutSlice("محايد", productivity.breakdown.neutralMs, neutralColor)
                .takeIf { it.valueMs > 0L },
            DonutSlice("مشتّت", productivity.breakdown.distractingMs, distractingColor)
                .takeIf { it.valueMs > 0L }
        )
    }

    val adaptedBuckets = remember(productivity.scoreBuckets) {
        productivity.scoreBuckets.map { b ->
            UsageChartBucket(
                label = b.label,
                startIso = b.startIso,
                endIso = b.endIso,
                totalForegroundMs = (b.scoreOrNull ?: 0).toLong(),
                unlockCount = 0,
                sessionCount = 0,
                daysCovered = if (b.scoreOrNull != null) 1 else 0
            )
        }
    }

    val granularityTitle = when (UsageRangeMath.bucketGranularity(rangeDayCount)) {
        UsageBucketGranularity.DAILY -> "يومياً"
        UsageBucketGranularity.WEEKLY -> "أسبوعياً"
        UsageBucketGranularity.MONTHLY -> "شهرياً"
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. High-contrast Calm Focus-Blue Hero Score Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(wp.heroStart, wp.heroEnd)))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "درجة الإنتاجية",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = wp.heroTextMuted
                                )
                                Text(
                                    text = if (score != null) "$score / 100" else "—",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = wp.heroText
                                )
                                if (score != null && prevScore != null) {
                                    val diff = score - prevScore
                                    val sign = if (diff > 0) "+" else if (diff < 0) "-" else ""
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = wp.heroChipBg
                                    ) {
                                        Text(
                                            text = "$sign${abs(diff)} نقطة عن السابقة",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = wp.heroText,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            ProductivityScoreRing(
                                score = score ?: 0,
                                hasScore = score != null,
                                ringColor = when {
                                    score == null -> wp.heroText.copy(alpha = 0.35f)
                                    score >= 60 -> wp.tealAccent
                                    score >= 45 -> Color(0xFFFBBF24)
                                    else -> Color(0xFFFB7185)
                                }
                            )
                        }

                        // 3 category mini stats
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProductivityHeroPill(
                                label = "منتج",
                                ms = productivity.breakdown.productiveMs,
                                totalMs = totalMs,
                                modifier = Modifier.weight(1f)
                            )
                            ProductivityHeroPill(
                                label = "محايد",
                                ms = productivity.breakdown.neutralMs,
                                totalMs = totalMs,
                                modifier = Modifier.weight(1f)
                            )
                            ProductivityHeroPill(
                                label = "مشتّت",
                                ms = productivity.breakdown.distractingMs,
                                totalMs = totalMs,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Formula transparency strip
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = wp.heroChipBg
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Functions,
                                    contentDescription = null,
                                    tint = wp.heroText,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "المعادلة: ${ProductivityMath.FORMULA_ARABIC}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = wp.heroTextMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Category Donut Chart
        item {
            ProductivitySectionCard(title = "توزيع وقتك حسب التصنيف") {
                if (donutSlices.isEmpty()) {
                    Text(
                        text = "لا توجد بيانات استخدام مسجلة في هذه الفترة بعد.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant
                    )
                } else {
                    UsageDonutChart(
                        slices = donutSlices,
                        centerLabel = "الإجمالي",
                        centerValue = UsageRangeMath.formatDurationCompact(totalMs)
                    )
                }
            }
        }

        // 3. Trend Line Chart
        if (adaptedBuckets.any { it.daysCovered > 0 }) {
            item {
                ProductivitySectionCard(title = "تطور درجة الإنتاجية ($granularityTitle)") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (prevScore != null) {
                            Text(
                                text = "الخط المتقطع يمثّل متوسط الفترة السابقة ($prevScore / 100)",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        UsageLineChart(
                            buckets = adaptedBuckets,
                            previousAverageMs = (prevScore ?: 0).toLong(),
                            accentColor = productiveColor,
                            showLegend = false
                        )
                    }
                }
            }
        }

        // 4. Relation to Habit Completion
        item {
            val corr = productivity.correlation
            ProductivitySectionCard(title = "العلاقة مع إنجاز العادات") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Insights,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${corr.pairedDays} يوم مشترك",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = cs.primaryContainer
                    ) {
                        Text(
                            text = "معامل الارتباط r = ${ProductivityMath.formatCorrelationR(corr.pearsonR)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = corr.summaryArabic,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurface
                )

                // High vs Low comparison bars
                if (corr.highProdAvgHabitPct != null || corr.lowProdAvgHabitPct != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HabitComparisonBar(
                            label = "إنجاز العادات في أيام الإنتاجية العالية (≥${ProductivityMath.HIGH_PRODUCTIVITY_THRESHOLD})",
                            percent = corr.highProdAvgHabitPct,
                            daysCount = corr.highProdDaysCount,
                            color = productiveColor
                        )
                        HabitComparisonBar(
                            label = "إنجاز العادات في الأيام المشتّتة (<${ProductivityMath.LOW_PRODUCTIVITY_THRESHOLD})",
                            percent = corr.lowProdAvgHabitPct,
                            daysCount = corr.lowProdDaysCount,
                            color = distractingColor
                        )
                    }
                }

                if (corr.points.size >= 2) {
                    ProductivityHabitScatterChart(
                        points = corr.points,
                        dotColor = cs.primary
                    )
                }
            }
        }

        // 5. Simple Weekly Tips
        if (productivity.tips.isNotEmpty()) {
            item {
                ProductivitySectionCard(title = "نصائح عملية مبنية على بياناتك") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        productivity.tips.forEach { tip ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = if (tip.isPositive) wp.positiveBg
                                else wp.warningBg
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = if (tip.isPositive) Icons.Rounded.TipsAndUpdates else Icons.Rounded.Lightbulb,
                                        contentDescription = null,
                                        tint = if (tip.isPositive) wp.positiveFg else wp.warningFg,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = tip.titleArabic,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = cs.onSurface
                                        )
                                        Text(
                                            text = tip.bodyArabic,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Interactive App Classifier header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "تصنيف التطبيقات (${productivity.apps.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onBackground
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث لتصنيف تطبيق...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("productivity_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterCategory == null,
                        onClick = { filterCategory = null },
                        label = { Text("الكل") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    AppProductivityCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = filterCategory == cat,
                            onClick = { filterCategory = if (filterCategory == cat) null else cat },
                            label = { Text(cat.labelAr) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        if (filteredApps.isEmpty()) {
            item {
                ProductivitySectionCard(title = "التطبيقات") {
                    Text(
                        text = "لا توجد تطبيقات مطابقة في هذه الفترة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredApps, key = { it.packageName }) { row ->
                AppClassifierRow(
                    row = row,
                    loadAppIcon = loadAppIcon,
                    onSelectCategory = { cat ->
                        onSetAppCategory(row.packageName, row.appLabel, cat)
                    }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun AppClassifierRow(
    row: ClassifiedAppRow,
    loadAppIcon: (String) -> ImageBitmap?,
    onSelectCategory: (AppProductivityCategory) -> Unit
) {
    val icon = remember(row.packageName) { loadAppIcon(row.packageName) }
    val wp = LocalWellbeingPalette.current
    val cs = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("classify_row_${row.packageName}"),
        shape = RoundedCornerShape(14.dp),
        color = wp.surface,
        border = BorderStroke(1.dp, wp.border.copy(alpha = 0.75f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = row.appLabel,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(cs.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = row.appLabel,
                            tint = cs.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.appLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = UsageRangeMath.formatDurationArabic(row.totalForegroundMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cs.surfaceVariant)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                AppProductivityCategory.entries.forEach { cat ->
                    val selected = row.category == cat
                    val activeBg = when (cat) {
                        AppProductivityCategory.PRODUCTIVE -> wp.tealAccent
                        AppProductivityCategory.NEUTRAL -> wp.slateNeutral
                        AppProductivityCategory.DISTRACTING -> wp.distractingMuted
                    }
                    val activeFg = when (cat) {
                        AppProductivityCategory.PRODUCTIVE -> wp.onTealAccent
                        AppProductivityCategory.NEUTRAL -> Color.White
                        AppProductivityCategory.DISTRACTING -> wp.onDistractingMuted
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) activeBg else Color.Transparent)
                            .clickable { onSelectCategory(cat) }
                            .testTag("classify_${row.packageName}_${cat.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat.labelAr,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) activeFg else wp.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductivityScoreRing(
    score: Int,
    hasScore: Boolean,
    ringColor: Color
) {
    val wp = LocalWellbeingPalette.current
    val track = wp.heroText.copy(alpha = 0.22f)
    Box(
        modifier = Modifier
            .size(64.dp)
            .semantics { contentDescription = "درجة الإنتاجية ${if (hasScore) score else "غير متوفرة"}" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(64.dp)) {
            val stroke = 6.dp.toPx()
            val d = minOf(size.width, size.height) - stroke
            val topLeft = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            val arcSize = Size(d, d)
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (hasScore && score > 0) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * (score / 100f).coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (hasScore) "$score" else "—",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = wp.heroText
            )
            Text(
                text = "من 100",
                style = MaterialTheme.typography.labelSmall,
                color = wp.heroTextMuted
            )
        }
    }
}

@Composable
private fun ProductivityHeroPill(
    label: String,
    ms: Long,
    totalMs: Long,
    modifier: Modifier = Modifier
) {
    val wp = LocalWellbeingPalette.current
    val pct = if (totalMs > 0L) ((ms.toDouble() / totalMs.toDouble()) * 100.0).roundToInt() else 0
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(wp.heroChipBg)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Column {
            Text(
                text = "$label ($pct%)",
                style = MaterialTheme.typography.labelSmall,
                color = wp.heroTextMuted,
                maxLines = 1
            )
            Text(
                text = UsageRangeMath.formatDurationCompact(ms),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = wp.heroText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HabitComparisonBar(
    label: String,
    percent: Int?,
    daysCount: Int,
    color: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$label ($daysCount يوم)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (percent != null) "$percent%" else "—",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        LinearProgressIndicator(
            progress = { ((percent ?: 0) / 100f).coerceIn(0f, 1f) },
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
        )
    }
}

@Composable
private fun ProductivityHabitScatterChart(
    points: List<ProductivityHabitPoint>,
    dotColor: Color
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .semantics { contentDescription = "مخطط العلاقة بين الإنتاجية وإنجاز العادات" }
        ) {
            val w = size.width
            val h = size.height
            val pad = 12.dp.toPx()
            val plotW = (w - pad * 2).coerceAtLeast(1f)
            val plotH = (h - pad * 2).coerceAtLeast(1f)

            for (i in 0..2) {
                val y = pad + plotH * (i / 2f)
                drawLine(
                    color = gridColor,
                    start = Offset(pad, y),
                    end = Offset(w - pad, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (i < 2) PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) else null
                )
            }

            points.forEach { pt ->
                val x = pad + (pt.productivityScore / 100f).coerceIn(0f, 1f) * plotW
                val y = pad + (1f - (pt.habitCompletionPercent / 100f).coerceIn(0f, 1f)) * plotH
                drawCircle(color = dotColor.copy(alpha = 0.25f), radius = 9.dp.toPx(), center = Offset(x, y))
                drawCircle(color = dotColor, radius = 4.5.dp.toPx(), center = Offset(x, y))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "إنتاجية منخفضة (0)",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "إنتاجية عالية (100)",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProductivitySectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val wp = LocalWellbeingPalette.current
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
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = wp.textPrimary
            )
            content()
        }
    }
}
