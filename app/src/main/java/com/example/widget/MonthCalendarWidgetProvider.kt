package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.example.R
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

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidgets(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach {
            WidgetStateStore.clearWidget(context, it)
            WidgetStyleStore.clearStyle(context, it)
        }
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
                    val settingsStore = app?.settingsStore ?: SettingsStore(context)
                    val settings = runCatching { settingsStore.settingsFlow.first() }
                        .getOrDefault(com.example.data.AppSettings())
                    val strings = stringsFor(settings.language)
                    val isRtl = settings.language == AppLanguage.AR
                    val startIsoDay = settings.resolvedStartIsoDay()
                    val orderedWeekdays = DateGridHelper.orderedIsoDays(startIsoDay)
                    val displayWeekdays = if (isRtl) orderedWeekdays.reversed() else orderedWeekdays
                    val today = DateKey.today()
                    val density = context.resources.displayMetrics.density

                    for (widgetId in appWidgetIds) {
                        val custom = WidgetStyleStore.getStyle(context, widgetId, WidgetKind.MONTH_CALENDAR)
                        val isLight = custom.isLightBackground()
                        val textScale = custom.textScalePercent / 100f

                        val opts = appWidgetManager.getAppWidgetOptions(widgetId)
                        val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250).coerceAtLeast(160)
                        val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 220).coerceAtLeast(140)

                        val offset = WidgetStateStore.getMonthOffset(context, widgetId)
                        val monthKey = MonthKey.current().plusMonths(offset)
                        val weekRows = DateGridHelper.buildMonthGrid(monthKey, startIsoDay)

                        val views = RemoteViews(context.packageName, R.layout.widget_month_calendar)

                        // Render dynamic translucent card bitmap
                        val bgBmp = WidgetCardRenderer.renderCardBitmap(context, custom, minW, minH)
                        views.setImageViewBitmap(R.id.widget_bg_image, bgBmp)

                        val padPx = ((if (custom.compactPadding) 7 else 12) * density).toInt()
                        views.setViewPadding(R.id.widget_month_root, padPx, padPx, padPx, padPx)

                        val pillBgRes = if (isLight) R.drawable.widget_pill_subtle else R.drawable.widget_dark_pill_subtle
                        val plusBgRes = if (isLight) R.drawable.widget_today_plus_button else R.drawable.widget_dark_plus_button
                        views.setInt(R.id.btn_prev_month, "setBackgroundResource", pillBgRes)
                        views.setInt(R.id.btn_next_month, "setBackgroundResource", pillBgRes)
                        views.setInt(R.id.btn_add_habit, "setBackgroundResource", plusBgRes)
                        views.setTextColor(R.id.btn_prev_month, custom.textColor)
                        views.setTextColor(R.id.btn_next_month, custom.textColor)
                        views.setTextColor(R.id.btn_add_habit, custom.textColor)

                        views.setViewVisibility(
                            R.id.month_header_row,
                            if (custom.showHeader) View.VISIBLE else View.GONE
                        )
                        views.setViewVisibility(
                            R.id.btn_add_habit,
                            if (custom.showQuickAdd) View.VISIBLE else View.GONE
                        )
                        views.setViewVisibility(
                            R.id.hdr_wk,
                            if (custom.showSecondaryInfo) View.VISIBLE else View.GONE
                        )

                        views.setTextViewText(R.id.txt_month_title, "${strings.monthName(monthKey.month)} ${monthKey.year}")
                        views.setTextColor(R.id.txt_month_title, custom.textColor)
                        views.setTextViewTextSize(R.id.txt_month_title, TypedValue.COMPLEX_UNIT_SP, 13.5f * textScale)
                        views.setTextViewText(R.id.hdr_wk, strings.weekShort)
                        views.setTextColor(R.id.hdr_wk, custom.secondaryTextColor)

                        // Prev / Next buttons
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
                                context, widgetId * 100 + 1, prevIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                        )
                        views.setOnClickPendingIntent(
                            R.id.btn_next_month,
                            PendingIntent.getBroadcast(
                                context, widgetId * 100 + 2, nextIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                        )

                        val openMonthPi = PendingIntent.getActivity(
                            context, widgetId * 100 + 3,
                            WidgetDeepLink.buildOpenMainIntent(
                                context = context,
                                target = WidgetDeepLink.TARGET_MONTH,
                                monthIso = monthKey.toIsoString()
                            ),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(R.id.txt_month_title, openMonthPi)

                        val addPi = PendingIntent.getActivity(
                            context, widgetId * 100 + 4,
                            WidgetDeepLink.buildOpenMainIntent(
                                context = context,
                                target = WidgetDeepLink.TARGET_MONTH,
                                monthIso = monthKey.toIsoString(),
                                openAddHabit = true
                            ),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(R.id.btn_add_habit, addPi)

                        displayWeekdays.forEachIndexed { colIdx, isoDay ->
                            val hdrId = HEADER_IDS[colIdx]
                            views.setTextViewText(hdrId, strings.weekdayShort(isoDay))
                            views.setTextColor(hdrId, if (isoDay == 5) custom.accentColor else custom.secondaryTextColor)
                            views.setTextViewTextSize(hdrId, TypedValue.COMPLEX_UNIT_SP, 10f * textScale)
                        }

                        val pastColor = WidgetCardRenderer.withAlpha(custom.secondaryTextColor, 44)
                        val futureBgColor = WidgetCardRenderer.pillTintForCard(custom)
                        val todayBgColor = custom.accentColor
                        val todayTextColor = WidgetCardRenderer.readableOnColor(custom.accentColor)

                        views.removeAllViews(R.id.month_grid_container)
                        weekRows.forEachIndexed { rowIdx, weekRow ->
                            val rowView = RemoteViews(context.packageName, R.layout.widget_month_week_row)
                            rowView.setViewVisibility(
                                R.id.row_week_num,
                                if (custom.showSecondaryInfo) View.VISIBLE else View.GONE
                            )
                            rowView.setTextViewText(R.id.row_week_num, weekRow.weekNumber.toString())
                            rowView.setTextColor(R.id.row_week_num, custom.secondaryTextColor)
                            rowView.setInt(
                                R.id.row_week_num,
                                "setBackgroundResource",
                                if (isLight) R.drawable.widget_pill_subtle else R.drawable.widget_dark_week_pill
                            )
                            rowView.setTextViewTextSize(R.id.row_week_num, TypedValue.COMPLEX_UNIT_SP, 9.5f * textScale)

                            val openWeekPi = PendingIntent.getActivity(
                                context, widgetId * 1000 + rowIdx * 20 + 1,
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
                                val isFuture = dateKey > today
                                val iso = dateKey.toIsoString()

                                if (!inMonth) {
                                    rowView.setTextViewText(cellId, "")
                                    rowView.setInt(cellId, "setBackgroundColor", android.graphics.Color.TRANSPARENT)
                                    rowView.setOnClickPendingIntent(cellId, null)
                                } else {
                                    rowView.setTextViewText(cellId, dateKey.day.toString())
                                    rowView.setTextViewTextSize(cellId, TypedValue.COMPLEX_UNIT_SP, 11.2f * textScale)

                                    when {
                                        isToday -> {
                                            rowView.setInt(cellId, "setBackgroundColor", todayBgColor)
                                            rowView.setTextColor(cellId, todayTextColor)
                                        }
                                        isFuture -> {
                                            rowView.setInt(cellId, "setBackgroundColor", futureBgColor)
                                            rowView.setTextColor(cellId, custom.textColor)
                                        }
                                        else -> {
                                            rowView.setInt(cellId, "setBackgroundColor", android.graphics.Color.TRANSPARENT)
                                            rowView.setTextColor(cellId, pastColor)
                                        }
                                    }

                                    val openDayPi = PendingIntent.getActivity(
                                        context, widgetId * 1000 + rowIdx * 20 + colIdx + 2,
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
