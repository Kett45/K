package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AdatyDatabase
import com.example.data.AppLanguage
import com.example.data.SettingsStore
import com.example.localization.stringsFor
import com.example.util.DateGridHelper
import com.example.util.DateKey
import com.example.util.MonthKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MonthCalendarWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pending = goAsync()
        updateWidgets(context, appWidgetManager, appWidgetIds) { pending.finish() }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetStateStore.clearWidget(context, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        when (action) {
            ACTION_PREV_MONTH -> {
                val cur = WidgetStateStore.getMonthOffset(context, widgetId)
                WidgetStateStore.setMonthOffset(context, widgetId, cur - 1)
                val pending = goAsync()
                updateWidgets(context, AppWidgetManager.getInstance(context), intArrayOf(widgetId)) { pending.finish() }
            }
            ACTION_NEXT_MONTH -> {
                val cur = WidgetStateStore.getMonthOffset(context, widgetId)
                WidgetStateStore.setMonthOffset(context, widgetId, cur + 1)
                val pending = goAsync()
                updateWidgets(context, AppWidgetManager.getInstance(context), intArrayOf(widgetId)) { pending.finish() }
            }
        }
    }

    companion object {
        private const val ACTION_PREV_MONTH = "com.example.widget.MONTH_PREV"
        private const val ACTION_NEXT_MONTH = "com.example.widget.MONTH_NEXT"

        private val HEADER_IDS = intArrayOf(
            R.id.hdr_d0, R.id.hdr_d1, R.id.hdr_d2, R.id.hdr_d3, R.id.hdr_d4, R.id.hdr_d5, R.id.hdr_d6
        )
        private val CELL_IDS = intArrayOf(
            R.id.cell_d0, R.id.cell_d1, R.id.cell_d2, R.id.cell_d3, R.id.cell_d4, R.id.cell_d5, R.id.cell_d6
        )

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            onFinished: (() -> Unit)? = null
        ) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                val app = context.applicationContext as? com.example.AdatyApplication
                val db = app?.database ?: AdatyDatabase.getInstance(context)
                val settingsStore = app?.settingsStore ?: SettingsStore(context)
                val settings = runCatching { settingsStore.settingsFlow.first() }
                    .getOrDefault(com.example.data.AppSettings())
                val strings = stringsFor(settings.language)
                val isRtl = settings.language == AppLanguage.AR
                val startIsoDay = settings.resolvedStartIsoDay()
                val orderedWeekdays = DateGridHelper.orderedIsoDays(startIsoDay)
                // Keep week number on the visual LEFT; in Arabic, render weekdays right-to-left in slots 6..0
                val displayWeekdays = if (isRtl) orderedWeekdays.reversed() else orderedWeekdays

                val today = DateKey.today()

                for (widgetId in appWidgetIds) {
                    val offset = WidgetStateStore.getMonthOffset(context, widgetId)
                    val monthKey = MonthKey.current().plusMonths(offset)
                    val weekRows = DateGridHelper.buildMonthGrid(monthKey, startIsoDay)

                    val views = RemoteViews(context.packageName, R.layout.widget_month_calendar)
                    views.setTextViewText(R.id.txt_month_title, "${strings.monthName(monthKey.month)} ${monthKey.year}")
                    views.setTextViewText(R.id.hdr_wk, strings.weekShort)

                    // Prev / Next buttons (respect RTL direction so arrows feel natural)
                    val prevIntent = Intent(context, MonthCalendarWidgetProvider::class.java).apply {
                        action = if (isRtl) ACTION_NEXT_MONTH else ACTION_PREV_MONTH
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    }
                    val nextIntent = Intent(context, MonthCalendarWidgetProvider::class.java).apply {
                        action = if (isRtl) ACTION_PREV_MONTH else ACTION_NEXT_MONTH
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    }
                    views.setOnClickPendingIntent(
                        R.id.btn_prev_month,
                        PendingIntent.getBroadcast(
                            context,
                            widgetId * 100 + 1,
                            prevIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                    views.setOnClickPendingIntent(
                        R.id.btn_next_month,
                        PendingIntent.getBroadcast(
                            context,
                            widgetId * 100 + 2,
                            nextIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    )

                    // Tap title -> open month in app
                    val openMonthPi = PendingIntent.getActivity(
                        context,
                        widgetId * 100 + 3,
                        WidgetDeepLink.buildOpenMainIntent(
                            context = context,
                            target = WidgetDeepLink.TARGET_MONTH,
                            monthIso = monthKey.toIsoString()
                        ),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.txt_month_title, openMonthPi)

                    // Tap + -> open app Add Habit
                    val addPi = PendingIntent.getActivity(
                        context,
                        widgetId * 100 + 4,
                        WidgetDeepLink.buildOpenMainIntent(
                            context = context,
                            target = WidgetDeepLink.TARGET_MONTH,
                            monthIso = monthKey.toIsoString(),
                            openAddHabit = true
                        ),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.btn_add_habit, addPi)

                    // Weekday headers (clean muted dark palette, no yellow/pink clash)
                    displayWeekdays.forEachIndexed { colIdx, isoDay ->
                        val hdrId = HEADER_IDS[colIdx]
                        views.setTextViewText(hdrId, strings.weekdayShort(isoDay))
                        views.setTextColor(
                            hdrId,
                            ContextCompat.getColor(
                                context,
                                if (isoDay == 5) R.color.widget_dark_text_primary else R.color.widget_dark_text_secondary
                            )
                        )
                    }

                    // Populate week rows dynamically
                    views.removeAllViews(R.id.month_grid_container)
                    weekRows.forEachIndexed { rowIdx, weekRow ->
                        val rowView = RemoteViews(context.packageName, R.layout.widget_month_week_row)
                        rowView.setTextViewText(R.id.row_week_num, weekRow.weekNumber.toString())

                        val openWeekPi = PendingIntent.getActivity(
                            context,
                            widgetId * 1000 + rowIdx * 20 + 1,
                            WidgetDeepLink.buildOpenMainIntent(
                                context = context,
                                target = WidgetDeepLink.TARGET_WEEK,
                                weekKey = weekRow.weekKey
                            ),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        rowView.setOnClickPendingIntent(R.id.row_week_num, openWeekPi)

                        val displayDays = if (isRtl) weekRow.days.reversed() else weekRow.days
                        displayDays.forEachIndexed { colIdx, dateKey ->
                            val cellId = CELL_IDS[colIdx]
                            val inMonth = dateKey.month == monthKey.month && dateKey.year == monthKey.year
                            val isToday = dateKey == today
                            val isPast = dateKey < today
                            val isFuture = dateKey > today
                            val iso = dateKey.toIsoString()

                            if (!inMonth) {
                                // Keep grid aligned cleanly with blank outside-month filler cells
                                rowView.setTextViewText(cellId, "")
                                rowView.setInt(cellId, "setBackgroundResource", 0)
                                rowView.setOnClickPendingIntent(cellId, null)
                            } else {
                                rowView.setTextViewText(cellId, dateKey.day.toString())

                                val bgRes = when {
                                    isToday -> R.drawable.widget_dark_cell_today
                                    isFuture -> R.drawable.widget_dark_cell_future
                                    else -> 0 // Past days: no colored background
                                }
                                rowView.setInt(cellId, "setBackgroundResource", bgRes)

                                val textColorRes = when {
                                    isToday -> R.color.widget_month_today_text
                                    isFuture -> R.color.widget_month_future_text
                                    isPast -> R.color.widget_month_past_text // Heavily faded / almost hidden
                                    else -> R.color.widget_month_past_text
                                }
                                rowView.setTextColor(cellId, ContextCompat.getColor(context, textColorRes))

                                val openDayPi = PendingIntent.getActivity(
                                    context,
                                    widgetId * 1000 + rowIdx * 20 + colIdx + 2,
                                    WidgetDeepLink.buildOpenMainIntent(
                                        context = context,
                                        target = WidgetDeepLink.TARGET_DAY,
                                        dateIso = iso
                                    ),
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                )
                                rowView.setOnClickPendingIntent(cellId, openDayPi)
                            }
                        }

                        views.addView(R.id.month_grid_container, rowView)
                    }

                    appWidgetManager.updateAppWidget(widgetId, views)
                }
                } finally {
                    onFinished?.invoke()
                }
            }
        }
    }
}
