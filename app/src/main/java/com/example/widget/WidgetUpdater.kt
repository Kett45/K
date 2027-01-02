package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.example.MainActivity
import com.example.R
import com.example.data.AdatyRepository
import com.example.data.DayEntryEntity
import com.example.data.HabitEntity
import com.example.util.DateKey
import kotlinx.coroutines.launch
import java.util.Calendar

object WidgetDeepLink {
    const val EXTRA_NAV_TARGET = "adaty_nav_target"
    const val EXTRA_NAV_DATE = "adaty_nav_date"
    const val EXTRA_NAV_WEEK = "adaty_nav_week"
    const val EXTRA_NAV_MONTH = "adaty_nav_month"
    const val EXTRA_NAV_GOAL_SCOPE = "adaty_nav_goal_scope"
    const val EXTRA_OPEN_ADD_HABIT = "adaty_open_add_habit"
    const val EXTRA_OPEN_ADD_ALARM = "adaty_open_add_alarm"
    const val EXTRA_NAV_PDF_ID = "adaty_nav_pdf_id"

    const val TARGET_MONTH = "month"
    const val TARGET_WEEK = "week"
    const val TARGET_DAY = "day"
    const val TARGET_CLOCK = "clock"
    const val TARGET_GOALS = "goals"
    const val TARGET_PDF = "pdf"

    fun buildOpenMainIntent(
        context: Context,
        target: String,
        dateIso: String? = null,
        weekKey: String? = null,
        monthIso: String? = null,
        goalScope: String? = null,
        openAddHabit: Boolean = false,
        openAddAlarm: Boolean = false,
        pdfId: Long? = null
    ): Intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(EXTRA_NAV_TARGET, target)
        if (dateIso != null) putExtra(EXTRA_NAV_DATE, dateIso)
        if (weekKey != null) putExtra(EXTRA_NAV_WEEK, weekKey)
        if (monthIso != null) putExtra(EXTRA_NAV_MONTH, monthIso)
        if (goalScope != null) putExtra(EXTRA_NAV_GOAL_SCOPE, goalScope)
        if (openAddHabit) putExtra(EXTRA_OPEN_ADD_HABIT, true)
        if (openAddAlarm) putExtra(EXTRA_OPEN_ADD_ALARM, true)
        if (pdfId != null && pdfId > 0L) putExtra(EXTRA_NAV_PDF_ID, pdfId)
    }
}

object WidgetStateStore {
    private const val PREFS_NAME = "adaty_widget_state"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getMonthOffset(context: Context, appWidgetId: Int): Int =
        prefs(context).getInt("month_offset_$appWidgetId", 0)

    fun setMonthOffset(context: Context, appWidgetId: Int, offset: Int) {
        prefs(context).edit().putInt("month_offset_$appWidgetId", offset).apply()
    }

    fun getWeekOffset(context: Context, appWidgetId: Int): Int =
        prefs(context).getInt("week_offset_$appWidgetId", 0)

    fun setWeekOffset(context: Context, appWidgetId: Int, offset: Int) {
        prefs(context).edit().putInt("week_offset_$appWidgetId", offset).apply()
    }

    fun clearWidget(context: Context, appWidgetId: Int) {
        prefs(context).edit()
            .remove("month_offset_$appWidgetId")
            .remove("week_offset_$appWidgetId")
            .apply()
    }
}

object WidgetUpdater {
    private const val MIDNIGHT_REQ_CODE = 884_001
    private val updaterScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
    )
    private var pendingRefreshJob: kotlinx.coroutines.Job? = null
    private var pendingHabitRefreshJob: kotlinx.coroutines.Job? = null
    private var pendingGoalRefreshJob: kotlinx.coroutines.Job? = null
    private val refreshLock = Any()

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        synchronized(refreshLock) {
            pendingRefreshJob?.cancel()
            pendingHabitRefreshJob?.cancel()
            pendingGoalRefreshJob?.cancel()
            pendingRefreshJob = updaterScope.launch {
                kotlinx.coroutines.delay(260L)
                performRefreshAllOnIo(appContext)
            }
        }
    }

    fun refreshHabitWidgets(context: Context) {
        val appContext = context.applicationContext
        synchronized(refreshLock) {
            if (pendingRefreshJob?.isActive == true) return
            pendingHabitRefreshJob?.cancel()
            pendingHabitRefreshJob = updaterScope.launch {
                kotlinx.coroutines.delay(260L)
                performRefreshHabitsOnIo(appContext, AppWidgetManager.getInstance(appContext))
            }
        }
    }

    fun refreshGoalWidgets(context: Context) {
        val appContext = context.applicationContext
        synchronized(refreshLock) {
            if (pendingRefreshJob?.isActive == true) return
            pendingGoalRefreshJob?.cancel()
            pendingGoalRefreshJob = updaterScope.launch {
                kotlinx.coroutines.delay(260L)
                performRefreshGoalsOnIo(appContext, AppWidgetManager.getInstance(appContext))
            }
        }
    }

    private suspend fun performRefreshHabitsOnIo(appContext: Context, mgr: AppWidgetManager) {
        runCatching {
            val monthIds = mgr.getAppWidgetIds(ComponentName(appContext, MonthCalendarWidgetProvider::class.java))
            if (monthIds.isNotEmpty()) {
                MonthCalendarWidgetProvider.updateWidgets(appContext, mgr, monthIds)
            }
            val habitIds = mgr.getAppWidgetIds(ComponentName(appContext, TodayHabitsWidgetProvider::class.java))
            if (habitIds.isNotEmpty()) {
                TodayHabitsWidgetProvider.updateWidgetsSync(appContext, mgr, habitIds)
                mgr.notifyAppWidgetViewDataChanged(habitIds, R.id.list_today_habits)
            }
        }
    }

    private suspend fun performRefreshGoalsOnIo(appContext: Context, mgr: AppWidgetManager) {
        runCatching {
            val monthGoalIds = mgr.getAppWidgetIds(ComponentName(appContext, MonthGoalsWidgetProvider::class.java))
            if (monthGoalIds.isNotEmpty()) {
                MonthGoalsWidgetProvider.updateWidgets(appContext, mgr, monthGoalIds)
                mgr.notifyAppWidgetViewDataChanged(monthGoalIds, R.id.list_goals)
            }
            val weekGoalIds = mgr.getAppWidgetIds(ComponentName(appContext, WeekGoalsWidgetProvider::class.java))
            if (weekGoalIds.isNotEmpty()) {
                WeekGoalsWidgetProvider.updateWidgets(appContext, mgr, weekGoalIds)
                mgr.notifyAppWidgetViewDataChanged(weekGoalIds, R.id.list_goals)
            }
        }
    }

    fun refreshPdfWidgets(context: Context) {
        val appContext = context.applicationContext
        updaterScope.launch {
            val mgr = AppWidgetManager.getInstance(appContext)
            val pdfIds = mgr.getAppWidgetIds(ComponentName(appContext, PdfReaderWidgetProvider::class.java))
            if (pdfIds.isNotEmpty()) {
                PdfReaderWidgetProvider.updateWidgetsSync(appContext, mgr, pdfIds)
            }
        }
    }

    private suspend fun performRefreshAllOnIo(appContext: Context) {
        runCatching {
            val mgr = AppWidgetManager.getInstance(appContext)

            performRefreshHabitsOnIo(appContext, mgr)
            performRefreshGoalsOnIo(appContext, mgr)

            // 5. Clock & Alarm Multi-Style Widgets
            val clockIds = mgr.getAppWidgetIds(ComponentName(appContext, ClockWidgetProvider::class.java))
            if (clockIds.isNotEmpty()) {
                ClockWidgetProvider.updateWidgets(appContext, mgr, clockIds)
            }

            // 6. PDF Reader Widgets
            val pdfIds = mgr.getAppWidgetIds(ComponentName(appContext, PdfReaderWidgetProvider::class.java))
            if (pdfIds.isNotEmpty()) {
                PdfReaderWidgetProvider.updateWidgetsSync(appContext, mgr, pdfIds)
            }
        }
    }

    /**
     * Schedules a single non-waking RTC alarm at next 00:01 so widgets flip to the new day
     * automatically without waking a sleeping phone or running any background service.
     */
    fun scheduleMidnightRefresh(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 1)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            MIDNIGHT_REQ_CODE,
            Intent(context, WidgetMidnightReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.set(AlarmManager.RTC, cal.timeInMillis, pi)
    }

    fun computeHabitStreak(
        habit: HabitEntity,
        entriesByDate: Map<String, Map<Long, DayEntryEntity>>,
        referenceDate: DateKey = DateKey.today(),
        freezeDates: Set<String> = emptySet()
    ): Int {
        var streak = 0
        var cursor = referenceDate
        val todayIso = cursor.toIsoString()
        val todayEntry = entriesByDate[todayIso]?.get(habit.id)
        if (!AdatyRepository.isEntryCompleted(habit, todayEntry) && todayIso !in freezeDates) {
            cursor = cursor.plusDays(-1)
        }
        for (i in 0 until 365) {
            val iso = cursor.toIsoString()
            val entry = entriesByDate[iso]?.get(habit.id)
            if (AdatyRepository.isEntryCompleted(habit, entry)) {
                streak++
                cursor = cursor.plusDays(-1)
            } else if (iso in freezeDates) {
                cursor = cursor.plusDays(-1)
            } else {
                break
            }
        }
        return streak
    }
}

class WidgetMidnightReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        WidgetUpdater.refreshAll(context)
        WidgetUpdater.scheduleMidnightRefresh(context)
    }
}
