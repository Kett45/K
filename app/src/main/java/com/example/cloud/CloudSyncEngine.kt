package com.example.cloud

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Immutable
import com.example.alarm.AlarmScheduler
import com.example.data.AdatyDatabase
import com.example.data.AppSettings
import com.example.data.MediaCloudStatus
import com.example.data.SettingsStore
import com.example.data.SyncEntityType
import com.example.data.SyncMetadataEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.io.File
import java.util.UUID

@Immutable
data class CloudSyncUiState(
    val isSyncing: Boolean = false,
    val lastSyncedAtMs: Long = 0L,
    val errorMessage: String? = null,
    val pendingMediaCount: Int = 0
)

/**
 * Full bidirectional cloud sync engine for all Adaty data (structured records +
 * chunked 512 KiB Blob audio/photo files) using the named Firestore database.
 *
 * Strictly optional: when the user is signed out, all sync operations no-op cleanly
 * and the app continues running 100% locally.
 */
class CloudSyncEngine(
    private val context: Context,
    private val room: AdatyDatabase,
    private val settingsStore: SettingsStore
) {
    companion object {
        private const val TAG = "CloudSyncEngine"
        private const val SETTINGS_SYNC_ID = "settings_app_v1"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val db: FirebaseFirestore by lazy { AdatyFirestore.getDb(context) }
    val mediaManager: ChunkedMediaSyncManager by lazy { ChunkedMediaSyncManager(context, db, room) }
    val remoteAlarmController: RemoteAlarmController by lazy { RemoteAlarmController(context, db) }

    private val _uiState = MutableStateFlow(CloudSyncUiState())
    val uiState: StateFlow<CloudSyncUiState> = _uiState.asStateFlow()

    private var activeSyncJob: Job? = null

    init {
        scope.launch {
            settingsStore.settingsFlow.collect { s ->
                _uiState.update { it.copy(lastSyncedAtMs = s.lastSyncedAtMs) }
            }
        }
        scope.launch {
            room.syncMetadataDao().observePendingCount().collect { count ->
                _uiState.update { it.copy(pendingMediaCount = count) }
            }
        }
    }

    private fun currentUid(): String? = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()

    private fun syncItemsCollection(uid: String) =
        db.collection(AdatyFirestore.COLLECTION_USERS)
            .document(uid)
            .collection(AdatyFirestore.COLLECTION_SYNC_ITEMS)

    private fun mediaFilesCollection(uid: String) =
        db.collection(AdatyFirestore.COLLECTION_USERS)
            .document(uid)
            .collection(AdatyFirestore.COLLECTION_MEDIA_FILES)

    private fun newSyncId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(20)}"

    fun stopSync() {
        activeSyncJob?.cancel()
        activeSyncJob = null
        _uiState.update { it.copy(isSyncing = false) }
    }

    /**
     * Launches an automatic startup/background sync only if the cooldown window has elapsed,
     * keeping daily Firestore read quotas well inside the free tier.
     */
    fun triggerAutoSync(forceMediaCellular: Boolean = false) {
        val uid = currentUid() ?: return
        if (_uiState.value.isSyncing) return
        scope.launch {
            val last = settingsStore.settingsFlow.first().lastSyncedAtMs
            if (!CloudSyncPolicy.shouldRunAutoSync(last, System.currentTimeMillis())) return@launch
            triggerFullSync(forceMediaCellular = forceMediaCellular)
        }
    }

    fun triggerFullSync(forceMediaCellular: Boolean = false) {
        val uid = currentUid() ?: return
        if (_uiState.value.isSyncing) return
        activeSyncJob?.cancel()
        activeSyncJob = scope.launch {
            syncMutex.withLock {
                performFullSync(uid, forceMediaCellular, forceFullResync = false)
            }
        }
    }

    /**
     * Resets incremental pull watermarks and performs a full reconciliation pass.
     * Used on account switch and when the user explicitly taps Full Resync.
     */
    fun resetAndTriggerFullResync(forceMediaCellular: Boolean = false) {
        val uid = currentUid() ?: return
        activeSyncJob?.cancel()
        activeSyncJob = scope.launch {
            settingsStore.resetCloudSyncWatermarks()
            syncMutex.withLock {
                performFullSync(uid, forceMediaCellular, forceFullResync = true)
            }
        }
    }

    /**
     * Publishes a local alarm Dismiss/Snooze/Done command on the application-lived scope
     * so the Firestore write always completes even after AlarmRingingService stops itself.
     */
    fun publishAlarmDecision(
        alertId: String,
        myDeviceId: String,
        status: RemoteAlertStatus,
        alertKind: com.example.data.ClockAlertKind,
        entitySyncId: String,
        habitSyncId: String,
        label: String,
        emoji: String,
        habitIdLocal: Long,
        snoozeMinutes: Int,
        snoozeUsedCount: Int,
        isSnoozeAttempt: Boolean
    ) {
        if (currentUid() == null) return
        scope.launch {
            val enabled = runCatching {
                settingsStore.settingsFlow.first().cloudRemoteAlarmEnabled
            }.getOrDefault(true)
            if (!enabled) return@launch
            remoteAlarmController.publishDecision(
                alertId = alertId,
                myDeviceId = myDeviceId,
                status = status,
                alertKind = alertKind,
                entitySyncId = entitySyncId,
                habitSyncId = habitSyncId,
                label = label,
                emoji = emoji,
                habitIdLocal = habitIdLocal,
                snoozeMinutes = snoozeMinutes,
                snoozeUsedCount = snoozeUsedCount,
                isSnoozeAttempt = isSnoozeAttempt
            )
        }
    }

    /**
     * Manually downloads or retries a specific voice note or photo by its local Room ID.
     */
    fun downloadOrRetryMedia(entityType: String, localId: Long, forceCellular: Boolean = true) {
        val uid = currentUid() ?: return
        scope.launch {
            try {
                val meta = room.syncMetadataDao().getByLocal(entityType, localId.toString()) ?: return@launch
                val snap = mediaFilesCollection(uid).document(meta.syncId).get().await()
                if (snap.exists() && snap.getString("uploadStatus") == "READY" && snap.getBoolean("deleted") != true) {
                    mediaManager.downloadMedia(
                        meta = meta,
                        date = snap.getString("date").orEmpty(),
                        title = snap.getString("title").orEmpty(),
                        durationMs = (snap.get("durationMs") as? Number)?.toLong() ?: 0L,
                        totalChunks = (snap.get("totalChunks") as? Number)?.toInt() ?: 0,
                        expectedBytes = (snap.get("totalBytes") as? Number)?.toLong() ?: 0L,
                        expectedSha256 = snap.getString("sha256").orEmpty(),
                        fileName = snap.getString("fileName").orEmpty(),
                        mimeType = snap.getString("mimeType").orEmpty(),
                        forceCellular = forceCellular,
                        wifiOnly = !forceCellular
                    )
                } else {
                    // Retry upload if local file exists
                    val settings = settingsStore.settingsFlow.first()
                    if (entityType == SyncEntityType.VOICE_NOTE) {
                        val vn = room.voiceNoteDao().getAll().firstOrNull { it.id == localId } ?: return@launch
                        val f = File(vn.filePath)
                        if (f.exists()) {
                            mediaManager.uploadMedia(
                                meta = meta,
                                file = f,
                                date = vn.date,
                                title = vn.title,
                                durationMs = vn.durationMs,
                                mimeType = "audio/mp4",
                                wifiOnly = !forceCellular && settings.cloudWifiOnlyMedia
                            )
                        }
                    } else {
                        val photo = room.dayPhotoDao().getAll().firstOrNull { it.id == localId } ?: return@launch
                        val f = File(photo.filePath)
                        if (f.exists()) {
                            mediaManager.uploadMedia(
                                meta = meta,
                                file = f,
                                date = photo.date,
                                title = photo.title,
                                durationMs = 0L,
                                mimeType = "image/jpeg",
                                wifiOnly = !forceCellular && settings.cloudWifiOnlyMedia
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, "users/$uid/mediaFiles")
            }
        }
    }

    /**
     * Soft-deletes a local media file remotely and cleans up all chunk documents.
     */
    fun notifyLocalMediaDeleted(entityType: String, localId: Long) {
        if (currentUid() == null) return
        scope.launch {
            val meta = room.syncMetadataDao().getByLocal(entityType, localId.toString()) ?: return@launch
            room.syncMetadataDao().upsert(meta.copy(deleted = true, updatedAtMs = System.currentTimeMillis()))
            mediaManager.deleteRemoteMedia(meta.syncId)
        }
    }

    /**
     * Pushes a voice note rename to Firestore immediately when signed in.
     */
    fun notifyVoiceNoteRenamed(localId: Long, newTitle: String) {
        if (currentUid() == null) return
        scope.launch {
            val meta = room.syncMetadataDao().getByLocal(SyncEntityType.VOICE_NOTE, localId.toString()) ?: return@launch
            room.syncMetadataDao().upsert(meta.copy(updatedAtMs = System.currentTimeMillis()))
            mediaManager.updateRemoteMediaTitle(meta.syncId, newTitle)
        }
    }

    private suspend fun performFullSync(
        uid: String,
        forceMediaCellular: Boolean,
        forceFullResync: Boolean
    ) {
        _uiState.update { it.copy(isSyncing = true, errorMessage = null) }
        try {
            val settings = settingsStore.settingsFlow.first()
            val prevItemsWatermark = if (forceFullResync) 0L else settingsStore.syncItemsPullWatermarkFlow.first()
            val prevMediaWatermark = if (forceFullResync) 0L else settingsStore.mediaPullWatermarkFlow.first()

            // 1. Pull remote structured deltas FIRST using a single-field watermark query (zero composite index!)
            val pullResult = pullStructuredRecords(uid, settings, prevItemsWatermark)

            // 1b. Merge any duplicate slots/habits/reminders/goals/alarms/presets locally (preserving all progress)
            val dedupReport = CloudDeduplicator.deduplicateLocalDatabase(room)
            if (dedupReport.totalMerged > 0) {
                Log.i(TAG, "Auto-merged duplicates after pull: $dedupReport")
            }

            // 2. Ensure sync metadata exists for all local structured records (includes newly pulled items)
            val metaMap = ensureLocalStructuredMetadata(settings)

            // 3. Push ONLY locally dirty records via zero-read content-hash comparison (no remote col.get()!)
            val pushedCount = pushStructuredRecords(
                uid = uid,
                settings = settings,
                keyToSyncId = metaMap,
                remoteUpdatedAtFromPull = pullResult.remoteUpdatedAtById,
                forceFullResync = forceFullResync
            )

            // Advance structured pull watermark only after pull + push succeed
            val nextItemsWatermark = CloudSyncPolicy.nextPullWatermarkMs(
                previousWatermarkMs = prevItemsWatermark,
                maxSeenRemoteUpdatedAtMs = maxOf(pullResult.maxUpdatedAtMs, if (pushedCount > 0) System.currentTimeMillis() else 0L)
            )
            if (nextItemsWatermark > prevItemsWatermark) {
                settingsStore.setSyncItemsPullWatermarkMs(nextItemsWatermark)
            }

            // 4. Sync chunked media incrementally if enabled
            if (settings.cloudMediaSyncEnabled) {
                val nextMediaWatermark = syncMediaFiles(
                    uid = uid,
                    wifiOnly = settings.cloudWifiOnlyMedia,
                    forceCellular = forceMediaCellular,
                    lastMediaPullWatermarkMs = prevMediaWatermark,
                    forceFullResync = forceFullResync
                )
                if (nextMediaWatermark > prevMediaWatermark) {
                    settingsStore.setMediaPullWatermarkMs(nextMediaWatermark)
                }
            }

            // 5. Reschedule alarms & timers and refresh widgets if remote changes or dedup occurred
            if (pullResult.appliedCount > 0 || dedupReport.totalMerged > 0) {
                AlarmScheduler.rescheduleAllEnabled(context)
                val latest = settingsStore.settingsFlow.first()
                AlarmScheduler.scheduleNightlySummary(
                    context,
                    latest.nightlySummaryEnabled,
                    latest.nightlySummaryMinutes
                )
                com.example.widget.WidgetUpdater.refreshAll(context)
            }

            val now = System.currentTimeMillis()
            settingsStore.setLastSyncedAtMs(now)
            _uiState.update { it.copy(isSyncing = false, lastSyncedAtMs = now, errorMessage = null) }
            Log.i(TAG, "Delta sync completed (pulled=${pullResult.appliedCount}, pushed=$pushedCount, full=$forceFullResync)")
        } catch (e: CancellationException) {
            _uiState.update { it.copy(isSyncing = false) }
            throw e
        } catch (e: Exception) {
            val fsErr: Throwable = generateSequence<Throwable>(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull() ?: e
            handleFirestoreError(fsErr, OperationType.WRITE, "users/$uid/syncItems")
            _uiState.update {
                it.copy(
                    isSyncing = false,
                    errorMessage = fsErr.localizedMessage ?: "Sync failed"
                )
            }
        }
    }

    private data class PullStructuredResult(
        val appliedCount: Int,
        val maxUpdatedAtMs: Long,
        val remoteUpdatedAtById: Map<String, Long>
    )

    private suspend fun getOrCreateMeta(
        entityType: String,
        localKey: String,
        defaultUpdatedAt: Long = System.currentTimeMillis(),
        preferredSyncId: String? = null
    ): SyncMetadataEntity {
        val existing = room.syncMetadataDao().getByLocal(entityType, localKey)
        if (existing != null) return existing
        val resolvedId = if (preferredSyncId != null && room.syncMetadataDao().getBySyncId(preferredSyncId) == null) {
            preferredSyncId
        } else {
            newSyncId(entityType)
        }
        val created = SyncMetadataEntity(
            entityType = entityType,
            localKey = localKey,
            syncId = resolvedId,
            updatedAtMs = defaultUpdatedAt.coerceAtLeast(1L),
            deleted = false
        )
        room.syncMetadataDao().upsert(created)
        return created
    }

    private suspend fun ensureLocalStructuredMetadata(settings: AppSettings): Map<String, String> {
        val now = System.currentTimeMillis()
        val keyToSyncId = mutableMapOf<String, String>()

        fun putKey(type: String, localKey: String, syncId: String) {
            keyToSyncId["$type:$localKey"] = syncId
        }

        room.slotDao().getAll().forEach { s ->
            val preferred = CloudDeduplicator.deterministicSlotSyncId(s)
            val m = getOrCreateMeta(SyncEntityType.SLOT, s.id.toString(), now, preferredSyncId = preferred)
            putKey(SyncEntityType.SLOT, s.id.toString(), m.syncId)
        }
        room.habitDao().getAll().forEach { h ->
            val m = getOrCreateMeta(SyncEntityType.HABIT, h.id.toString(), h.createdAt)
            putKey(SyncEntityType.HABIT, h.id.toString(), m.syncId)
        }
        room.dayEntryDao().getAll().forEach { e ->
            val key = "${e.date}_${e.habitId}"
            val m = getOrCreateMeta(SyncEntityType.DAY_ENTRY, key, e.updatedAt)
            putKey(SyncEntityType.DAY_ENTRY, key, m.syncId)
        }
        room.dayNoteDao().getAll().forEach { n ->
            val m = getOrCreateMeta(SyncEntityType.DAY_NOTE, n.date, n.updatedAt)
            putKey(SyncEntityType.DAY_NOTE, n.date, m.syncId)
        }
        room.goalDao().getAll().forEach { g ->
            val m = getOrCreateMeta(SyncEntityType.GOAL, g.id.toString(), g.createdAt)
            putKey(SyncEntityType.GOAL, g.id.toString(), m.syncId)
        }
        room.reminderDao().getAll().forEach { r ->
            val m = getOrCreateMeta(SyncEntityType.REMINDER, r.id.toString(), now)
            putKey(SyncEntityType.REMINDER, r.id.toString(), m.syncId)
        }
        room.clockAlarmDao().getAll().forEach { a ->
            val m = getOrCreateMeta(SyncEntityType.CLOCK_ALARM, a.id.toString(), a.createdAt)
            putKey(SyncEntityType.CLOCK_ALARM, a.id.toString(), m.syncId)
        }
        room.timerDao().getAll().forEach { t ->
            val m = getOrCreateMeta(SyncEntityType.TIMER, t.id.toString(), t.createdAt)
            putKey(SyncEntityType.TIMER, t.id.toString(), m.syncId)
        }
        room.timerPresetDao().getAll().forEach { p ->
            val m = getOrCreateMeta(SyncEntityType.TIMER_PRESET, p.id.toString(), now)
            putKey(SyncEntityType.TIMER_PRESET, p.id.toString(), m.syncId)
        }
        room.worldCityDao().getAll().forEach { c ->
            val m = getOrCreateMeta(SyncEntityType.WORLD_CITY, c.cityKey, now)
            putKey(SyncEntityType.WORLD_CITY, c.cityKey, m.syncId)
        }
        room.streakFreezeDao().getAll().forEach { f ->
            val key = "${f.date}_${f.habitId}"
            val m = getOrCreateMeta(SyncEntityType.STREAK_FREEZE, key, f.createdAt)
            putKey(SyncEntityType.STREAK_FREEZE, key, m.syncId)
        }
        getOrCreateMeta(SyncEntityType.SETTINGS, "app", settings.lastSyncedAtMs.coerceAtLeast(1L), SETTINGS_SYNC_ID)
        putKey(SyncEntityType.SETTINGS, "app", SETTINGS_SYNC_ID)
        return keyToSyncId
    }

    private suspend fun pushStructuredRecords(
        uid: String,
        settings: AppSettings,
        keyToSyncId: Map<String, String>,
        remoteUpdatedAtFromPull: Map<String, Long>,
        forceFullResync: Boolean
    ): Int {
        val col = syncItemsCollection(uid)
        val now = System.currentTimeMillis()
        var pushed = 0

        suspend fun pushIfDirty(
            meta: SyncMetadataEntity,
            entityType: String,
            sourceUpdatedAtMs: Long,
            payload: String
        ) {
            if (payload.length > 95_000) return
            val payloadHash = RemoteAlarmSyncPolicy.sha256Hex(payload).take(16)
            val isDirty = CloudSyncPolicy.shouldPushStructuredRecord(
                lastSyncedStatus = meta.cloudStatus,
                lastSyncedHash = meta.remoteSha256,
                currentPayloadHash = payloadHash,
                deleted = meta.deleted,
                isForceFullResync = forceFullResync
            )
            if (!isDirty) return

            val candidateUpdatedAt = maxOf(meta.updatedAtMs, sourceUpdatedAtMs, now)
            val remoteTs = remoteUpdatedAtFromPull[meta.syncId]
            if (remoteTs != null && remoteTs >= candidateUpdatedAt && !forceFullResync) return

            val docRef = col.document(meta.syncId)
            val knownRemoteExists = meta.cloudStatus == MediaCloudStatus.SYNCED.name || remoteTs != null
            if (knownRemoteExists) {
                try {
                    docRef.update(
                        mapOf(
                            "updatedAtMs" to candidateUpdatedAt,
                            "deleted" to meta.deleted,
                            "payload" to payload,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (notFound: FirebaseFirestoreException) {
                    if (notFound.code != FirebaseFirestoreException.Code.NOT_FOUND) throw notFound
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "entityType" to entityType,
                            "updatedAtMs" to candidateUpdatedAt,
                            "deleted" to meta.deleted,
                            "payload" to payload,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "entityType" to entityType,
                        "updatedAtMs" to candidateUpdatedAt,
                        "deleted" to meta.deleted,
                        "payload" to payload,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            room.syncMetadataDao().upsert(
                meta.copy(
                    updatedAtMs = candidateUpdatedAt,
                    cloudStatus = MediaCloudStatus.SYNCED.name,
                    remoteSha256 = payloadHash
                )
            )
            pushed++
        }

        // Push in dependency order (zero remote reads!)
        room.slotDao().getAll().forEach { s ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.SLOT, s.id.toString()) ?: return@forEach
            pushIfDirty(m, SyncEntityType.SLOT, m.updatedAtMs, CloudSyncCodec.encodeSlot(s))
        }
        room.habitDao().getAll().forEach { h ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.HABIT, h.id.toString()) ?: return@forEach
            val slotSyncId = keyToSyncId["${SyncEntityType.SLOT}:${h.slotId}"] ?: return@forEach
            pushIfDirty(m, SyncEntityType.HABIT, maxOf(m.updatedAtMs, h.createdAt), CloudSyncCodec.encodeHabit(h, slotSyncId))
        }
        room.dayEntryDao().getAll().forEach { e ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.DAY_ENTRY, "${e.date}_${e.habitId}") ?: return@forEach
            val habitSyncId = keyToSyncId["${SyncEntityType.HABIT}:${e.habitId}"] ?: return@forEach
            pushIfDirty(m, SyncEntityType.DAY_ENTRY, maxOf(m.updatedAtMs, e.updatedAt), CloudSyncCodec.encodeDayEntry(e, habitSyncId))
        }
        room.dayNoteDao().getAll().forEach { n ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.DAY_NOTE, n.date) ?: return@forEach
            pushIfDirty(m, SyncEntityType.DAY_NOTE, maxOf(m.updatedAtMs, n.updatedAt), CloudSyncCodec.encodeDayNote(n))
        }
        room.goalDao().getAll().forEach { g ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.GOAL, g.id.toString()) ?: return@forEach
            val parentSync = g.parentGoalId?.let { keyToSyncId["${SyncEntityType.GOAL}:$it"] }
            pushIfDirty(m, SyncEntityType.GOAL, maxOf(m.updatedAtMs, g.createdAt), CloudSyncCodec.encodeGoal(g, parentSync))
        }
        room.reminderDao().getAll().forEach { r ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.REMINDER, r.id.toString()) ?: return@forEach
            val habitSyncId = keyToSyncId["${SyncEntityType.HABIT}:${r.habitId}"] ?: return@forEach
            pushIfDirty(m, SyncEntityType.REMINDER, m.updatedAtMs, CloudSyncCodec.encodeReminder(r, habitSyncId))
        }
        room.clockAlarmDao().getAll().forEach { a ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.CLOCK_ALARM, a.id.toString()) ?: return@forEach
            val linkedSync = a.linkedHabitId?.let { keyToSyncId["${SyncEntityType.HABIT}:$it"] }
            pushIfDirty(m, SyncEntityType.CLOCK_ALARM, maxOf(m.updatedAtMs, a.createdAt), CloudSyncCodec.encodeClockAlarm(a, linkedSync))
        }
        room.timerDao().getAll().forEach { t ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.TIMER, t.id.toString()) ?: return@forEach
            pushIfDirty(m, SyncEntityType.TIMER, maxOf(m.updatedAtMs, t.createdAt), CloudSyncCodec.encodeTimer(t))
        }
        room.timerPresetDao().getAll().forEach { p ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.TIMER_PRESET, p.id.toString()) ?: return@forEach
            pushIfDirty(m, SyncEntityType.TIMER_PRESET, m.updatedAtMs, CloudSyncCodec.encodeTimerPreset(p))
        }
        room.worldCityDao().getAll().forEach { c ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.WORLD_CITY, c.cityKey) ?: return@forEach
            pushIfDirty(m, SyncEntityType.WORLD_CITY, m.updatedAtMs, CloudSyncCodec.encodeWorldCity(c))
        }
        room.streakFreezeDao().getAll().forEach { f ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.STREAK_FREEZE, "${f.date}_${f.habitId}") ?: return@forEach
            val habitSyncId = keyToSyncId["${SyncEntityType.HABIT}:${f.habitId}"] ?: return@forEach
            pushIfDirty(m, SyncEntityType.STREAK_FREEZE, maxOf(m.updatedAtMs, f.createdAt), CloudSyncCodec.encodeStreakFreeze(f, habitSyncId))
        }
        val settingsMeta = room.syncMetadataDao().getByLocal(SyncEntityType.SETTINGS, "app")
        if (settingsMeta != null) {
            pushIfDirty(settingsMeta, SyncEntityType.SETTINGS, settingsMeta.updatedAtMs, CloudSyncCodec.encodeSettings(settings))
        }

        // Push pending deduplication/deletion tombstones exactly once so peer devices drop duplicates too
        val pendingTombstones = room.syncMetadataDao().getAll().filter { m ->
            m.deleted && m.remoteSha256 != "tombstone_sent" && m.cloudStatus == MediaCloudStatus.SYNCED.name
        }
        for (tomb in pendingTombstones) {
            runCatching {
                val ts = maxOf(tomb.updatedAtMs, now)
                col.document(tomb.syncId).update(
                    mapOf(
                        "updatedAtMs" to ts,
                        "deleted" to true,
                        "payload" to "{}",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                room.syncMetadataDao().upsert(
                    tomb.copy(
                        updatedAtMs = ts,
                        remoteSha256 = "tombstone_sent"
                    )
                )
                pushed++
            }.onFailure { err ->
                if (err is FirebaseFirestoreException && err.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    room.syncMetadataDao().deleteBySyncId(tomb.syncId)
                }
            }
        }
        return pushed
    }

    private suspend fun pullStructuredRecords(
        uid: String,
        currentSettings: AppSettings,
        lastPullWatermarkMs: Long
    ): PullStructuredResult {
        val col = syncItemsCollection(uid)
        val afterMs = CloudSyncPolicy.computeIncrementalQueryAfterMs(lastPullWatermarkMs)
        val snap = if (afterMs != null) {
            col.whereGreaterThan("updatedAtMs", afterMs).get().await()
        } else {
            col.get().await()
        }
        if (snap.isEmpty) {
            return PullStructuredResult(appliedCount = 0, maxUpdatedAtMs = lastPullWatermarkMs, remoteUpdatedAtById = emptyMap())
        }
        val docs = snap.documents
        val remoteUpdatedAtById = HashMap<String, Long>(docs.size)
        var maxRemoteTs = lastPullWatermarkMs
        docs.forEach { d ->
            val ts = (d.get("updatedAtMs") as? Number)?.toLong() ?: 0L
            remoteUpdatedAtById[d.id] = ts
            if (ts > maxRemoteTs) maxRemoteTs = ts
        }

        val order = listOf(
            SyncEntityType.SLOT,
            SyncEntityType.HABIT,
            SyncEntityType.DAY_ENTRY,
            SyncEntityType.DAY_NOTE,
            SyncEntityType.GOAL,
            SyncEntityType.REMINDER,
            SyncEntityType.CLOCK_ALARM,
            SyncEntityType.TIMER,
            SyncEntityType.TIMER_PRESET,
            SyncEntityType.WORLD_CITY,
            SyncEntityType.STREAK_FREEZE,
            SyncEntityType.SETTINGS
        )
        val grouped = docs.groupBy { it.getString("entityType").orEmpty() }
        var applied = 0

        for (type in order) {
            val typeDocs = grouped[type].orEmpty()
            for (doc in typeDocs) {
                val syncId = doc.id
                val remoteTs = remoteUpdatedAtById[syncId] ?: 0L
                val deleted = doc.getBoolean("deleted") == true
                val payload = doc.getString("payload") ?: continue
                val payloadHash = RemoteAlarmSyncPolicy.sha256Hex(payload).take(16)
                val localMeta = room.syncMetadataDao().getBySyncId(syncId)
                if (localMeta != null && localMeta.updatedAtMs >= remoteTs) {
                    // Mark confirmed remote existence so subsequent edits use update() with zero reads
                    if (localMeta.cloudStatus != MediaCloudStatus.SYNCED.name) {
                        room.syncMetadataDao().upsert(localMeta.copy(cloudStatus = MediaCloudStatus.SYNCED.name))
                    }
                    continue
                }

                val localKey = applyRemoteRecord(type, payload, localMeta?.localKey, deleted, currentSettings)
                if (localKey != null) {
                    room.syncMetadataDao().upsert(
                        SyncMetadataEntity(
                            entityType = type,
                            localKey = localKey,
                            syncId = syncId,
                            updatedAtMs = remoteTs,
                            deleted = deleted,
                            cloudStatus = MediaCloudStatus.SYNCED.name,
                            remoteSha256 = payloadHash
                        )
                    )
                    applied++
                }
            }
        }
        return PullStructuredResult(
            appliedCount = applied,
            maxUpdatedAtMs = maxRemoteTs,
            remoteUpdatedAtById = remoteUpdatedAtById
        )
    }

    private suspend fun applyRemoteRecord(
        type: String,
        payload: String,
        existingLocalKey: String?,
        deleted: Boolean,
        currentSettings: AppSettings
    ): String? = runCatching {
        when (type) {
            SyncEntityType.SLOT -> {
                val existingId = existingLocalKey?.toLongOrNull() ?: 0L
                if (deleted) {
                    room.slotDao().getAll().firstOrNull { it.id == existingId }?.let { room.slotDao().delete(it) }
                    return@runCatching existingLocalKey
                }
                val candidate = CloudSyncCodec.decodeSlot(payload, existingId)
                val targetId = if (existingId > 0L) existingId
                    else CloudDeduplicator.findLocalSlotMatch(room, candidate) ?: 0L
                val entity = candidate.copy(id = targetId)
                val id = if (targetId > 0L) {
                    room.slotDao().update(entity); targetId
                } else {
                    room.slotDao().insert(entity)
                }
                id.toString()
            }
            SyncEntityType.HABIT -> {
                val obj = JSONObject(payload)
                val slotSyncId = obj.optString("slotSyncId")
                val slotId = room.syncMetadataDao().getBySyncId(slotSyncId)?.localKey?.toLongOrNull()
                    ?: room.slotDao().getAll().firstOrNull()?.id ?: return@runCatching null
                val existingId = existingLocalKey?.toLongOrNull() ?: 0L
                if (deleted) {
                    room.habitDao().getById(existingId)?.let { room.habitDao().delete(it) }
                    return@runCatching existingLocalKey
                }
                val candidate = CloudSyncCodec.decodeHabit(payload, slotId, existingId)
                val targetId = if (existingId > 0L) existingId
                    else CloudDeduplicator.findLocalHabitMatch(room, candidate) ?: 0L
                val entity = candidate.copy(id = targetId)
                val id = if (targetId > 0L) {
                    room.habitDao().update(entity); targetId
                } else {
                    room.habitDao().insert(entity)
                }
                id.toString()
            }
            SyncEntityType.DAY_ENTRY -> {
                val obj = JSONObject(payload)
                val habitId = room.syncMetadataDao().getBySyncId(obj.optString("habitSyncId"))?.localKey?.toLongOrNull()
                    ?: return@runCatching null
                val date = obj.optString("date")
                if (deleted) {
                    room.dayEntryDao().delete(date, habitId)
                } else {
                    val incoming = CloudSyncCodec.decodeDayEntry(payload, habitId)
                    val existing = room.dayEntryDao().getEntry(date, habitId)
                    val merged = CloudDeduplicator.mergeDayEntries(existing, incoming, habitId)
                    room.dayEntryDao().upsert(merged)
                }
                "${date}_$habitId"
            }
            SyncEntityType.DAY_NOTE -> {
                val entity = CloudSyncCodec.decodeDayNote(payload)
                if (deleted) room.dayNoteDao().deleteByDate(entity.date) else room.dayNoteDao().upsert(entity)
                entity.date
            }
            SyncEntityType.GOAL -> {
                val obj = JSONObject(payload)
                val parentSync = obj.optString("parentGoalSyncId").takeIf { it.isNotBlank() && it != "null" }
                val parentId = parentSync?.let { room.syncMetadataDao().getBySyncId(it)?.localKey?.toLongOrNull() }
                val existingId = existingLocalKey?.toLongOrNull() ?: 0L
                if (deleted) {
                    room.goalDao().getAll().firstOrNull { it.id == existingId }?.let { room.goalDao().delete(it) }
                    return@runCatching existingLocalKey
                }
                val candidate = CloudSyncCodec.decodeGoal(payload, parentId, existingId)
                val targetId = if (existingId > 0L) existingId
                    else CloudDeduplicator.findLocalGoalMatch(room, candidate) ?: 0L
                val entity = candidate.copy(id = targetId)
                val id = if (targetId > 0L) {
                    room.goalDao().update(entity); targetId
                } else {
                    room.goalDao().insert(entity)
                }
                id.toString()
            }
            SyncEntityType.REMINDER -> {
                val obj = JSONObject(payload)
                val habitId = room.syncMetadataDao().getBySyncId(obj.optString("habitSyncId"))?.localKey?.toLongOrNull()
                    ?: return@runCatching null
                val existingId = existingLocalKey?.toLongOrNull() ?: 0L
                if (deleted) {
                    room.reminderDao().getById(existingId)?.let { room.reminderDao().delete(it) }
                    return@runCatching existingLocalKey
                }
                val candidate = CloudSyncCodec.decodeReminder(payload, habitId, existingId)
                val targetId = if (existingId > 0L) existingId
                    else CloudDeduplicator.findLocalReminderMatch(room, candidate) ?: 0L
                room.reminderDao().upsert(candidate.copy(id = targetId)).toString()
            }
            SyncEntityType.CLOCK_ALARM -> {
                val obj = JSONObject(payload)
                val linkedSync = obj.optString("linkedHabitSyncId").takeIf { it.isNotBlank() && it != "null" }
                val linkedHabitId = linkedSync?.let { room.syncMetadataDao().getBySyncId(it)?.localKey?.toLongOrNull() }
                val existingId = existingLocalKey?.toLongOrNull() ?: 0L
                if (deleted) {
                    room.clockAlarmDao().getById(existingId)?.let { room.clockAlarmDao().delete(it) }
                    return@runCatching existingLocalKey
                }
                val candidate = CloudSyncCodec.decodeClockAlarm(payload, linkedHabitId, existingId)
                val targetId = if (existingId > 0L) existingId
                    else CloudDeduplicator.findLocalClockAlarmMatch(room, candidate) ?: 0L
                room.clockAlarmDao().upsert(candidate.copy(id = targetId)).toString()
            }
            SyncEntityType.TIMER -> {
                val existingId = existingLocalKey?.toLongOrNull() ?: 0L
                if (deleted) {
                    room.timerDao().getById(existingId)?.let { room.timerDao().delete(it) }
                    return@runCatching existingLocalKey
                }
                val entity = CloudSyncCodec.decodeTimer(payload, existingId)
                val id = if (existingId > 0L) {
                    room.timerDao().update(entity); existingId
                } else {
                    room.timerDao().insert(entity)
                }
                id.toString()
            }
            SyncEntityType.TIMER_PRESET -> {
                val existingId = existingLocalKey?.toLongOrNull() ?: 0L
                if (deleted) {
                    room.timerPresetDao().getAll().firstOrNull { it.id == existingId }?.let { room.timerPresetDao().delete(it) }
                    return@runCatching existingLocalKey
                }
                val candidate = CloudSyncCodec.decodeTimerPreset(payload, existingId)
                val targetId = if (existingId > 0L) existingId
                    else CloudDeduplicator.findLocalTimerPresetMatch(room, candidate) ?: 0L
                val entity = candidate.copy(id = targetId)
                val id = if (targetId > 0L) {
                    room.timerPresetDao().update(entity); targetId
                } else {
                    room.timerPresetDao().insert(entity)
                }
                id.toString()
            }
            SyncEntityType.WORLD_CITY -> {
                val existingId = existingLocalKey?.toLongOrNull() ?: 0L
                val entity = CloudSyncCodec.decodeWorldCity(payload, existingId)
                if (deleted) {
                    room.worldCityDao().getAll().firstOrNull { it.cityKey == entity.cityKey }?.let { room.worldCityDao().delete(it) }
                } else {
                    room.worldCityDao().insert(entity)
                }
                entity.cityKey
            }
            SyncEntityType.STREAK_FREEZE -> {
                val obj = JSONObject(payload)
                val habitId = room.syncMetadataDao().getBySyncId(obj.optString("habitSyncId"))?.localKey?.toLongOrNull()
                    ?: return@runCatching null
                val date = obj.optString("date")
                if (deleted) {
                    room.streakFreezeDao().delete(date, habitId)
                } else {
                    room.streakFreezeDao().upsert(CloudSyncCodec.decodeStreakFreeze(payload, habitId))
                }
                "${date}_$habitId"
            }
            SyncEntityType.SETTINGS -> {
                val decoded = CloudSyncCodec.decodeSettings(payload, currentSettings)
                settingsStore.restoreAllSettings(decoded)
                "app"
            }
            else -> null
        }
    }.getOrNull()

    private suspend fun syncMediaFiles(
        uid: String,
        wifiOnly: Boolean,
        forceCellular: Boolean,
        lastMediaPullWatermarkMs: Long,
        forceFullResync: Boolean
    ): Long {
        val effectiveWifiOnly = wifiOnly && !forceCellular
        val afterMs = if (forceFullResync) null else CloudSyncPolicy.computeIncrementalQueryAfterMs(lastMediaPullWatermarkMs)
        val col = mediaFilesCollection(uid)
        val remoteSnap = if (afterMs != null) {
            col.whereGreaterThan("updatedAtMs", afterMs).get().await()
        } else {
            col.get().await()
        }
        val remoteDocsById = remoteSnap.documents.associateBy { it.id }
        var maxRemoteTs = lastMediaPullWatermarkMs
        remoteSnap.documents.forEach { d ->
            val ts = (d.get("updatedAtMs") as? Number)?.toLong() ?: 0L
            if (ts > maxRemoteTs) maxRemoteTs = ts
        }

        // 1. Push ONLY local voice notes that aren't already marked SYNCED
        val localVoiceNotes = room.voiceNoteDao().getAll()
        for (vn in localVoiceNotes) {
            val meta = getOrCreateMeta(SyncEntityType.VOICE_NOTE, vn.id.toString(), vn.createdAt)
            if (meta.deleted) continue
            if (!forceFullResync && meta.statusEnum() == MediaCloudStatus.SYNCED) continue
            val remote = remoteDocsById[meta.syncId]
            val remoteStatus = remote?.getString("uploadStatus")
            val f = File(vn.filePath)
            if (remoteStatus != "READY" && f.exists()) {
                mediaManager.uploadMedia(
                    meta = meta,
                    file = f,
                    date = vn.date,
                    title = vn.title,
                    durationMs = vn.durationMs,
                    mimeType = "audio/mp4",
                    wifiOnly = effectiveWifiOnly
                )
            } else if (remoteStatus == "READY" && meta.statusEnum() != MediaCloudStatus.SYNCED && f.exists()) {
                room.syncMetadataDao().upsert(meta.copy(cloudStatus = MediaCloudStatus.SYNCED.name, lastError = null))
            }
        }

        // 2. Push ONLY local day photos that aren't already marked SYNCED
        val localPhotos = room.dayPhotoDao().getAll()
        for (photo in localPhotos) {
            val meta = getOrCreateMeta(SyncEntityType.DAY_PHOTO, photo.id.toString(), photo.createdAt)
            if (meta.deleted) continue
            if (!forceFullResync && meta.statusEnum() == MediaCloudStatus.SYNCED) continue
            val remote = remoteDocsById[meta.syncId]
            val remoteStatus = remote?.getString("uploadStatus")
            val f = File(photo.filePath)
            if (remoteStatus != "READY" && f.exists()) {
                mediaManager.uploadMedia(
                    meta = meta,
                    file = f,
                    date = photo.date,
                    title = photo.title,
                    durationMs = 0L,
                    mimeType = "image/jpeg",
                    wifiOnly = effectiveWifiOnly
                )
            } else if (remoteStatus == "READY" && meta.statusEnum() != MediaCloudStatus.SYNCED && f.exists()) {
                room.syncMetadataDao().upsert(meta.copy(cloudStatus = MediaCloudStatus.SYNCED.name, lastError = null))
            }
        }

        // 3. Pull remote READY media files missing locally
        for (doc in remoteSnap.documents) {
            val syncId = doc.id
            val deleted = doc.getBoolean("deleted") == true
            val mediaType = doc.getString("mediaType") ?: continue
            val uploadStatus = doc.getString("uploadStatus").orEmpty()
            val localMeta = room.syncMetadataDao().getBySyncId(syncId)

            if (deleted) {
                if (localMeta != null) {
                    val localId = localMeta.localKey.toLongOrNull()
                    if (mediaType == SyncEntityType.VOICE_NOTE && localId != null) {
                        room.voiceNoteDao().getAll().firstOrNull { it.id == localId }?.let {
                            File(it.filePath).delete()
                            room.voiceNoteDao().delete(it)
                        }
                    } else if (mediaType == SyncEntityType.DAY_PHOTO && localId != null) {
                        room.dayPhotoDao().getAll().firstOrNull { it.id == localId }?.let {
                            File(it.filePath).delete()
                            room.dayPhotoDao().delete(it)
                        }
                    }
                    room.syncMetadataDao().upsert(localMeta.copy(deleted = true))
                }
                continue
            }

            if (uploadStatus != "READY") continue

            val date = doc.getString("date").orEmpty()
            val title = doc.getString("title").orEmpty()
            val durationMs = (doc.get("durationMs") as? Number)?.toLong() ?: 0L
            val totalChunks = (doc.get("totalChunks") as? Number)?.toInt() ?: 0
            val totalBytes = (doc.get("totalBytes") as? Number)?.toLong() ?: 0L
            val sha256 = doc.getString("sha256").orEmpty()
            val fileName = doc.getString("fileName").orEmpty()
            val mimeType = doc.getString("mimeType").orEmpty()
            val updatedAtMs = (doc.get("updatedAtMs") as? Number)?.toLong() ?: System.currentTimeMillis()

            val localFileExists = localMeta?.localKey?.toLongOrNull()?.let { id ->
                if (mediaType == SyncEntityType.VOICE_NOTE) {
                    room.voiceNoteDao().getAll().firstOrNull { it.id == id }?.let { File(it.filePath).exists() } == true
                } else {
                    room.dayPhotoDao().getAll().firstOrNull { it.id == id }?.let { File(it.filePath).exists() } == true
                }
            } == true

            if (localFileExists) {
                // Keep remote rename synced locally
                val id = localMeta.localKey.toLongOrNull()
                if (mediaType == SyncEntityType.VOICE_NOTE && id != null && updatedAtMs > localMeta.updatedAtMs) {
                    room.voiceNoteDao().getAll().firstOrNull { it.id == id }?.let {
                        room.voiceNoteDao().update(it.copy(title = title))
                    }
                    room.syncMetadataDao().upsert(localMeta.copy(updatedAtMs = updatedAtMs))
                }
                continue
            }

            val metaToUse = localMeta ?: SyncMetadataEntity(
                entityType = mediaType,
                localKey = "pending_$syncId",
                syncId = syncId,
                updatedAtMs = updatedAtMs,
                cloudStatus = MediaCloudStatus.CLOUD_ONLY.name,
                progressTotal = totalChunks,
                remoteSha256 = sha256,
                remoteTotalBytes = totalBytes,
                remoteFileName = fileName,
                remoteMimeType = mimeType
            ).also { room.syncMetadataDao().upsert(it) }

            if (!effectiveWifiOnly || ChunkedMediaSyncManager.isOnUnmeteredOrWifi(context)) {
                mediaManager.downloadMedia(
                    meta = metaToUse,
                    date = date,
                    title = title,
                    durationMs = durationMs,
                    totalChunks = totalChunks,
                    expectedBytes = totalBytes,
                    expectedSha256 = sha256,
                    fileName = fileName,
                    mimeType = mimeType,
                    forceCellular = forceCellular,
                    wifiOnly = effectiveWifiOnly
                )
            }
        }
        return maxRemoteTs
    }
}
