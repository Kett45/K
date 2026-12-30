package com.example.cloud

import android.content.Context
import androidx.compose.runtime.Immutable
import com.example.data.ClockAlertKind
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

enum class RemoteAlertStatus {
    RINGING,
    DISMISSED,
    SNOOZED,
    DONE;

    companion object {
        fun fromName(raw: String?): RemoteAlertStatus =
            entries.firstOrNull { it.name == raw } ?: RINGING
    }
}

@Immutable
data class RemoteActiveAlert(
    val alertId: String,
    val userId: String,
    val deviceId: String,
    val alertKind: ClockAlertKind,
    val entitySyncId: String,
    val habitSyncId: String,
    val label: String,
    val emoji: String,
    val status: RemoteAlertStatus,
    val habitIdLocal: Long,
    val snoozeMinutes: Int,
    val snoozeUsedCount: Int,
    val isSnoozeAttempt: Boolean,
    val startedAtMs: Long,
    val actionAtMs: Long,
    val suppressedUntilMs: Long,
    val updatedByDeviceId: String
)

data class RemoteAlertDecision(
    val status: RemoteAlertStatus,
    val snoozeMinutes: Int,
    val snoozeUsedCount: Int,
    val habitSyncId: String,
    val updatedByDeviceId: String
)

/**
 * Coordinates real-time cross-device alarm/timer ringing state and remote
 * Dismiss / Snooze / Done commands using a single SHARED occurrence document
 * `/users/{uid}/activeAlerts/{sharedAlertId}` with 10-minute suppression and zero daily deletes.
 */
class RemoteAlarmController(
    context: Context,
    private val db: FirebaseFirestore = AdatyFirestore.getDb(context)
) {
    private val auth = runCatching { Firebase.auth }.getOrNull()

    private fun alertsCollection(uid: String) =
        db.collection(AdatyFirestore.COLLECTION_USERS)
            .document(uid)
            .collection(AdatyFirestore.COLLECTION_ACTIVE_ALERTS)

    fun buildSharedAlertId(
        kind: ClockAlertKind,
        entitySyncId: String?,
        fallbackLabel: String,
        fallbackMinuteOfDay: Int = -1
    ): String = RemoteAlarmSyncPolicy.buildSharedAlertId(
        kind = kind,
        entitySyncId = entitySyncId,
        fallbackLabel = fallbackLabel,
        fallbackMinuteOfDay = fallbackMinuteOfDay
    )

    private fun DocumentSnapshot.toSharedSnapshot(): SharedAlertSnapshot? {
        if (!exists()) return null
        return SharedAlertSnapshot(
            alertId = id,
            deviceId = getString("deviceId").orEmpty(),
            alertKind = ClockAlertKind.fromName(getString("alertKind")),
            entitySyncId = getString("entitySyncId").orEmpty(),
            habitSyncId = getString("habitSyncId").orEmpty(),
            label = getString("label").orEmpty(),
            emoji = getString("emoji").orEmpty().ifBlank { "⏰" },
            status = RemoteAlertStatus.fromName(getString("status")),
            habitIdLocal = (get("habitIdLocal") as? Number)?.toLong() ?: -1L,
            snoozeMinutes = (get("snoozeMinutes") as? Number)?.toInt() ?: 10,
            snoozeUsedCount = (get("snoozeUsedCount") as? Number)?.toInt() ?: 0,
            isSnoozeAttempt = getBoolean("isSnoozeAttempt") == true,
            startedAtMs = (get("startedAtMs") as? Number)?.toLong() ?: 0L,
            actionAtMs = (get("actionAtMs") as? Number)?.toLong() ?: 0L,
            suppressedUntilMs = (get("suppressedUntilMs") as? Number)?.toLong() ?: 0L,
            updatedByDeviceId = getString("updatedByDeviceId").orEmpty()
        )
    }

    /**
     * Fast, fail-open single-document check executed before starting sound/vibration.
     * Returns null if offline, timed out, or not signed in so alarms always ring locally.
     */
    suspend fun fetchAlertSnapshot(
        alertId: String,
        timeoutMs: Long = RemoteAlarmSyncPolicy.PRE_RING_CHECK_TIMEOUT_MS
    ): SharedAlertSnapshot? {
        val uid = auth?.currentUser?.uid ?: return null
        val ref = alertsCollection(uid).document(alertId)
        return try {
            withTimeoutOrNull(timeoutMs) {
                ref.get().await().toSharedSnapshot()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Activates (creates or re-arms without deleting) the shared alert occurrence document,
     * OR joins silently if the other device already activated the current cycle within 2 minutes.
     * Returns a suppression decision if the other device already dismissed/done/snoozed it.
     */
    suspend fun activateOrJoinRingingAlert(
        alertId: String,
        deviceId: String,
        alertKind: ClockAlertKind,
        entitySyncId: String,
        habitSyncId: String,
        label: String,
        emoji: String,
        habitIdLocal: Long,
        snoozeMinutes: Int,
        snoozeUsedCount: Int,
        isSnoozeAttempt: Boolean,
        prefetchedSnapshot: SharedAlertSnapshot? = null,
        hasPrefetchedSnapshot: Boolean = false
    ): Result<RemoteAlertDecision?> {
        val uid = auth?.currentUser?.uid ?: return Result.success(null)
        val ref = alertsCollection(uid).document(alertId)
        val nowMs = System.currentTimeMillis()
        return try {
            val existing = if (hasPrefetchedSnapshot) prefetchedSnapshot else ref.get().await().toSharedSnapshot()

            // Guard against race: never overwrite a recent Dismiss/Done/Snooze decision with RINGING
            val suppressed = RemoteAlarmSyncPolicy.shouldSuppressBeforeRing(
                snapshot = existing,
                isSnoozeAttempt = isSnoozeAttempt,
                currentSnoozeUsedCount = snoozeUsedCount,
                nowMs = nowMs
            )
            if (suppressed != null && existing != null) {
                return Result.success(
                    RemoteAlertDecision(
                        status = suppressed,
                        snoozeMinutes = existing.snoozeMinutes.coerceIn(1, 180),
                        snoozeUsedCount = existing.snoozeUsedCount.coerceAtLeast(0),
                        habitSyncId = existing.habitSyncId,
                        updatedByDeviceId = existing.updatedByDeviceId
                    )
                )
            }

            // Save 1 write per dual-ringing alarm when the other phone already started this cycle
            if (RemoteAlarmSyncPolicy.shouldJoinExistingRingingCycle(existing, nowMs)) {
                return Result.success(null)
            }

            val safeEntitySync = entitySyncId.take(128)
            val safeHabitSync = habitSyncId.take(128)
            val safeDevice = deviceId.take(80)
            val safeLabel = label.take(200)
            val safeEmoji = emoji.take(16).ifBlank { "⏰" }
            val safeHabitLocal = habitIdLocal.coerceAtLeast(-1L)
            val safeSnoozeMin = snoozeMinutes.coerceIn(0, 180)
            val safeSnoozeUsed = snoozeUsedCount.coerceIn(0, 1000)

            if (existing == null) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "deviceId" to safeDevice,
                        "alertKind" to alertKind.name,
                        "entitySyncId" to safeEntitySync,
                        "habitSyncId" to safeHabitSync,
                        "label" to safeLabel,
                        "emoji" to safeEmoji,
                        "status" to RemoteAlertStatus.RINGING.name,
                        "habitIdLocal" to safeHabitLocal,
                        "snoozeMinutes" to safeSnoozeMin,
                        "snoozeUsedCount" to safeSnoozeUsed,
                        "isSnoozeAttempt" to isSnoozeAttempt,
                        "startedAtMs" to nowMs,
                        "actionAtMs" to 0L,
                        "suppressedUntilMs" to 0L,
                        "updatedByDeviceId" to safeDevice,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                // Re-arm the existing document without deleting it (0 deletes/day, preserves createdAt & userId)
                ref.update(
                    mapOf(
                        "deviceId" to safeDevice,
                        "alertKind" to alertKind.name,
                        "entitySyncId" to safeEntitySync,
                        "habitSyncId" to safeHabitSync,
                        "label" to safeLabel,
                        "emoji" to safeEmoji,
                        "status" to RemoteAlertStatus.RINGING.name,
                        "habitIdLocal" to safeHabitLocal,
                        "snoozeMinutes" to safeSnoozeMin,
                        "snoozeUsedCount" to safeSnoozeUsed,
                        "isSnoozeAttempt" to isSnoozeAttempt,
                        "startedAtMs" to nowMs,
                        "actionAtMs" to 0L,
                        "suppressedUntilMs" to 0L,
                        "updatedByDeviceId" to safeDevice,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    /**
     * Watches the single shared occurrence document in real time (1 listener, 1 read per change)
     * and emits whenever the OTHER device posts DISMISSED, SNOOZED, or DONE.
     */
    fun observeAlertRemoteCommand(
        alertId: String,
        myDeviceId: String,
        localRingStartedAtMs: Long,
        isSnoozeAttempt: Boolean,
        currentSnoozeUsedCount: Int
    ): Flow<RemoteAlertDecision> = flow {
        val uid = auth?.currentUser?.uid ?: return@flow
        val ref = alertsCollection(uid).document(alertId)
        emitAll(
            ref.snapshots()
                .mapNotNull { snap ->
                    val shared = snap.toSharedSnapshot() ?: return@mapNotNull null
                    val applyStatus = RemoteAlarmSyncPolicy.shouldApplyRemoteCommand(
                        snapshot = shared,
                        myDeviceId = myDeviceId,
                        localRingStartedAtMs = localRingStartedAtMs,
                        isSnoozeAttempt = isSnoozeAttempt,
                        currentSnoozeUsedCount = currentSnoozeUsedCount,
                        nowMs = System.currentTimeMillis()
                    ) ?: return@mapNotNull null
                    RemoteAlertDecision(
                        status = applyStatus,
                        snoozeMinutes = shared.snoozeMinutes.coerceIn(1, 180),
                        snoozeUsedCount = shared.snoozeUsedCount.coerceAtLeast(0),
                        habitSyncId = shared.habitSyncId,
                        updatedByDeviceId = shared.updatedByDeviceId
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, ref.path)
                    }
                }
        )
    }

    /**
     * Publishes a local Dismiss / Snooze / Done decision with a 10-minute suppression window.
     * Uses `update()` first and falls back to `set()` if the doc did not exist yet (e.g. went online late).
     * Never deletes the document so late-waking devices honor the same decision.
     */
    suspend fun publishDecision(
        alertId: String,
        myDeviceId: String,
        status: RemoteAlertStatus,
        alertKind: ClockAlertKind,
        entitySyncId: String,
        habitSyncId: String,
        label: String,
        emoji: String,
        habitIdLocal: Long,
        snoozeMinutes: Int,
        snoozeUsedCount: Int,
        isSnoozeAttempt: Boolean
    ): Result<Unit> {
        val uid = auth?.currentUser?.uid ?: return Result.success(Unit)
        val ref = alertsCollection(uid).document(alertId)
        val nowMs = System.currentTimeMillis()
        val suppressedUntilMs = RemoteAlarmSyncPolicy.computeSuppressedUntilMs(status, nowMs)
        val safeDevice = myDeviceId.take(80)
        val safeSnoozeMin = snoozeMinutes.coerceIn(0, 180)
        val safeSnoozeUsed = snoozeUsedCount.coerceIn(0, 1000)

        return try {
            try {
                ref.update(
                    mapOf(
                        "status" to status.name,
                        "actionAtMs" to nowMs,
                        "suppressedUntilMs" to suppressedUntilMs,
                        "snoozeMinutes" to safeSnoozeMin,
                        "snoozeUsedCount" to safeSnoozeUsed,
                        "isSnoozeAttempt" to isSnoozeAttempt,
                        "updatedByDeviceId" to safeDevice,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (notFound: FirebaseFirestoreException) {
                if (notFound.code != FirebaseFirestoreException.Code.NOT_FOUND) throw notFound
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "deviceId" to safeDevice,
                        "alertKind" to alertKind.name,
                        "entitySyncId" to entitySyncId.take(128),
                        "habitSyncId" to habitSyncId.take(128),
                        "label" to label.take(200),
                        "emoji" to emoji.take(16).ifBlank { "⏰" },
                        "status" to status.name,
                        "habitIdLocal" to habitIdLocal.coerceAtLeast(-1L),
                        "snoozeMinutes" to safeSnoozeMin,
                        "snoozeUsedCount" to safeSnoozeUsed,
                        "isSnoozeAttempt" to isSnoozeAttempt,
                        "startedAtMs" to nowMs,
                        "actionAtMs" to nowMs,
                        "suppressedUntilMs" to suppressedUntilMs,
                        "updatedByDeviceId" to safeDevice,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    /**
     * Quick command helper for the in-app RemoteAlarmBanner (1 write, 0 reads).
     */
    suspend fun sendRemoteCommand(
        alert: RemoteActiveAlert,
        myDeviceId: String,
        status: RemoteAlertStatus
    ): Result<Unit> {
        val nextSnoozeUsed = if (status == RemoteAlertStatus.SNOOZED) {
            (alert.snoozeUsedCount + 1).coerceAtMost(1000)
        } else {
            alert.snoozeUsedCount
        }
        return publishDecision(
            alertId = alert.alertId,
            myDeviceId = myDeviceId,
            status = status,
            alertKind = alert.alertKind,
            entitySyncId = alert.entitySyncId,
            habitSyncId = alert.habitSyncId,
            label = alert.label,
            emoji = alert.emoji,
            habitIdLocal = alert.habitIdLocal,
            snoozeMinutes = alert.snoozeMinutes,
            snoozeUsedCount = nextSnoozeUsed,
            isSnoozeAttempt = alert.isSnoozeAttempt
        )
    }

    /**
     * Observes active RINGING alerts originating from OTHER devices using a single-field
     * bounded query (`status == RINGING`, max 10) — zero composite index needed and minimal reads.
     */
    fun observeOtherDeviceAlerts(myDeviceId: String): Flow<List<RemoteActiveAlert>> = flow {
        val uid = auth?.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emitAll(emptyFlow())
            return@flow
        }
        val query = alertsCollection(uid)
            .whereEqualTo("status", RemoteAlertStatus.RINGING.name)
            .limit(10)
        emitAll(
            query.snapshots()
                .map { snap ->
                    val nowMs = System.currentTimeMillis()
                    snap.documents.mapNotNull { doc ->
                        val shared = doc.toSharedSnapshot() ?: return@mapNotNull null
                        if (shared.status != RemoteAlertStatus.RINGING) return@mapNotNull null
                        if (shared.deviceId == myDeviceId) return@mapNotNull null
                        if (!RemoteAlarmSyncPolicy.isBannerAlertFresh(shared.startedAtMs, nowMs)) {
                            return@mapNotNull null
                        }
                        RemoteActiveAlert(
                            alertId = doc.id,
                            userId = doc.getString("userId").orEmpty(),
                            deviceId = shared.deviceId,
                            alertKind = shared.alertKind,
                            entitySyncId = shared.entitySyncId,
                            habitSyncId = shared.habitSyncId,
                            label = shared.label,
                            emoji = shared.emoji,
                            status = shared.status,
                            habitIdLocal = shared.habitIdLocal,
                            snoozeMinutes = shared.snoozeMinutes,
                            snoozeUsedCount = shared.snoozeUsedCount,
                            isSnoozeAttempt = shared.isSnoozeAttempt,
                            startedAtMs = shared.startedAtMs,
                            actionAtMs = shared.actionAtMs,
                            suppressedUntilMs = shared.suppressedUntilMs,
                            updatedByDeviceId = shared.updatedByDeviceId
                        )
                    }.sortedByDescending { it.startedAtMs }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "users/$uid/activeAlerts")
                    }
                    emit(emptyList())
                }
        )
    }
}
