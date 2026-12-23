package com.example.cloud

import android.content.Context
import androidx.compose.runtime.Immutable
import com.example.data.ClockAlertKind
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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
import kotlinx.coroutines.tasks.await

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
    val label: String,
    val emoji: String,
    val status: RemoteAlertStatus,
    val habitIdLocal: Long,
    val snoozeMinutes: Int,
    val startedAtMs: Long,
    val updatedByDeviceId: String
)

/**
 * Coordinates cross-device alarm/timer ringing state and remote Dismiss/Snooze/Done commands
 * using `/users/{uid}/activeAlerts/{alertId}`.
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

    fun buildAlertId(deviceId: String, kind: ClockAlertKind, entityId: Long): String {
        val safeDev = deviceId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32)
        val safeId = if (entityId > 0L) entityId.toString() else "single"
        return "alert_${safeDev}_${kind.name.lowercase()}_$safeId".take(120)
    }

    suspend fun publishRingingAlert(
        alertId: String,
        deviceId: String,
        alertKind: ClockAlertKind,
        label: String,
        emoji: String,
        habitIdLocal: Long,
        snoozeMinutes: Int
    ): Result<Unit> {
        val uid = auth?.currentUser?.uid ?: return Result.success(Unit)
        val ref = alertsCollection(uid).document(alertId)
        return try {
            val payload = mapOf(
                "userId" to uid,
                "deviceId" to deviceId.take(80),
                "alertKind" to alertKind.name,
                "label" to label.take(200),
                "emoji" to emoji.take(16).ifBlank { "⏰" },
                "status" to RemoteAlertStatus.RINGING.name,
                "habitIdLocal" to habitIdLocal.coerceAtLeast(-1L),
                "snoozeMinutes" to snoozeMinutes.coerceIn(0, 180),
                "startedAtMs" to System.currentTimeMillis(),
                "updatedByDeviceId" to deviceId.take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    /**
     * Observes the local device's own ringing alert document and emits whenever
     * another device updates status to DISMISSED, SNOOZED, or DONE.
     */
    fun observeMyAlertRemoteCommand(
        alertId: String,
        myDeviceId: String
    ): Flow<RemoteAlertStatus> = flow {
        val uid = auth?.currentUser?.uid ?: return@flow
        val ref = alertsCollection(uid).document(alertId)
        emitAll(
            ref.snapshots()
                .map { snap ->
                    if (!snap.exists()) return@map null
                    val status = RemoteAlertStatus.fromName(snap.getString("status"))
                    val updatedBy = snap.getString("updatedByDeviceId").orEmpty()
                    if (status != RemoteAlertStatus.RINGING && updatedBy.isNotBlank() && updatedBy != myDeviceId) {
                        status
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth?.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, ref.path)
                    }
                }
        )
    }.map { it }.let { raw ->
        flow {
            raw.collect { status ->
                if (status != null) emit(status)
            }
        }
    }

    /**
     * Observes active RINGING alerts originating from OTHER devices belonging to the same user.
     */
    fun observeOtherDeviceAlerts(myDeviceId: String): Flow<List<RemoteActiveAlert>> = flow {
        val uid = auth?.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emitAll(emptyFlow())
            return@flow
        }
        val col = alertsCollection(uid)
        val staleCutoffMs = System.currentTimeMillis() - 6 * 60_000L
        emitAll(
            col.snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        val status = RemoteAlertStatus.fromName(doc.getString("status"))
                        val devId = doc.getString("deviceId").orEmpty()
                        val startedAtMs = (doc.get("startedAtMs") as? Number)?.toLong() ?: 0L
                        if (status != RemoteAlertStatus.RINGING || devId == myDeviceId || startedAtMs < staleCutoffMs) {
                            return@mapNotNull null
                        }
                        RemoteActiveAlert(
                            alertId = doc.id,
                            userId = doc.getString("userId").orEmpty(),
                            deviceId = devId,
                            alertKind = ClockAlertKind.fromName(doc.getString("alertKind")),
                            label = doc.getString("label").orEmpty(),
                            emoji = doc.getString("emoji").orEmpty().ifBlank { "⏰" },
                            status = status,
                            habitIdLocal = (doc.get("habitIdLocal") as? Number)?.toLong() ?: -1L,
                            snoozeMinutes = (doc.get("snoozeMinutes") as? Number)?.toInt() ?: 10,
                            startedAtMs = startedAtMs,
                            updatedByDeviceId = doc.getString("updatedByDeviceId").orEmpty()
                        )
                    }.sortedByDescending { it.startedAtMs }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth?.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, col.path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun sendRemoteCommand(
        alertId: String,
        myDeviceId: String,
        status: RemoteAlertStatus
    ): Result<Unit> {
        val uid = auth?.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = alertsCollection(uid).document(alertId)
        return try {
            ref.update(
                mapOf(
                    "status" to status.name,
                    "updatedByDeviceId" to myDeviceId.take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun clearAlert(alertId: String): Result<Unit> {
        val uid = auth?.currentUser?.uid ?: return Result.success(Unit)
        val ref = alertsCollection(uid).document(alertId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }
}
