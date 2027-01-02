package com.example.ui.wellbeing

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.AdatyArtEmblem
import com.example.wellbeing.UsageBucketGranularity
import com.example.wellbeing.UsageDateRange
import com.example.wellbeing.UsageDelta
import com.example.wellbeing.UsageRangeMath
import com.example.wellbeing.UsageSessionEntity
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Standalone Arabic RTL Digital Wellbeing Analytics Hub (Phase 1).
 * Hosts 4 tabs: وقت الشاشة (default), التطبيقات, الفتح والجلسات, and العادات (existing habit StatsScreen).
 */
@Composable
fun WellbeingAnalyticsHubScreen(
    viewModel: WellbeingAnalyticsViewModel,
    onBack: () -> Unit,
    habitsTabContent: @Composable () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val activityPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onActivityPermissionChanged(granted)
    }

    val requestActivityPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            activityPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        } else {
            viewModel.onActivityPermissionChanged(true)
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.onHostResumed()
        onPauseOrDispose { }
    }

    ProvideWellbeingPalette {
        val wp = LocalWellbeingPalette.current

        // Sub-screens take full priority cleanly with BackHandler
        val detail = state.selectedAppDetail
        if (detail != null) {
            WellbeingAppDetailScreen(
                detail = detail,
                range = state.selectedRange,
                loadAppIcon = viewModel::loadAppIcon,
                onBack = viewModel::closeAppDetail
            )
            return@ProvideWellbeingPalette
        }

        if (state.showPermissionsScreen) {
            WellbeingPermissionsScreen(
                hasUsageAccess = state.hasUsageAccess,
                hasStepSensor = state.movement.hasStepSensor,
                hasActivityPermission = state.movement.hasActivityPermission,
                onBack = viewModel::closePermissionsScreen,
                onOpenUsageAccessSettings = viewModel::openUsageAccessSettings,
                onRequestActivityPermission = requestActivityPermission,
                onContinueWithoutPermission = viewModel::continueWithoutPermission
            )
            return@ProvideWellbeingPalette
        }

        BackHandler { onBack() }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(wp.background)
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Hub Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("analytics_hub_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "رجوع"
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    AdatyArtEmblem(
                        drawableRes = R.drawable.img_btn_analytics_calm,
                        contentDescription = null,
                        size = 32.dp
                    )
                    Text(
                        text = "التحليلات",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                val isMovementTab = state.selectedTab == WellbeingHubTab.MOVEMENT
                val canRefreshUsage = state.selectedTab != WellbeingHubTab.HABITS && !isMovementTab && state.hasUsageAccess
                val canRefreshMovement = isMovementTab && state.movement.hasStepSensor && state.movement.hasActivityPermission
                val anyRefreshing = if (isMovementTab) state.movement.isRefreshing else state.isRefreshing

                if (canRefreshUsage || canRefreshMovement) {
                    IconButton(
                        onClick = {
                            if (isMovementTab) viewModel.refreshMovementFromSensor()
                            else viewModel.refreshFromDevice(force = true)
                        },
                        enabled = !anyRefreshing,
                        modifier = Modifier.testTag("analytics_refresh_button")
                    ) {
                        if (anyRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "تحديث البيانات"
                            )
                        }
                    }
                }
                IconButton(
                    onClick = viewModel::openPermissionsScreen,
                    modifier = Modifier.testTag("analytics_permissions_button")
                ) {
                    Box {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "الأذونات والخصوصية"
                        )
                        val missingAnyPerm = !state.hasUsageAccess ||
                            (state.movement.hasStepSensor && !state.movement.hasActivityPermission)
                        if (missingAnyPerm) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(wp.warningFg)
                            )
                        }
                    }
                }
            }

            // Calm blue cohesive tab bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WellbeingHubTab.entries.forEach { tab ->
                    val selected = state.selectedTab == tab
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) wp.bluePrimary else wp.blueContainer,
                        animationSpec = spring(stiffness = 450f),
                        label = "tab_bg_${tab.name}"
                    )
                    val pillFg by animateColorAsState(
                        targetValue = if (selected) wp.onBluePrimary else wp.onBlueContainer,
                        animationSpec = spring(stiffness = 450f),
                        label = "tab_fg_${tab.name}"
                    )
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { viewModel.selectTab(tab) }
                            .testTag("analytics_tab_${tab.name.lowercase()}"),
                        shape = RoundedCornerShape(999.dp),
                        color = pillBg,
                        border = if (selected) null else BorderStroke(
                            width = 0.8.dp,
                            color = wp.borderAccent.copy(alpha = if (wp.isDark) 0.55f else 0.7f)
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.titleAr,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = pillFg,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (state.selectedTab == WellbeingHubTab.HABITS) {
                Box(modifier = Modifier.weight(1f)) {
                    habitsTabContent()
                }
            } else {
                // Shared flexible Date Range selector bar across usage & movement tabs
                FlexibleDateRangeBar(
                    range = state.selectedRange,
                    onPrev = { viewModel.shiftRange(-1) },
                    onNext = { viewModel.shiftRange(1) },
                    onOpenPicker = viewModel::openDatePicker
                )

                if (state.selectedTab == WellbeingHubTab.MOVEMENT) {
                    MovementTabContent(
                        movement = state.movement,
                        rangeDayCount = state.selectedRange.dayCount,
                        onRequestPermission = requestActivityPermission,
                        onOpenPermissions = viewModel::openPermissionsScreen,
                        onGoToHabits = { viewModel.selectTab(WellbeingHubTab.HABITS) },
                        onUpdateStrideMeters = viewModel::updateStrideLength,
                        onUpdateDailyGoal = viewModel::updateDailyStepGoal,
                        modifier = Modifier.weight(1f)
                    )
                } else if (!state.hasUsageAccess && state.earliestStoredIso == null && state.totalForegroundMs == 0L) {
                    PermissionMissingBanner(
                        onOpenPermissions = viewModel::openPermissionsScreen,
                        onOpenSettings = viewModel::openUsageAccessSettings,
                        onGoToHabits = { viewModel.selectTab(WellbeingHubTab.HABITS) }
                    )
                } else {
                    state.partialHistoryNotice?.let { notice ->
                        PartialHistoryNotice(notice)
                    }

                    if (state.isLoadingRange) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        )
                    }

                    when (state.selectedTab) {
                        WellbeingHubTab.SCREEN_TIME -> ScreenTimeTabContent(
                            state = state,
                            onOpenSleepTab = { viewModel.selectTab(WellbeingHubTab.SLEEP) },
                            modifier = Modifier.weight(1f)
                        )

                        WellbeingHubTab.SLEEP -> SleepTabContent(
                            sleep = state.sleep,
                            onUpdateSleepSchedule = viewModel::updateSleepSchedule,
                            modifier = Modifier.weight(1f)
                        )

                        WellbeingHubTab.APPS -> AppsTabContent(
                            state = state,
                            loadAppIcon = viewModel::loadAppIcon,
                            onSearchChange = viewModel::updateAppSearchQuery,
                            onSortChange = viewModel::updateAppSort,
                            onAppClick = viewModel::openAppDetail,
                            modifier = Modifier.weight(1f)
                        )

                        WellbeingHubTab.UNLOCKS_SESSIONS -> UnlocksSessionsTabContent(
                            state = state,
                            loadAppIcon = viewModel::loadAppIcon,
                            modifier = Modifier.weight(1f)
                        )

                        WellbeingHubTab.PRODUCTIVITY -> ProductivityTabContent(
                            productivity = state.productivity,
                            rangeDayCount = state.selectedRange.dayCount,
                            loadAppIcon = viewModel::loadAppIcon,
                            onSetAppCategory = viewModel::setAppProductivityCategory,
                            modifier = Modifier.weight(1f)
                        )

                        WellbeingHubTab.MOVEMENT,
                        WellbeingHubTab.HABITS -> Unit
                    }
                }
            }
        }
    }

        if (state.showDatePickerSheet) {
            CustomDateRangePickerSheet(
                initialRange = state.selectedRange,
                onDismiss = viewModel::closeDatePicker,
                onApplyRange = viewModel::applyDateRange
            )
        }
    }
}

@Composable
private fun FlexibleDateRangeBar(
    range: UsageDateRange,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenPicker: () -> Unit
) {
    val wp = LocalWellbeingPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(
            onClick = onPrev,
            modifier = Modifier.testTag("range_prev_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "الفترة السابقة",
                tint = wp.bluePrimary
            )
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable { onOpenPicker() }
                .testTag("open_date_range_picker_button"),
            shape = RoundedCornerShape(14.dp),
            color = wp.surface,
            border = BorderStroke(1.dp, wp.borderAccent)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = wp.bluePrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                val labelText = range.labelArabic()
                val labelStyle = if (labelText.length > 22) {
                    MaterialTheme.typography.labelMedium
                } else {
                    MaterialTheme.typography.labelLarge
                }
                Text(
                    text = labelText,
                    style = labelStyle.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = wp.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = wp.blueContainer
                ) {
                    Text(
                        text = "${range.dayCount} ي",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Bold,
                        color = wp.onBlueContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        IconButton(
            onClick = onNext,
            modifier = Modifier.testTag("range_next_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "الفترة التالية",
                tint = wp.bluePrimary
            )
        }
    }
}

@Composable
private fun PermissionMissingBanner(
    onOpenPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onGoToHabits: () -> Unit
) {
    val wp = LocalWellbeingPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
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
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(wp.warningBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = wp.warningFg
                    )
                }
                Text(
                    text = "إذن الوصول إلى الاستخدام غير مفعّل",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "لعرض وقت الشاشة وتفاصيل التطبيقات وعدد مرات الفتح، فعّل إذن الاستخدام من إعدادات النظام. تُخزَّن كل البيانات محلياً على هاتفك فقط لمدة 365 يوماً.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("banner_enable_usage_access_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(text = "تفعيل الإذن من الإعدادات", fontWeight = FontWeight.Bold)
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
                        Text(text = "تفاصيل الأذونات", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onGoToHabits,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(text = "إحصائيات العادات", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun PartialHistoryNotice(text: String) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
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
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ScreenTimeTabContent(
    state: WellbeingAnalyticsUiState,
    onOpenSleepTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val wp = LocalWellbeingPalette.current
    val palette = rememberWellbeingSeriesColors()
    val donutSlices = remember(state.donutApps, state.otherAppsMs, palette) {
        val list = state.donutApps.mapIndexed { idx, app ->
            DonutSlice(
                label = app.appLabel,
                valueMs = app.totalForegroundMs,
                color = palette[idx % (palette.size - 1)],
                packageName = app.packageName
            )
        }.toMutableList()
        if (state.otherAppsMs > 0L) {
            list.add(
                DonutSlice(
                    label = "تطبيقات أخرى",
                    valueMs = state.otherAppsMs,
                    color = palette.last()
                )
            )
        }
        list
    }

    val granularityTitle = when (UsageRangeMath.bucketGranularity(state.selectedRange.dayCount)) {
        UsageBucketGranularity.DAILY -> "يومياً"
        UsageBucketGranularity.WEEKLY -> "أسبوعياً"
        UsageBucketGranularity.MONTHLY -> "شهرياً"
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // High-contrast Calm Focus-Blue Hero Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, wp.heroText.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(listOf(wp.heroStart, wp.heroEnd))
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
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(wp.heroChipBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Smartphone,
                                        contentDescription = null,
                                        tint = wp.heroText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = "وقت الشاشة",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = wp.heroTextMuted
                                )
                            }
                            DeltaChip(delta = state.screenTimeDelta)
                        }

                        Text(
                            text = UsageRangeMath.formatDurationArabic(state.totalForegroundMs),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.Bold,
                            color = wp.heroText
                        )

                        Text(
                            text = if (state.previousTotalForegroundMs > 0L) {
                                "السابقة: ${UsageRangeMath.formatDurationArabic(state.previousTotalForegroundMs)}"
                            } else {
                                "لا توجد فترة سابقة للمقارنة"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = wp.heroTextMuted
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroMiniStat(
                                title = "المتوسط/يوم",
                                value = UsageRangeMath.formatDurationCompact(state.dailyAverageMs),
                                modifier = Modifier.weight(1f)
                            )
                            HeroMiniStat(
                                title = "الفتح",
                                value = state.totalUnlocks.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            HeroMiniStat(
                                title = "الجلسات",
                                value = state.totalSessions.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Sleep Analytics Quick Peek Card
        item {
            SleepQuickPeekCard(
                sleep = state.sleep,
                onOpenSleepTab = onOpenSleepTab
            )
        }

        // Donut Chart Card
        item {
            SectionCard(title = "توزيع التطبيقات") {
                if (donutSlices.isEmpty()) {
                    EmptyUsageStateText()
                } else {
                    UsageDonutChart(
                        slices = donutSlices,
                        centerLabel = "الإجمالي",
                        centerValue = UsageRangeMath.formatDurationCompact(state.totalForegroundMs)
                    )
                }
            }
        }

        // Bar Chart Card
        item {
            SectionCard(title = "الاستخدام ($granularityTitle)") {
                UsageBarChart(
                    buckets = state.chartBuckets,
                    valueSelector = { it.totalForegroundMs },
                    peakFormatter = { UsageRangeMath.formatDurationCompact(it) },
                    accentColor = wp.bluePrimary
                )
            }
        }

        // Line Chart Trend Card
        item {
            SectionCard(title = "الاتجاه") {
                UsageLineChart(
                    buckets = state.chartBuckets,
                    previousAverageMs = state.previousDailyAverageMs * if (
                        UsageRangeMath.bucketGranularity(state.selectedRange.dayCount) == UsageBucketGranularity.WEEKLY
                    ) 7L else if (
                        UsageRangeMath.bucketGranularity(state.selectedRange.dayCount) == UsageBucketGranularity.MONTHLY
                    ) 30L else 1L,
                    accentColor = wp.tealAccent
                )
            }
        }

        item { Spacer(modifier = Modifier.height(10.dp)) }
    }
}

@Composable
private fun AppsTabContent(
    state: WellbeingAnalyticsUiState,
    loadAppIcon: (String) -> ImageBitmap?,
    onSearchChange: (String) -> Unit,
    onSortChange: (AppUsageSort) -> Unit,
    onAppClick: (AggregatedAppRow) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = state.appSearchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("ابحث عن تطبيق...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apps_search_input")
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppUsageSort.entries.forEach { sort ->
                    FilterChip(
                        selected = state.appSort == sort,
                        onClick = { onSortChange(sort) },
                        label = { Text(sort.labelAr) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        if (state.filteredApps.isEmpty()) {
            item {
                SectionCard(title = "قائمة التطبيقات") {
                    EmptyUsageStateText()
                }
            }
        } else {
            items(state.filteredApps, key = { it.packageName }) { app ->
                AppUsageListRow(
                    row = app,
                    loadAppIcon = loadAppIcon,
                    onClick = { onAppClick(app) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun AppUsageListRow(
    row: AggregatedAppRow,
    loadAppIcon: (String) -> ImageBitmap?,
    onClick: () -> Unit
) {
    val icon = remember(row.packageName) { loadAppIcon(row.packageName) }
    val sharePct = (row.shareFraction * 100f).roundToInt()

    val wp = LocalWellbeingPalette.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("app_usage_row_${row.packageName}"),
        shape = RoundedCornerShape(14.dp),
        color = wp.surface,
        border = BorderStroke(1.dp, wp.border.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = row.appLabel,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = row.appLabel,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.appLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = UsageRangeMath.formatDurationArabic(row.totalForegroundMs),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                LinearProgressIndicator(
                    progress = { row.shareFraction.coerceIn(0.02f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                )

                Text(
                    text = "${row.launchCount} فتح • $sharePct% • آخر استخدام: ${UsageRangeMath.formatRelativeTimeArabic(row.lastUsedAtMs)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun UnlocksSessionsTabContent(
    state: WellbeingAnalyticsUiState,
    loadAppIcon: (String) -> ImageBitmap?,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    icon = Icons.Rounded.LockOpen,
                    title = "مرات الفتح",
                    value = state.totalUnlocks.toString(),
                    subtitle = if (state.previousTotalUnlocks > 0) {
                        val diff = state.unlocksDelta.diff
                        val sign = if (diff >= 0) "+" else ""
                        "$sign$diff عن السابقة"
                    } else null,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    icon = Icons.Rounded.Schedule,
                    title = "عدد الجلسات",
                    value = state.totalSessions.toString(),
                    subtitle = "المتوسط ${UsageRangeMath.formatDurationCompact(state.averageSessionMs)}",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    icon = Icons.Rounded.Schedule,
                    title = "أطول جلسة",
                    value = UsageRangeMath.formatDurationCompact(state.longestSessionMs),
                    subtitle = null,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            SectionCard(title = "خريطة أوقات الاستخدام (24 ساعة × الأسبوع)") {
                HourlyHeatmapChart(matrix = state.heatmapMatrix)
            }
        }

        item {
            SectionCard(title = "الخط الزمني للجلسات (${state.sessions.size})") {
                if (state.sessions.isEmpty()) {
                    EmptyUsageStateText("لا توجد جلسات مفصلة مسجلة في هذه الفترة.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.sessions.take(60).forEachIndexed { idx, session ->
                            if (idx > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            SessionTimelineRow(session = session, loadAppIcon = loadAppIcon)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun SessionTimelineRow(
    session: UsageSessionEntity,
    loadAppIcon: (String) -> ImageBitmap?
) {
    val icon = remember(session.primaryPackageName) {
        if (session.primaryPackageName.isNotBlank()) loadAppIcon(session.primaryPackageName) else null
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = session.primaryAppLabel,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = session.primaryAppLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${UsageRangeMath.formatClockArabic(session.startTimeMs)} – ${UsageRangeMath.formatClockArabic(session.endTimeMs)} • ${UsageRangeMath.formatClockDateArabic(session.startTimeMs)}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = UsageRangeMath.formatDurationArabic(session.durationMs),
            style = MaterialTheme.typography.labelLarge.copy(
                fontFeatureSettings = "tnum"
            ),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun SectionCard(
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
private fun HeroMiniStat(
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
private fun DeltaChip(delta: UsageDelta) {
    val wp = LocalWellbeingPalette.current
    val pct = delta.percentChange ?: return
    val arrow = if (pct > 0) "↑" else if (pct < 0) "↓" else "•"
    val sign = if (pct > 0) "+" else if (pct < 0) "-" else ""
    val label = "$arrow $sign${abs(pct)}%"
    Surface(shape = RoundedCornerShape(999.dp), color = wp.heroChipBg) {
        Text(
            text = label,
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

@Composable
private fun MetricTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    subtitle: String?,
    modifier: Modifier = Modifier
) {
    val wp = LocalWellbeingPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = wp.surface,
        border = BorderStroke(1.dp, wp.border.copy(alpha = 0.75f))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = wp.bluePrimary,
                modifier = Modifier.size(16.dp)
            )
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
                maxLines = 1
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = wp.bluePrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmptyUsageStateText(
    message: String = "لا توجد بيانات استخدام مسجلة في هذه الفترة بعد. اضغط على زر التحديث بالأعلى أو اختر فترة أخرى."
) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}
