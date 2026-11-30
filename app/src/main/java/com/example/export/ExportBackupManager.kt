package com.example.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.example.alarm.AlarmScheduler
import com.example.data.AdatyDatabase
import com.example.data.AdatyRepository
import com.example.data.AppLanguage
import com.example.data.AppSettings
import com.example.data.ClockAlarmEntity
import com.example.data.DayEntryEntity
import com.example.data.DayGoalsPosition
import com.example.data.DayNoteEntity
import com.example.data.DisplayScalePreset
import com.example.data.DisplayScaleResolver
import com.example.data.FirstDayMode
import com.example.data.FreezeMode
import com.example.data.GoalEntity
import com.example.data.HabitEntity
import com.example.data.ReminderEntity
import com.example.data.SettingsStore
import com.example.data.SleepSchedule
import com.example.data.SlotEntity
import com.example.data.StreakFreezeEntity
import com.example.data.ThemeMode
import com.example.data.TimerPresetEntity
import com.example.data.UiVisibilitySettings
import com.example.data.VoiceNoteEntity
import com.example.data.WorldCityEntity
import com.example.localization.stringsFor
import com.example.stats.StatsEngine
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
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt

enum class ExportScope { ALL, MONTH, LAST_30_DAYS }

object ExportBackupManager {

    private data class SnapshotData(
        val settings: AppSettings,
        val slots: List<SlotEntity>,
        val habits: List<HabitEntity>,
        val entries: List<DayEntryEntity>,
        val notes: List<DayNoteEntity>,
        val goals: List<GoalEntity>,
        val reminders: List<ReminderEntity>,
        val voiceNotes: List<VoiceNoteEntity>,
        val freezes: List<StreakFreezeEntity>,
        val clockAlarms: List<ClockAlarmEntity>,
        val timerPresets: List<TimerPresetEntity>,
        val worldCities: List<WorldCityEntity>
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
            freezes = db.streakFreezeDao().getAll(),
            clockAlarms = db.clockAlarmDao().getAll(),
            timerPresets = db.timerPresetDao().getAll(),
            worldCities = db.worldCityDao().getAll()
        )
    }

    private fun dateMatchesScope(dateIso: String, scope: ExportScope, monthKey: MonthKey): Boolean {
        return when (scope) {
            ExportScope.ALL -> true
            ExportScope.MONTH -> dateIso.startsWith(monthKey.toIsoString())
            ExportScope.LAST_30_DAYS -> {
                val minDate = DateKey.today().plusDays(-29).toIsoString()
                dateIso >= minDate
            }
        }
    }

    /**
     * Builds the ready-to-paste "Copy for AI" prompt + markdown report (100% offline).
     */
    suspend fun buildCopyForAiText(
        db: AdatyDatabase,
        settingsStore: SettingsStore,
        scope: ExportScope,
        monthKey: MonthKey
    ): String = withContext(Dispatchers.IO) {
        val snap = readSnapshot(db, settingsStore)
        val strings = stringsFor(snap.settings.language)
        val reportMd = buildMarkdownReport(snap, scope, monthKey, strings.language)

        val promptHeader = if (snap.settings.language == AppLanguage.AR) {
            """
            |أنت مدرب عادات شخصي عملي ومتعاطف. حلّل بيانات عاداتي وأهدافي وملاحظاتي التالية بدقة، ثم قدّم لي:
            |1. أهم 3 أنماط (نقاط قوتي وأوقات التراجع).
            |2. تحليل أسباب الأيام الضعيفة بناءً على الملاحظات والفترات.
            |3. خطة عملية بسيطة من 3 خطوات للأسبوع القادم.
            |تكلّم معي بعربية بسيطة وواضحة ومباشرة.
            |
            |---
            |
            """.trimMargin()
        } else {
            """
            |Du bist ein pragmatischer, motivierender Gewohnheits-Coach. Analysiere meine folgenden Gewohnheitsdaten, Ziele und Notizen und gib mir:
            |1. Die 3 wichtigsten Muster (Stärken & schwache Phasen).
            |2. Mögliche Ursachen für schwache Tage anhand der Notizen.
            |3. Einen einfachen 3-Schritte-Plan für die nächste Woche.
            |Antworte klar, freundlich und auf Deutsch.
            |
            |---
            |
            """.trimMargin()
        }
        promptHeader + reportMd
    }

    /**
     * Creates a clean ZIP export package in cacheDir/exports/ and returns the File ready for FileProvider sharing.
     */
    suspend fun createExportZip(
        context: Context,
        db: AdatyDatabase,
        settingsStore: SettingsStore,
        scope: ExportScope,
        monthKey: MonthKey
    ): File = withContext(Dispatchers.IO) {
        val snap = readSnapshot(db, settingsStore)
        val filteredEntries = snap.entries.filter { dateMatchesScope(it.date, scope, monthKey) }
        val filteredNotes = snap.notes.filter { dateMatchesScope(it.date, scope, monthKey) }
        val filteredVoices = snap.voiceNotes.filter { dateMatchesScope(it.date, scope, monthKey) }
        val filteredFreezes = snap.freezes.filter { dateMatchesScope(it.date, scope, monthKey) }

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        // Clean old temp export zips
        exportDir.listFiles()?.forEach { if (it.name.endsWith(".zip")) it.delete() }

        val scopeLabel = when (scope) {
            ExportScope.ALL -> "all"
            ExportScope.MONTH -> monthKey.toIsoString()
            ExportScope.LAST_30_DAYS -> "last30days"
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val zipFile = File(exportDir, "adaty_export_${scopeLabel}_$stamp.zip")

        ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
            // 1. README.txt
            writeZipText(zos, "README.txt", buildReadmeTxt(scopeLabel, snap.settings.language))

            // 2. report.md
            writeZipText(zos, "report.md", buildMarkdownReport(snap, scope, monthKey, snap.settings.language))

            // 3. entries.csv (UTF-8 with BOM for Excel Arabic support)
            writeZipText(zos, "entries.csv", buildEntriesCsv(snap, filteredEntries, filteredNotes))

            // 4. data.json
            val jsonObj = buildExportJson(
                snap = snap,
                entries = filteredEntries,
                notes = filteredNotes,
                voices = filteredVoices,
                freezes = filteredFreezes,
                scopeLabel = scopeLabel
            )
            writeZipText(zos, "data.json", jsonObj.toString(2))

            // 5. audio/ folder with YYYY-MM-DD_HH-mm_title.m4a
            val usedNames = mutableSetOf<String>()
            val timeFmt = SimpleDateFormat("HH-mm", Locale.US)
            for (v in filteredVoices) {
                val src = File(v.filePath)
                if (!src.exists() || !src.isFile) continue
                val hhmm = timeFmt.format(Date(v.createdAt))
                val safeTitle = sanitizeFileName(v.title).ifBlank { "voice" }
                var candidate = "audio/${v.date}_${hhmm}_${safeTitle}.m4a"
                var suffix = 2
                while (candidate in usedNames) {
                    candidate = "audio/${v.date}_${hhmm}_${safeTitle}_$suffix.m4a"
                    suffix++
                }
                usedNames.add(candidate)
                writeZipFile(zos, candidate, src)
            }
        }
        zipFile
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

        val backupJson = buildFullBackupJson(snap, mediaMap)

        val outStream = context.contentResolver.openOutputStream(destUri)
            ?: throw IllegalStateException("Unable to open backup destination")

        ZipOutputStream(BufferedOutputStream(outStream)).use { zos ->
            writeZipText(zos, "backup.json", backupJson.toString(2))
            val packedEntries = mutableSetOf<String>()
            for ((rel, file) in filesToPack) {
                if (packedEntries.add(rel)) {
                    writeZipFile(zos, rel, file)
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
        val alarmMediaDir = File(context.filesDir, "alarm_media").apply { mkdirs() }

        var backupJsonText: String? = null
        val restoredFiles = mutableMapOf<String, String>() // zipRelPath -> new absPath

        ZipInputStream(inStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name
                if (!entry.isDirectory && !name.contains("..")) {
                    when {
                        name == "backup.json" -> {
                            val baos = ByteArrayOutputStream()
                            zis.copyTo(baos)
                            backupJsonText = baos.toString(Charsets.UTF_8.name())
                        }
                        name.startsWith("audio/") -> {
                            val fileName = File(name).name
                            if (fileName.isNotBlank()) {
                                val dest = File(voiceDir, fileName)
                                FileOutputStream(dest).use { zis.copyTo(it) }
                                restoredFiles[name] = dest.absolutePath
                            }
                        }
                        name.startsWith("alarm_media/") -> {
                            val fileName = File(name).name
                            if (fileName.isNotBlank()) {
                                val dest = File(alarmMediaDir, fileName)
                                FileOutputStream(dest).use { zis.copyTo(it) }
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
        val freezes = parseFreezes(root.optJSONArray("freezes"))
        val clockAlarms = parseClockAlarms(root.optJSONArray("clockAlarms"), restoredFiles)
        val timerPresets = parseTimerPresets(root.optJSONArray("timerPresets"))
        val worldCities = parseWorldCities(root.optJSONArray("worldCities"))
        val settings = parseSettings(root.optJSONObject("settings"))

        // Replace Room data atomically in foreign-key-safe order
        db.withTransaction {
            db.streakFreezeDao().deleteAll()
            db.reminderDao().deleteAll()
            db.dayEntryDao().deleteAll()
            db.dayNoteDao().deleteAll()
            db.voiceNoteDao().deleteAll()
            db.goalDao().deleteAll()
            db.habitDao().deleteAll()
            db.slotDao().deleteAll()
            db.clockAlarmDao().deleteAll()
            db.timerPresetDao().deleteAll()
            db.worldCityDao().deleteAll()

            if (slots.isNotEmpty()) db.slotDao().insertAll(slots)
            if (habits.isNotEmpty()) db.habitDao().insertAll(habits)
            if (entries.isNotEmpty()) db.dayEntryDao().insertAll(entries)
            if (notes.isNotEmpty()) db.dayNoteDao().insertAll(notes)
            if (goals.isNotEmpty()) db.goalDao().insertAll(goals)
            if (reminders.isNotEmpty()) db.reminderDao().insertAll(reminders)
            if (voices.isNotEmpty()) db.voiceNoteDao().insertAll(voices)
            if (freezes.isNotEmpty()) db.streakFreezeDao().insertAll(freezes)
            if (clockAlarms.isNotEmpty()) db.clockAlarmDao().insertAll(clockAlarms)
            if (timerPresets.isNotEmpty()) db.timerPresetDao().insertAll(timerPresets)
            if (worldCities.isNotEmpty()) db.worldCityDao().insertAll(worldCities)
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

    private fun buildMarkdownReport(
        snap: SnapshotData,
        scope: ExportScope,
        monthKey: MonthKey,
        language: AppLanguage
    ): String {
        val strings = stringsFor(language)
        val entriesByDate = snap.entries.groupBy { it.date }.mapValues { (_, l) -> l.associateBy { it.habitId } }
        val notesByDate = snap.notes.associate { it.date to it.text }
        val voicesByDate = snap.voiceNotes.groupBy { it.date }
        val stats = StatsEngine.computeMonthStats(
            monthKey = monthKey,
            slots = snap.slots,
            habits = snap.habits,
            entriesByDate = entriesByDate,
            notesByDate = notesByDate,
            voiceNotesByDate = voicesByDate,
            goals = snap.goals,
            freezes = snap.freezes,
            startIsoDay = snap.settings.resolvedStartIsoDay(),
            strings = strings
        )

        val sb = StringBuilder()
        val isAr = language == AppLanguage.AR
        val scopeName = when (scope) {
            ExportScope.ALL -> if (isAr) "كل البيانات" else "Alle Daten"
            ExportScope.MONTH -> "${strings.monthName(monthKey.month)} ${monthKey.year}"
            ExportScope.LAST_30_DAYS -> if (isAr) "آخر 30 يوم" else "Letzte 30 Tage"
        }

        sb.appendLine("# ${strings.appName} — $scopeName")
        sb.appendLine()
        sb.appendLine("## ${strings.statsOverallRate}: ${(stats.overallRate * 100).roundToInt()}% (${stats.totalCompletedChecks}/${stats.totalScheduledChecks})")
        sb.appendLine()

        if (stats.conclusions.isNotEmpty()) {
            sb.appendLine("### ${strings.statsConclusionsTitle}")
            stats.conclusions.forEach { sb.appendLine("- $it") }
            sb.appendLine()
        }

        if (stats.bestHabits.isNotEmpty()) {
            sb.appendLine("### ${strings.statsBestHabits}")
            stats.bestHabits.forEach {
                sb.appendLine("- **${it.habit.name}**: ${(it.rate * 100).roundToInt()}% (${it.completedDays}/${it.totalDays}) | ${strings.statsLongestStreaks}: ${it.longestStreak}")
            }
            sb.appendLine()
        }

        if (stats.slotStats.any { it.total > 0 }) {
            sb.appendLine("### ${strings.statsWeakPeriods}")
            stats.slotStats.filter { it.total > 0 }.forEach {
                sb.appendLine("- ${it.displayName} (${formatTimeMinutes(it.slot.timeMinutes)}): ${(it.rate * 100).roundToInt()}% (${it.completed}/${it.total})")
            }
            sb.appendLine()
        }

        // Goals
        val monthGoals = snap.goals.filter { it.scope == "MONTH" && (scope == ExportScope.ALL || it.periodKey == monthKey.toIsoString()) }
        if (monthGoals.isNotEmpty()) {
            sb.appendLine("### ${strings.monthGoals}")
            monthGoals.forEach { g ->
                sb.appendLine("- [${if (g.done) "x" else " "}] ${g.text} (${g.periodKey})")
            }
            sb.appendLine()
        }

        // Daily log (notes + scores)
        val filteredDates = snap.entries.map { it.date }
            .plus(snap.notes.map { it.date })
            .plus(snap.voiceNotes.map { it.date })
            .filter { dateMatchesScope(it, scope, monthKey) }
            .distinct()
            .sorted()

        if (filteredDates.isNotEmpty()) {
            sb.appendLine(if (isAr) "### سجل الأيام والملاحظات" else "### Tagesverlauf & Notizen")
            sb.appendLine("| Date | Score | Done | Note | Voice |")
            sb.appendLine("|---|---|---|---|---|")
            for (iso in filteredDates) {
                val summary = AdatyRepository.computeDaySummary(iso, snap.habits, entriesByDate[iso].orEmpty())
                val pct = if (summary.totalHabits > 0) "${(summary.score * 100).roundToInt()}%" else "-"
                val note = notesByDate[iso].orEmpty().replace("\n", " ").replace("|", "/")
                val vCount = voicesByDate[iso]?.size ?: 0
                sb.appendLine("| $iso | $pct | ${summary.completedHabits}/${summary.totalHabits} | $note | $vCount |")
            }
        }
        return sb.toString()
    }

    private fun buildEntriesCsv(
        snap: SnapshotData,
        entries: List<DayEntryEntity>,
        notes: List<DayNoteEntity>
    ): String {
        val habitsById = snap.habits.associateBy { it.id }
        val slotsById = snap.slots.associateBy { it.id }
        val notesByDate = notes.associate { it.date to it.text }
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for proper Arabic display in Excel
        sb.appendLine("date,habit_id,habit_name,habit_type,slot_name,done,number_value,target_value,day_note")
        for (e in entries.sortedWith(compareBy({ it.date }, { it.habitId }))) {
            val h = habitsById[e.habitId]
            val slot = h?.let { slotsById[it.slotId] }
            sb.append(csvEsc(e.date)).append(',')
            sb.append(e.habitId).append(',')
            sb.append(csvEsc(h?.name.orEmpty())).append(',')
            sb.append(csvEsc(h?.type.orEmpty())).append(',')
            sb.append(csvEsc(slot?.name.orEmpty())).append(',')
            sb.append(if (e.done) "1" else "0").append(',')
            sb.append(e.numberValue?.let { formatNumberClean(it) }.orEmpty()).append(',')
            sb.append(h?.targetValue?.let { formatNumberClean(it) }.orEmpty()).append(',')
            sb.appendLine(csvEsc(notesByDate[e.date].orEmpty()))
        }
        return sb.toString()
    }

    private fun csvEsc(raw: String): String {
        val cleaned = raw.replace("\r\n", " ").replace("\n", " ")
        return if (cleaned.contains(',') || cleaned.contains('"')) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else cleaned
    }

    private fun buildReadmeTxt(scopeLabel: String, language: AppLanguage): String {
        return if (language == AppLanguage.AR) {
            """
            |حزمة تصدير تطبيق عاداتي (Adaty) — النطاق: $scopeLabel
            |
            |محتويات هذا الملف المضغوط:
            |1. report.md   : تقرير مقروء ومختصر جاهز للقراءة أو الرفع لأي ذكاء اصطناعي (ChatGPT / Claude).
            |2. entries.csv : جدول بيانات العادات اليومي قابل للفتح في Excel أو Google Sheets.
            |3. data.json   : كل البيانات المنظمة بصيغة JSON (العادات، الفترات، الأهداف، الملاحظات، التجميدات، التسجيلات).
            |4. audio/      : جميع التسجيلات الصوتية بصيغة .m4a مرتبة بالتاريخ والوقت والاسم.
            """.trimMargin()
        } else {
            """
            |Adaty Export-Paket — Zeitraum: $scopeLabel
            |
            |Inhalt dieses ZIP-Archivs:
            |1. report.md   : Lesbare Zusammenfassung, ideal zum Lesen oder für KI (ChatGPT / Claude).
            |2. entries.csv : Tägliche Gewohnheitstabelle für Excel oder Google Sheets.
            |3. data.json   : Vollständige strukturierte Daten im JSON-Format.
            |4. audio/      : Alle Sprachnotizen (.m4a) sortiert nach Datum, Uhrzeit und Titel.
            """.trimMargin()
        }
    }

    private fun buildExportJson(
        snap: SnapshotData,
        entries: List<DayEntryEntity>,
        notes: List<DayNoteEntity>,
        voices: List<VoiceNoteEntity>,
        freezes: List<StreakFreezeEntity>,
        scopeLabel: String
    ): JSONObject = JSONObject().apply {
        put("app", "Adaty")
        put("exportedAt", System.currentTimeMillis())
        put("scope", scopeLabel)
        put("slots", slotsToJson(snap.slots))
        put("habits", habitsToJson(snap.habits))
        put("entries", entriesToJson(entries))
        put("notes", notesToJson(notes))
        put("goals", goalsToJson(snap.goals))
        put("voiceNotes", voicesToJson(voices, emptyMap()))
        put("freezes", freezesToJson(freezes))
    }

    private fun buildFullBackupJson(
        snap: SnapshotData,
        mediaMap: Map<String, String>
    ): JSONObject = JSONObject().apply {
        put("app", "Adaty")
        put("backupVersion", 1)
        put("createdAt", System.currentTimeMillis())
        put("settings", settingsToJson(snap.settings))
        put("slots", slotsToJson(snap.slots))
        put("habits", habitsToJson(snap.habits))
        put("entries", entriesToJson(snap.entries))
        put("notes", notesToJson(snap.notes))
        put("goals", goalsToJson(snap.goals))
        put("reminders", remindersToJson(snap.reminders, mediaMap))
        put("voiceNotes", voicesToJson(snap.voiceNotes, mediaMap))
        put("freezes", freezesToJson(snap.freezes))
        put("clockAlarms", clockAlarmsToJson(snap.clockAlarms, mediaMap))
        put("timerPresets", timerPresetsToJson(snap.timerPresets))
        put("worldCities", worldCitiesToJson(snap.worldCities))
    }

    private fun settingsToJson(s: AppSettings): JSONObject = JSONObject().apply {
        put("language", s.language.code)
        put("themeMode", s.themeMode.name)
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

    private fun habitsToJson(list: List<HabitEntity>) = JSONArray().apply {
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
            })
        }
    }

    private fun parseHabits(arr: JSONArray?): List<HabitEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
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
                endDate = if (o.has("endDate") && !o.isNull("endDate")) o.getString("endDate") else null
            )
        }
    }

    private fun entriesToJson(list: List<DayEntryEntity>) = JSONArray().apply {
        list.forEach { e ->
            put(JSONObject().apply {
                put("date", e.date)
                put("habitId", e.habitId)
                put("done", e.done)
                if (e.numberValue != null) put("numberValue", e.numberValue)
                put("updatedAt", e.updatedAt)
            })
        }
    }

    private fun parseEntries(arr: JSONArray?): List<DayEntryEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            DayEntryEntity(
                date = o.getString("date"),
                habitId = o.getLong("habitId"),
                done = o.optBoolean("done", false),
                numberValue = if (o.has("numberValue") && !o.isNull("numberValue")) o.getDouble("numberValue") else null,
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
                targetDate = if (o.has("targetDate") && !o.isNull("targetDate")) o.getString("targetDate") else null
            )
        }
    }

    private fun remindersToJson(list: List<ReminderEntity>, mediaMap: Map<String, String>) = JSONArray().apply {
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
            })
        }
    }

    private fun parseReminders(arr: JSONArray?, restoredFiles: Map<String, String>): List<ReminderEntity> {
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
                snoozeMinutes = o.optInt("snoozeMinutes", 10)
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

    private fun writeZipText(zos: ZipOutputStream, entryName: String, content: String) {
        zos.putNextEntry(ZipEntry(entryName))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun writeZipFile(zos: ZipOutputStream, entryName: String, file: File) {
        zos.putNextEntry(ZipEntry(entryName))
        file.inputStream().use { it.copyTo(zos) }
        zos.closeEntry()
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.trim()
            .replace(Regex("[^\\p{L}\\p{N}_-]+"), "_")
            .trim('_')
            .take(32)
    }
}
