package com.example.ui.wellbeing

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SettingsStore
import com.example.util.DateKey
import com.example.wellbeing.AppProductivityCategory
import com.example.wellbeing.MovementAnalyticsRepository
import com.example.wellbeing.MovementMath
import com.example.wellbeing.ProductivityMath
import com.example.wellbeing.ProductivityRepository
import com.example.wellbeing.SleepAnalyticsMath
import com.example.wellbeing.SleepAnalyticsSummary
import com.example.wellbeing.UsageAnalyticsRepository
import com.example.wellbeing.UsageChartBucket
import com.example.wellbeing.UsageDailyAppEntity
import com.example.wellbeing.UsageDailySummaryEntity
import com.example.wellbeing.UsageDateRange
import com.example.wellbeing.UsageDelta
import com.example.wellbeing.UsageRangeMath
import com.example.wellbeing.UsageSessionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class WellbeingHubTab(val titleAr: String) {
    SCREEN_TIME("وقت الشاشة"),
    SLEEP("النوم"),
    APPS("التطبيقات"),
    UNLOCKS_SESSIONS("الفتح والجلسات"),
    MOVEMENT("الحركة"),
    PRODUCTIVITY("الإنتاجية"),
    HABITS("العادات")
}

enum class AppUsageSort(val labelAr: String) {
    TIME("الأكثر وقتاً"),
    LAUNCHES("الأكثر فتحاً"),
    LAST_USED("آخر استخدام")
}

@Immutable
data class AggregatedAppRow(
    val packageName: String,
    val appLabel: String,
    val totalForegroundMs: Long,
    val launchCount: Int,
    val lastUsedAtMs: Long,
    val shareFraction: Float
)

@Immutable
data class AppDetailUiState(
    val packageName: String,
    val appLabel: String,
    val totalForegroundMs: Long,
    val launchCount: Int,
    val lastUsedAtMs: Long,
    val shareFraction: Float,
    val periodBuckets: List<UsageChartBucket>,
    val hourlyMs: LongArray,
    val sessions: List<UsageSessionEntity>,
    val isLoading: Boolean = false
)

@Immutable
data class WellbeingAnalyticsUiState(
    val selectedTab: WellbeingHubTab = WellbeingHubTab.SCREEN_TIME,
    val selectedRange: UsageDateRange = UsageDateRange.defaultRecentDays(days = 7),
    val hasUsageAccess: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingRange: Boolean = false,
    val earliestStoredIso: String? = null,
    val lastUpdatedMs: Long = 0L,
    val totalForegroundMs: Long = 0L,
    val previousTotalForegroundMs: Long = 0L,
    val screenTimeDelta: UsageDelta = UsageDelta(0L, null, true),
    val dailyAverageMs: Long = 0L,
    val previousDailyAverageMs: Long = 0L,
    val totalUnlocks: Int = 0,
    val previousTotalUnlocks: Int = 0,
    val unlocksDelta: UsageDelta = UsageDelta(0L, null, true),
    val totalSessions: Int = 0,
    val averageSessionMs: Long = 0L,
    val longestSessionMs: Long = 0L,
    val chartBuckets: List<UsageChartBucket> = emptyList(),
    val donutApps: List<AggregatedAppRow> = emptyList(),
    val otherAppsMs: Long = 0L,
    val allApps: List<AggregatedAppRow> = emptyList(),
    val appSearchQuery: String = "",
    val appSort: AppUsageSort = AppUsageSort.TIME,
    val filteredApps: List<AggregatedAppRow> = emptyList(),
    val heatmapMatrix: Array<LongArray> = Array(7) { LongArray(24) },
    val sessions: List<UsageSessionEntity> = emptyList(),
    val selectedAppDetail: AppDetailUiState? = null,
    val showPermissionsScreen: Boolean = false,
    val showDatePickerSheet: Boolean = false,
    val partialHistoryNotice: String? = null,
    val movement: MovementUiState = MovementUiState(),
    val productivity: ProductivityUiState = ProductivityUiState(),
    val sleep: SleepAnalyticsSummary = SleepAnalyticsSummary()
)

class WellbeingAnalyticsViewModel(
    private val repository: UsageAnalyticsRepository,
    private val movementRepository: MovementAnalyticsRepository,
    private val productivityRepository: ProductivityRepository,
    private val settingsStore: SettingsStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        WellbeingAnalyticsUiState(
            hasUsageAccess = repository.hasUsageAccess(),
            movement = MovementUiState(
                hasStepSensor = movementRepository.hasStepSensor(),
                hasActivityPermission = movementRepository.hasActivityPermission()
            )
        )
    )
    val uiState: StateFlow<WellbeingAnalyticsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var movementLoadJob: Job? = null
    private var productivityLoadJob: Job? = null
    private var detailJob: Job? = null
    private var didInitialAutoRefresh = false

    init {
        val initialGranted = repository.hasUsageAccess()
        val movementSensor = movementRepository.hasStepSensor()
        val movementPerm = movementRepository.hasActivityPermission()
        _uiState.update {
            it.copy(
                hasUsageAccess = initialGranted,
                movement = it.movement.copy(
                    hasStepSensor = movementSensor,
                    hasActivityPermission = movementPerm
                )
            )
        }
        loadRangeData(_uiState.value.selectedRange)
        loadMovementRangeData(_uiState.value.selectedRange)
        if (initialGranted) {
            refreshFromDevice(force = false)
        }
        if (movementSensor && movementPerm) {
            refreshMovementFromSensor()
        }
    }

    fun onHostResumed() {
        val grantedNow = repository.hasUsageAccess()
        val wasGranted = _uiState.value.hasUsageAccess
        val movementPermNow = movementRepository.hasActivityPermission()
        val movementSensor = movementRepository.hasStepSensor()
        val wasMovementPerm = _uiState.value.movement.hasActivityPermission

        _uiState.update {
            it.copy(
                hasUsageAccess = grantedNow,
                movement = it.movement.copy(
                    hasStepSensor = movementSensor,
                    hasActivityPermission = movementPermNow
                )
            )
        }
        if (grantedNow && (!wasGranted || !didInitialAutoRefresh)) {
            refreshFromDevice(force = true)
        }
        if (movementSensor && movementPermNow && !wasMovementPerm) {
            refreshMovementFromSensor()
        }
    }

    fun onActivityPermissionChanged(granted: Boolean) {
        val sensor = movementRepository.hasStepSensor()
        _uiState.update {
            it.copy(
                movement = it.movement.copy(
                    hasStepSensor = sensor,
                    hasActivityPermission = granted
                )
            )
        }
        if (sensor && granted) {
            movementRepository.ensureScreenTrackerRegistered()
            refreshMovementFromSensor()
        }
    }

    fun openAppDetailsSettings() {
        movementRepository.openAppDetailsSettings()
    }

    fun updateStrideLength(strideMeters: Float) {
        viewModelScope.launch {
            movementRepository.updateStrideLength(strideMeters)
            loadMovementRangeData(_uiState.value.selectedRange)
        }
    }

    fun updateDailyStepGoal(goal: Int) {
        viewModelScope.launch {
            movementRepository.updateDailyStepGoal(goal)
            loadMovementRangeData(_uiState.value.selectedRange)
        }
    }

    fun updateSleepSchedule(sleepMinutes: Int, wakeMinutes: Int) {
        viewModelScope.launch {
            settingsStore.setDefaultSleepWake(sleepMinutes, wakeMinutes)
            val range = _uiState.value.selectedRange
            val prevRange = range.previousEqualPeriod()
            val extRange = UsageDateRange(range.startDate.plusDays(-1), range.endDate)
            val extPrevRange = UsageDateRange(prevRange.startDate.plusDays(-1), prevRange.endDate)
            val sleepSessions = repository.getSessions(extRange, limit = 1500)
            val sleepSummaries = repository.getSummaries(extRange).associateBy { it.dateIso }
            val prevSleepSessions = repository.getSessions(extPrevRange, limit = 1200)
            val prevSleepSummaries = repository.getSummaries(extPrevRange).associateBy { it.dateIso }
            val settings = settingsStore.settingsFlow.first()
            val computedSleep = withContext(Dispatchers.Default) {
                val prevSleep = SleepAnalyticsMath.analyzeRange(
                    range = prevRange,
                    sessions = prevSleepSessions,
                    summariesByDate = prevSleepSummaries,
                    settings = settings
                )
                SleepAnalyticsMath.analyzeRange(
                    range = range,
                    sessions = sleepSessions,
                    summariesByDate = sleepSummaries,
                    settings = settings,
                    previousAverageMs = prevSleep.averageDurationMs
                )
            }
            _uiState.update { it.copy(sleep = computedSleep) }
        }
    }

    fun refreshMovementFromSensor() {
        if (_uiState.value.movement.isRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(movement = it.movement.copy(isRefreshing = true)) }
            val res = movementRepository.refreshFromSensor()
            _uiState.update {
                it.copy(
                    movement = it.movement.copy(
                        isRefreshing = false,
                        hasStepSensor = res.hasSensor,
                        hasActivityPermission = res.permissionGranted
                    )
                )
            }
            if (res.hasSensor && res.permissionGranted) {
                loadMovementRangeData(_uiState.value.selectedRange)
            }
        }
    }

    fun selectTab(tab: WellbeingHubTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun openPermissionsScreen() {
        _uiState.update { it.copy(showPermissionsScreen = true) }
    }

    fun closePermissionsScreen() {
        _uiState.update { it.copy(showPermissionsScreen = false) }
    }

    fun continueWithoutPermission() {
        _uiState.update {
            it.copy(showPermissionsScreen = false, selectedTab = WellbeingHubTab.HABITS)
        }
    }

    fun openUsageAccessSettings() {
        repository.openUsageAccessSettings()
    }

    fun openDatePicker() {
        _uiState.update { it.copy(showDatePickerSheet = true) }
    }

    fun closeDatePicker() {
        _uiState.update { it.copy(showDatePickerSheet = false) }
    }

    fun applyDateRange(range: UsageDateRange) {
        _uiState.update {
            it.copy(
                selectedRange = range,
                showDatePickerSheet = false,
                selectedAppDetail = null
            )
        }
        loadRangeData(range)
        loadMovementRangeData(range)
    }

    fun shiftRange(direction: Int) {
        val next = _uiState.value.selectedRange.shiftByPeriod(direction)
        applyDateRange(next)
    }

    fun updateAppSearchQuery(query: String) {
        _uiState.update { state ->
            state.copy(
                appSearchQuery = query,
                filteredApps = filterAndSortApps(state.allApps, query, state.appSort)
            )
        }
    }

    fun updateAppSort(sort: AppUsageSort) {
        _uiState.update { state ->
            state.copy(
                appSort = sort,
                filteredApps = filterAndSortApps(state.allApps, state.appSearchQuery, sort)
            )
        }
    }

    fun loadAppIcon(packageName: String): ImageBitmap? = repository.loadAppIcon(packageName)

    fun refreshFromDevice(force: Boolean = true) {
        if (!force && didInitialAutoRefresh) return
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            val isSecondary = settingsStore?.settingsFlow?.first()?.isSecondaryDevice() == true
            if (isSecondary) {
                didInitialAutoRefresh = true
                loadRangeData(_uiState.value.selectedRange)
                return@launch
            }
            _uiState.update { it.copy(isRefreshing = true) }
            val result = repository.refreshRecentDays()
            didInitialAutoRefresh = true
            _uiState.update {
                it.copy(
                    isRefreshing = false,
                    hasUsageAccess = result.permissionGranted,
                    earliestStoredIso = result.earliestStoredIso ?: it.earliestStoredIso
                )
            }
            if (result.permissionGranted) {
                loadRangeData(_uiState.value.selectedRange)
            }
        }
    }

    fun openAppDetail(row: AggregatedAppRow) {
        val range = _uiState.value.selectedRange
        _uiState.update {
            it.copy(
                selectedAppDetail = AppDetailUiState(
                    packageName = row.packageName,
                    appLabel = row.appLabel,
                    totalForegroundMs = row.totalForegroundMs,
                    launchCount = row.launchCount,
                    lastUsedAtMs = row.lastUsedAtMs,
                    shareFraction = row.shareFraction,
                    periodBuckets = emptyList(),
                    hourlyMs = LongArray(24),
                    sessions = emptyList(),
                    isLoading = true
                )
            )
        }
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            val history = repository.getAppHistory(row.packageName, range)
            val sessions = repository.getSessionsForApp(row.packageName, range)
            val (buckets, hourly) = withContext(Dispatchers.Default) {
                val fakeSummaries = history.associate { appDay ->
                    appDay.dateIso to UsageDailySummaryEntity(
                        dateIso = appDay.dateIso,
                        totalForegroundMs = appDay.foregroundMs,
                        unlockCount = appDay.launchCount,
                        sessionCount = 0,
                        longestSessionMs = 0L,
                        uniqueAppsCount = 1,
                        hourlyForegroundMsCsv = appDay.hourlyForegroundMsCsv,
                        hourlyUnlocksCsv = "",
                        lastUpdatedMs = appDay.lastUsedAtMs
                    )
                }
                val b = UsageRangeMath.buildChartBuckets(range, fakeSummaries)
                val h = LongArray(24)
                history.forEach { appDay ->
                    val parsed = UsageRangeMath.parseHourlyLongs(appDay.hourlyForegroundMsCsv)
                    for (i in 0 until 24) h[i] += parsed[i]
                }
                b to h
            }
            _uiState.update { state ->
                if (state.selectedAppDetail?.packageName == row.packageName) {
                    state.copy(
                        selectedAppDetail = state.selectedAppDetail.copy(
                            periodBuckets = buckets,
                            hourlyMs = hourly,
                            sessions = sessions,
                            isLoading = false
                        )
                    )
                } else state
            }
        }
    }

    fun closeAppDetail() {
        detailJob?.cancel()
        _uiState.update { it.copy(selectedAppDetail = null) }
    }

    private fun loadRangeData(range: UsageDateRange) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingRange = true) }

            val prevRange = range.previousEqualPeriod()
            val extRange = UsageDateRange(range.startDate.plusDays(-1), range.endDate)
            val extPrevRange = UsageDateRange(prevRange.startDate.plusDays(-1), prevRange.endDate)
            val summaries = repository.getSummaries(range)
            val prevSummaries = repository.getSummaries(prevRange)
            val rawApps = repository.getApps(range)
            val sessions = repository.getSessions(range, limit = 400)
            val sleepSessions = repository.getSessions(extRange, limit = 1500)
            val sleepSummariesByDate = repository.getSummaries(extRange).associateBy { it.dateIso }
            val prevSleepSessions = repository.getSessions(extPrevRange, limit = 1200)
            val prevSleepSummariesByDate = repository.getSummaries(extPrevRange).associateBy { it.dateIso }
            val settings = settingsStore.settingsFlow.first()
            val earliestIso = repository.getEarliestSummaryDate()

            recomputeProductivityForRange(
                range = range,
                rawApps = rawApps,
                avgDailyUnlocks = if (range.dayCount > 0) summaries.sumOf { it.unlockCount } / range.dayCount else 0
            )

            val computed = withContext(Dispatchers.Default) {
                val byDate = summaries.associateBy { it.dateIso }
                val buckets = UsageRangeMath.buildChartBuckets(range, byDate)

                val totalMs = summaries.sumOf { it.totalForegroundMs }
                val prevTotalMs = prevSummaries.sumOf { it.totalForegroundMs }
                val delta = UsageRangeMath.calculateDelta(totalMs, prevTotalMs)

                val days = range.dayCount.coerceAtLeast(1)
                val dailyAvg = totalMs / days
                val prevDailyAvg = prevTotalMs / days

                val unlocks = summaries.sumOf { it.unlockCount }
                val prevUnlocks = prevSummaries.sumOf { it.unlockCount }
                val unlocksDelta = UsageRangeMath.calculateDelta(unlocks.toLong(), prevUnlocks.toLong())

                val totalSess = summaries.sumOf { it.sessionCount }
                val longestSess = summaries.maxOfOrNull { it.longestSessionMs } ?: 0L
                val avgSess = if (sessions.isNotEmpty()) {
                    sessions.sumOf { it.durationMs } / sessions.size
                } else if (totalSess > 0) {
                    totalMs / totalSess
                } else 0L

                val aggApps = aggregateApps(rawApps, totalMs)
                val topDonut = aggApps.take(5)
                val otherMs = aggApps.drop(5).sumOf { it.totalForegroundMs }

                val matrix = buildHeatmapMatrix(summaries)
                val lastUpdated = summaries.maxOfOrNull { it.lastUpdatedMs } ?: 0L

                val notice = buildPartialHistoryNotice(range, earliestIso, summaries.size)

                val prevSleep = SleepAnalyticsMath.analyzeRange(
                    range = prevRange,
                    sessions = prevSleepSessions,
                    summariesByDate = prevSleepSummariesByDate,
                    settings = settings
                )
                val sleepSummary = SleepAnalyticsMath.analyzeRange(
                    range = range,
                    sessions = sleepSessions,
                    summariesByDate = sleepSummariesByDate,
                    settings = settings,
                    previousAverageMs = prevSleep.averageDurationMs
                )

                ComputedBundle(
                    totalMs = totalMs,
                    prevTotalMs = prevTotalMs,
                    screenTimeDelta = delta,
                    dailyAvg = dailyAvg,
                    prevDailyAvg = prevDailyAvg,
                    unlocks = unlocks,
                    prevUnlocks = prevUnlocks,
                    unlocksDelta = unlocksDelta,
                    totalSessions = totalSess,
                    avgSession = avgSess,
                    longestSession = longestSess,
                    buckets = buckets,
                    donutApps = topDonut,
                    otherMs = otherMs,
                    allApps = aggApps,
                    matrix = matrix,
                    lastUpdated = lastUpdated,
                    notice = notice,
                    sleep = sleepSummary
                )
            }

            _uiState.update { state ->
                state.copy(
                    isLoadingRange = false,
                    earliestStoredIso = earliestIso,
                    lastUpdatedMs = computed.lastUpdated,
                    totalForegroundMs = computed.totalMs,
                    previousTotalForegroundMs = computed.prevTotalMs,
                    screenTimeDelta = computed.screenTimeDelta,
                    dailyAverageMs = computed.dailyAvg,
                    previousDailyAverageMs = computed.prevDailyAvg,
                    totalUnlocks = computed.unlocks,
                    previousTotalUnlocks = computed.prevUnlocks,
                    unlocksDelta = computed.unlocksDelta,
                    totalSessions = computed.totalSessions,
                    averageSessionMs = computed.avgSession,
                    longestSessionMs = computed.longestSession,
                    chartBuckets = computed.buckets,
                    donutApps = computed.donutApps,
                    otherAppsMs = computed.otherMs,
                    allApps = computed.allApps,
                    filteredApps = filterAndSortApps(computed.allApps, state.appSearchQuery, state.appSort),
                    heatmapMatrix = computed.matrix,
                    sessions = sessions,
                    partialHistoryNotice = computed.notice,
                    sleep = computed.sleep
                )
            }
        }
    }

    private fun aggregateApps(
        rows: List<UsageDailyAppEntity>,
        totalForegroundMs: Long
    ): List<AggregatedAppRow> {
        if (rows.isEmpty()) return emptyList()
        val denominator = totalForegroundMs.coerceAtLeast(1L).toFloat()
        return rows.groupBy { it.packageName }
            .map { (pkg, entries) ->
                val sumMs = entries.sumOf { it.foregroundMs }
                val latestEntry = entries.maxByOrNull { it.lastUsedAtMs }
                AggregatedAppRow(
                    packageName = pkg,
                    appLabel = latestEntry?.appLabel?.ifBlank { pkg } ?: pkg,
                    totalForegroundMs = sumMs,
                    launchCount = entries.sumOf { it.launchCount },
                    lastUsedAtMs = latestEntry?.lastUsedAtMs ?: 0L,
                    shareFraction = (sumMs.toFloat() / denominator).coerceIn(0f, 1f)
                )
            }
            .sortedByDescending { it.totalForegroundMs }
    }

    private fun filterAndSortApps(
        apps: List<AggregatedAppRow>,
        query: String,
        sort: AppUsageSort
    ): List<AggregatedAppRow> {
        val q = query.trim().lowercase()
        val filtered = if (q.isEmpty()) apps else apps.filter {
            it.appLabel.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
        return when (sort) {
            AppUsageSort.TIME -> filtered.sortedByDescending { it.totalForegroundMs }
            AppUsageSort.LAUNCHES -> filtered.sortedByDescending { it.launchCount }
            AppUsageSort.LAST_USED -> filtered.sortedByDescending { it.lastUsedAtMs }
        }
    }

    /** Row 0 = Saturday (ISO 6), Row 1 = Sunday (ISO 7), Row 2 = Monday (ISO 1) ... Row 6 = Friday (ISO 5). */
    private fun buildHeatmapMatrix(summaries: List<UsageDailySummaryEntity>): Array<LongArray> {
        val matrix = Array(7) { LongArray(24) }
        for (summary in summaries) {
            val dk = DateKey.parseOrNull(summary.dateIso) ?: continue
            val rowIdx = (dk.isoDayOfWeek() - 6 + 7) % 7
            val hourly = UsageRangeMath.parseHourlyLongs(summary.hourlyForegroundMsCsv)
            for (h in 0 until 24) {
                matrix[rowIdx][h] += hourly[h]
            }
        }
        return matrix
    }

    private fun buildPartialHistoryNotice(
        range: UsageDateRange,
        earliestIso: String?,
        storedDaysInRange: Int
    ): String? {
        if (storedDaysInRange == 0) return null
        val earliest = earliestIso?.let { DateKey.parseOrNull(it) } ?: return null
        if (range.startDate < earliest) {
            return "البيانات المحلية المتاحة تبدأ من ${earliest.day} ${UsageRangeMath.arabicMonthName(earliest.month)} ${earliest.year}؛ يُحتفظ بآخر 365 يوماً محلياً على جهازك فقط."
        }
        return null
    }

    private class ComputedBundle(
        val totalMs: Long,
        val prevTotalMs: Long,
        val screenTimeDelta: UsageDelta,
        val dailyAvg: Long,
        val prevDailyAvg: Long,
        val unlocks: Int,
        val prevUnlocks: Int,
        val unlocksDelta: UsageDelta,
        val totalSessions: Int,
        val avgSession: Long,
        val longestSession: Long,
        val buckets: List<UsageChartBucket>,
        val donutApps: List<AggregatedAppRow>,
        val otherMs: Long,
        val allApps: List<AggregatedAppRow>,
        val matrix: Array<LongArray>,
        val lastUpdated: Long,
        val notice: String?,
        val sleep: SleepAnalyticsSummary
    )

    private fun loadMovementRangeData(range: UsageDateRange) {
        movementLoadJob?.cancel()
        movementLoadJob = viewModelScope.launch {
            val prevRange = range.previousEqualPeriod()
            val sensorState = movementRepository.getSensorState()
            val summaries = movementRepository.getSummaries(range)
            val prevSummaries = movementRepository.getSummaries(prevRange)
            val phoneSessions = movementRepository.getPhoneWhileWalkingSessions(range)

            val computed = withContext(Dispatchers.Default) {
                val byDate = summaries.associateBy { it.dateIso }
                val buckets = MovementMath.buildChartBuckets(range, byDate)
                val totalSteps = summaries.sumOf { it.steps }
                val prevSteps = prevSummaries.sumOf { it.steps }
                val delta = UsageRangeMath.calculateDelta(totalSteps.toLong(), prevSteps.toLong())
                val days = range.dayCount.coerceAtLeast(1)
                val totalDistance = summaries.sumOf { it.estimatedDistanceMeters }
                val totalWalkMs = summaries.sumOf { it.walkingDurationMs }
                val phoneSteps = summaries.sumOf { it.phoneWhileWalkingSteps }
                val phoneMs = summaries.sumOf { it.phoneWhileWalkingMs }
                val phoneCount = summaries.sumOf { it.phoneWhileWalkingSessions }
                val hourly = IntArray(24)
                summaries.forEach { s ->
                    val parsed = UsageRangeMath.parseHourlyInts(s.hourlyStepsCsv)
                    for (h in 0 until 24) hourly[h] += parsed[h]
                }
                val lastUpdated = summaries.maxOfOrNull { it.lastUpdatedMs } ?: 0L

                MovementUiState(
                    hasStepSensor = movementRepository.hasStepSensor(),
                    hasActivityPermission = movementRepository.hasActivityPermission(),
                    isRefreshing = false,
                    trackingStartedDateIso = sensorState.trackingStartedDateIso,
                    strideLengthMeters = sensorState.strideLengthMeters,
                    dailyStepGoal = sensorState.dailyStepGoal,
                    totalSteps = totalSteps,
                    previousTotalSteps = prevSteps,
                    stepsDelta = delta,
                    dailyAverageSteps = totalSteps / days,
                    previousDailyAverageSteps = prevSteps / days,
                    totalDistanceMeters = totalDistance,
                    totalWalkingMs = totalWalkMs,
                    phoneWhileWalkingSteps = phoneSteps,
                    phoneWhileWalkingMs = phoneMs,
                    phoneWhileWalkingSessionsCount = phoneCount,
                    chartBuckets = buckets,
                    hourlySteps = hourly,
                    phoneWhileWalkingSessions = phoneSessions,
                    lastUpdatedMs = lastUpdated
                )
            }

            _uiState.update { state ->
                state.copy(
                    movement = computed.copy(isRefreshing = state.movement.isRefreshing)
                )
            }
        }
    }

    fun setAppProductivityCategory(
        packageName: String,
        appLabel: String,
        category: AppProductivityCategory
    ) {
        viewModelScope.launch {
            productivityRepository.setAppCategory(packageName, appLabel, category)
            val range = _uiState.value.selectedRange
            val rawApps = repository.getApps(range)
            val avgUnlocks = if (range.dayCount > 0) {
                _uiState.value.totalUnlocks / range.dayCount
            } else 0
            recomputeProductivityForRange(range, rawApps, avgUnlocks)
        }
    }

    private fun recomputeProductivityForRange(
        range: UsageDateRange,
        rawApps: List<UsageDailyAppEntity>,
        avgDailyUnlocks: Int
    ) {
        productivityLoadJob?.cancel()
        productivityLoadJob = viewModelScope.launch {
            val prevRange = range.previousEqualPeriod()
            val categories = productivityRepository.getCategoryMap()
            val prevApps = repository.getApps(prevRange)
            val habitByDate = productivityRepository.getHabitCompletionByDate(range)

            val computed = withContext(Dispatchers.Default) {
                val breakdown = ProductivityMath.computeBreakdown(rawApps, categories)
                val dailyBreakdowns = ProductivityMath.computeDailyBreakdowns(rawApps, categories)
                val prevBreakdown = ProductivityMath.computeBreakdown(prevApps, categories)
                val scoreBuckets = ProductivityMath.buildChartBuckets(range, dailyBreakdowns)
                val correlation = ProductivityMath.computeHabitCorrelation(dailyBreakdowns, habitByDate)
                val tips = ProductivityMath.generateArabicTips(
                    breakdown = breakdown,
                    appRows = rawApps,
                    categoryByPackage = categories,
                    correlation = correlation,
                    avgDailyUnlocks = avgDailyUnlocks
                )
                val classifiedApps = rawApps
                    .groupBy { it.packageName }
                    .map { (pkg, rows) ->
                        val label = rows.maxByOrNull { it.lastUsedAtMs }?.appLabel?.ifBlank { pkg } ?: pkg
                        ClassifiedAppRow(
                            packageName = pkg,
                            appLabel = label,
                            totalForegroundMs = rows.sumOf { it.foregroundMs },
                            category = categories[pkg] ?: AppProductivityCategory.NEUTRAL
                        )
                    }
                    .sortedByDescending { it.totalForegroundMs }

                ProductivityUiState(
                    breakdown = breakdown,
                    previousScoreOrNull = prevBreakdown.scoreOrNull,
                    scoreBuckets = scoreBuckets,
                    correlation = correlation,
                    tips = tips,
                    apps = classifiedApps
                )
            }

            _uiState.update { state ->
                state.copy(productivity = computed)
            }
        }
    }

    class Factory(
        private val repository: UsageAnalyticsRepository,
        private val movementRepository: MovementAnalyticsRepository,
        private val productivityRepository: ProductivityRepository,
        private val settingsStore: SettingsStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WellbeingAnalyticsViewModel(
                repository,
                movementRepository,
                productivityRepository,
                settingsStore
            ) as T
        }
    }
}
