package com.example.cloud

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Immutable
import com.example.alarm.AlarmScheduler
import com.example.data.AdatyDatabase
import com.example.data.AppSettings
import com.example.data.DayPhotoEntity
import com.example.data.MediaCloudStatus
import com.example.data.SettingsStore
import com.example.data.SyncEntityType
import com.example.data.SyncMetadataEntity
import com.example.data.VoiceNoteEntity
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

    fun triggerFullSync(forceMediaCellular: Boolean = false) {
        val uid = currentUid() ?: return
        if (_uiState.value.isSyncing) return
        activeSyncJob?.cancel()
        activeSyncJob = scope.launch {
            syncMutex.withLock {
                performFullSync(uid, forceMediaCellular)
            }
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

    private suspend fun performFullSync(uid: String, forceMediaCellular: Boolean) {
        _uiState.update { it.copy(isSyncing = true, errorMessage = null) }
        try {
            val settings = settingsStore.settingsFlow.first()

            // 1. Ensure sync metadata exists for all current local structured records
            val metaMap = ensureLocalStructuredMetadata(settings)

            // 2. Push local structured records to Firestore (LWW upsert)
            pushStructuredRecords(uid, settings, metaMap)

            // 3. Pull remote structured records and merge via Last-Write-Wins (dependency order!)
            val pulledCount = pullStructuredRecords(uid, settings)

            // 4. Sync chunked media (voice notes & day photos) if enabled
            if (settings.cloudMediaSyncEnabled) {
                syncMediaFiles(uid, settings.cloudWifiOnlyMedia, forceMediaCellular)
            }

            // 5. Reschedule alarms & timers if remote changes arrived
            if (pulledCount > 0) {
                AlarmScheduler.rescheduleAllEnabled(context)
                val latest = settingsStore.settingsFlow.first()
                AlarmScheduler.scheduleNightlySummary(
                    context,
                    latest.nightlySummaryEnabled,
                    latest.nightlySummaryMinutes
                )
            }

            val now = System.currentTimeMillis()
            settingsStore.setLastSyncedAtMs(now)
            _uiState.update { it.copy(isSyncing = false, lastSyncedAtMs = now, errorMessage = null) }
            Log.i(TAG, "Full sync completed cleanly (pulled=$pulledCount)")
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

    private suspend fun getOrCreateMeta(
        entityType: String,
        localKey: String,
        defaultUpdatedAt: Long = System.currentTimeMillis(),
        preferredSyncId: String? = null
    ): SyncMetadataEntity {
        val existing = room.syncMetadataDao().getByLocal(entityType, localKey)
        if (existing != null) return existing
        val created = SyncMetadataEntity(
            entityType = entityType,
            localKey = localKey,
            syncId = preferredSyncId ?: newSyncId(entityType),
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
            val m = getOrCreateMeta(SyncEntityType.SLOT, s.id.toString(), now)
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
        keyToSyncId: Map<String, String>
    ) {
        val col = syncItemsCollection(uid)
        val existingRemoteUpdatedAt = mutableMapOf<String, Long>()
        val existingSnap = col.get().await()
        existingSnap.documents.forEach { doc ->
            existingRemoteUpdatedAt[doc.id] = (doc.get("updatedAtMs") as? Number)?.toLong() ?: 0L
        }

        suspend fun upsertIfNewer(syncId: String, entityType: String, updatedAtMs: Long, deleted: Boolean, payload: String) {
            if (payload.length > 95_000) return
            val remoteTs = existingRemoteUpdatedAt[syncId]
            if (remoteTs != null && remoteTs >= updatedAtMs) return
            val docRef = col.document(syncId)
            if (remoteTs == null) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "entityType" to entityType,
                        "updatedAtMs" to updatedAtMs.coerceAtLeast(0L),
                        "deleted" to deleted,
                        "payload" to payload,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "updatedAtMs" to updatedAtMs.coerceAtLeast(0L),
                        "deleted" to deleted,
                        "payload" to payload,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

        // Push in dependency order
        room.slotDao().getAll().forEach { s ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.SLOT, s.id.toString()) ?: return@forEach
            upsertIfNewer(m.syncId, SyncEntityType.SLOT, m.updatedAtMs, m.deleted, CloudSyncCodec.encodeSlot(s))
        }
        room.habitDao().getAll().forEach { h ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.HABIT, h.id.toString()) ?: return@forEach
            val slotSyncId = keyToSyncId["${SyncEntityType.SLOT}:${h.slotId}"] ?: return@forEach
            upsertIfNewer(m.syncId, SyncEntityType.HABIT, m.updatedAtMs, m.deleted, CloudSyncCodec.encodeHabit(h, slotSyncId))
        }
        room.dayEntryDao().getAll().forEach { e ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.DAY_ENTRY, "${e.date}_${e.habitId}") ?: return@forEach
            val habitSyncId = keyToSyncId["${SyncEntityType.HABIT}:${e.habitId}"] ?: return@forEach
            upsertIfNewer(m.syncId, SyncEntityType.DAY_ENTRY, maxOf(m.updatedAtMs, e.updatedAt), m.deleted, CloudSyncCodec.encodeDayEntry(e, habitSyncId))
        }
        room.dayNoteDao().getAll().forEach { n ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.DAY_NOTE, n.date) ?: return@forEach
            upsertIfNewer(m.syncId, SyncEntityType.DAY_NOTE, maxOf(m.updatedAtMs, n.updatedAt), m.deleted, CloudSyncCodec.encodeDayNote(n))
        }
        room.goalDao().getAll().forEach { g ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.GOAL, g.id.toString()) ?: return@forEach
            val parentSync = g.parentGoalId?.let { keyToSyncId["${SyncEntityType.GOAL}:$it"] }
            upsertIfNewer(m.syncId, SyncEntityType.GOAL, m.updatedAtMs, m.deleted, CloudSyncCodec.encodeGoal(g, parentSync))
        }
        room.reminderDao().getAll().forEach { r ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.REMINDER, r.id.toString()) ?: return@forEach
            val habitSyncId = keyToSyncId["${SyncEntityType.HABIT}:${r.habitId}"] ?: return@forEach
            upsertIfNewer(m.syncId, SyncEntityType.REMINDER, m.updatedAtMs, m.deleted, CloudSyncCodec.encodeReminder(r, habitSyncId))
        }
        room.clockAlarmDao().getAll().forEach { a ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.CLOCK_ALARM, a.id.toString()) ?: return@forEach
            val linkedSync = a.linkedHabitId?.let { keyToSyncId["${SyncEntityType.HABIT}:$it"] }
            upsertIfNewer(m.syncId, SyncEntityType.CLOCK_ALARM, m.updatedAtMs, m.deleted, CloudSyncCodec.encodeClockAlarm(a, linkedSync))
        }
        room.timerDao().getAll().forEach { t ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.TIMER, t.id.toString()) ?: return@forEach
            upsertIfNewer(m.syncId, SyncEntityType.TIMER, m.updatedAtMs, m.deleted, CloudSyncCodec.encodeTimer(t))
        }
        room.timerPresetDao().getAll().forEach { p ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.TIMER_PRESET, p.id.toString()) ?: return@forEach
            upsertIfNewer(m.syncId, SyncEntityType.TIMER_PRESET, m.updatedAtMs, m.deleted, CloudSyncCodec.encodeTimerPreset(p))
        }
        room.worldCityDao().getAll().forEach { c ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.WORLD_CITY, c.cityKey) ?: return@forEach
            upsertIfNewer(m.syncId, SyncEntityType.WORLD_CITY, m.updatedAtMs, m.deleted, CloudSyncCodec.encodeWorldCity(c))
        }
        room.streakFreezeDao().getAll().forEach { f ->
            val m = room.syncMetadataDao().getByLocal(SyncEntityType.STREAK_FREEZE, "${f.date}_${f.habitId}") ?: return@forEach
            val habitSyncId = keyToSyncId["${SyncEntityType.HABIT}:${f.habitId}"] ?: return@forEach
            upsertIfNewer(m.syncId, SyncEntityType.STREAK_FREEZE, m.updatedAtMs, m.deleted, CloudSyncCodec.encodeStreakFreeze(f, habitSyncId))
        }
        val settingsMeta = room.syncMetadataDao().getByLocal(SyncEntityType.SETTINGS, "app")
        if (settingsMeta != null) {
            upsertIfNewer(SETTINGS_SYNC_ID, SyncEntityType.SETTINGS, settingsMeta.updatedAtMs, false, CloudSyncCodec.encodeSettings(settings))
        }
    }

    private suspend fun pullStructuredRecords(uid: String, currentSettings: AppSettings): Int {
        val snap = syncItemsCollection(uid).get().await()
        if (snap.isEmpty) return 0
        val docs = snap.documents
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
                val remoteTs = (doc.get("updatedAtMs") as? Number)?.toLong() ?: 0L
                val deleted = doc.getBoolean("deleted") == true
                val payload = doc.getString("payload") ?: continue
                val localMeta = room.syncMetadataDao().getBySyncId(syncId)
                if (localMeta != null && localMeta.updatedAtMs >= remoteTs) continue

                val localKey = applyRemoteRecord(type, payload, localMeta?.localKey, deleted, currentSettings)
                if (localKey != null) {
                    room.syncMetadataDao().upsert(
                        SyncMetadataEntity(
                            entityType = type,
                            localKey = localKey,
                            syncId = syncId,
                            updatedAtMs = remoteTs,
                            deleted = deleted
                        )
                    )
                    applied++
                }
            }
        }
        return applied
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
                val entity = CloudSyncCodec.decodeSlot(payload, existingId)
                val id = if (existingId > 0L) {
                    room.slotDao().update(entity); existingId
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
                val entity = CloudSyncCodec.decodeHabit(payload, slotId, existingId)
                val id = if (existingId > 0L) {
                    room.habitDao().update(entity); existingId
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
                    room.dayEntryDao().upsert(CloudSyncCodec.decodeDayEntry(payload, habitId))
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
                val entity = CloudSyncCodec.decodeGoal(payload, parentId, existingId)
                val id = if (existingId > 0L) {
                    room.goalDao().update(entity); existingId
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
                val entity = CloudSyncCodec.decodeReminder(payload, habitId, existingId)
                room.reminderDao().upsert(entity).toString()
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
                val entity = CloudSyncCodec.decodeClockAlarm(payload, linkedHabitId, existingId)
                room.clockAlarmDao().upsert(entity).toString()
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
                val entity = CloudSyncCodec.decodeTimerPreset(payload, existingId)
                val id = if (existingId > 0L) {
                    room.timerPresetDao().update(entity); existingId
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

    private suspend fun syncMediaFiles(uid: String, wifiOnly: Boolean, forceCellular: Boolean) {
        val effectiveWifiOnly = wifiOnly && !forceCellular
        val remoteSnap = mediaFilesCollection(uid).get().await()
        val remoteDocsById = remoteSnap.documents.associateBy { it.id }

        // 1. Push local voice notes that aren't synced yet
        val localVoiceNotes = room.voiceNoteDao().getAll()
        for (vn in localVoiceNotes) {
            val meta = getOrCreateMeta(SyncEntityType.VOICE_NOTE, vn.id.toString(), vn.createdAt)
            if (meta.deleted) continue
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

        // 2. Push local day photos that aren't synced yet
        val localPhotos = room.dayPhotoDao().getAll()
        for (photo in localPhotos) {
            val meta = getOrCreateMeta(SyncEntityType.DAY_PHOTO, photo.id.toString(), photo.createdAt)
            if (meta.deleted) continue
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

            if (localFileExists && localMeta != null) {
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
    }
}
