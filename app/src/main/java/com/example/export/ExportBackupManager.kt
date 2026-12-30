package com.example.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.example.alarm.AlarmScheduler
import com.example.data.AdatyDatabase
import com.example.data.AdatyRepository
import com.example.data.AppFontStyle
import com.example.data.AppLanguage
import com.example.data.AppSettings
import com.example.data.ClockAlarmEntity
import com.example.data.ClockFaceStyle
import com.example.data.DayEntryEntity
import com.example.data.DayGoalsPosition
import com.example.data.DayNoteEntity
import com.example.data.DayPhotoEntity
import com.example.data.DisplayScalePreset
import com.example.data.DisplayScaleResolver
import com.example.data.DocumentEntity
import com.example.data.FirstDayMode
import com.example.data.FreezeMode
import com.example.data.GoalEntity
import com.example.data.HabitEntity
import com.example.data.HabitType
import com.example.data.ReminderEntity
import com.example.data.SettingsStore
import com.example.data.SleepSchedule
import com.example.data.SlotEntity
import com.example.data.StreakFreezeEntity
import com.example.data.ThemeMode
import com.example.data.TimerEntity
import com.example.data.TimerPresetEntity
import com.example.data.UiVisibilitySettings
import com.example.data.VoiceNoteEntity
import com.example.data.WorldCityEntity
import com.example.localization.stringsFor
import com.example.ui.components.RichNoteCodec
import com.example.util.DateGridHelper
import com.example.util.DateKey
import com.example.util.MonthKey
import com.example.util.formatNumberClean
import com.example.util.formatTimeMinutes
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt

enum class ExportScope { ALL, MONTH, LAST_30_DAYS }

object ExportBackupManager {

    private const val IO_BUFFER_SIZE = 64 * 1024
    private const val MAX_ZIP_ENTRY_BYTES = 100L * 1024L * 1024L
    private const val MAX_BACKUP_JSON_BYTES = 20L * 1024L * 1024L

    private val ALREADY_COMPRESSED_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "webp", "gif",
        "m4a", "mp3", "aac", "ogg", "opus",
        "mp4", "mov", "webm", "zip"
    )

    internal fun isAlreadyCompressedMedia(entryName: String): Boolean {
        val ext = entryName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return ext in ALREADY_COMPRESSED_EXTENSIONS
    }

    internal fun resolveSafeRestoreFile(targetDir: File, rawEntryName: String): File? {
        val fileName = rawEntryName.substringAfterLast('/').substringAfterLast('\\').trim()
        if (fileName.isBlank() || fileName == "." || fileName == "..") return null
        val dirCanonical = targetDir.canonicalPath
        val dest = File(targetDir, fileName)
        val destCanonical = dest.canonicalPath
        return if (destCanonical.startsWith(dirCanonical + File.separator)) dest else null
    }

    private fun copyStreamWithLimit(
        input: InputStream,
        output: OutputStream,
        buffer: ByteArray,
        maxBytes: Long
    ): Long {
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("Backup entry exceeds safety limit ($maxBytes bytes)")
            }
            output.write(buffer, 0, read)
        }
        return total
    }

    private data class SnapshotData(
        val settings: AppSettings,
        val slots: List<SlotEntity>,
        val habits: List<HabitEntity>,
        val entries: List<DayEntryEntity>,
        val notes: List<DayNoteEntity>,
        val goals: List<GoalEntity>,
        val reminders: List<ReminderEntity>,
        val voiceNotes: List<VoiceNoteEntity>,
        val dayPhotos: List<DayPhotoEntity>,
        val freezes: List<StreakFreezeEntity>,
        val clockAlarms: List<ClockAlarmEntity>,
        val timers: List<TimerEntity>,
        val timerPresets: List<TimerPresetEntity>,
        val worldCities: List<WorldCityEntity>,
        val documents: List<DocumentEntity>
    )

    private suspend fun readSnapshot(db: AdatyDatabase, settingsStore: SettingsStore): SnapshotData {
        return SnapshotData(
            settings = settingsStore.settingsFlow.first(),
            slots = db.slotDao().getAll(),
            habits = db.habitDao().getAll(),
            entries = db.dayEntryDao().getAll(),
            notes = db.dayNoteDao().getAll(),
            goals = db.goalDao().getAll(),
            reminders = db.reminderDao().getAll(),
            voiceNotes = db.voiceNoteDao().getAll(),
            dayPhotos = db.dayPhotoDao().getAll(),
            freezes = db.streakFreezeDao().getAll(),
            clockAlarms = db.clockAlarmDao().getAll(),
            timers = db.timerDao().getAll(),
            timerPresets = db.timerPresetDao().getAll(),
            worldCities = db.worldCityDao().getAll(),
            documents = db.documentDao().getAll()
        )
    }

    private fun resolveScopeRange(
        snap: SnapshotData,
        scope: ExportScope,
        monthKey: MonthKey
    ): Triple<DateKey, DateKey, Boolean> {
        val today = DateKey.today()
        return when (scope) {
            ExportScope.ALL -> {
                val minIso = buildList {
                    addAll(snap.entries.map { it.date })
                    addAll(snap.notes.map { it.date })
                    addAll(snap.dayPhotos.map { it.date })
                    addAll(snap.voiceNotes.map { it.date })
                    addAll(snap.freezes.map { it.date })
                    addAll(snap.habits.map { it.startDate })
                }.filter { it.length == 10 }.minOrNull()
                val maxIso = buildList {
                    addAll(snap.entries.map { it.date })
                    addAll(snap.notes.map { it.date })
                    addAll(snap.dayPhotos.map { it.date })
                    addAll(snap.voiceNotes.map { it.date })
                    addAll(snap.freezes.map { it.date })
                    add(today.toIsoString())
                }.filter { it.length == 10 }.maxOrNull()
                val start = minIso?.let { runCatching { DateKey.parse(it) }.getOrNull() } ?: today
                val end = maxIso?.let { runCatching { DateKey.parse(it) }.getOrNull() } ?: today
                Triple(minOf(start, end), maxOf(start, end), true)
            }
            ExportScope.MONTH -> Triple(monthKey.firstDate(), monthKey.lastDate(), false)
            ExportScope.LAST_30_DAYS -> Triple(today.plusDays(-29), today, false)
        }
    }

    private fun dateMatchesRange(
        dateIso: String,
        startIso: String,
        endIso: String,
        isAllTime: Boolean
    ): Boolean = isAllTime || (dateIso in startIso..endIso)

    private fun goalMatchesRange(
        goal: GoalEntity,
        startDate: DateKey,
        endDate: DateKey,
        isAllTime: Boolean
    ): Boolean {
        if (isAllTime) return true
        val startIso = startDate.toIsoString()
        val endIso = endDate.toIsoString()
        return when (goal.scope) {
            "DAY" -> goal.periodKey in startIso..endIso
            "MONTH" -> goal.periodKey in startDate.toMonthKey()..endDate.toMonthKey()
            "QUARTER" -> goal.periodKey in startDate.toQuarterKey()..endDate.toQuarterKey()
            "YEAR" -> goal.periodKey in startDate.toYearKey()..endDate.toYearKey()
            "WEEK" -> {
                val weekDates = DateGridHelper.datesForWeekKey(goal.periodKey)
                weekDates.any { it in startDate..endDate }
            }
            else -> goal.targetDate?.let { it in startIso..endIso } ?: true
        }
    }

    private fun buildArchiveFileMapForDocMedia(docs: List<DocumentEntity>): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        val usedNames = mutableSetOf<String>()
        for (doc in docs.sortedBy { it.id }) {
            for (rawPath in RichNoteCodec.extractMediaPaths(doc.content)) {
                if (rawPath in map) continue
                val src = File(rawPath)
                if (!src.exists() || !src.isFile) continue
                val baseName = sanitizeFileName(src.nameWithoutExtension).ifBlank { "media" }
                val ext = src.extension.lowercase(Locale.US).ifBlank { "bin" }
                var candidate = "doc_media/${baseName}.$ext"
                var suffix = 2
                while (candidate in usedNames) {
                    candidate = "doc_media/${baseName}_$suffix.$ext"
                    suffix++
                }
                usedNames.add(candidate)
                map[rawPath] = candidate
            }
        }
        return map
    }

    private fun buildArchiveFileMapForPhotos(photos: List<DayPhotoEntity>): Map<Long, String> {
        val map = LinkedHashMap<Long, String>(photos.size)
        val usedNames = mutableSetOf<String>()
        val timeFmt = SimpleDateFormat("HH-mm", Locale.US)
        for (p in photos.sortedWith(compareBy({ it.date }, { it.createdAt }))) {
            val src = File(p.filePath)
            if (!src.exists() || !src.isFile) continue
            val ext = src.extension.lowercase(Locale.US).ifBlank { "jpg" }
            val hhmm = timeFmt.format(Date(p.createdAt))
            val safeTitle = sanitizeFileName(p.title).ifBlank { "foto" }
            var candidate = "photos/${p.date}_${hhmm}_${safeTitle}.$ext"
            var suffix = 2
            while (candidate in usedNames) {
                candidate = "photos/${p.date}_${hhmm}_${safeTitle}_$suffix.$ext"
                suffix++
            }
            usedNames.add(candidate)
            map[p.id] = candidate
        }
        return map
    }

    private fun buildArchiveFileMapForVoices(voices: List<VoiceNoteEntity>): Map<Long, String> {
        val map = LinkedHashMap<Long, String>(voices.size)
        val usedNames = mutableSetOf<String>()
        val timeFmt = SimpleDateFormat("HH-mm", Locale.US)
        for (v in voices.sortedWith(compareBy({ it.date }, { it.createdAt }))) {
            val src = File(v.filePath)
            if (!src.exists() || !src.isFile) continue
            val ext = src.extension.lowercase(Locale.US).ifBlank { "m4a" }
            val hhmm = timeFmt.format(Date(v.createdAt))
            val safeTitle = sanitizeFileName(v.title).ifBlank { "voice" }
            var candidate = "audio/${v.date}_${hhmm}_${safeTitle}.$ext"
            var suffix = 2
            while (candidate in usedNames) {
                candidate = "audio/${v.date}_${hhmm}_${safeTitle}_$suffix.$ext"
                suffix++
            }
            usedNames.add(candidate)
            map[v.id] = candidate
        }
        return map
    }

    private fun formatRangeDisplayLabel(
        startDate: DateKey,
        endDate: DateKey,
        isAllTime: Boolean,
        language: AppLanguage
    ): String {
        val s = formatShortGermanDate(startDate)
        val e = formatShortGermanDate(endDate)
        val range = if (s == e) s else "$s – $e"
        return if (isAllTime) {
            if (language == AppLanguage.AR) "كل الوقت ($range)" else "Alle Zeiten ($range)"
        } else {
            range
        }
    }

    private fun formatShortGermanDate(d: DateKey): String =
        "${d.day.toString().padStart(2, '0')}.${d.month.toString().padStart(2, '0')}.${d.year}"

    /**
     * Builds the raw structured Markdown data report (no embedded AI prompts) for a legacy ExportScope.
     */
    suspend fun buildCopyForAiText(
        db: AdatyDatabase,
        settingsStore: SettingsStore,
        scope: ExportScope,
        monthKey: MonthKey
    ): String = withContext(Dispatchers.IO) {
        val snap = readSnapshot(db, settingsStore)
        val (startDate, endDate, isAllTime) = resolveScopeRange(snap, scope, monthKey)
        buildCopyForAiTextInternal(snap, startDate, endDate, isAllTime)
    }

    /**
     * Builds the raw structured Markdown data report (no embedded AI prompts) for an exact date range.
     */
    suspend fun buildCopyForAiTextForRange(
        db: AdatyDatabase,
        settingsStore: SettingsStore,
        startDate: DateKey,
        endDate: DateKey,
        isAllTime: Boolean
    ): String = withContext(Dispatchers.IO) {
        val snap = readSnapshot(db, settingsStore)
        val orderedStart = minOf(startDate, endDate)
        val orderedEnd = maxOf(startDate, endDate)
        buildCopyForAiTextInternal(snap, orderedStart, orderedEnd, isAllTime)
    }

    private fun buildCopyForAiTextInternal(
        snap: SnapshotData,
        startDate: DateKey,
        endDate: DateKey,
        isAllTime: Boolean
    ): String {
        val startIso = startDate.toIsoString()
        val endIso = endDate.toIsoString()
        val filteredPhotos = snap.dayPhotos.filter { dateMatchesRange(it.date, startIso, endIso, isAllTime) }
        val filteredVoices = snap.voiceNotes.filter { dateMatchesRange(it.date, startIso, endIso, isAllTime) }
        val photoMap = buildArchiveFileMapForPhotos(filteredPhotos)
        val voiceMap = buildArchiveFileMapForVoices(filteredVoices)
        val docMediaMap = buildArchiveFileMapForDocMedia(snap.documents)
        return buildMarkdownReport(
            snap = snap,
            startDate = startDate,
            endDate = endDate,
            isAllTime = isAllTime,
            photoArchiveMap = photoMap,
            voiceArchiveMap = voiceMap,
            docMediaArchiveMap = docMediaMap,
            language = snap.settings.language
        )
    }

    /**
     * Creates a clean complete ZIP export package for a legacy ExportScope.
     */
    suspend fun createExportZip(
        context: Context,
        db: AdatyDatabase,
        settingsStore: SettingsStore,
        scope: ExportScope,
        monthKey: MonthKey
    ): File = withContext(Dispatchers.IO) {
        val snap = readSnapshot(db, settingsStore)
        val (startDate, endDate, isAllTime) = resolveScopeRange(snap, scope, monthKey)
        createExportZipInternal(context, snap, startDate, endDate, isAllTime)
    }

    /**
     * Creates a clean complete ZIP export package in cacheDir/exports/ for an exact date range.
     * Includes ALL data: days, habits, entries, notes, goals, streak freezes, photos (+ actual files),
     * voice recordings (+ actual files), README.txt, report.md (ChatGPT/Claude ready), entries.csv,
     * days_summary.csv, and data.json.
     */
    suspend fun createExportZipForRange(
        context: Context,
        db: AdatyDatabase,
        settingsStore: SettingsStore,
        startDate: DateKey,
        endDate: DateKey,
        isAllTime: Boolean
    ): File = withContext(Dispatchers.IO) {
        val snap = readSnapshot(db, settingsStore)
        val orderedStart = minOf(startDate, endDate)
        val orderedEnd = maxOf(startDate, endDate)
        createExportZipInternal(context, snap, orderedStart, orderedEnd, isAllTime)
    }

    private fun createExportZipInternal(
        context: Context,
        snap: SnapshotData,
        startDate: DateKey,
        endDate: DateKey,
        isAllTime: Boolean
    ): File {
        val startIso = startDate.toIsoString()
        val endIso = endDate.toIsoString()

        val filteredEntries = snap.entries.filter { dateMatchesRange(it.date, startIso, endIso, isAllTime) }
        val filteredNotes = snap.notes.filter { dateMatchesRange(it.date, startIso, endIso, isAllTime) }
        val filteredPhotos = snap.dayPhotos.filter { dateMatchesRange(it.date, startIso, endIso, isAllTime) }
        val filteredVoices = snap.voiceNotes.filter { dateMatchesRange(it.date, startIso, endIso, isAllTime) }
        val filteredFreezes = snap.freezes.filter { dateMatchesRange(it.date, startIso, endIso, isAllTime) }
        val filteredGoals = snap.goals.filter { goalMatchesRange(it, startDate, endDate, isAllTime) }

        val photoArchiveMap = buildArchiveFileMapForPhotos(filteredPhotos)
        val voiceArchiveMap = buildArchiveFileMapForVoices(filteredVoices)
        val docMediaArchiveMap = buildArchiveFileMapForDocMedia(snap.documents)

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        exportDir.listFiles()?.forEach { if (it.name.endsWith(".zip")) it.delete() }

        val scopeFileTag = if (isAllTime) "all" else "${startIso}_to_${endIso}"
        val rangeLabel = formatRangeDisplayLabel(startDate, endDate, isAllTime, snap.settings.language)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val zipFile = File(exportDir, "adaty_export_${scopeFileTag}_$stamp.zip")

        val allExportDates = collectExportDates(snap, startDate, endDate, isAllTime, filteredEntries, filteredNotes, filteredPhotos, filteredVoices, filteredFreezes)

        val totalDocMediaRefs = snap.documents.flatMap { RichNoteCodec.extractMediaPaths(it.content) }.distinct().size

        ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile), IO_BUFFER_SIZE)).use { zos ->
            zos.setLevel(Deflater.DEFAULT_COMPRESSION)
            val ioBuffer = ByteArray(IO_BUFFER_SIZE)
            // 1. README.txt
            writeZipText(
                zos,
                "README.txt",
                buildReadmeTxt(
                    scopeLabel = rangeLabel,
                    language = snap.settings.language,
                    dayCount = allExportDates.size,
                    habitCount = snap.habits.size,
                    entryCount = filteredEntries.size,
                    noteCount = filteredNotes.size,
                    goalCount = filteredGoals.size,
                    docCount = snap.documents.size,
                    photoCount = filteredPhotos.size,
                    packedPhotoCount = photoArchiveMap.size,
                    voiceCount = filteredVoices.size,
                    packedVoiceCount = voiceArchiveMap.size,
                    docMediaCount = totalDocMediaRefs,
                    packedDocMediaCount = docMediaArchiveMap.size,
                    reminderCount = snap.reminders.size,
                    alarmCount = snap.clockAlarms.size,
                    timerCount = snap.timers.size
                )
            )

            // 2. report.md (pure raw structured data — zero AI prompt instructions)
            val reportMd = buildMarkdownReport(
                snap = snap,
                startDate = startDate,
                endDate = endDate,
                isAllTime = isAllTime,
                photoArchiveMap = photoArchiveMap,
                voiceArchiveMap = voiceArchiveMap,
                docMediaArchiveMap = docMediaArchiveMap,
                language = snap.settings.language
            )
            writeZipText(zos, "report.md", reportMd)

            // 3. entries.csv (UTF-8 with BOM for Excel Arabic & German support)
            writeZipText(
                zos,
                "entries.csv",
                buildEntriesCsv(snap, filteredEntries, filteredNotes, filteredPhotos, filteredVoices)
            )

            // 4. days_summary.csv (one row per day with habits, missed, notes, media counts & titles)
            writeZipText(
                zos,
                "days_summary.csv",
                buildDaysSummaryCsv(
                    snap = snap,
                    dates = allExportDates,
                    filteredEntries = filteredEntries,
                    filteredNotes = filteredNotes,
                    filteredPhotos = filteredPhotos,
                    filteredVoices = filteredVoices,
                    filteredFreezes = filteredFreezes
                )
            )

            // 5. data.json (complete raw structured snapshot — v3)
            val jsonObj = buildExportJson(
                snap = snap,
                entries = filteredEntries,
                notes = filteredNotes,
                goals = filteredGoals,
                photos = filteredPhotos,
                voices = filteredVoices,
                freezes = filteredFreezes,
                photoArchiveMap = photoArchiveMap,
                voiceArchiveMap = voiceArchiveMap,
                docMediaArchiveMap = docMediaArchiveMap,
                scopeLabel = scopeFileTag,
                rangeStart = startIso,
                rangeEnd = endIso,
                isAllTime = isAllTime
            )
            writeZipText(zos, "data.json", jsonObj.toString())

            // 6. photos/ folder with actual image files (STORED for speed on JPEGs)
            for (p in filteredPhotos) {
                val entryName = photoArchiveMap[p.id] ?: continue
                val src = File(p.filePath)
                if (src.exists() && src.isFile) {
                    writeZipFile(zos, entryName, src, ioBuffer)
                }
            }

            // 7. audio/ folder with actual voice recording files (STORED for speed on M4As)
            for (v in filteredVoices) {
                val entryName = voiceArchiveMap[v.id] ?: continue
                val src = File(v.filePath)
                if (src.exists() && src.isFile) {
                    writeZipFile(zos, entryName, src, ioBuffer)
                }
            }

            // 8. doc_media/ folder with embedded document images & audio recordings
            val packedDocEntries = mutableSetOf<String>()
            for ((absPath, entryName) in docMediaArchiveMap) {
                if (!packedDocEntries.add(entryName)) continue
                val src = File(absPath)
                if (src.exists() && src.isFile) {
                    writeZipFile(zos, entryName, src, ioBuffer)
                }
            }
        }
        return zipFile
    }

    fun launchShareZip(context: Context, zipFile: File, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            zipFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, zipFile.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    /**
     * Full Backup to ONE user-chosen SAF URI (.zip containing backup.json + audio/ + alarm_media/).
     */
    suspend fun createFullBackupToUri(
        context: Context,
        db: AdatyDatabase,
        settingsStore: SettingsStore,
        destUri: Uri
    ) = withContext(Dispatchers.IO) {
        val snap = readSnapshot(db, settingsStore)

        // Map internal media paths to relative archive entries so restore works across phones
        val mediaMap = mutableMapOf<String, String>() // absPath -> zipEntryPath
        val filesToPack = mutableListOf<Pair<String, File>>()

        // Voice notes
        for (v in snap.voiceNotes) {
            val f = File(v.filePath)
            if (f.exists() && f.isFile) {
                val rel = "audio/${f.name}"
                mediaMap[v.filePath] = rel
                filesToPack.add(rel to f)
            }
        }

        // Day photos
        for (p in snap.dayPhotos) {
            val f = File(p.filePath)
            if (f.exists() && f.isFile) {
                val rel = "photos/${f.name}"
                mediaMap[p.filePath] = rel
                filesToPack.add(rel to f)
            }
        }

        // Custom alarm sounds & images stored in app filesDir
        for (r in snap.reminders) {
            r.soundUri?.let { path ->
                val f = File(path)
                if (f.exists() && f.isFile && path.startsWith(context.filesDir.absolutePath)) {
                    val rel = "alarm_media/${f.name}"
                    if (path !in mediaMap) {
                        mediaMap[path] = rel
                        filesToPack.add(rel to f)
                    }
                }
            }
            r.backgroundImageUri?.let { path ->
                val f = File(path)
                if (f.exists() && f.isFile && path.startsWith(context.filesDir.absolutePath)) {
                    val rel = "alarm_media/${f.name}"
                    if (path !in mediaMap) {
                        mediaMap[path] = rel
                        filesToPack.add(rel to f)
                    }
                }
            }
        }
        for (a in snap.clockAlarms) {
            listOfNotNull(a.soundUri, a.backgroundImageUri).forEach { path ->
                val f = File(path)
                if (f.exists() && f.isFile && path.startsWith(context.filesDir.absolutePath)) {
                    val rel = "alarm_media/${f.name}"
                    if (path !in mediaMap) {
                        mediaMap[path] = rel
                        filesToPack.add(rel to f)
                    }
                }
            }
        }
        for (t in snap.timers) {
            t.soundUri?.let { path ->
                val f = File(path)
                if (f.exists() && f.isFile && path.startsWith(context.filesDir.absolutePath)) {
                    val rel = "alarm_media/${f.name}"
                    if (path !in mediaMap) {
                        mediaMap[path] = rel
                        filesToPack.add(rel to f)
                    }
                }
            }
        }

        // Document embedded images & audio recordings
        val docMediaMap = buildArchiveFileMapForDocMedia(snap.documents)
        for ((absPath, rel) in docMediaMap) {
            val f = File(absPath)
            if (f.exists() && f.isFile && absPath !in mediaMap) {
                mediaMap[absPath] = rel
                filesToPack.add(rel to f)
            }
        }

        val backupJson = buildFullBackupJson(snap, mediaMap)

        val outStream = context.contentResolver.openOutputStream(destUri)
            ?: throw IllegalStateException("Unable to open backup destination")

        ZipOutputStream(BufferedOutputStream(outStream, IO_BUFFER_SIZE)).use { zos ->
            zos.setLevel(Deflater.DEFAULT_COMPRESSION)
            val ioBuffer = ByteArray(IO_BUFFER_SIZE)
            writeZipText(zos, "backup.json", backupJson.toString())
            val packedEntries = mutableSetOf<String>()
            for ((rel, file) in filesToPack) {
                if (packedEntries.add(rel)) {
                    writeZipFile(zos, rel, file, ioBuffer)
                }
            }
        }
    }

    /**
     * Full Restore from ONE user-chosen SAF URI (.zip).
     * Replaces Room tables atomically, restores voice & alarm media files, restores DataStore settings,
     * reschedules alarms + nightly summary, and refreshes widgets.
     */
    suspend fun restoreFullBackupFromUri(
        context: Context,
        db: AdatyDatabase,
        settingsStore: SettingsStore,
        srcUri: Uri
    ) = withContext(Dispatchers.IO) {
        val inStream = context.contentResolver.openInputStream(srcUri)
            ?: throw IllegalStateException("Unable to open backup file")

        val voiceDir = File(context.filesDir, "voice_notes").apply { mkdirs() }
        val photoDir = File(context.filesDir, "day_photos").apply { mkdirs() }
        val alarmMediaDir = File(context.filesDir, "alarm_media").apply { mkdirs() }
        val docMediaDir = File(context.filesDir, "doc_media").apply { mkdirs() }

        var backupJsonText: String? = null
        val restoredFiles = mutableMapOf<String, String>() // zipRelPath -> new absPath

        ZipInputStream(BufferedInputStream(inStream, IO_BUFFER_SIZE)).use { zis ->
            val ioBuffer = ByteArray(IO_BUFFER_SIZE)
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name
                if (!entry.isDirectory) {
                    when {
                        name == "backup.json" -> {
                            val baos = ByteArrayOutputStream(8192)
                            copyStreamWithLimit(zis, baos, ioBuffer, MAX_BACKUP_JSON_BYTES)
                            backupJsonText = baos.toString(Charsets.UTF_8.name())
                        }
                        name.startsWith("audio/") -> {
                            val dest = resolveSafeRestoreFile(voiceDir, name)
                            if (dest != null) {
                                BufferedOutputStream(FileOutputStream(dest), IO_BUFFER_SIZE).use { out ->
                                    copyStreamWithLimit(zis, out, ioBuffer, MAX_ZIP_ENTRY_BYTES)
                                }
                                restoredFiles[name] = dest.absolutePath
                            }
                        }
                        name.startsWith("photos/") -> {
                            val dest = resolveSafeRestoreFile(photoDir, name)
                            if (dest != null) {
                                BufferedOutputStream(FileOutputStream(dest), IO_BUFFER_SIZE).use { out ->
                                    copyStreamWithLimit(zis, out, ioBuffer, MAX_ZIP_ENTRY_BYTES)
                                }
                                restoredFiles[name] = dest.absolutePath
                            }
                        }
                        name.startsWith("alarm_media/") -> {
                            val dest = resolveSafeRestoreFile(alarmMediaDir, name)
                            if (dest != null) {
                                BufferedOutputStream(FileOutputStream(dest), IO_BUFFER_SIZE).use { out ->
                                    copyStreamWithLimit(zis, out, ioBuffer, MAX_ZIP_ENTRY_BYTES)
                                }
                                restoredFiles[name] = dest.absolutePath
                            }
                        }
                        name.startsWith("doc_media/") -> {
                            val dest = resolveSafeRestoreFile(docMediaDir, name)
                            if (dest != null) {
                                BufferedOutputStream(FileOutputStream(dest), IO_BUFFER_SIZE).use { out ->
                                    copyStreamWithLimit(zis, out, ioBuffer, MAX_ZIP_ENTRY_BYTES)
                                }
                                restoredFiles[name] = dest.absolutePath
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val jsonStr = backupJsonText ?: throw IllegalArgumentException("Invalid backup: missing backup.json")
        val root = JSONObject(jsonStr)
        if (root.optString("app") != "Adaty") {
            throw IllegalArgumentException("Invalid backup file format")
        }

        // Cancel existing alarms before replacing reminders & clock alarms
        val oldReminders = db.reminderDao().getAll()
        for (old in oldReminders) {
            AlarmScheduler.cancelReminder(context, old.id)
        }
        val oldClockAlarms = db.clockAlarmDao().getAll()
        for (old in oldClockAlarms) {
            AlarmScheduler.cancelClockAlarm(context, old.id)
        }

        val slots = parseSlots(root.optJSONArray("slots"))
        val habits = parseHabits(root.optJSONArray("habits"))
        val entries = parseEntries(root.optJSONArray("entries"))
        val notes = parseNotes(root.optJSONArray("notes"))
        val goals = parseGoals(root.optJSONArray("goals"))
        val reminders = parseReminders(root.optJSONArray("reminders"), restoredFiles)
        val voices = parseVoiceNotes(root.optJSONArray("voiceNotes"), restoredFiles)
        val dayPhotos = parseDayPhotos(root.optJSONArray("dayPhotos"), restoredFiles)
        val freezes = parseFreezes(root.optJSONArray("freezes"))
        val clockAlarms = parseClockAlarms(root.optJSONArray("clockAlarms"), restoredFiles)
        val timers = parseTimers(root.optJSONArray("timers"), restoredFiles)
        val timerPresets = parseTimerPresets(root.optJSONArray("timerPresets"))
        val worldCities = parseWorldCities(root.optJSONArray("worldCities"))
        val documents = parseDocuments(root.optJSONArray("documents"), restoredFiles)
        val settings = parseSettings(root.optJSONObject("settings"))

        // Replace Room data atomically in foreign-key-safe order
        db.withTransaction {
            db.streakFreezeDao().deleteAll()
            db.reminderDao().deleteAll()
            db.dayEntryDao().deleteAll()
            db.dayNoteDao().deleteAll()
            db.voiceNoteDao().deleteAll()
            db.dayPhotoDao().deleteAll()
            db.goalDao().deleteAll()
            db.habitDao().deleteAll()
            db.slotDao().deleteAll()
            db.clockAlarmDao().deleteAll()
            db.timerDao().deleteAll()
            db.timerPresetDao().deleteAll()
            db.worldCityDao().deleteAll()
            db.documentDao().deleteAll()

            if (slots.isNotEmpty()) db.slotDao().insertAll(slots)
            if (habits.isNotEmpty()) db.habitDao().insertAll(habits)
            if (entries.isNotEmpty()) db.dayEntryDao().insertAll(entries)
            if (notes.isNotEmpty()) db.dayNoteDao().insertAll(notes)
            if (goals.isNotEmpty()) db.goalDao().insertAll(goals)
            if (reminders.isNotEmpty()) db.reminderDao().insertAll(reminders)
            if (voices.isNotEmpty()) db.voiceNoteDao().insertAll(voices)
            if (dayPhotos.isNotEmpty()) db.dayPhotoDao().insertAll(dayPhotos)
            if (freezes.isNotEmpty()) db.streakFreezeDao().insertAll(freezes)
            if (clockAlarms.isNotEmpty()) db.clockAlarmDao().insertAll(clockAlarms)
            if (timers.isNotEmpty()) db.timerDao().insertAll(timers)
            if (timerPresets.isNotEmpty()) db.timerPresetDao().insertAll(timerPresets)
            if (worldCities.isNotEmpty()) db.worldCityDao().insertAll(worldCities)
            if (documents.isNotEmpty()) db.documentDao().insertAll(documents)
        }

        // Ensure at least default slots & timer presets exist if backup was empty or older
        val repo = AdatyRepository(context, db, settingsStore)
        if (slots.isEmpty()) repo.ensureDefaultSlots()
        if (timerPresets.isEmpty()) repo.ensureDefaultTimerPresets()

        settingsStore.restoreAllSettings(settings)
        AlarmScheduler.rescheduleAllEnabled(context)
        AlarmScheduler.scheduleNightlySummary(context, settings.nightlySummaryEnabled, settings.nightlySummaryMinutes)
        WidgetUpdater.refreshAll(context)
    }

    // --- Serialization Helpers ---

    private fun collectExportDates(
        snap: SnapshotData,
        startDate: DateKey,
        endDate: DateKey,
        isAllTime: Boolean,
        filteredEntries: List<DayEntryEntity>,
        filteredNotes: List<DayNoteEntity>,
        filteredPhotos: List<DayPhotoEntity>,
        filteredVoices: List<VoiceNoteEntity>,
        filteredFreezes: List<StreakFreezeEntity>
    ): List<String> {
        val explicitDates = buildSet {
            filteredEntries.mapTo(this) { it.date }
            filteredNotes.mapTo(this) { it.date }
            filteredPhotos.mapTo(this) { it.date }
            filteredVoices.mapTo(this) { it.date }
            filteredFreezes.mapTo(this) { it.date }
        }
        val spanDays = startDate.daysUntil(endDate).coerceAtLeast(0)
        val merged = LinkedHashSet<String>()
        if (spanDays <= 400) {
            var cursor = startDate
            while (cursor <= endDate) {
                merged.add(cursor.toIsoString())
                cursor = cursor.plusDays(1)
            }
        }
        merged.addAll(explicitDates)
        if (isAllTime) {
            merged.add(DateKey.today().toIsoString())
        }
        return merged.filter { it.length == 10 }.sorted()
    }

    private fun appendGoalSubtree(
        sb: StringBuilder,
        parentId: Long?,
        childrenByParent: Map<Long?, List<GoalEntity>>,
        depth: Int,
        visited: MutableSet<Long>
    ) {
        val children = childrenByParent[parentId].orEmpty().sortedWith(compareBy({ it.sortOrder }, { it.id }))
        for (g in children) {
            if (!visited.add(g.id)) continue
            val indent = "  ".repeat(depth)
            val catPart = g.category?.takeIf { it.isNotBlank() }?.let { " [$it]" }.orEmpty()
            val duePart = g.targetDate?.takeIf { it.isNotBlank() }?.let { " (target:$it)" }.orEmpty()
            val carryPart = g.carriedOverFrom?.takeIf { it.isNotBlank() }?.let { " (carriedFrom:$it)" }.orEmpty()
            sb.appendLine("$indent- [${if (g.done) "x" else " "}] #${g.id} ${g.scope} (${g.periodKey}): ${g.text}$catPart$duePart$carryPart")
            appendGoalSubtree(sb, g.id, childrenByParent, depth + 1, visited)
        }
    }

    private fun buildMarkdownReport(
        snap: SnapshotData,
        startDate: DateKey,
        endDate: DateKey,
        isAllTime: Boolean,
        photoArchiveMap: Map<Long, String>,
        voiceArchiveMap: Map<Long, String>,
        docMediaArchiveMap: Map<String, String>,
        language: AppLanguage
    ): String {
        val strings = stringsFor(language)
        val isAr = language == AppLanguage.AR
        val startIso = startDate.toIsoString()
        val endIso = endDate.toIsoString()

        val filteredEntries = snap.entries.filter { dateMatchesRange(it.date, startIso, endIso, isAllTime) }
        val filteredNotes = snap.notes.filter { dateMatchesRange(it.date, startIso, endIso, isAllTime) }
        val filteredPhotos = snap.dayPhotos.filter { dateMatchesRange(it.date, startIso, endIso, isAllTime) }
        val filteredVoices = snap.voiceNotes.filter { dateMatchesRange(it.date, startIso, endIso, isAllTime) }
        val filteredFreezes = snap.freezes.filter { dateMatchesRange(it.date, startIso, endIso, isAllTime) }
        val filteredGoals = snap.goals.filter { goalMatchesRange(it, startDate, endDate, isAllTime) }

        val entriesByDate = filteredEntries.groupBy { it.date }.mapValues { (_, l) -> l.associateBy { it.habitId } }
        val notesByDate = filteredNotes.associate { it.date to it.text }
        val photosByDate = filteredPhotos.groupBy { it.date }
        val voicesByDate = filteredVoices.groupBy { it.date }
        val freezesByDate = filteredFreezes.groupBy { it.date }
        val slotsById = snap.slots.associateBy { it.id }
        val habitsById = snap.habits.associateBy { it.id }

        val allDates = collectExportDates(
            snap = snap,
            startDate = startDate,
            endDate = endDate,
            isAllTime = isAllTime,
            filteredEntries = filteredEntries,
            filteredNotes = filteredNotes,
            filteredPhotos = filteredPhotos,
            filteredVoices = filteredVoices,
            filteredFreezes = filteredFreezes
        )

        var totalScheduled = 0
        var totalCompleted = 0
        var totalMissed = 0
        val weekdayTotals = IntArray(8)
        val weekdayCompleted = IntArray(8)
        val slotTotals = mutableMapOf<Long, Int>()
        val slotCompleted = mutableMapOf<Long, Int>()

        val todayIso = DateKey.today().toIsoString()
        for (iso in allDates) {
            val dk = runCatching { DateKey.parse(iso) }.getOrNull() ?: continue
            val dow = dk.isoDayOfWeek()
            val dayEntries = entriesByDate[iso].orEmpty()
            val countForStats = iso <= todayIso || dayEntries.isNotEmpty()
            if (!countForStats) continue
            for (h in snap.habits) {
                if (!h.appliesToDate(iso)) continue
                val entry = dayEntries[h.id]
                val done = AdatyRepository.isEntryCompleted(h, entry)
                totalScheduled++
                weekdayTotals[dow]++
                slotTotals[h.slotId] = (slotTotals[h.slotId] ?: 0) + 1
                if (done) {
                    totalCompleted++
                    weekdayCompleted[dow]++
                    slotCompleted[h.slotId] = (slotCompleted[h.slotId] ?: 0) + 1
                } else if (entry?.missed == true) {
                    totalMissed++
                }
            }
        }
        val overallRate = if (totalScheduled > 0) totalCompleted.toFloat() / totalScheduled.toFloat() else 0f
        val rangeLabel = formatRangeDisplayLabel(startDate, endDate, isAllTime, language)
        val exportedAtIso = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

        val sb = StringBuilder()

        // 1. Metadata & Totals (Pure Raw Data — No AI Prompts)
        sb.appendLine("# ${strings.appName} — $rangeLabel")
        sb.appendLine()
        sb.appendLine(if (isAr) "## 1. البيانات الوصفية والإحصاءات العامة" else "## 1. Metadaten & Gesamtstatistik")
        sb.appendLine("- app: Adaty")
        sb.appendLine("- exportVersion: 3")
        sb.appendLine("- exportedAt: $exportedAtIso")
        sb.appendLine("- rangeStart: $startIso")
        sb.appendLine("- rangeEnd: $endIso")
        sb.appendLine("- isAllTime: $isAllTime")
        sb.appendLine("- days: ${allDates.size}")
        sb.appendLine("- completionRate: ${(overallRate * 100f).roundToInt()}% ($totalCompleted/$totalScheduled)")
        sb.appendLine("- missedCount: $totalMissed")
        sb.appendLine("- slots: ${snap.slots.size}")
        sb.appendLine("- habits: ${snap.habits.size}")
        sb.appendLine("- entries: ${filteredEntries.size}")
        sb.appendLine("- goals: ${filteredGoals.size}")
        sb.appendLine("- dayNotes: ${filteredNotes.size}")
        sb.appendLine("- documents: ${snap.documents.size}")
        sb.appendLine("- dayPhotos: ${filteredPhotos.size}")
        sb.appendLine("- voiceNotes: ${filteredVoices.size}")
        sb.appendLine("- docMediaFiles: ${docMediaArchiveMap.size}")
        sb.appendLine("- streakFreezes: ${filteredFreezes.size}")
        sb.appendLine("- reminders: ${snap.reminders.size}")
        sb.appendLine("- clockAlarms: ${snap.clockAlarms.size}")
        sb.appendLine("- timers: ${snap.timers.size}")
        sb.appendLine("- timerPresets: ${snap.timerPresets.size}")
        sb.appendLine("- worldCities: ${snap.worldCities.size}")
        sb.appendLine()

        // 2. Slots
        sb.appendLine(if (isAr) "## 2. الفترات اليومية" else "## 2. Tagesabschnitte (Slots)")
        if (snap.slots.isEmpty()) {
            sb.appendLine("-")
        } else {
            for (slot in snap.slots.sortedBy { it.sortOrder }) {
                val tot = slotTotals[slot.id] ?: 0
                val comp = slotCompleted[slot.id] ?: 0
                val pct = if (tot > 0) "${(comp * 100f / tot).roundToInt()}% ($comp/$tot)" else "-"
                val defKey = slot.defaultKey?.let { " | defaultKey=$it" }.orEmpty()
                sb.appendLine("- #${slot.id} ${slot.name} | time=${formatTimeMinutes(slot.timeMinutes)} | sort=${slot.sortOrder} | rate=$pct$defKey")
            }
        }
        sb.appendLine()

        // 3. Habits & Recurrence Rules
        sb.appendLine(if (isAr) "## 3. العادات وقواعد التكرار" else "## 3. Gewohnheiten & Wiederholungsregeln")
        if (snap.habits.isEmpty()) {
            sb.appendLine("-")
        } else {
            for (h in snap.habits.sortedBy { it.sortOrder }) {
                var applicable = 0
                var completed = 0
                var missed = 0
                var currentRun = 0
                var longestRun = 0
                var numSum = 0.0
                for (iso in allDates) {
                    if (!h.appliesToDate(iso)) continue
                    val entry = entriesByDate[iso]?.get(h.id)
                    if (iso > todayIso && entry == null) continue
                    applicable++
                    val isDone = AdatyRepository.isEntryCompleted(h, entry)
                    val isFrozen = freezesByDate[iso]?.any { it.habitId == h.id } == true
                    if (isDone) {
                        completed++
                        currentRun++
                        if (currentRun > longestRun) longestRun = currentRun
                    } else {
                        if (entry?.missed == true) missed++
                        if (!isFrozen) currentRun = 0
                    }
                    entry?.numberValue?.let { numSum += it }
                }
                val pct = if (applicable > 0) (completed * 100f / applicable).roundToInt() else 0
                val slotName = slotsById[h.slotId]?.name.orEmpty()
                val numPart = if (h.habitTypeEnum() == HabitType.NUMBER) {
                    val targetStr = h.targetValue?.let { formatNumberClean(it) } ?: "-"
                    " | sum=${formatNumberClean(numSum)} | target=$targetStr"
                } else ""
                val timePart = if (!h.allDay && h.startMinutes != null && h.endMinutes != null) {
                    "${formatTimeMinutes(h.startMinutes)}-${formatTimeMinutes(h.endMinutes)}"
                } else "allDay"
                val repeatPart = buildString {
                    append(h.repeatType ?: "NONE")
                    append("/x${h.repeatInterval}")
                    if (h.repeatDaysMask != 0) append("/mask=${h.repeatDaysMask}")
                    append("/monthly=${h.repeatMonthlyMode}")
                    append("/end=${h.repeatEndType}")
                    h.repeatEndCount?.let { append("($it)") }
                    if (!h.endDate.isNullOrBlank()) append("/until=${h.endDate}")
                    if (h.excludedDatesCsv.isNotBlank()) append("/excl=${h.excludedDatesCsv}")
                }
                sb.appendLine("- #${h.id} **${h.name}** | active=${h.active} | type=${h.type} | slot=$slotName | scope=${h.scope} | start=${h.startDate} | time=$timePart | repeat=$repeatPart | rate=$pct% ($completed/$applicable) | missed=$missed | longestStreak=$longestRun$numPart")
            }
        }
        sb.appendLine()

        // 4. Period Breakdown & Daily Log
        sb.appendLine(if (isAr) "## 4. سجل الأيام والأداء اليومي" else "## 4. Wochentags- & Tagesverlauf")
        if (weekdayTotals.any { it > 0 }) {
            val wdLine = listOf(1, 2, 3, 4, 5, 6, 7).filter { weekdayTotals[it] > 0 }.joinToString(" | ") { isoDay ->
                val tot = weekdayTotals[isoDay]
                val comp = weekdayCompleted[isoDay]
                "${strings.weekdayFull(isoDay)}: ${(comp * 100f / tot).roundToInt()}% ($comp/$tot)"
            }
            sb.appendLine("- $wdLine")
            sb.appendLine()
        }
        val activeDates = allDates.filter { iso ->
            entriesByDate[iso]?.isNotEmpty() == true ||
                !notesByDate[iso].isNullOrBlank() ||
                photosByDate[iso]?.isNotEmpty() == true ||
                voicesByDate[iso]?.isNotEmpty() == true ||
                freezesByDate[iso]?.isNotEmpty() == true ||
                iso == todayIso
        }
        if (activeDates.isNotEmpty()) {
            sb.appendLine("| date | weekday | rate | count | completed | missed | freezes | photos | audio | note |")
            sb.appendLine("|---|---|---|---|---|---|---|---|---|---|")
            for (iso in activeDates) {
                val dk = runCatching { DateKey.parse(iso) }.getOrNull() ?: continue
                val wd = strings.weekdayFull(dk.isoDayOfWeek())
                val dayEntries = entriesByDate[iso].orEmpty()
                val summary = AdatyRepository.computeDaySummary(iso, snap.habits, dayEntries)
                val pct = if (summary.totalHabits > 0) "${(summary.score * 100f).roundToInt()}%" else "-"
                val doneNames = snap.habits
                    .filter { h -> h.appliesToDate(iso) && AdatyRepository.isEntryCompleted(h, dayEntries[h.id]) }
                    .joinToString(", ") { h ->
                        val v = dayEntries[h.id]?.numberValue
                        if (h.habitTypeEnum() == HabitType.NUMBER && v != null) "${h.name} (${formatNumberClean(v)})"
                        else h.name
                    }
                    .replace("|", "/")
                val missedNames = snap.habits
                    .filter { h -> h.appliesToDate(iso) && dayEntries[h.id]?.missed == true && !AdatyRepository.isEntryCompleted(h, dayEntries[h.id]) }
                    .joinToString(", ") { it.name }
                    .replace("|", "/")
                val notePlain = RichNoteCodec.toPlainReadableText(notesByDate[iso].orEmpty())
                    .replace("\r\n", " ").replace("\n", " ").replace("|", "/")
                val photoList = photosByDate[iso].orEmpty()
                val photoSummary = if (photoList.isEmpty()) "-" else photoList.joinToString("; ") { p ->
                    val title = p.title.ifBlank { "photo" }
                    val path = photoArchiveMap[p.id]
                    if (path != null) "$title ($path)" else title
                }.replace("|", "/")
                val voiceList = voicesByDate[iso].orEmpty()
                val voiceSummary = if (voiceList.isEmpty()) "-" else voiceList.joinToString("; ") { v ->
                    val durSec = (v.durationMs / 1000L).coerceAtLeast(1L)
                    val path = voiceArchiveMap[v.id]
                    val base = "${v.title} (${durSec}s)"
                    if (path != null) "$base [$path]" else base
                }.replace("|", "/")
                val freezeList = freezesByDate[iso].orEmpty()
                val freezeSummary = if (freezeList.isEmpty()) "-" else freezeList.joinToString(", ") {
                    habitsById[it.habitId]?.name ?: "#${it.habitId}"
                }.replace("|", "/")
                sb.appendLine("| $iso | $wd | $pct | ${summary.completedHabits}/${summary.totalHabits} | ${doneNames.ifBlank { "-" }} | ${missedNames.ifBlank { "-" }} | $freezeSummary | $photoSummary | $voiceSummary | ${notePlain.ifBlank { "-" }} |")
            }
            sb.appendLine()
        }

        // 5. Hierarchical Goals Tree
        sb.appendLine(if (isAr) "## 5. شجرة الأهداف" else "## 5. Ziele (Hierarchie)")
        if (filteredGoals.isEmpty()) {
            sb.appendLine("-")
        } else {
            val goalIds = filteredGoals.map { it.id }.toSet()
            val byParent = filteredGoals.groupBy { g -> g.parentGoalId?.takeIf { it in goalIds } }
            val visited = mutableSetOf<Long>()
            appendGoalSubtree(sb, null, byParent, 0, visited)
            // Safety pass in case of cyclic/orphaned parent references
            for (g in filteredGoals) {
                if (g.id !in visited) {
                    appendGoalSubtree(sb, g.parentGoalId, byParent, 0, visited)
                }
            }
        }
        sb.appendLine()

        // 6. Day Notes (Full readable text)
        sb.appendLine(if (isAr) "## 6. الملاحظات اليومية" else "## 6. Tagesnotizen")
        val nonEmptyNotes = filteredNotes.filter { it.text.isNotBlank() }.sortedBy { it.date }
        if (nonEmptyNotes.isEmpty()) {
            sb.appendLine("-")
        } else {
            for (n in nonEmptyNotes) {
                sb.appendLine("### ${n.date}")
                sb.appendLine(RichNoteCodec.toPlainReadableText(n.text))
                sb.appendLine()
            }
        }
        sb.appendLine()

        // 7. Documents Library
        sb.appendLine(if (isAr) "## 7. المستندات (Docs)" else "## 7. Dokumente (Docs)")
        if (snap.documents.isEmpty()) {
            sb.appendLine("-")
        } else {
            for (doc in snap.documents.sortedWith(compareByDescending<DocumentEntity> { it.pinned }.thenByDescending { it.updatedAt })) {
                val (imgCount, audCount) = RichNoteCodec.countMedia(doc.content)
                val meta = buildList {
                    add("id=${doc.id}")
                    if (doc.category.isNotBlank()) add("category=${doc.category}")
                    if (doc.pinned) add("pinned=true")
                    add("schedule=${doc.recurrenceSummary(isAr)}")
                    if (doc.startDate != null) add("start=${doc.startDate}")
                    if (doc.endDate != null) add("end=${doc.endDate}")
                    if (imgCount > 0) add("images=$imgCount")
                    if (audCount > 0) add("audio=$audCount")
                }.joinToString(" | ")
                sb.appendLine("### ${doc.title.ifBlank { "(Untitled)" }}")
                sb.appendLine("- $meta")
                val plainBody = RichNoteCodec.toPlainReadableText(doc.content, docMediaArchiveMap)
                if (plainBody.isNotBlank()) {
                    sb.appendLine()
                    sb.appendLine(plainBody)
                }
                sb.appendLine()
            }
        }
        sb.appendLine()

        // 8. Alarms, Habit Reminders, Timers, Timer Presets & World Cities
        sb.appendLine(if (isAr) "## 8. المنبهات والتذكيرات والمؤقتات والمدن العالمية" else "## 8. Wecker, Erinnerungen, Timer & Weltuhr")
        sb.appendLine("### Habit Reminders (${snap.reminders.size})")
        if (snap.reminders.isEmpty()) {
            sb.appendLine("-")
        } else {
            for (r in snap.reminders.sortedBy { it.timeMinutes }) {
                val hName = habitsById[r.habitId]?.name ?: "#${r.habitId}"
                sb.appendLine("- #${r.id} habit=$hName (#${r.habitId}) | time=${formatTimeMinutes(r.timeMinutes)} | mask=${r.daysOfWeekMask} | enabled=${r.enabled} | snooze=${r.snoozeMinutes}m | vibrate=${r.vibrate} | sound=${r.soundType}")
            }
        }
        sb.appendLine("### Clock Alarms (${snap.clockAlarms.size})")
        if (snap.clockAlarms.isEmpty()) {
            sb.appendLine("-")
        } else {
            for (a in snap.clockAlarms.sortedBy { it.timeMinutes }) {
                val linked = a.linkedHabitId?.let { " | linkedHabit=${habitsById[it]?.name ?: "#$it"}" }.orEmpty()
                sb.appendLine("- #${a.id} ${a.label.ifBlank { "(Alarm)" }} | time=${formatTimeMinutes(a.timeMinutes)} | mask=${a.daysOfWeekMask} | enabled=${a.enabled} | skipNext=${a.skipNext} | snooze=${a.snoozeMinutes}m x${a.snoozeMaxCount} | gradual=${a.gradualVolume} | sound=${a.soundType}$linked")
            }
        }
        sb.appendLine("### Timers (${snap.timers.size})")
        if (snap.timers.isEmpty()) {
            sb.appendLine("-")
        } else {
            for (t in snap.timers.sortedBy { it.createdAt }) {
                val totalSec = t.totalDurationMs / 1000L
                val remSec = t.remainingMs / 1000L
                sb.appendLine("- #${t.id} ${t.label.ifBlank { "(Timer)" }} | total=${totalSec}s | remaining=${remSec}s | running=${t.isRunning} | sound=${t.soundType}")
            }
        }
        sb.appendLine("### Timer Presets (${snap.timerPresets.size})")
        if (snap.timerPresets.isEmpty()) {
            sb.appendLine("-")
        } else {
            for (p in snap.timerPresets.sortedBy { it.sortOrder }) {
                sb.appendLine("- #${p.id} ${p.label} | duration=${p.durationSeconds}s")
            }
        }
        sb.appendLine("### World Cities (${snap.worldCities.size})")
        if (snap.worldCities.isEmpty()) {
            sb.appendLine("-")
        } else {
            for (c in snap.worldCities.sortedBy { it.sortOrder }) {
                val name = if (isAr) c.nameAr.ifBlank { c.nameDe } else c.nameDe.ifBlank { c.nameAr }
                val country = if (isAr) c.countryAr.ifBlank { c.countryDe } else c.countryDe.ifBlank { c.countryAr }
                sb.appendLine("- ${c.cityKey}: $name ($country) | tz=${c.timeZoneId}")
            }
        }
        sb.appendLine()

        // 9. Media File Index
        sb.appendLine(if (isAr) "## 9. فهرس ملفات الوسائط" else "## 9. Medienarchiv-Verzeichnis")
        if (filteredPhotos.isEmpty() && filteredVoices.isEmpty() && docMediaArchiveMap.isEmpty()) {
            sb.appendLine("-")
        } else {
            for (p in filteredPhotos.sortedWith(compareBy({ it.date }, { it.createdAt }))) {
                val arch = photoArchiveMap[p.id] ?: "missing"
                sb.appendLine("- [photo] ${p.date} — ${p.title.ifBlank { "photo" }} -> `$arch`")
            }
            for (v in filteredVoices.sortedWith(compareBy({ it.date }, { it.createdAt }))) {
                val arch = voiceArchiveMap[v.id] ?: "missing"
                val durSec = (v.durationMs / 1000L).coerceAtLeast(1L)
                sb.appendLine("- [voice] ${v.date} — ${v.title} (${durSec}s) -> `$arch`")
            }
            for ((absPath, arch) in docMediaArchiveMap) {
                sb.appendLine("- [doc_media] ${File(absPath).name} -> `$arch`")
            }
        }
        sb.appendLine()

        // 10. Settings Snapshot
        val s = snap.settings
        sb.appendLine(if (isAr) "## 10. إعدادات التطبيق" else "## 10. App-Einstellungen")
        sb.appendLine("- language: ${s.language.code}")
        sb.appendLine("- themeMode: ${s.themeMode.name}")
        sb.appendLine("- firstDayMode: ${s.firstDayMode.name}")
        sb.appendLine("- dayGoalsPosition: ${s.dayGoalsPosition.name}")
        sb.appendLine("- defaultSleep: ${formatTimeMinutes(s.defaultSleepMinutes)} | defaultWake: ${formatTimeMinutes(s.defaultWakeMinutes)} | perDay=${s.differentSleepPerDay}")
        sb.appendLine("- freezeMode: ${s.freezeMode.name}")
        sb.appendLine("- nightlySummary: enabled=${s.nightlySummaryEnabled} | time=${formatTimeMinutes(s.nightlySummaryMinutes)}")
        sb.appendLine("- displayScale: preset=${s.displayScalePreset.name} | ui=${s.customUiScale} | font=${s.customFontScale}")
        sb.appendLine("- clockFaceStyle: ${s.clockFaceStyle.name}")
        return sb.toString()
    }

    private fun buildEntriesCsv(
        snap: SnapshotData,
        entries: List<DayEntryEntity>,
        notes: List<DayNoteEntity>,
        photos: List<DayPhotoEntity>,
        voices: List<VoiceNoteEntity>
    ): String {
        val habitsById = snap.habits.associateBy { it.id }
        val slotsById = snap.slots.associateBy { it.id }
        val notesByDate = notes.associate { it.date to RichNoteCodec.toPlainReadableText(it.text) }
        val photoCounts = photos.groupingBy { it.date }.eachCount()
        val voiceCounts = voices.groupingBy { it.date }.eachCount()
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for proper Arabic/German display in Excel
        sb.appendLine("date,habit_id,habit_name,habit_type,slot_name,done,missed,number_value,target_value,day_note,photo_count,voice_count")
        for (e in entries.sortedWith(compareBy({ it.date }, { it.habitId }))) {
            val h = habitsById[e.habitId]
            val slot = h?.let { slotsById[it.slotId] }
            sb.append(csvEsc(e.date)).append(',')
            sb.append(e.habitId).append(',')
            sb.append(csvEsc(h?.name.orEmpty())).append(',')
            sb.append(csvEsc(h?.type.orEmpty())).append(',')
            sb.append(csvEsc(slot?.name.orEmpty())).append(',')
            sb.append(if (e.done) "1" else "0").append(',')
            sb.append(if (e.missed) "1" else "0").append(',')
            sb.append(e.numberValue?.let { formatNumberClean(it) }.orEmpty()).append(',')
            sb.append(h?.targetValue?.let { formatNumberClean(it) }.orEmpty()).append(',')
            sb.append(csvEsc(notesByDate[e.date].orEmpty())).append(',')
            sb.append(photoCounts[e.date] ?: 0).append(',')
            sb.appendLine(voiceCounts[e.date] ?: 0)
        }
        return sb.toString()
    }

    private fun buildDaysSummaryCsv(
        snap: SnapshotData,
        dates: List<String>,
        filteredEntries: List<DayEntryEntity>,
        filteredNotes: List<DayNoteEntity>,
        filteredPhotos: List<DayPhotoEntity>,
        filteredVoices: List<VoiceNoteEntity>,
        filteredFreezes: List<StreakFreezeEntity>
    ): String {
        val strings = stringsFor(snap.settings.language)
        val entriesByDate = filteredEntries.groupBy { it.date }.mapValues { (_, l) -> l.associateBy { it.habitId } }
        val notesByDate = filteredNotes.associate { it.date to RichNoteCodec.toPlainReadableText(it.text) }
        val photosByDate = filteredPhotos.groupBy { it.date }
        val voicesByDate = filteredVoices.groupBy { it.date }
        val freezesByDate = filteredFreezes.groupBy { it.date }

        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("date,weekday,score_pct,completed_habits,total_habits,completed_names,missed_names,day_note,photo_count,photo_titles,voice_count,voice_titles,freeze_count")
        for (iso in dates) {
            val dk = runCatching { DateKey.parse(iso) }.getOrNull() ?: continue
            val dayEntries = entriesByDate[iso].orEmpty()
            val summary = AdatyRepository.computeDaySummary(iso, snap.habits, dayEntries)
            val pct = if (summary.totalHabits > 0) (summary.score * 100f).roundToInt() else 0
            val doneNames = snap.habits
                .filter { h -> h.appliesToDate(iso) && AdatyRepository.isEntryCompleted(h, dayEntries[h.id]) }
                .joinToString("; ") { h ->
                    val v = dayEntries[h.id]?.numberValue
                    if (h.habitTypeEnum() == HabitType.NUMBER && v != null) "${h.name} (${formatNumberClean(v)})" else h.name
                }
            val missedNames = snap.habits
                .filter { h -> h.appliesToDate(iso) && dayEntries[h.id]?.missed == true && !AdatyRepository.isEntryCompleted(h, dayEntries[h.id]) }
                .joinToString("; ") { it.name }
            val dayPhotos = photosByDate[iso].orEmpty()
            val dayVoices = voicesByDate[iso].orEmpty()
            val dayFreezes = freezesByDate[iso].orEmpty()
            sb.append(csvEsc(iso)).append(',')
            sb.append(csvEsc(strings.weekdayFull(dk.isoDayOfWeek()))).append(',')
            sb.append(pct).append(',')
            sb.append(summary.completedHabits).append(',')
            sb.append(summary.totalHabits).append(',')
            sb.append(csvEsc(doneNames)).append(',')
            sb.append(csvEsc(missedNames)).append(',')
            sb.append(csvEsc(notesByDate[iso].orEmpty())).append(',')
            sb.append(dayPhotos.size).append(',')
            sb.append(csvEsc(dayPhotos.joinToString("; ") { it.title.ifBlank { "Foto" } })).append(',')
            sb.append(dayVoices.size).append(',')
            sb.append(csvEsc(dayVoices.joinToString("; ") { it.title })).append(',')
            sb.appendLine(dayFreezes.size)
        }
        return sb.toString()
    }

    private fun csvEsc(raw: String): String {
        val cleaned = raw.replace("\r\n", " ").replace("\n", " ")
        return if (cleaned.contains(',') || cleaned.contains('"')) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else cleaned
    }

    private fun buildReadmeTxt(
        scopeLabel: String,
        language: AppLanguage,
        dayCount: Int,
        habitCount: Int,
        entryCount: Int,
        noteCount: Int,
        goalCount: Int,
        docCount: Int,
        photoCount: Int,
        packedPhotoCount: Int,
        voiceCount: Int,
        packedVoiceCount: Int,
        docMediaCount: Int,
        packedDocMediaCount: Int,
        reminderCount: Int,
        alarmCount: Int,
        timerCount: Int
    ): String {
        return if (language == AppLanguage.AR) {
            """
            |حزمة بيانات خام لتطبيق عاداتي (Adaty) — الإصدار 3 — الفترة: $scopeLabel
            |
            |الإحصاءات:
            |- الأيام: $dayCount | العادات: $habitCount | السجلات: $entryCount
            |- الملاحظات: $noteCount | الأهداف: $goalCount | المستندات: $docCount
            |- التذكيرات: $reminderCount | المنبهات: $alarmCount | المؤقتات: $timerCount
            |- الصور: $packedPhotoCount/$photoCount | التسجيلات الصوتية: $packedVoiceCount/$voiceCount | وسائط المستندات: $packedDocMediaCount/$docMediaCount
            |
            |محتويات الملف المضغوط (بيانات خام بدون أي برومبت):
            |1. report.md        : بيانات خام منظمة في 10 أقسام واضحة.
            |2. days_summary.csv : ملخص يومي شامل (العادات، الفائتة، النسبة، الملاحظات، الوسائط).
            |3. entries.csv      : جدول بيانات العادات اليومي (يتضمن حقل missed).
            |4. data.json        : كامل البيانات المنظمة بصيغة JSON (v3) مع مسارات الوسائط.
            |5. photos/          : الصور اليومية.
            |6. audio/           : التسجيلات الصوتية اليومية.
            |7. doc_media/       : الصور والتسجيلات الصوتية المدمجة داخل المستندات.
            """.trimMargin()
        } else {
            """
            |Adaty Rohdaten-Export (v3) — Zeitraum: $scopeLabel
            |
            |Übersicht:
            |- Tage: $dayCount | Gewohnheiten: $habitCount | Einträge: $entryCount
            |- Notizen: $noteCount | Ziele: $goalCount | Dokumente: $docCount
            |- Erinnerungen: $reminderCount | Wecker: $alarmCount | Timer: $timerCount
            |- Fotos: $packedPhotoCount/$photoCount | Sprachaufnahmen: $packedVoiceCount/$voiceCount | Dokument-Medien: $packedDocMediaCount/$docMediaCount
            |
            |Inhalt dieses ZIP-Archivs (reine Rohdaten ohne Prompts):
            |1. report.md        : Strukturierter Rohdatenbericht in 10 Abschnitten.
            |2. days_summary.csv : Tagesübersicht inkl. verpasster Gewohnheiten, Notizen & Medien.
            |3. entries.csv      : Tägliche Gewohnheitstabelle (inkl. missed).
            |4. data.json        : Vollständige strukturierte Daten im JSON-Format (v3).
            |5. photos/          : Tagesfotos.
            |6. audio/           : Sprachnotizen.
            |7. doc_media/       : Eingebettete Bilder & Audioaufnahmen aus Dokumenten.
            """.trimMargin()
        }
    }

    private fun buildExportJson(
        snap: SnapshotData,
        entries: List<DayEntryEntity>,
        notes: List<DayNoteEntity>,
        goals: List<GoalEntity>,
        photos: List<DayPhotoEntity>,
        voices: List<VoiceNoteEntity>,
        freezes: List<StreakFreezeEntity>,
        photoArchiveMap: Map<Long, String>,
        voiceArchiveMap: Map<Long, String>,
        docMediaArchiveMap: Map<String, String>,
        scopeLabel: String,
        rangeStart: String,
        rangeEnd: String,
        isAllTime: Boolean
    ): JSONObject = JSONObject().apply {
        val photoPathMap = photos.mapNotNull { p -> photoArchiveMap[p.id]?.let { p.filePath to it } }.toMap()
        val voicePathMap = voices.mapNotNull { v -> voiceArchiveMap[v.id]?.let { v.filePath to it } }.toMap()
        put("app", "Adaty")
        put("exportVersion", 3)
        put("exportedAt", System.currentTimeMillis())
        put("scope", scopeLabel)
        put("rangeStart", rangeStart)
        put("rangeEnd", rangeEnd)
        put("isAllTime", isAllTime)
        put("settings", settingsToJson(snap.settings))
        put("slots", slotsToJson(snap.slots))
        put("habits", habitsToJson(snap.habits))
        put("entries", entriesToJson(entries))
        put("notes", notesToJson(notes))
        put("goals", goalsToJson(goals))
        put("documents", documentsToJson(snap.documents, docMediaArchiveMap))
        put("dayPhotos", dayPhotosToJson(photos, photoPathMap))
        put("voiceNotes", voicesToJson(voices, voicePathMap))
        put("freezes", freezesToJson(freezes))
        put("reminders", remindersToJson(snap.reminders, emptyMap()))
        put("clockAlarms", clockAlarmsToJson(snap.clockAlarms, emptyMap()))
        put("timers", timersToJson(snap.timers, emptyMap()))
        put("timerPresets", timerPresetsToJson(snap.timerPresets))
        put("worldCities", worldCitiesToJson(snap.worldCities))
    }

    private fun buildFullBackupJson(
        snap: SnapshotData,
        mediaMap: Map<String, String>
    ): JSONObject = JSONObject().apply {
        put("app", "Adaty")
        put("backupVersion", 3)
        put("createdAt", System.currentTimeMillis())
        put("settings", settingsToJson(snap.settings))
        put("slots", slotsToJson(snap.slots))
        put("habits", habitsToJson(snap.habits))
        put("entries", entriesToJson(snap.entries))
        put("notes", notesToJson(snap.notes))
        put("goals", goalsToJson(snap.goals))
        put("documents", documentsToJson(snap.documents, mediaMap))
        put("reminders", remindersToJson(snap.reminders, mediaMap))
        put("voiceNotes", voicesToJson(snap.voiceNotes, mediaMap))
        put("dayPhotos", dayPhotosToJson(snap.dayPhotos, mediaMap))
        put("freezes", freezesToJson(snap.freezes))
        put("clockAlarms", clockAlarmsToJson(snap.clockAlarms, mediaMap))
        put("timers", timersToJson(snap.timers, mediaMap))
        put("timerPresets", timerPresetsToJson(snap.timerPresets))
        put("worldCities", worldCitiesToJson(snap.worldCities))
    }

    private fun settingsToJson(s: AppSettings): JSONObject = JSONObject().apply {
        put("language", s.language.code)
        put("themeMode", s.themeMode.name)
        put("fontStyle", s.fontStyle.name)
        put("firstDayMode", s.firstDayMode.name)
        put("dayGoalsPosition", s.dayGoalsPosition.name)
        put("defaultSleepMinutes", s.defaultSleepMinutes)
        put("defaultWakeMinutes", s.defaultWakeMinutes)
        put("differentSleepPerDay", s.differentSleepPerDay)
        put("freezeMode", s.freezeMode.name)
        put("nightlySummaryEnabled", s.nightlySummaryEnabled)
        put("nightlySummaryMinutes", s.nightlySummaryMinutes)
        put("displayScalePreset", s.displayScalePreset.name)
        put("customUiScale", s.customUiScale.toDouble())
        put("customFontScale", s.customFontScale.toDouble())
        put("clockFaceStyle", s.clockFaceStyle.name)
        put("visibility", JSONObject().apply {
            put("showTopTimelineBar", s.visibility.showTopTimelineBar)
            put("showDayHeroCard", s.visibility.showDayHeroCard)
            put("showMascotCard", s.visibility.showMascotCard)
            put("showStreaksAndFreezes", s.visibility.showStreaksAndFreezes)
            put("showGoalsSection", s.visibility.showGoalsSection)
            put("showDayNoteCard", s.visibility.showDayNoteCard)
            put("showVoiceNotesSection", s.visibility.showVoiceNotesSection)
            put("showBottomMicButton", s.visibility.showBottomMicButton)
            put("showMonthQuickStrip", s.visibility.showMonthQuickStrip)
            put("showFloatingAddButton", s.visibility.showFloatingAddButton)
        })
        val perDayObj = JSONObject()
        s.perDaySleep.forEach { (day, sched) ->
            perDayObj.put(day.toString(), JSONObject().apply {
                put("sleep", sched.sleepMinutes)
                put("wake", sched.wakeMinutes)
            })
        }
        put("perDaySleep", perDayObj)
    }

    private fun parseSettings(obj: JSONObject?): AppSettings {
        if (obj == null) return AppSettings(onboardingCompleted = true)
        val defaultSleep = obj.optInt("defaultSleepMinutes", 23 * 60)
        val defaultWake = obj.optInt("defaultWakeMinutes", 6 * 60 + 30)
        val perDayObj = obj.optJSONObject("perDaySleep")
        val perDay = (1..7).associateWith { day ->
            val dObj = perDayObj?.optJSONObject(day.toString())
            SleepSchedule(
                sleepMinutes = dObj?.optInt("sleep", defaultSleep) ?: defaultSleep,
                wakeMinutes = dObj?.optInt("wake", defaultWake) ?: defaultWake
            )
        }
        val visObj = obj.optJSONObject("visibility")
        val visibility = UiVisibilitySettings(
            showTopTimelineBar = visObj?.optBoolean("showTopTimelineBar", true) ?: true,
            showDayHeroCard = visObj?.optBoolean("showDayHeroCard", true) ?: true,
            showMascotCard = visObj?.optBoolean("showMascotCard", true) ?: true,
            showStreaksAndFreezes = visObj?.optBoolean("showStreaksAndFreezes", true) ?: true,
            showGoalsSection = visObj?.optBoolean("showGoalsSection", true) ?: true,
            showDayNoteCard = visObj?.optBoolean("showDayNoteCard", true) ?: true,
            showVoiceNotesSection = visObj?.optBoolean("showVoiceNotesSection", true) ?: true,
            showBottomMicButton = visObj?.optBoolean("showBottomMicButton", true) ?: true,
            showMonthQuickStrip = visObj?.optBoolean("showMonthQuickStrip", true) ?: true,
            showFloatingAddButton = visObj?.optBoolean("showFloatingAddButton", true) ?: true
        )
        return AppSettings(
            language = AppLanguage.fromCode(obj.optString("language", "ar")),
            themeMode = runCatching { ThemeMode.valueOf(obj.optString("themeMode")) }.getOrDefault(ThemeMode.SYSTEM),
            fontStyle = AppFontStyle.fromName(obj.optString("fontStyle", AppFontStyle.ARTISTIC.name)),
            firstDayMode = runCatching { FirstDayMode.valueOf(obj.optString("firstDayMode")) }.getOrDefault(FirstDayMode.AUTO),
            dayGoalsPosition = runCatching { DayGoalsPosition.valueOf(obj.optString("dayGoalsPosition")) }.getOrDefault(DayGoalsPosition.TOP),
            defaultSleepMinutes = defaultSleep,
            defaultWakeMinutes = defaultWake,
            differentSleepPerDay = obj.optBoolean("differentSleepPerDay", false),
            perDaySleep = perDay,
            freezeMode = runCatching { FreezeMode.valueOf(obj.optString("freezeMode")) }.getOrDefault(FreezeMode.HYBRID),
            nightlySummaryEnabled = obj.optBoolean("nightlySummaryEnabled", true),
            nightlySummaryMinutes = obj.optInt("nightlySummaryMinutes", 21 * 60 + 30),
            onboardingCompleted = true,
            displayScalePreset = runCatching {
                DisplayScalePreset.valueOf(obj.optString("displayScalePreset"))
            }.getOrDefault(DisplayScalePreset.AUTO),
            customUiScale = DisplayScaleResolver.clampUiScale(obj.optDouble("customUiScale", 1.0).toFloat()),
            customFontScale = DisplayScaleResolver.clampFontScale(obj.optDouble("customFontScale", 1.0).toFloat()),
            clockFaceStyle = runCatching {
                ClockFaceStyle.valueOf(obj.optString("clockFaceStyle"))
            }.getOrDefault(ClockFaceStyle.DIGITAL_MODERN),
            visibility = visibility
        )
    }

    private fun slotsToJson(list: List<SlotEntity>) = JSONArray().apply {
        list.forEach { s ->
            put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("timeMinutes", s.timeMinutes)
                put("sortOrder", s.sortOrder)
                if (s.defaultKey != null) put("defaultKey", s.defaultKey)
            })
        }
    }

    private fun parseSlots(arr: JSONArray?): List<SlotEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            SlotEntity(
                id = o.getLong("id"),
                name = o.getString("name"),
                timeMinutes = o.getInt("timeMinutes"),
                sortOrder = o.optInt("sortOrder", i),
                defaultKey = if (o.has("defaultKey") && !o.isNull("defaultKey")) o.getString("defaultKey") else null
            )
        }
    }

    internal fun habitsToJson(list: List<HabitEntity>) = JSONArray().apply {
        list.forEach { h ->
            put(JSONObject().apply {
                put("id", h.id)
                put("name", h.name)
                put("type", h.type)
                put("iconKey", h.iconKey)
                put("colorHex", h.colorHex)
                put("slotId", h.slotId)
                put("sortOrder", h.sortOrder)
                put("active", h.active)
                put("createdAt", h.createdAt)
                if (h.targetValue != null) put("targetValue", h.targetValue)
                put("numberPresetsCsv", h.numberPresetsCsv)
                put("scope", h.scope)
                put("startDate", h.startDate)
                if (h.endDate != null) put("endDate", h.endDate)
                put("allDay", h.allDay)
                if (h.startMinutes != null) put("startMinutes", h.startMinutes)
                if (h.endMinutes != null) put("endMinutes", h.endMinutes)
                if (h.repeatType != null) put("repeatType", h.repeatType)
                put("repeatInterval", h.repeatInterval)
                put("repeatDaysMask", h.repeatDaysMask)
                put("repeatMonthlyMode", h.repeatMonthlyMode)
                put("repeatEndType", h.repeatEndType)
                if (h.repeatEndCount != null) put("repeatEndCount", h.repeatEndCount)
                put("excludedDatesCsv", h.excludedDatesCsv)
            })
        }
    }

    internal fun parseHabits(arr: JSONArray?): List<HabitEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val startMin = if (o.has("startMinutes") && !o.isNull("startMinutes")) o.getInt("startMinutes") else null
            val endMin = if (o.has("endMinutes") && !o.isNull("endMinutes")) o.getInt("endMinutes") else null
            val hasValidRange = startMin != null && endMin != null && endMin > startMin
            val resolvedAllDay = if (hasValidRange) false else o.optBoolean("allDay", true)
            HabitEntity(
                id = o.getLong("id"),
                name = o.getString("name"),
                type = o.optString("type", "CHECK"),
                iconKey = o.optString("iconKey", "star"),
                colorHex = o.optLong("colorHex", 0xFFFF6B35),
                slotId = o.getLong("slotId"),
                sortOrder = o.optInt("sortOrder", i),
                active = o.optBoolean("active", true),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                targetValue = if (o.has("targetValue") && !o.isNull("targetValue")) o.getDouble("targetValue") else null,
                numberPresetsCsv = o.optString("numberPresetsCsv", "5,10,15,20,30"),
                scope = o.optString("scope", "FROM_DATE"),
                startDate = o.getString("startDate"),
                endDate = if (o.has("endDate") && !o.isNull("endDate")) o.getString("endDate") else null,
                allDay = resolvedAllDay,
                startMinutes = startMin,
                endMinutes = endMin,
                repeatType = if (o.has("repeatType") && !o.isNull("repeatType")) o.getString("repeatType") else null,
                repeatInterval = o.optInt("repeatInterval", 1),
                repeatDaysMask = o.optInt("repeatDaysMask", 0),
                repeatMonthlyMode = o.optString("repeatMonthlyMode", "DAY_OF_MONTH"),
                repeatEndType = o.optString("repeatEndType", "NEVER"),
                repeatEndCount = if (o.has("repeatEndCount") && !o.isNull("repeatEndCount")) o.getInt("repeatEndCount") else null,
                excludedDatesCsv = o.optString("excludedDatesCsv", "")
            )
        }
    }

    internal fun entriesToJson(list: List<DayEntryEntity>) = JSONArray().apply {
        list.forEach { e ->
            put(JSONObject().apply {
                put("date", e.date)
                put("habitId", e.habitId)
                put("done", e.done)
                if (e.numberValue != null) put("numberValue", e.numberValue)
                put("missed", e.missed)
                put("updatedAt", e.updatedAt)
            })
        }
    }

    internal fun parseEntries(arr: JSONArray?): List<DayEntryEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            DayEntryEntity(
                date = o.getString("date"),
                habitId = o.getLong("habitId"),
                done = o.optBoolean("done", false),
                numberValue = if (o.has("numberValue") && !o.isNull("numberValue")) o.getDouble("numberValue") else null,
                missed = o.optBoolean("missed", false),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
            )
        }
    }

    private fun notesToJson(list: List<DayNoteEntity>) = JSONArray().apply {
        list.forEach { n ->
            put(JSONObject().apply {
                put("date", n.date)
                put("text", n.text)
                put("updatedAt", n.updatedAt)
            })
        }
    }

    private fun parseNotes(arr: JSONArray?): List<DayNoteEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            DayNoteEntity(
                date = o.getString("date"),
                text = o.getString("text"),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
            )
        }
    }

    private fun goalsToJson(list: List<GoalEntity>) = JSONArray().apply {
        list.forEach { g ->
            put(JSONObject().apply {
                put("id", g.id)
                put("scope", g.scope)
                put("periodKey", g.periodKey)
                put("text", g.text)
                put("done", g.done)
                put("sortOrder", g.sortOrder)
                if (g.parentGoalId != null) put("parentGoalId", g.parentGoalId)
                put("createdAt", g.createdAt)
                if (g.carriedOverFrom != null) put("carriedOverFrom", g.carriedOverFrom)
                if (g.category != null) put("category", g.category)
                if (g.targetDate != null) put("targetDate", g.targetDate)
                if (g.linkedGroupId != null) put("linkedGroupId", g.linkedGroupId)
            })
        }
    }

    private fun parseGoals(arr: JSONArray?): List<GoalEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            GoalEntity(
                id = o.getLong("id"),
                scope = o.getString("scope"),
                periodKey = o.getString("periodKey"),
                text = o.getString("text"),
                done = o.optBoolean("done", false),
                sortOrder = o.optInt("sortOrder", i),
                parentGoalId = if (o.has("parentGoalId") && !o.isNull("parentGoalId")) o.getLong("parentGoalId") else null,
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                carriedOverFrom = if (o.has("carriedOverFrom") && !o.isNull("carriedOverFrom")) o.getString("carriedOverFrom") else null,
                category = if (o.has("category") && !o.isNull("category")) o.getString("category") else null,
                targetDate = if (o.has("targetDate") && !o.isNull("targetDate")) o.getString("targetDate") else null,
                linkedGroupId = if (o.has("linkedGroupId") && !o.isNull("linkedGroupId")) o.getString("linkedGroupId") else null
            )
        }
    }

    internal fun remindersToJson(list: List<ReminderEntity>, mediaMap: Map<String, String>) = JSONArray().apply {
        list.forEach { r ->
            put(JSONObject().apply {
                put("id", r.id)
                put("habitId", r.habitId)
                put("timeMinutes", r.timeMinutes)
                put("daysOfWeekMask", r.daysOfWeekMask)
                put("enabled", r.enabled)
                put("soundType", r.soundType)
                r.soundUri?.let { put("soundUri", mediaMap[it] ?: it) }
                r.backgroundImageUri?.let { put("backgroundImageUri", mediaMap[it] ?: it) }
                put("snoozeMinutes", r.snoozeMinutes)
                put("vibrate", r.vibrate)
            })
        }
    }

    internal fun parseReminders(arr: JSONArray?, restoredFiles: Map<String, String>): List<ReminderEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val rawSound = if (o.has("soundUri") && !o.isNull("soundUri")) o.getString("soundUri") else null
            val rawBg = if (o.has("backgroundImageUri") && !o.isNull("backgroundImageUri")) o.getString("backgroundImageUri") else null
            ReminderEntity(
                id = o.getLong("id"),
                habitId = o.getLong("habitId"),
                timeMinutes = o.getInt("timeMinutes"),
                daysOfWeekMask = o.optInt("daysOfWeekMask", ReminderEntity.ALL_DAYS_MASK),
                enabled = o.optBoolean("enabled", true),
                soundType = o.optString("soundType", "SYSTEM"),
                soundUri = rawSound?.let { restoredFiles[it] ?: it },
                backgroundImageUri = rawBg?.let { restoredFiles[it] ?: it },
                snoozeMinutes = o.optInt("snoozeMinutes", 10),
                vibrate = o.optBoolean("vibrate", true)
            )
        }
    }

    private fun voicesToJson(list: List<VoiceNoteEntity>, mediaMap: Map<String, String>) = JSONArray().apply {
        list.forEach { v ->
            put(JSONObject().apply {
                put("id", v.id)
                put("date", v.date)
                put("title", v.title)
                put("filePath", mediaMap[v.filePath] ?: v.filePath)
                put("durationMs", v.durationMs)
                put("createdAt", v.createdAt)
            })
        }
    }

    private fun parseVoiceNotes(arr: JSONArray?, restoredFiles: Map<String, String>): List<VoiceNoteEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val rawPath = o.getString("filePath")
            VoiceNoteEntity(
                id = o.getLong("id"),
                date = o.getString("date"),
                title = o.getString("title"),
                filePath = restoredFiles[rawPath] ?: rawPath,
                durationMs = o.optLong("durationMs", 0L),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }

    private fun dayPhotosToJson(list: List<DayPhotoEntity>, mediaMap: Map<String, String>) = JSONArray().apply {
        list.forEach { p ->
            put(JSONObject().apply {
                put("id", p.id)
                put("date", p.date)
                put("title", p.title)
                put("filePath", mediaMap[p.filePath] ?: p.filePath)
                put("createdAt", p.createdAt)
            })
        }
    }

    private fun parseDayPhotos(arr: JSONArray?, restoredFiles: Map<String, String>): List<DayPhotoEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val rawPath = o.getString("filePath")
            DayPhotoEntity(
                id = o.getLong("id"),
                date = o.getString("date"),
                title = o.optString("title", ""),
                filePath = restoredFiles[rawPath] ?: rawPath,
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }

    private fun freezesToJson(list: List<StreakFreezeEntity>) = JSONArray().apply {
        list.forEach { f ->
            put(JSONObject().apply {
                put("date", f.date)
                put("habitId", f.habitId)
                put("createdAt", f.createdAt)
            })
        }
    }

    private fun parseFreezes(arr: JSONArray?): List<StreakFreezeEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            StreakFreezeEntity(
                date = o.getString("date"),
                habitId = o.getLong("habitId"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }

    private fun clockAlarmsToJson(list: List<ClockAlarmEntity>, mediaMap: Map<String, String>) = JSONArray().apply {
        list.forEach { a ->
            put(JSONObject().apply {
                put("id", a.id)
                put("timeMinutes", a.timeMinutes)
                put("daysOfWeekMask", a.daysOfWeekMask)
                put("enabled", a.enabled)
                put("label", a.label)
                put("emoji", a.emoji)
                put("soundType", a.soundType)
                a.soundUri?.let { put("soundUri", mediaMap[it] ?: it) }
                a.backgroundImageUri?.let { put("backgroundImageUri", mediaMap[it] ?: it) }
                put("vibrate", a.vibrate)
                put("gradualVolume", a.gradualVolume)
                put("snoozeMinutes", a.snoozeMinutes)
                put("snoozeMaxCount", a.snoozeMaxCount)
                put("skipNext", a.skipNext)
                if (a.linkedHabitId != null) put("linkedHabitId", a.linkedHabitId)
                put("createdAt", a.createdAt)
            })
        }
    }

    private fun parseClockAlarms(arr: JSONArray?, restoredFiles: Map<String, String>): List<ClockAlarmEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val rawSound = if (o.has("soundUri") && !o.isNull("soundUri")) o.getString("soundUri") else null
            val rawBg = if (o.has("backgroundImageUri") && !o.isNull("backgroundImageUri")) o.getString("backgroundImageUri") else null
            ClockAlarmEntity(
                id = o.getLong("id"),
                timeMinutes = o.getInt("timeMinutes"),
                daysOfWeekMask = o.optInt("daysOfWeekMask", 0),
                enabled = o.optBoolean("enabled", true),
                label = o.optString("label", ""),
                emoji = o.optString("emoji", "⏰"),
                soundType = o.optString("soundType", "SYSTEM"),
                soundUri = rawSound?.let { restoredFiles[it] ?: it },
                backgroundImageUri = rawBg?.let { restoredFiles[it] ?: it },
                vibrate = o.optBoolean("vibrate", true),
                gradualVolume = o.optBoolean("gradualVolume", false),
                snoozeMinutes = o.optInt("snoozeMinutes", 10),
                snoozeMaxCount = o.optInt("snoozeMaxCount", 3),
                skipNext = o.optBoolean("skipNext", false),
                linkedHabitId = if (o.has("linkedHabitId") && !o.isNull("linkedHabitId")) o.getLong("linkedHabitId") else null,
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }

    private fun timerPresetsToJson(list: List<TimerPresetEntity>) = JSONArray().apply {
        list.forEach { p ->
            put(JSONObject().apply {
                put("id", p.id)
                put("label", p.label)
                put("durationSeconds", p.durationSeconds)
                put("sortOrder", p.sortOrder)
            })
        }
    }

    private fun parseTimerPresets(arr: JSONArray?): List<TimerPresetEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            TimerPresetEntity(
                id = o.getLong("id"),
                label = o.optString("label", ""),
                durationSeconds = o.optLong("durationSeconds", 300L),
                sortOrder = o.optInt("sortOrder", i)
            )
        }
    }

    private fun worldCitiesToJson(list: List<WorldCityEntity>) = JSONArray().apply {
        list.forEach { c ->
            put(JSONObject().apply {
                put("id", c.id)
                put("cityKey", c.cityKey)
                put("nameAr", c.nameAr)
                put("nameDe", c.nameDe)
                put("countryAr", c.countryAr)
                put("countryDe", c.countryDe)
                put("timeZoneId", c.timeZoneId)
                put("sortOrder", c.sortOrder)
            })
        }
    }

    private fun parseWorldCities(arr: JSONArray?): List<WorldCityEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            WorldCityEntity(
                id = o.getLong("id"),
                cityKey = o.getString("cityKey"),
                nameAr = o.optString("nameAr", ""),
                nameDe = o.optString("nameDe", ""),
                countryAr = o.optString("countryAr", ""),
                countryDe = o.optString("countryDe", ""),
                timeZoneId = o.getString("timeZoneId"),
                sortOrder = o.optInt("sortOrder", i)
            )
        }
    }

    private fun timersToJson(list: List<TimerEntity>, mediaMap: Map<String, String>) = JSONArray().apply {
        list.forEach { t ->
            put(JSONObject().apply {
                put("id", t.id)
                put("label", t.label)
                put("totalDurationMs", t.totalDurationMs)
                put("remainingMs", t.remainingMs)
                if (t.endAtEpochMs != null) put("endAtEpochMs", t.endAtEpochMs)
                put("isRunning", t.isRunning)
                put("soundType", t.soundType)
                t.soundUri?.let { put("soundUri", mediaMap[it] ?: it) }
                put("createdAt", t.createdAt)
            })
        }
    }

    private fun parseTimers(arr: JSONArray?, restoredFiles: Map<String, String>): List<TimerEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val rawSound = if (o.has("soundUri") && !o.isNull("soundUri")) o.getString("soundUri") else null
            TimerEntity(
                id = o.getLong("id"),
                label = o.optString("label", ""),
                totalDurationMs = o.optLong("totalDurationMs", 60_000L),
                remainingMs = o.optLong("remainingMs", o.optLong("totalDurationMs", 60_000L)),
                endAtEpochMs = if (o.has("endAtEpochMs") && !o.isNull("endAtEpochMs")) o.getLong("endAtEpochMs") else null,
                isRunning = false, // Restored timers stay paused to prevent stale immediate triggers
                soundType = o.optString("soundType", "SYSTEM"),
                soundUri = rawSound?.let { restoredFiles[it] ?: it },
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }

    private fun documentsToJson(list: List<DocumentEntity>, mediaMap: Map<String, String>) = JSONArray().apply {
        list.forEach { d ->
            put(JSONObject().apply {
                put("id", d.id)
                put("title", d.title)
                put("content", RichNoteCodec.remapMediaPaths(d.content, mediaMap))
                put("category", d.category)
                put("createdAt", d.createdAt)
                put("updatedAt", d.updatedAt)
                put("pinned", d.pinned)
                put("repeatType", d.repeatType)
                put("repeatInterval", d.repeatInterval)
                put("repeatDaysMask", d.repeatDaysMask)
                if (d.startDate != null) put("startDate", d.startDate)
                if (d.endDate != null) put("endDate", d.endDate)
                put("excludedDatesCsv", d.excludedDatesCsv)
            })
        }
    }

    private fun parseDocuments(arr: JSONArray?, restoredFiles: Map<String, String>): List<DocumentEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val rawContent = o.optString("content", "")
            DocumentEntity(
                id = o.getLong("id"),
                title = o.optString("title", ""),
                content = RichNoteCodec.remapMediaPaths(rawContent, restoredFiles),
                category = o.optString("category", ""),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                pinned = o.optBoolean("pinned", false),
                repeatType = o.optString("repeatType", "NONE"),
                repeatInterval = o.optInt("repeatInterval", 1),
                repeatDaysMask = o.optInt("repeatDaysMask", 0),
                startDate = if (o.has("startDate") && !o.isNull("startDate")) o.getString("startDate") else null,
                endDate = if (o.has("endDate") && !o.isNull("endDate")) o.getString("endDate") else null,
                excludedDatesCsv = o.optString("excludedDatesCsv", "")
            )
        }
    }

    private fun writeZipText(zos: ZipOutputStream, entryName: String, content: String) {
        val entry = ZipEntry(entryName).apply { method = ZipEntry.DEFLATED }
        zos.putNextEntry(entry)
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    internal fun writeZipFile(
        zos: ZipOutputStream,
        entryName: String,
        file: File,
        buffer: ByteArray = ByteArray(IO_BUFFER_SIZE)
    ) {
        val useStored = isAlreadyCompressedMedia(entryName)
        val entry = ZipEntry(entryName)
        if (useStored) {
            val crc = CRC32()
            var size = 0L
            BufferedInputStream(file.inputStream(), IO_BUFFER_SIZE).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    crc.update(buffer, 0, read)
                    size += read
                }
            }
            entry.method = ZipEntry.STORED
            entry.size = size
            entry.compressedSize = size
            entry.crc = crc.value
        } else {
            entry.method = ZipEntry.DEFLATED
        }
        zos.putNextEntry(entry)
        BufferedInputStream(file.inputStream(), IO_BUFFER_SIZE).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                zos.write(buffer, 0, read)
            }
        }
        zos.closeEntry()
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.trim()
            .replace(Regex("[^\\p{L}\\p{N}_-]+"), "_")
            .trim('_')
            .take(32)
    }
}
