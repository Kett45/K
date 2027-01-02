package com.example.cloud

import com.example.data.AdatyDatabase
import com.example.data.ClockAlarmEntity
import com.example.data.DayEntryEntity
import com.example.data.DocumentEntity
import com.example.data.GoalEntity
import com.example.data.HabitEntity
import com.example.data.MediaCloudStatus
import com.example.data.ReminderEntity
import com.example.data.SlotEntity
import com.example.data.SyncEntityType
import com.example.data.SyncMetadataEntity
import com.example.data.SyncMetadataHelper
import com.example.data.TimerPresetEntity
import java.util.Locale

data class DeduplicationReport(
    val slotsMerged: Int = 0,
    val habitsMerged: Int = 0,
    val remindersMerged: Int = 0,
    val goalsMerged: Int = 0,
    val clockAlarmsMerged: Int = 0,
    val presetsMerged: Int = 0,
    val documentsMerged: Int = 0,
    val orphansCleaned: Int = 0
) {
    val totalMerged: Int
        get() = slotsMerged + habitsMerged + remindersMerged + goalsMerged + clockAlarmsMerged + presetsMerged + documentsMerged + orphansCleaned
}

/**
 * Pure semantic deduplication and natural-key matching engine that prevents cross-device
 * record doubling and safely merges existing duplicate rows without losing completion history.
 */
object CloudDeduplicator {

    private fun norm(raw: String?): String =
        raw.orEmpty().trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

    fun slotSignature(slot: SlotEntity): String {
        val dk = slot.defaultKey?.trim()?.lowercase(Locale.ROOT)
        return if (!dk.isNullOrBlank()) "default:$dk"
        else "custom:${norm(slot.name)}|${slot.timeMinutes}"
    }

    fun deterministicSlotSyncId(slot: SlotEntity): String? {
        return when (slot.defaultKey?.trim()?.lowercase(Locale.ROOT)) {
            "start" -> "slot_default_start"
            "midday" -> "slot_default_midday"
            "end" -> "slot_default_end"
            else -> null
        }
    }

    fun habitSignature(h: HabitEntity): String = buildString {
        append(norm(h.name)).append('|')
        append(h.type).append('|')
        append(h.scope).append('|')
        append(h.allDay).append('|')
        append(h.startMinutes ?: -1).append('|')
        append(h.endMinutes ?: -1).append('|')
        append(h.startDate).append('|')
        append(h.endDate.orEmpty()).append('|')
        append(h.repeatType.orEmpty()).append('|')
        append(h.repeatInterval).append('|')
        append(h.repeatDaysMask).append('|')
        append(h.repeatMonthlyMode).append('|')
        append(h.repeatEndType).append('|')
        append(h.repeatEndCount ?: -1)
    }

    fun goalSignature(g: GoalEntity): String {
        val base = "${g.scope}|${g.periodKey}|${norm(g.text)}|${g.parentGoalId ?: -1L}"
        return if (!g.linkedGroupId.isNullOrBlank()) "$base|lg:${g.linkedGroupId}" else base
    }

    fun reminderSignature(r: ReminderEntity): String =
        "${r.habitId}|${r.timeMinutes}|${r.daysOfWeekMask}"

    fun clockAlarmSignature(a: ClockAlarmEntity): String =
        "${a.timeMinutes}|${a.daysOfWeekMask}|${norm(a.label)}|${a.linkedHabitId ?: -1L}"

    fun timerPresetSignature(p: TimerPresetEntity): String =
        "${norm(p.label)}|${p.durationSeconds}"

    fun documentSignature(d: DocumentEntity): String =
        "${norm(d.title)}|${norm(d.category)}|${d.content.trim()}|${d.repeatType}|${d.startDate.orEmpty()}|${d.endDate.orEmpty()}"

    /**
     * Merges two DayEntryEntity rows for the same (date, habitId) without losing progress:
     * - Completed state (`done`) always wins.
     * - Numeric value keeps the higher non-null reading.
     * - `missed` is cleared whenever either entry is done; otherwise newest wins.
     */
    fun mergeDayEntries(winner: DayEntryEntity?, loser: DayEntryEntity, targetHabitId: Long): DayEntryEntity {
        if (winner == null) return loser.copy(habitId = targetHabitId)
        val mergedDone = winner.done || loser.done
        val mergedValue = when {
            winner.numberValue != null && loser.numberValue != null -> maxOf(winner.numberValue, loser.numberValue)
            else -> winner.numberValue ?: loser.numberValue
        }
        val newestUpdatedAt = maxOf(winner.updatedAt, loser.updatedAt)
        val mergedMissed = if (mergedDone) {
            false
        } else if (loser.updatedAt > winner.updatedAt) {
            loser.missed
        } else {
            winner.missed
        }
        return winner.copy(
            habitId = targetHabitId,
            done = mergedDone,
            numberValue = mergedValue,
            missed = mergedMissed,
            updatedAt = newestUpdatedAt
        )
    }

    /**
     * Selects the canonical winner from a duplicate group while preferring records
     * that are already cloud-synced, active/enabled, done, older, or lower local ID.
     */
    fun <T> pickWinnerIndex(
        items: List<T>,
        isSynced: (T) -> Boolean,
        priorityFlag: (T) -> Boolean = { false },
        createdAt: (T) -> Long = { 0L },
        localId: (T) -> Long
    ): Int {
        var bestIdx = 0
        for (i in 1 until items.size) {
            val best = items[bestIdx]
            val cur = items[i]
            val curScore = (if (isSynced(cur)) 4 else 0) + (if (priorityFlag(cur)) 2 else 0)
            val bestScore = (if (isSynced(best)) 4 else 0) + (if (priorityFlag(best)) 2 else 0)
            val beats = when {
                curScore != bestScore -> curScore > bestScore
                createdAt(cur) != createdAt(best) -> createdAt(cur) < createdAt(best)
                else -> localId(cur) < localId(best)
            }
            if (beats) bestIdx = i
        }
        return bestIdx
    }

    /**
     * Scans Room for duplicate slots, habits, reminders, goals, clock alarms, and presets.
     * Safely merges all foreign keys and completion records onto canonical winners, and marks
     * already-synced losing records as deleted tombstones so Firestore & peer devices converge cleanly.
     */
    suspend fun deduplicateLocalDatabase(room: AdatyDatabase): DeduplicationReport {
        val now = System.currentTimeMillis()
        val metaDao = room.syncMetadataDao()

        suspend fun tombstoneOrDropMeta(entityType: String, localKey: String) {
            SyncMetadataHelper.markDeletedForSync(metaDao, entityType, localKey, now)
        }

        val allMetaByKey = metaDao.getAll().associateBy { "${it.entityType}:${it.localKey}" }
        fun isSynced(type: String, localKey: String): Boolean =
            allMetaByKey["$type:$localKey"]?.cloudStatus == MediaCloudStatus.SYNCED.name

        // 1. Deduplicate Slots
        var slotsMerged = 0
        val slots = room.slotDao().getAll()
        val slotGroups = slots.groupBy { slotSignature(it) }.values.filter { it.size > 1 }
        for (group in slotGroups) {
            val winnerIdx = pickWinnerIndex(
                items = group,
                isSynced = { isSynced(SyncEntityType.SLOT, it.id.toString()) },
                localId = { it.id }
            )
            val winner = group[winnerIdx]
            for (loser in group) {
                if (loser.id == winner.id) continue
                room.habitDao().moveHabitsToSlot(loser.id, winner.id)
                tombstoneOrDropMeta(SyncEntityType.SLOT, loser.id.toString())
                room.slotDao().delete(loser)
                slotsMerged++
            }
        }

        // 2. Deduplicate Habits (preserving ALL DayEntries, Freezes, Reminders, and ClockAlarms!)
        var habitsMerged = 0
        val habits = room.habitDao().getAll()
        val habitGroups = habits.groupBy { habitSignature(it) }.values.filter { it.size > 1 }
        if (habitGroups.isNotEmpty()) {
            val allEntries = room.dayEntryDao().getAll().groupBy { it.habitId }
            val allFreezes = room.streakFreezeDao().getAll().groupBy { it.habitId }
            val allReminders = room.reminderDao().getAll().groupBy { it.habitId }
            val allClockAlarms = room.clockAlarmDao().getAll()

            for (group in habitGroups) {
                val winnerIdx = pickWinnerIndex(
                    items = group,
                    isSynced = { isSynced(SyncEntityType.HABIT, it.id.toString()) },
                    priorityFlag = { it.active },
                    createdAt = { it.createdAt },
                    localId = { it.id }
                )
                var winner = group[winnerIdx]
                val mergedExclusions = group
                    .flatMap { it.excludedDatesCsv.split(",") }
                    .mapNotNull { it.trim().takeIf(String::isNotEmpty) }
                    .toSortedSet()
                    .joinToString(",")
                if (mergedExclusions != winner.excludedDatesCsv) {
                    winner = winner.copy(excludedDatesCsv = mergedExclusions)
                    room.habitDao().update(winner)
                }

                val winnerEntriesByDate = allEntries[winner.id].orEmpty()
                    .associateBy { it.date }
                    .toMutableMap()
                val winnerFreezeDates = allFreezes[winner.id].orEmpty()
                    .map { it.date }
                    .toMutableSet()

                for (loser in group) {
                    if (loser.id == winner.id) continue

                    // Merge day entries
                    for (entry in allEntries[loser.id].orEmpty()) {
                        val existing = winnerEntriesByDate[entry.date]
                        val merged = mergeDayEntries(existing, entry, winner.id)
                        room.dayEntryDao().upsert(merged)
                        winnerEntriesByDate[entry.date] = merged
                        tombstoneOrDropMeta(SyncEntityType.DAY_ENTRY, "${entry.date}_${loser.id}")
                        metaDao.getByLocal(SyncEntityType.DAY_ENTRY, "${merged.date}_${winner.id}")?.let { wm ->
                            metaDao.upsert(wm.copy(updatedAtMs = maxOf(wm.updatedAtMs + 1L, merged.updatedAt), remoteSha256 = null))
                        }
                    }

                    // Merge streak freezes
                    for (freeze in allFreezes[loser.id].orEmpty()) {
                        if (winnerFreezeDates.add(freeze.date)) {
                            room.streakFreezeDao().upsert(freeze.copy(habitId = winner.id))
                        }
                        tombstoneOrDropMeta(SyncEntityType.STREAK_FREEZE, "${freeze.date}_${loser.id}")
                    }

                    // Move reminders onto winner habit
                    for (rem in allReminders[loser.id].orEmpty()) {
                        room.reminderDao().upsert(rem.copy(habitId = winner.id))
                        metaDao.getByLocal(SyncEntityType.REMINDER, rem.id.toString())?.let { rm ->
                            metaDao.upsert(rm.copy(updatedAtMs = maxOf(rm.updatedAtMs + 1L, now), remoteSha256 = null))
                        }
                    }

                    // Relink clock alarms pointing to loser habit
                    for (alarm in allClockAlarms) {
                        if (alarm.linkedHabitId == loser.id) {
                            room.clockAlarmDao().update(alarm.copy(linkedHabitId = winner.id))
                            metaDao.getByLocal(SyncEntityType.CLOCK_ALARM, alarm.id.toString())?.let { am ->
                                metaDao.upsert(am.copy(updatedAtMs = maxOf(am.updatedAtMs + 1L, now), remoteSha256 = null))
                            }
                        }
                    }

                    tombstoneOrDropMeta(SyncEntityType.HABIT, loser.id.toString())
                    room.habitDao().delete(loser)
                    habitsMerged++
                }
            }
        }

        // 3. Deduplicate Reminders (including ones just moved onto the same winner habit)
        var remindersMerged = 0
        val reminders = room.reminderDao().getAll()
        val remGroups = reminders.groupBy { reminderSignature(it) }.values.filter { it.size > 1 }
        for (group in remGroups) {
            val winnerIdx = pickWinnerIndex(
                items = group,
                isSynced = { isSynced(SyncEntityType.REMINDER, it.id.toString()) },
                priorityFlag = { it.enabled },
                localId = { it.id }
            )
            val winner = group[winnerIdx]
            for (loser in group) {
                if (loser.id == winner.id) continue
                tombstoneOrDropMeta(SyncEntityType.REMINDER, loser.id.toString())
                room.reminderDao().delete(loser)
                remindersMerged++
            }
        }

        // 4. Deduplicate Goals (reparenting child goals safely)
        var goalsMerged = 0
        val goals = room.goalDao().getAll()
        val goalGroups = goals.groupBy { goalSignature(it) }.values.filter { it.size > 1 }
        if (goalGroups.isNotEmpty()) {
            var currentGoals = goals.toMutableList()
            for (group in goalGroups) {
                val winnerIdx = pickWinnerIndex(
                    items = group,
                    isSynced = { isSynced(SyncEntityType.GOAL, it.id.toString()) },
                    priorityFlag = { it.done },
                    createdAt = { it.createdAt },
                    localId = { it.id }
                )
                val winner = group[winnerIdx]
                for (loser in group) {
                    if (loser.id == winner.id) continue
                    // Reparent children pointing to loser -> winner
                    val children = currentGoals.filter { it.parentGoalId == loser.id }
                    for (child in children) {
                        val updated = child.copy(parentGoalId = winner.id)
                        room.goalDao().update(updated)
                        val idx = currentGoals.indexOfFirst { it.id == child.id }
                        if (idx >= 0) currentGoals[idx] = updated
                    }
                    tombstoneOrDropMeta(SyncEntityType.GOAL, loser.id.toString())
                    room.goalDao().delete(loser)
                    currentGoals.removeAll { it.id == loser.id }
                    goalsMerged++
                }
            }
        }

        // 5. Deduplicate Clock Alarms
        var clockAlarmsMerged = 0
        val alarms = room.clockAlarmDao().getAll()
        val alarmGroups = alarms.groupBy { clockAlarmSignature(it) }.values.filter { it.size > 1 }
        for (group in alarmGroups) {
            val winnerIdx = pickWinnerIndex(
                items = group,
                isSynced = { isSynced(SyncEntityType.CLOCK_ALARM, it.id.toString()) },
                priorityFlag = { it.enabled },
                createdAt = { it.createdAt },
                localId = { it.id }
            )
            val winner = group[winnerIdx]
            for (loser in group) {
                if (loser.id == winner.id) continue
                tombstoneOrDropMeta(SyncEntityType.CLOCK_ALARM, loser.id.toString())
                room.clockAlarmDao().delete(loser)
                clockAlarmsMerged++
            }
        }

        // 6. Deduplicate Timer Presets
        var presetsMerged = 0
        val presets = room.timerPresetDao().getAll()
        val presetGroups = presets.groupBy { timerPresetSignature(it) }.values.filter { it.size > 1 }
        for (group in presetGroups) {
            val winnerIdx = pickWinnerIndex(
                items = group,
                isSynced = { isSynced(SyncEntityType.TIMER_PRESET, it.id.toString()) },
                localId = { it.id }
            )
            val winner = group[winnerIdx]
            for (loser in group) {
                if (loser.id == winner.id) continue
                tombstoneOrDropMeta(SyncEntityType.TIMER_PRESET, loser.id.toString())
                room.timerPresetDao().delete(loser)
                presetsMerged++
            }
        }

        // 7. Deduplicate Documents
        var documentsMerged = 0
        val documents = room.documentDao().getAll()
        val documentGroups = documents.groupBy { documentSignature(it) }.values.filter { it.size > 1 }
        for (group in documentGroups) {
            val winnerIdx = pickWinnerIndex(
                items = group,
                isSynced = { isSynced(SyncEntityType.DOCUMENT, it.id.toString()) },
                priorityFlag = { it.pinned },
                createdAt = { it.createdAt },
                localId = { it.id }
            )
            val winner = group[winnerIdx]
            for (loser in group) {
                if (loser.id == winner.id) continue
                tombstoneOrDropMeta(SyncEntityType.DOCUMENT, loser.id.toString())
                room.documentDao().delete(loser)
                documentsMerged++
            }
        }

        // 8. Sweep orphaned sync_metadata rows whose local Room entity no longer exists
        val orphansCleaned = cleanOrphanedSyncMetadata(room, now)

        return DeduplicationReport(
            slotsMerged = slotsMerged,
            habitsMerged = habitsMerged,
            remindersMerged = remindersMerged,
            goalsMerged = goalsMerged,
            clockAlarmsMerged = clockAlarmsMerged,
            presetsMerged = presetsMerged,
            documentsMerged = documentsMerged,
            orphansCleaned = orphansCleaned
        )
    }

    /**
     * Cleans up dangling structured `sync_metadata` rows whose local Room entity was removed
     * directly (e.g. via SQLite ON DELETE CASCADE or prior app versions without tombstones).
     * Unsynced orphans are deleted immediately; synced orphans are tombstoned so Firestore
     * drops the stale record too.
     */
    suspend fun cleanOrphanedSyncMetadata(
        room: AdatyDatabase,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        val metaDao = room.syncMetadataDao()
        val allMeta = metaDao.getAll()
        if (allMeta.isEmpty()) return 0

        val liveKeysByType: Map<String, Set<String>> = mapOf(
            SyncEntityType.SLOT to room.slotDao().getAll().mapTo(HashSet()) { it.id.toString() },
            SyncEntityType.HABIT to room.habitDao().getAll().mapTo(HashSet()) { it.id.toString() },
            SyncEntityType.DAY_ENTRY to room.dayEntryDao().getAll().mapTo(HashSet()) { "${it.date}_${it.habitId}" },
            SyncEntityType.DAY_NOTE to room.dayNoteDao().getAll().mapTo(HashSet()) { it.date },
            SyncEntityType.GOAL to room.goalDao().getAll().mapTo(HashSet()) { it.id.toString() },
            SyncEntityType.REMINDER to room.reminderDao().getAll().mapTo(HashSet()) { it.id.toString() },
            SyncEntityType.CLOCK_ALARM to room.clockAlarmDao().getAll().mapTo(HashSet()) { it.id.toString() },
            SyncEntityType.TIMER to room.timerDao().getAll().mapTo(HashSet()) { it.id.toString() },
            SyncEntityType.TIMER_PRESET to room.timerPresetDao().getAll().mapTo(HashSet()) { it.id.toString() },
            SyncEntityType.WORLD_CITY to room.worldCityDao().getAll().mapTo(HashSet()) { it.cityKey },
            SyncEntityType.STREAK_FREEZE to room.streakFreezeDao().getAll().mapTo(HashSet()) { "${it.date}_${it.habitId}" },
            SyncEntityType.DOCUMENT to room.documentDao().getAll().mapTo(HashSet()) { it.id.toString() },
            SyncEntityType.APP_PRODUCTIVITY to room.productivityDao().getAll().mapTo(HashSet()) { it.packageName }
        )

        var cleaned = 0
        for (meta in allMeta) {
            if (meta.deleted) continue
            val liveKeys = liveKeysByType[meta.entityType] ?: continue
            if (meta.localKey !in liveKeys) {
                SyncMetadataHelper.markDeletedForSync(metaDao, meta.entityType, meta.localKey, nowMs)
                cleaned++
            }
        }
        return cleaned
    }

    /**
     * Finds a matching local Slot ID for an incoming remote slot that has no syncId link yet.
     */
    suspend fun findLocalSlotMatch(room: AdatyDatabase, incoming: SlotEntity): Long? {
        val sig = slotSignature(incoming)
        return room.slotDao().getAll().firstOrNull { slotSignature(it) == sig }?.id
    }

    suspend fun findLocalHabitMatch(room: AdatyDatabase, incoming: HabitEntity): Long? {
        val sig = habitSignature(incoming)
        return room.habitDao().getAll().firstOrNull { habitSignature(it) == sig }?.id
    }

    suspend fun findLocalGoalMatch(room: AdatyDatabase, incoming: GoalEntity): Long? {
        val sig = goalSignature(incoming)
        return room.goalDao().getAll().firstOrNull { goalSignature(it) == sig }?.id
    }

    suspend fun findLocalReminderMatch(room: AdatyDatabase, incoming: ReminderEntity): Long? {
        val sig = reminderSignature(incoming)
        return room.reminderDao().getAll().firstOrNull { reminderSignature(it) == sig }?.id
    }

    suspend fun findLocalClockAlarmMatch(room: AdatyDatabase, incoming: ClockAlarmEntity): Long? {
        val sig = clockAlarmSignature(incoming)
        return room.clockAlarmDao().getAll().firstOrNull { clockAlarmSignature(it) == sig }?.id
    }

    suspend fun findLocalTimerPresetMatch(room: AdatyDatabase, incoming: TimerPresetEntity): Long? {
        val sig = timerPresetSignature(incoming)
        return room.timerPresetDao().getAll().firstOrNull { timerPresetSignature(it) == sig }?.id
    }

    suspend fun findLocalDocumentMatch(room: AdatyDatabase, incoming: DocumentEntity): Long? {
        val sig = documentSignature(incoming)
        return room.documentDao().getAll().firstOrNull { documentSignature(it) == sig }?.id
    }
}
