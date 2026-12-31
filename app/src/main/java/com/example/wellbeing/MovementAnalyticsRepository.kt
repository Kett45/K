package com.example.wellbeing

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.example.util.DateKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Calendar

data class MovementRefreshResult(
    val hasSensor: Boolean,
    val permissionGranted: Boolean,
    val sampledStepsDelta: Int,
    val earliestStoredIso: String?
)

/**
 * Local-only repository for Phase 2 Movement Analytics.
 * Uses hardware TYPE_STEP_COUNTER snapshots (no continuous polling, no GPS, no cloud sync).
 * Automatically prunes daily summaries and sessions older than 365 days.
 */
class MovementAnalyticsRepository(
    private val context: Context,
    private val dao: MovementAnalyticsDao
) {
    private val mutex = Mutex()
    private val trackerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var screenReceiver: BroadcastReceiver? = null

    fun hasStepSensor(): Boolean = MovementSensorCollector.hasStepCounterSensor(context)

    fun hasActivityPermission(): Boolean = MovementSensorCollector.hasActivityRecognitionPermission(context)

    fun openAppDetailsSettings() = MovementSensorCollector.openAppDetailsSettings(context)

    /**
     * Dynamically listens to SCREEN_ON / SCREEN_OFF only while the app process is alive
     * to measure real steps taken while using the phone with near-zero battery impact.
     */
    fun ensureScreenTrackerRegistered() {
        if (screenReceiver != null) return
        if (!hasStepSensor() || !hasActivityPermission()) return

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_ON -> trackerScope.launch { onScreenTurnedOn() }
                    Intent.ACTION_SCREEN_OFF -> trackerScope.launch { onScreenTurnedOff() }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        runCatching {
            ContextCompat.registerReceiver(
                context.applicationContext,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            screenReceiver = receiver
        }
    }

    suspend fun getSummaries(range: UsageDateRange): List<MovementDailySummaryEntity> =
        withContext(Dispatchers.IO) {
            dao.getSummariesInRange(range.startIso, range.endIso)
        }

    suspend fun getPhoneWhileWalkingSessions(
        range: UsageDateRange,
        limit: Int = 150
    ): List<MovementSessionEntity> = withContext(Dispatchers.IO) {
        dao.getPhoneWhileWalkingSessionsInRange(range.startIso, range.endIso, limit)
    }

    suspend fun getSensorState(): MovementSensorStateEntity = withContext(Dispatchers.IO) {
        dao.getSensorState() ?: MovementSensorStateEntity()
    }

    suspend fun getEarliestSummaryDate(): String? = withContext(Dispatchers.IO) {
        dao.getEarliestSummaryDate()
    }

    suspend fun updateStrideLength(strideMeters: Float) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val safeStride = MovementMath.clampStrideMeters(strideMeters)
            val state = dao.getSensorState() ?: MovementSensorStateEntity()
            dao.upsertSensorState(state.copy(strideLengthMeters = safeStride))

            val todayIso = DateKey.today().toIsoString()
            val todaySummary = dao.getSummaryForDate(todayIso)
            if (todaySummary != null) {
                dao.upsertSummary(
                    todaySummary.copy(
                        estimatedDistanceMeters = MovementMath.estimateDistanceMeters(
                            todaySummary.steps,
                            safeStride
                        )
                    )
                )
            }
        }
    }

    suspend fun updateDailyStepGoal(goal: Int) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val safeGoal = goal.coerceIn(1000, 30_000)
            val state = dao.getSensorState() ?: MovementSensorStateEntity()
            dao.upsertSensorState(state.copy(dailyStepGoal = safeGoal))
        }
    }

    suspend fun refreshFromSensor(): MovementRefreshResult = withContext(Dispatchers.IO) {
        mutex.withLock {
            val sensorAvailable = hasStepSensor()
            val granted = hasActivityPermission()
            if (!sensorAvailable || !granted) {
                return@withLock MovementRefreshResult(
                    hasSensor = sensorAvailable,
                    permissionGranted = granted,
                    sampledStepsDelta = 0,
                    earliestStoredIso = dao.getEarliestSummaryDate()
                )
            }

            ensureScreenTrackerRegistered()
            val reading = MovementSensorCollector.readCurrentStepCounter(context)
            val delta = if (reading != null) {
                recordStepCounterSnapshotLocked(reading, System.currentTimeMillis())
            } else {
                0
            }

            val cutoffIso = DateKey.today().plusDays(-(RETENTION_DAYS - 1)).toIsoString()
            dao.pruneOlderThan(cutoffIso)

            MovementRefreshResult(
                hasSensor = true,
                permissionGranted = true,
                sampledStepsDelta = delta,
                earliestStoredIso = dao.getEarliestSummaryDate()
            )
        }
    }

    private suspend fun onScreenTurnedOn() {
        val reading = MovementSensorCollector.readCurrentStepCounter(context) ?: return
        val now = System.currentTimeMillis()
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val state = dao.getSensorState() ?: MovementSensorStateEntity()
                recordStepCounterSnapshotLocked(reading, now)
                val updated = dao.getSensorState() ?: state
                dao.upsertSensorState(
                    updated.copy(
                        screenOnActive = true,
                        screenOnStartTimeMs = now,
                        screenOnStartBootCounter = reading
                    )
                )
            }
        }
    }

    private suspend fun onScreenTurnedOff() {
        val reading = MovementSensorCollector.readCurrentStepCounter(context) ?: return
        val now = System.currentTimeMillis()
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val prevState = dao.getSensorState() ?: MovementSensorStateEntity()
                recordStepCounterSnapshotLocked(reading, now)

                val currentState = dao.getSensorState() ?: prevState
                if (prevState.screenOnActive && prevState.screenOnStartBootCounter >= 0L) {
                    val eval = MovementMath.evaluateScreenSessionWalking(
                        startBootCounter = prevState.screenOnStartBootCounter,
                        endBootCounter = reading,
                        startTimeMs = prevState.screenOnStartTimeMs,
                        endTimeMs = now,
                        strideMeters = currentState.strideLengthMeters
                    )
                    if (eval != null) {
                        val todayIso = DateKey.today().toIsoString()
                        val existing = dao.getSummaryForDate(todayIso) ?: emptyDailySummary(todayIso, now)
                        val hour = currentHourOfDay(now)
                        val hourlyPhoneWalk = UsageRangeMath.parseHourlyLongs(existing.hourlyPhoneWalkMsCsv)
                        hourlyPhoneWalk[hour] += eval.durationMs

                        dao.upsertSummary(
                            existing.copy(
                                phoneWhileWalkingSteps = existing.phoneWhileWalkingSteps + eval.steps,
                                phoneWhileWalkingMs = existing.phoneWhileWalkingMs + eval.durationMs,
                                phoneWhileWalkingSessions = existing.phoneWhileWalkingSessions + 1,
                                hourlyPhoneWalkMsCsv = UsageRangeMath.encodeLongsCsv(hourlyPhoneWalk),
                                lastUpdatedMs = now
                            )
                        )
                        dao.insertSession(
                            MovementSessionEntity(
                                dateIso = todayIso,
                                startTimeMs = prevState.screenOnStartTimeMs,
                                endTimeMs = now,
                                durationMs = eval.durationMs,
                                steps = eval.steps,
                                distanceMeters = eval.distanceMeters,
                                isPhoneWhileWalking = true
                            )
                        )
                    }
                }

                dao.upsertSensorState(
                    currentState.copy(
                        screenOnActive = false,
                        screenOnStartTimeMs = 0L,
                        screenOnStartBootCounter = -1L
                    )
                )
            }
        }
    }

    private suspend fun recordStepCounterSnapshotLocked(
        currentBootCounter: Long,
        nowMs: Long
    ): Int {
        val todayIso = DateKey.today().toIsoString()
        val prevState = dao.getSensorState() ?: MovementSensorStateEntity()
        val deltaResult = MovementMath.computeStepDelta(
            previousRawCounter = if (prevState.lastRawBootCounter >= 0L) prevState.lastRawBootCounter else null,
            currentRawCounter = currentBootCounter
        )

        val startedIso = prevState.trackingStartedDateIso.ifBlank { todayIso }
        val existingSummary = dao.getSummaryForDate(todayIso) ?: emptyDailySummary(todayIso, nowMs)

        if (deltaResult.deltaSteps > 0) {
            val newSteps = existingSummary.steps + deltaResult.deltaSteps
            val hour = currentHourOfDay(nowMs)
            val hourlySteps = UsageRangeMath.parseHourlyInts(existingSummary.hourlyStepsCsv)
            hourlySteps[hour] += deltaResult.deltaSteps

            dao.upsertSummary(
                existingSummary.copy(
                    steps = newSteps,
                    estimatedDistanceMeters = MovementMath.estimateDistanceMeters(
                        newSteps,
                        prevState.strideLengthMeters
                    ),
                    walkingDurationMs = MovementMath.estimateWalkingDurationMs(newSteps),
                    hourlyStepsCsv = UsageRangeMath.encodeIntsCsv(hourlySteps),
                    lastUpdatedMs = nowMs
                )
            )
        } else if (dao.getSummaryForDate(todayIso) == null) {
            // Establish a visible day row once tracking starts so the UI shows baseline active date
            dao.upsertSummary(existingSummary)
        }

        dao.upsertSensorState(
            prevState.copy(
                lastRawBootCounter = currentBootCounter,
                lastSampleTimeMs = nowMs,
                lastSampleDateIso = todayIso,
                trackingStartedDateIso = startedIso
            )
        )
        return deltaResult.deltaSteps
    }

    private fun emptyDailySummary(dateIso: String, nowMs: Long) = MovementDailySummaryEntity(
        dateIso = dateIso,
        steps = 0,
        estimatedDistanceMeters = 0.0,
        walkingDurationMs = 0L,
        phoneWhileWalkingSteps = 0,
        phoneWhileWalkingMs = 0L,
        phoneWhileWalkingSessions = 0,
        hourlyStepsCsv = UsageRangeMath.encodeIntsCsv(IntArray(24)),
        hourlyPhoneWalkMsCsv = UsageRangeMath.encodeLongsCsv(LongArray(24)),
        lastUpdatedMs = nowMs
    )

    private fun currentHourOfDay(timestampMs: Long): Int {
        return Calendar.getInstance().apply { timeInMillis = timestampMs }
            .get(Calendar.HOUR_OF_DAY)
            .coerceIn(0, 23)
    }

    companion object {
        const val RETENTION_DAYS = 365
    }
}
