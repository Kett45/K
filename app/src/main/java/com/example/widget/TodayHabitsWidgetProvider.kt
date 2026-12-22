package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.core.content.ContextCompat
import com.example.AdatyApplication
import com.example.R
import com.example.data.AdatyDatabase
import com.example.data.AdatyRepository
import com.example.data.AppSettings
import com.example.data.HabitEntity
import com.example.data.HabitType
import com.example.data.SettingsStore
import com.example.localization.localizedSlotName
import com.example.localization.stringsFor
import com.example.util.DateKey
import com.example.util.formatNumberClean
import com.example.util.formatTimeMinutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.ConcurrentHashMap

class TodayHabitsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgetsSync(context, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_HABIT_CLICK) {
            val habitId = intent.getLongExtra(EXTRA_HABIT_ID, -1L)
            val habitType = intent.getStringExtra(EXTRA_HABIT_TYPE) ?: HabitType.CHECK.name
            val dateIso = intent.getStringExtra(EXTRA_DATE_ISO) ?: DateKey.today().toIsoString()
            val rowAction = intent.getStringExtra(EXTRA_ROW_ACTION) ?: ROW_ACTION_DONE
            if (habitId <= 0L) return

            if (rowAction == ROW_ACTION_DISMISS) {
                val pendingResult = goAsync()
                val appContext = context.applicationContext
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = appContext as? AdatyApplication
                        val db = app?.database ?: AdatyDatabase.getInstance(appContext)
                        val settingsStore = app?.settingsStore ?: SettingsStore(appContext)
                        val repo = app?.repository ?: AdatyRepository(appContext, db, settingsStore)

                        justCheckedDates.remove(habitId)
                        repo.markHabitMissed(dateIso, habitId, missed = true, refreshWidgets = false)

                        val mgr = AppWidgetManager.getInstance(appContext)
                        val widgetIds = mgr.getAppWidgetIds(
                            android.content.ComponentName(appContext, TodayHabitsWidgetProvider::class.java)
                        )
                        if (widgetIds.isNotEmpty()) {
                            updateWidgetsSync(appContext, mgr, widgetIds)
                            mgr.notifyAppWidgetViewDataChanged(widgetIds, R.id.list_today_habits)
                        }
                        val monthIds = mgr.getAppWidgetIds(
                            android.content.ComponentName(appContext, MonthCalendarWidgetProvider::class.java)
                        )
                        if (monthIds.isNotEmpty()) {
                            MonthCalendarWidgetProvider.updateWidgets(appContext, mgr, monthIds)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            } else if (habitType == HabitType.NUMBER.name) {
                val pickerIntent = Intent(context, WidgetNumberPickerActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(EXTRA_HABIT_ID, habitId)
                    putExtra(EXTRA_DATE_ISO, dateIso)
                }
                context.startActivity(pickerIntent)
            } else {
                val pendingResult = goAsync()
                val appContext = context.applicationContext
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = appContext as? AdatyApplication
                        val db = app?.database ?: AdatyDatabase.getInstance(appContext)
                        val settingsStore = app?.settingsStore ?: SettingsStore(appContext)
                        val repo = app?.repository ?: AdatyRepository(appContext, db, settingsStore)

                        justCheckedDates[habitId] = dateIso
                        val newDone = repo.toggleCheckHabit(dateIso, habitId, refreshWidgets = false)
                        if (!newDone) {
                            justCheckedDates.remove(habitId)
                        }

                        val mgr = AppWidgetManager.getInstance(appContext)
                        val widgetIds = mgr.getAppWidgetIds(
                            android.content.ComponentName(appContext, TodayHabitsWidgetProvider::class.java)
                        )

                        if (widgetIds.isNotEmpty()) {
                            updateWidgetsSync(appContext, mgr, widgetIds)
                            mgr.notifyAppWidgetViewDataChanged(widgetIds, R.id.list_today_habits)
                        }

                        if (newDone) {
                            delay(450L)
                            justCheckedDates.remove(habitId)
                            if (widgetIds.isNotEmpty()) {
                                updateWidgetsSync(appContext, mgr, widgetIds)
                                mgr.notifyAppWidgetViewDataChanged(widgetIds, R.id.list_today_habits)
                            }
                        }

                        val monthIds = mgr.getAppWidgetIds(
                            android.content.ComponentName(appContext, MonthCalendarWidgetProvider::class.java)
                        )
                        if (monthIds.isNotEmpty()) {
                            MonthCalendarWidgetProvider.updateWidgets(appContext, mgr, monthIds)
                        }
                    } finally {
                        justCheckedDates.remove(habitId)
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_HABIT_CLICK = "com.example.widget.HABIT_CLICK"
        const val EXTRA_HABIT_ID = "extra_widget_habit_id"
        const val EXTRA_HABIT_TYPE = "extra_widget_habit_type"
        const val EXTRA_DATE_ISO = "extra_widget_date_iso"
        const val EXTRA_ROW_ACTION = "extra_widget_row_action"
        const val ROW_ACTION_DONE = "DONE"
        const val ROW_ACTION_DISMISS = "DISMISS"

        private val justCheckedDates = ConcurrentHashMap<Long, String>()

        fun isJustChecked(habitId: Long, dateIso: String): Boolean =
            justCheckedDates[habitId] == dateIso

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            onFinished: (() -> Unit)? = null
        ) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    updateWidgetsSync(context, appWidgetManager, appWidgetIds)
                } finally {
                    onFinished?.invoke()
                }
            }
        }

        suspend fun updateWidgetsSync(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val app = context.applicationContext as? AdatyApplication
            val db = app?.database ?: AdatyDatabase.getInstance(context)
            val settingsStore = app?.settingsStore ?: SettingsStore(context)
            val settings = runCatching { settingsStore.settingsFlow.first() }
                .getOrDefault(AppSettings())
            val strings = stringsFor(settings.language)
            val today = DateKey.today()
            val todayIso = today.toIsoString()

            val habits = db.habitDao().observeAll().first()
            val entriesForToday = db.dayEntryDao().observeForDate(todayIso).first()
                .associateBy { it.habitId }
            val applicableToday = habits.filter { it.appliesToDate(todayIso) }
            val allHandled = applicableToday.isNotEmpty() && applicableToday.all { h ->
                val e = entriesForToday[h.id]
                AdatyRepository.isEntryCompleted(h, e) || e?.missed == true
            }
            val summary = AdatyRepository.computeDaySummary(todayIso, habits, entriesForToday)
            val emptyMessage = when {
                summary.totalHabits > 0 && summary.completedHabits >= summary.totalHabits ->
                    "✓ ${summary.completedHabits}/${summary.totalHabits} • ${strings.widgetDayFinishedMsg}"
                allHandled ->
                    "${summary.completedHabits}/${summary.totalHabits} • ${strings.widgetDayWrapUpMsg}"
                else -> strings.widgetNoHabitsToday
            }

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_today_habits)
                views.setTextViewText(
                    R.id.txt_habits_title,
                    "${strings.weekdayFull(today.isoDayOfWeek())} • ${today.day} ${strings.monthName(today.month)}"
                )
                views.setTextViewText(
                    R.id.txt_habits_progress,
                    "${summary.completedHabits}/${summary.totalHabits}"
                )
                views.setTextViewText(R.id.txt_habits_empty, emptyMessage)
                views.setTextViewText(R.id.btn_habits_open_app, strings.widgetOpenApp)

                // Tap header or empty-state button -> open Day screen
                val openDayPi = PendingIntent.getActivity(
                    context,
                    widgetId * 50 + 1,
                    WidgetDeepLink.buildOpenMainIntent(
                        context = context,
                        target = WidgetDeepLink.TARGET_DAY,
                        dateIso = todayIso
                    ),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.txt_habits_title, openDayPi)
                views.setOnClickPendingIntent(R.id.layout_habits_empty, openDayPi)
                views.setOnClickPendingIntent(R.id.btn_habits_open_app, openDayPi)

                // Tap + -> open Add Habit
                val addPi = PendingIntent.getActivity(
                    context,
                    widgetId * 50 + 2,
                    WidgetDeepLink.buildOpenMainIntent(
                        context = context,
                        target = WidgetDeepLink.TARGET_DAY,
                        dateIso = todayIso,
                        openAddHabit = true
                    ),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.btn_habits_add, addPi)

                // Bind RemoteViewsService for scrollable grouped habits list
                val serviceIntent = Intent(context, TodayHabitsRemoteViewsService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                }
                views.setRemoteAdapter(R.id.list_today_habits, serviceIntent)
                views.setEmptyView(R.id.list_today_habits, R.id.layout_habits_empty)

                // PendingIntent template for clicking any habit row
                val clickTemplateIntent = Intent(context, TodayHabitsWidgetProvider::class.java).apply {
                    action = ACTION_HABIT_CLICK
                }
                val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val clickFlags = PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag
                val clickTemplatePi = PendingIntent.getBroadcast(
                    context,
                    widgetId * 50 + 3,
                    clickTemplateIntent,
                    clickFlags
                )
                views.setPendingIntentTemplate(R.id.list_today_habits, clickTemplatePi)

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}

class TodayHabitsRemoteViewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        TodayHabitsRemoteViewsFactory(applicationContext)
}

private sealed interface HabitsWidgetRow {
    data class SlotHeader(val title: String, val timeText: String) : HabitsWidgetRow
    data class HabitItem(
        val habit: HabitEntity,
        val completed: Boolean,
        val numberDisplay: String?,
        val streakDays: Int,
        val dateIso: String
    ) : HabitsWidgetRow
}

private class TodayHabitsRemoteViewsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var rows: List<HabitsWidgetRow> = emptyList()

    override fun onCreate() {}

    override fun onDataSetChanged() {
        runBlocking(Dispatchers.IO) {
            val app = context.applicationContext as? AdatyApplication
            val db = app?.database ?: AdatyDatabase.getInstance(context)
            val settingsStore = app?.settingsStore ?: SettingsStore(context)
            val settings = runCatching { settingsStore.settingsFlow.first() }
                .getOrDefault(AppSettings())
            val strings = stringsFor(settings.language)
            val today = DateKey.today()
            val todayIso = today.toIsoString()

            val slots = db.slotDao().getAll()
            val habits = db.habitDao().observeAll().first().filter { it.appliesToDate(todayIso) }
            val allEntries = db.dayEntryDao().observeAll().first()
                .groupBy { it.date }
                .mapValues { (_, list) -> list.associateBy { it.habitId } }
            val allFreezesByHabit = db.streakFreezeDao().getAll()
                .groupBy { it.habitId }
                .mapValues { (_, list) -> list.map { it.date }.toHashSet() }
            val todayEntries = allEntries[todayIso].orEmpty()

            val built = mutableListOf<HabitsWidgetRow>()
            for (slot in slots) {
                val slotHabits = habits.filter { it.slotId == slot.id }
                    .sortedWith(compareBy({ it.sortOrder }, { it.id }))
                if (slotHabits.isEmpty()) continue

                val visibleItems = mutableListOf<HabitsWidgetRow.HabitItem>()
                for (h in slotHabits) {
                    val entry = todayEntries[h.id]
                    val completed = AdatyRepository.isEntryCompleted(h, entry)
                    val isMissed = entry?.missed == true
                    val showBriefCheck = TodayHabitsWidgetProvider.isJustChecked(h.id, todayIso)
                    if ((completed || isMissed) && !showBriefCheck) {
                        continue
                    }
                    val numDisp = if (h.habitTypeEnum() == HabitType.NUMBER) {
                        val cur = entry?.numberValue?.let { formatNumberClean(it) } ?: "0"
                        val target = h.targetValue?.let { " / ${formatNumberClean(it)}" } ?: ""
                        "$cur$target"
                    } else null
                    val streak = WidgetUpdater.computeHabitStreak(
                        habit = h,
                        entriesByDate = allEntries,
                        referenceDate = today,
                        freezeDates = allFreezesByHabit[h.id].orEmpty()
                    )
                    visibleItems.add(
                        HabitsWidgetRow.HabitItem(
                            habit = h,
                            completed = completed,
                            numberDisplay = numDisp,
                            streakDays = streak,
                            dateIso = todayIso
                        )
                    )
                }

                if (visibleItems.isEmpty()) continue
                built.add(
                    HabitsWidgetRow.SlotHeader(
                        title = localizedSlotName(slot, strings),
                        timeText = formatTimeMinutes(slot.timeMinutes)
                    )
                )
                built.addAll(visibleItems)
            }
            rows = built
        }
    }

    override fun onDestroy() {
        rows = emptyList()
    }

    override fun getCount(): Int = rows.size

    override fun getViewAt(position: Int): RemoteViews {
        val row = rows.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.widget_item_slot_header)
        return when (row) {
            is HabitsWidgetRow.SlotHeader -> {
                RemoteViews(context.packageName, R.layout.widget_item_slot_header).apply {
                    setTextViewText(R.id.txt_slot_header_name, row.title)
                    setTextViewText(R.id.txt_slot_header_time, row.timeText)
                }
            }
            is HabitsWidgetRow.HabitItem -> {
                RemoteViews(context.packageName, R.layout.widget_item_habit).apply {
                    setTextViewText(R.id.txt_habit_name, row.habit.name)

                    if (row.completed) {
                        setInt(R.id.widget_habit_row_root, "setBackgroundResource", R.drawable.widget_habit_checked)
                        setTextViewText(R.id.txt_habit_check_mark, "✓")
                        setTextColor(R.id.txt_habit_check_mark, ContextCompat.getColor(context, R.color.widget_checked_fg))
                        setTextColor(R.id.txt_habit_name, ContextCompat.getColor(context, R.color.widget_checked_fg))
                        setViewVisibility(R.id.layout_streak_badge, View.GONE)
                    } else {
                        setInt(R.id.widget_habit_row_root, "setBackgroundResource", R.drawable.widget_habit_unchecked)
                        setTextViewText(
                            R.id.txt_habit_check_mark,
                            if (row.habit.habitTypeEnum() == HabitType.NUMBER) "#" else "○"
                        )
                        setTextColor(R.id.txt_habit_check_mark, ContextCompat.getColor(context, R.color.widget_text_secondary))
                        setTextColor(R.id.txt_habit_name, ContextCompat.getColor(context, R.color.widget_text_primary))

                        // Show motivational flame badge on all uncompleted habits
                        setViewVisibility(R.id.layout_streak_badge, View.VISIBLE)
                        if (row.streakDays > 0) {
                            setViewVisibility(R.id.txt_habit_streak, View.VISIBLE)
                            setTextViewText(R.id.txt_habit_streak, row.streakDays.toString())
                        } else {
                            setViewVisibility(R.id.txt_habit_streak, View.GONE)
                        }
                    }

                    if (row.numberDisplay != null) {
                        setViewVisibility(R.id.txt_habit_value, View.VISIBLE)
                        setTextViewText(R.id.txt_habit_value, row.numberDisplay)
                        setTextColor(
                            R.id.txt_habit_value,
                            ContextCompat.getColor(
                                context,
                                if (row.completed) R.color.widget_checked_fg else R.color.widget_accent
                            )
                        )
                    } else {
                        setViewVisibility(R.id.txt_habit_value, View.GONE)
                    }

                    setViewVisibility(
                        R.id.btn_habit_dismiss,
                        if (row.completed) View.GONE else View.VISIBLE
                    )

                    val fillInDone = Intent().apply {
                        putExtra(TodayHabitsWidgetProvider.EXTRA_HABIT_ID, row.habit.id)
                        putExtra(TodayHabitsWidgetProvider.EXTRA_HABIT_TYPE, row.habit.type)
                        putExtra(TodayHabitsWidgetProvider.EXTRA_DATE_ISO, row.dateIso)
                        putExtra(TodayHabitsWidgetProvider.EXTRA_ROW_ACTION, TodayHabitsWidgetProvider.ROW_ACTION_DONE)
                    }
                    setOnClickFillInIntent(R.id.widget_habit_row_root, fillInDone)
                    setOnClickFillInIntent(R.id.layout_habit_main, fillInDone)

                    val fillInDismiss = Intent().apply {
                        putExtra(TodayHabitsWidgetProvider.EXTRA_HABIT_ID, row.habit.id)
                        putExtra(TodayHabitsWidgetProvider.EXTRA_HABIT_TYPE, row.habit.type)
                        putExtra(TodayHabitsWidgetProvider.EXTRA_DATE_ISO, row.dateIso)
                        putExtra(TodayHabitsWidgetProvider.EXTRA_ROW_ACTION, TodayHabitsWidgetProvider.ROW_ACTION_DISMISS)
                    }
                    setOnClickFillInIntent(R.id.btn_habit_dismiss, fillInDismiss)
                }
            }
        }
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 2
    override fun getItemId(position: Int): Long = when (val row = rows.getOrNull(position)) {
        is HabitsWidgetRow.HabitItem -> row.habit.id
        is HabitsWidgetRow.SlotHeader -> -1000L - position
        null -> position.toLong()
    }
    override fun hasStableIds(): Boolean = true
}
