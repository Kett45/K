package com.example.ui.wellbeing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SensorsOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.wellbeing.MovementChartBucket
import com.example.wellbeing.MovementMath
import com.example.wellbeing.MovementSensorStateEntity
import com.example.wellbeing.MovementSessionEntity
import com.example.wellbeing.UsageBucketGranularity
import com.example.wellbeing.UsageChartBucket
import com.example.wellbeing.UsageDelta
import com.example.wellbeing.UsageRangeMath
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
data class MovementUiState(
    val hasStepSensor: Boolean = false,
    val hasActivityPermission: Boolean = false,
    val isRefreshing: Boolean = false,
    val trackingStartedDateIso: String = "",
    val strideLengthMeters: Float = MovementSensorStateEntity.DEFAULT_STRIDE_METERS,
    val dailyStepGoal: Int = MovementSensorStateEntity.DEFAULT_DAILY_STEP_GOAL,
    val totalSteps: Int = 0,
    val previousTotalSteps: Int = 0,
    val stepsDelta: UsageDelta = UsageDelta(0L, null, true),
    val dailyAverageSteps: Int = 0,
    val previousDailyAverageSteps: Int = 0,
    val totalDistanceMeters: Double = 0.0,
    val totalWalkingMs: Long = 0L,
    val phoneWhileWalkingSteps: Int = 0,
    val phoneWhileWalkingMs: Long = 0L,
    val phoneWhileWalkingSessionsCount: Int = 0,
    val chartBuckets: List<MovementChartBucket> = emptyList(),
    val hourlySteps: IntArray = IntArray(24),
    val phoneWhileWalkingSessions: List<MovementSessionEntity> = emptyList(),
    val lastUpdatedMs: Long = 0L
)

@Composable
fun MovementTabContent(
    movement: MovementUiState,
    rangeDayCount: Int,
    onRequestPermission: () -> Unit,
    onOpenPermissions: () -> Unit,
    onGoToHabits: () -> Unit,
    onUpdateStrideMeters: (Float) -> Unit,
    onUpdateDailyGoal: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCalibrationDialog by remember { mutableStateOf(false) }

    if (!movement.hasStepSensor) {
        MovementUnavailableCard(
            onGoToHabits = onGoToHabits,
            modifier = modifier
        )
        return
    }

    if (!movement.hasActivityPermission) {
        MovementPermissionMissingCard(
            onRequestPermission = onRequestPermission,
            onOpenPermissions = onOpenPermissions,
            onGoToHabits = onGoToHabits,
            modifier = modifier
        )
        return
    }

    val wp = LocalWellbeingPalette.current
    val granularity = UsageRangeMath.bucketGranularity(rangeDayCount)
    val granularityTitle = when (granularity) {
        UsageBucketGranularity.DAILY -> "يومياً"
        UsageBucketGranularity.WEEKLY -> "أسبوعياً"
        UsageBucketGranularity.MONTHLY -> "شهرياً"
    }

    val adaptedBuckets = remember(movement.chartBuckets) {
        movement.chartBuckets.map { b ->
            UsageChartBucket(
                label = b.label,
                startIso = b.startIso,
                endIso = b.endIso,
                totalForegroundMs = b.steps.toLong(),
                unlockCount = 0,
                sessionCount = 0,
                daysCovered = b.daysCovered
            )
        }
    }
    val hourlyAsLongs = remember(movement.hourlySteps) {
        LongArray(24) { i -> movement.hourlySteps.getOrElse(i) { 0 }.toLong() }
    }
    val goalProgress = remember(movement.dailyAverageSteps, movement.dailyStepGoal) {
        val goal = movement.dailyStepGoal.coerceAtLeast(1)
        (movement.dailyAverageSteps.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    }
    val phoneWalkPct = remember(movement.phoneWhileWalkingMs, movement.totalWalkingMs) {
        if (movement.totalWalkingMs <= 0L) 0
        else (((movement.phoneWhileWalkingMs.toDouble() / movement.totalWalkingMs.toDouble()) * 100.0).roundToInt()).coerceIn(0, 100)
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Honest tracking baseline note
        if (movement.trackingStartedDateIso.isNotBlank()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "بدأ تسجيل الخطوات من مستشعر الجهاز بتاريخ ${movement.trackingStartedDateIso} ويُحفظ محلياً فقط لمدة 365 يوماً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // High-contrast Calm Focus-Blue Hero Movement Card with compact Goal Ring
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
                                    text = "إجمالي الخطوات",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = wp.heroTextMuted
                                )
                                Text(
                                    text = MovementMath.formatStepsArabic(movement.totalSteps),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = wp.heroText
                                )
                                MovementDeltaChip(delta = movement.stepsDelta)
                            }
                            GoalProgressRing(
                                progress = goalProgress,
                                centerValue = "${(goalProgress * 100f).roundToInt()}%",
                                centerLabel = "الهدف",
                                ringColor = wp.tealAccent
                            )
                        }

                        Text(
                            text = if (movement.previousTotalSteps > 0) {
                                "السابقة: ${MovementMath.formatStepsArabic(movement.previousTotalSteps)} خطوة"
                            } else {
                                "لا توجد فترة سابقة للمقارنة"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = wp.heroTextMuted
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MovementMiniHeroStat(
                                title = "المسافة",
                                value = MovementMath.formatDistanceArabic(movement.totalDistanceMeters),
                                modifier = Modifier.weight(1f)
                            )
                            MovementMiniHeroStat(
                                title = "المشي",
                                value = UsageRangeMath.formatDurationCompact(movement.totalWalkingMs),
                                modifier = Modifier.weight(1f)
                            )
                            MovementMiniHeroStat(
                                title = "المتوسط/يوم",
                                value = MovementMath.formatStepsArabic(movement.dailyAverageSteps),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Phone Use While Walking Card
        item {
            MovementSectionCard(title = "استخدام الهاتف أثناء المشي") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MovementKpiTile(
                        icon = Icons.Rounded.PhoneAndroid,
                        title = "المدة",
                        value = UsageRangeMath.formatDurationCompact(movement.phoneWhileWalkingMs),
                        subtitle = if (movement.totalWalkingMs > 0L) "$phoneWalkPct% من المشي" else null,
                        modifier = Modifier.weight(1f)
                    )
                    MovementKpiTile(
                        icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                        title = "الخطوات",
                        value = MovementMath.formatStepsArabic(movement.phoneWhileWalkingSteps),
                        subtitle = null,
                        modifier = Modifier.weight(1f)
                    )
                    MovementKpiTile(
                        icon = Icons.Rounded.Schedule,
                        title = "الجلسات",
                        value = movement.phoneWhileWalkingSessionsCount.toString(),
                        subtitle = null,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "يُقاس تلقائياً عند فتح الشاشة وإغلاقها باستخدام مستشعر الخطوات فقط (دون تتبع الموقع أو خدمة خلفية).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (movement.phoneWhileWalkingSessions.isEmpty()) {
                    Text(
                        text = "لم تُسجَّل جلسات استخدام للهاتف أثناء المشي في هذه الفترة بعد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        movement.phoneWhileWalkingSessions.take(25).forEachIndexed { idx, s ->
                            if (idx > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${UsageRangeMath.formatClockArabic(s.startTimeMs)} – ${UsageRangeMath.formatClockArabic(s.endTimeMs)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${UsageRangeMath.formatClockDateArabic(s.startTimeMs)} • ${MovementMath.formatStepsArabic(s.steps)} خطوة • ${MovementMath.formatDistanceArabic(s.distanceMeters)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = UsageRangeMath.formatDurationArabic(s.durationMs),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = wp.tealAccent
                                )
                            }
                        }
                    }
                }
            }
        }

        // Steps Bar Chart
        item {
            MovementSectionCard(title = "الخطوات ($granularityTitle)") {
                UsageBarChart(
                    buckets = adaptedBuckets,
                    valueSelector = { it.totalForegroundMs },
                    peakFormatter = { MovementMath.formatStepsArabic(it.toInt()) },
                    accentColor = wp.bluePrimary
                )
            }
        }

        // Steps Line Chart vs previous average
        item {
            val multiplier = when (granularity) {
                UsageBucketGranularity.WEEKLY -> 7L
                UsageBucketGranularity.MONTHLY -> 30L
                UsageBucketGranularity.DAILY -> 1L
            }
            MovementSectionCard(title = "اتجاه الخطوات") {
                StepsTrendLineChart(
                    buckets = adaptedBuckets,
                    previousAverageSteps = movement.previousDailyAverageSteps.toLong() * multiplier,
                    accentColor = wp.tealAccent
                )
            }
        }

        // 24h Distribution Chart
        item {
            MovementSectionCard(title = "توزيع الخطوات حسب الساعة") {
                AppHourlyBarChart(
                    hourlyMs = hourlyAsLongs,
                    accentColor = wp.blueMid
                )
            }
        }

        // Calibration Card (stride length & daily step goal)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Route,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "إعدادات قياس الحركة",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "طول الخطوة: ${MovementMath.formatStrideCm(movement.strideLengthMeters)} • الهدف اليومي: ${MovementMath.formatStepsArabic(movement.dailyStepGoal)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { showCalibrationDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("movement_calibrate_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تعديل")
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showCalibrationDialog) {
        MovementCalibrationDialog(
            initialStrideMeters = movement.strideLengthMeters,
            initialGoal = movement.dailyStepGoal,
            onDismiss = { showCalibrationDialog = false },
            onSave = { stride, goal ->
                onUpdateStrideMeters(stride)
                onUpdateDailyGoal(goal)
                showCalibrationDialog = false
            }
        )
    }
}

@Composable
private fun MovementUnavailableCard(
    onGoToHabits: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().padding(16.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SensorsOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "مستشعر الخطوات غير متوفر على هذا الجهاز",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "لا يحتوي هذا الجهاز على مستشعر عدّاد خطوات مدمج (Step Counter)، لذا لا يمكن حساب الخطوات محلياً. بقية أقسام التحليلات والعادات تعمل بشكل طبيعي تماماً.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onGoToHabits,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("الانتقال إلى العادات")
                }
            }
        }
    }
}

@Composable
private fun MovementPermissionMissingCard(
    onRequestPermission: () -> Unit,
    onOpenPermissions: () -> Unit,
    onGoToHabits: () -> Unit,
    modifier: Modifier = Modifier
) {
    val wp = LocalWellbeingPalette.current
    Column(modifier = modifier.fillMaxWidth().padding(14.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = wp.surface,
            border = BorderStroke(1.dp, wp.border.copy(alpha = 0.75f))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(wp.warningBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                        contentDescription = null,
                        tint = wp.warningFg
                    )
                }
                Text(
                    text = "إذن النشاط البدني غير مفعّل",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "لحساب الخطوات والمسافة ومدة المشي واستخدام الهاتف أثناء المشي محلياً من مستشعر الجهاز (دون GPS ودون رفع للسحابة)، اسمح للتطبيق بقراءة النشاط البدني.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("banner_enable_movement_permission_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("تفعيل إذن الحركة الآن", fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenPermissions,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("تفاصيل الأذونات", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onGoToHabits,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("إحصائيات العادات", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalProgressRing(
    progress: Float,
    centerValue: String,
    centerLabel: String,
    ringColor: Color
) {
    val wp = LocalWellbeingPalette.current
    val track = wp.heroText.copy(alpha = 0.22f)
    Box(
        modifier = Modifier
            .size(64.dp)
            .semantics { contentDescription = "$centerLabel $centerValue" },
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
            if (progress > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerValue,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = wp.heroText
            )
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.labelSmall,
                color = wp.heroTextMuted
            )
        }
    }
}

@Composable
private fun StepsTrendLineChart(
    buckets: List<UsageChartBucket>,
    previousAverageSteps: Long,
    accentColor: Color
) {
    val comparisonColor = MaterialTheme.colorScheme.outline
    Column(modifier = Modifier.fillMaxWidth()) {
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
            if (previousAverageSteps > 0L) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = 16.dp, height = 2.dp)
                            .background(comparisonColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "متوسط السابقة (${MovementMath.formatStepsArabic(previousAverageSteps.toInt())})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        UsageLineChart(
            buckets = buckets,
            previousAverageMs = previousAverageSteps,
            accentColor = accentColor,
            comparisonColor = comparisonColor,
            showLegend = false
        )
    }
}

@Composable
private fun MovementCalibrationDialog(
    initialStrideMeters: Float,
    initialGoal: Int,
    onDismiss: () -> Unit,
    onSave: (Float, Int) -> Unit
) {
    var stride by remember { mutableFloatStateOf(MovementMath.clampStrideMeters(initialStrideMeters)) }
    var goal by remember { mutableIntStateOf(initialGoal.coerceIn(1000, 30_000)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إعدادات قياس الحركة", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column {
                    Text(
                        text = "طول الخطوة: ${MovementMath.formatStrideCm(stride)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = stride,
                        onValueChange = { stride = it },
                        valueRange = MovementMath.MIN_STRIDE_METERS..MovementMath.MAX_STRIDE_METERS
                    )
                }
                Column {
                    Text(
                        text = "الهدف اليومي: ${MovementMath.formatStepsArabic(goal)} خطوة",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = goal.toFloat(),
                        onValueChange = { goal = ((it / 500f).roundToInt() * 500).coerceIn(1000, 30_000) },
                        valueRange = 1000f..30_000f
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(stride, goal) }) {
                Text("حفظ", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
private fun MovementSectionCard(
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

@Composable
private fun MovementMiniHeroStat(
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
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = wp.heroTextMuted,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = wp.heroText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MovementDeltaChip(delta: UsageDelta) {
    val wp = LocalWellbeingPalette.current
    val pct = delta.percentChange ?: return
    val sign = if (pct > 0) "+" else if (pct < 0) "-" else ""
    Surface(shape = RoundedCornerShape(999.dp), color = wp.heroChipBg) {
        Text(
            text = "$sign${abs(pct)}%",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = wp.heroText,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun MovementKpiTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    subtitle: String?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
