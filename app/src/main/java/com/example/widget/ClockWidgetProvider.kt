package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.example.AdatyApplication
import com.example.R
import com.example.alarm.AlarmScheduler
import com.example.clock.ClockMath
import com.example.data.AppLanguage
import com.example.data.ClockFaceStyle
import com.example.util.formatTimeMinutesForSystem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class ClockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_CYCLE_CLOCK_STYLE -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as AdatyApplication
                        val currentSettings = app.repository.settingsFlow.first()
                        val styles = ClockFaceStyle.entries
                        val nextIdx = (styles.indexOf(currentSettings.clockFaceStyle) + 1) % styles.size
                        val nextStyle = styles[nextIdx]
                        app.repository.settingsStore.setClockFaceStyle(nextStyle)
                        val mgr = AppWidgetManager.getInstance(context)
                        val ids = mgr.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))
                        if (ids.isNotEmpty()) {
                            updateWidgetsSync(context, mgr, ids)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val mgr = AppWidgetManager.getInstance(context)
                        val ids = mgr.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))
                        if (ids.isNotEmpty()) {
                            updateWidgetsSync(context, mgr, ids)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_CYCLE_CLOCK_STYLE = "com.example.widget.ACTION_CYCLE_CLOCK_STYLE"

        private val arDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat =
                SimpleDateFormat("EEEE، d MMM", Locale.forLanguageTag("ar"))
        }

        private val deDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat =
                SimpleDateFormat("EEEE, d. MMM", Locale.GERMAN)
        }

        private val localCalendar = object : ThreadLocal<Calendar>() {
            override fun initialValue(): Calendar = Calendar.getInstance()
        }

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            CoroutineScope(Dispatchers.IO).launch {
                updateWidgetsSync(context, appWidgetManager, appWidgetIds)
            }
        }

        private suspend fun updateWidgetsSync(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val app = context.applicationContext as AdatyApplication
            val repo = app.repository
            val settings = repo.settingsFlow.first()
            val isArabic = settings.language == AppLanguage.AR
            val style = settings.clockFaceStyle
            val now = System.currentTimeMillis()
            val is24h = DateFormat.is24HourFormat(context)

            // Compute earliest upcoming alarm across standalone clock alarms & habit alarms
            val standaloneAlarms = repo.clock.clockAlarmsFlow.first()
            val habitReminders = repo.remindersFlow.first()

            val nextStandalone: List<Pair<String, Long>> = standaloneAlarms
                .filter { it.enabled }
                .mapNotNull { alarm ->
                    val trigger = ClockMath.computeNextClockAlarmTriggerMillis(alarm, now)
                        ?: return@mapNotNull null
                    Pair(formatTimeMinutesForSystem(context, alarm.timeMinutes, isArabic), trigger)
                }

            val nextHabit: List<Pair<String, Long>> = habitReminders
                .filter { it.enabled }
                .mapNotNull { rem ->
                    val trigger = AlarmScheduler.computeNextTriggerMillis(
                        timeMinutes = rem.timeMinutes,
                        daysMask = rem.daysOfWeekMask,
                        nowMillis = now
                    ) ?: return@mapNotNull null
                    Pair(formatTimeMinutesForSystem(context, rem.timeMinutes, isArabic), trigger)
                }

            val earliest = (nextStandalone + nextHabit).minByOrNull { it.second }
            val nextAlarmText = if (earliest != null) {
                "⏰ ${earliest.first}"
            } else {
                if (isArabic) "لا يوجد منبه" else "Kein Wecker"
            }

            val styleLabel = when (style) {
                ClockFaceStyle.DIGITAL_MODERN -> if (isArabic) "رقمي" else "Digital"
                ClockFaceStyle.ANALOG_CLASSIC -> if (isArabic) "عقارب" else "Analog"
                ClockFaceStyle.MINIMAL_CLEAN -> if (isArabic) "هادئ" else "Minimal"
                ClockFaceStyle.NEON_NIGHT -> if (isArabic) "نيون" else "Neon"
            }

            val formatter = if (isArabic) arDateFormatter.get() else deDateFormatter.get()
            val dateStr = formatter?.format(Date(now)).orEmpty()

            val analogBitmap = if (style == ClockFaceStyle.ANALOG_CLASSIC) {
                renderAnalogFaceBitmap(
                    nowMillis = now,
                    is24h = is24h,
                    isArabic = isArabic
                )
            } else null

            val cardBgRes = if (style == ClockFaceStyle.NEON_NIGHT) {
                R.drawable.widget_dark_bg_neon_card
            } else {
                R.drawable.widget_dark_bg_card
            }

            val timeColor = ContextCompat.getColor(
                context,
                when (style) {
                    ClockFaceStyle.NEON_NIGHT -> R.color.widget_dark_neon_text
                    else -> R.color.widget_dark_text_primary
                }
            )
            val amPmColor = ContextCompat.getColor(
                context,
                when (style) {
                    ClockFaceStyle.NEON_NIGHT -> R.color.widget_dark_neon_sub
                    else -> R.color.widget_dark_text_secondary
                }
            )
            val dateColor = ContextCompat.getColor(
                context,
                when (style) {
                    ClockFaceStyle.NEON_NIGHT -> R.color.widget_dark_neon_sub
                    else -> R.color.widget_dark_text_secondary
                }
            )

            // Use dynamic 'a' format so TextClock flips AM/PM automatically at noon and midnight
            val amPmFormat12 = "a"

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_clock)

                views.setInt(R.id.widget_clock_root, "setBackgroundResource", cardBgRes)
                views.setTextViewText(R.id.btn_clock_style, styleLabel)
                views.setTextViewText(R.id.tv_clock_date, dateStr)
                views.setTextColor(R.id.tv_clock_date, dateColor)
                views.setTextViewText(R.id.tv_clock_next_alarm, nextAlarmText)

                if (style == ClockFaceStyle.ANALOG_CLASSIC && analogBitmap != null) {
                    views.setViewVisibility(R.id.clock_digital_container, View.GONE)
                    views.setViewVisibility(R.id.img_clock_analog, View.VISIBLE)
                    views.setImageViewBitmap(R.id.img_clock_analog, analogBitmap)
                } else {
                    views.setViewVisibility(R.id.clock_digital_container, View.VISIBLE)
                    views.setViewVisibility(R.id.img_clock_analog, View.GONE)
                    views.setTextColor(R.id.tv_clock_time, timeColor)
                    views.setTextColor(R.id.tv_clock_ampm, amPmColor)
                    views.setCharSequence(R.id.tv_clock_time, "setFormat12Hour", "h:mm")
                    views.setCharSequence(R.id.tv_clock_time, "setFormat24Hour", "HH:mm")
                    views.setCharSequence(R.id.tv_clock_ampm, "setFormat12Hour", amPmFormat12)
                    views.setCharSequence(R.id.tv_clock_ampm, "setFormat24Hour", "")
                    views.setViewVisibility(
                        R.id.tv_clock_ampm,
                        if (is24h) View.GONE else View.VISIBLE
                    )
                }

                // 1. Tap clock body -> open Clock Hub (Alarms tab) immediately
                val openClockIntent = WidgetDeepLink.buildOpenMainIntent(
                    context = context,
                    target = WidgetDeepLink.TARGET_CLOCK
                )
                val openClockPi = PendingIntent.getActivity(
                    context,
                    910_000 + widgetId,
                    openClockIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_clock_root, openClockPi)
                views.setOnClickPendingIntent(R.id.clock_center_slot, openClockPi)
                views.setOnClickPendingIntent(R.id.tv_clock_date, openClockPi)
                views.setOnClickPendingIntent(R.id.tv_clock_next_alarm, openClockPi)

                // 2. Tap '+' -> open Clock Hub with New Alarm editor sheet immediately
                val addAlarmIntent = WidgetDeepLink.buildOpenMainIntent(
                    context = context,
                    target = WidgetDeepLink.TARGET_CLOCK,
                    openAddAlarm = true
                )
                val addAlarmPi = PendingIntent.getActivity(
                    context,
                    920_000 + widgetId,
                    addAlarmIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.btn_clock_add_alarm, addAlarmPi)

                // 3. Tap Style pill -> cycle through the 4 clock face styles directly on the home screen
                val cycleStyleIntent = Intent(context, ClockWidgetProvider::class.java).apply {
                    action = ACTION_CYCLE_CLOCK_STYLE
                }
                val cycleStylePi = PendingIntent.getBroadcast(
                    context,
                    930_000 + widgetId,
                    cycleStyleIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.btn_clock_style, cycleStylePi)

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }

        private fun renderAnalogFaceBitmap(
            nowMillis: Long,
            is24h: Boolean,
            isArabic: Boolean
        ): Bitmap {
            val width = 460
            val height = 190
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            val cal = (localCalendar.get() ?: Calendar.getInstance()).apply { timeInMillis = nowMillis }
            val hour24 = cal.get(Calendar.HOUR_OF_DAY)
            val minute = cal.get(Calendar.MINUTE)
            val second = cal.get(Calendar.SECOND)

            val timeStr = if (is24h) {
                String.format(Locale.US, "%02d:%02d", hour24, minute)
            } else {
                val h12 = when {
                    hour24 == 0 -> 12
                    hour24 > 12 -> hour24 - 12
                    else -> hour24
                }
                val period = if (isArabic) {
                    if (hour24 < 12) "ص" else "م"
                } else {
                    if (hour24 < 12) "AM" else "PM"
                }
                String.format(Locale.US, "%d:%02d %s", h12, minute, period)
            }

            // Analog dial on left, clean system-formatted time on right
            val cx = width * 0.28f
            val cy = height * 0.50f
            val radius = min(width, height) * 0.42f

            val dialBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#162032")
            }
            canvas.drawCircle(cx, cy, radius, dialBgPaint)

            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#38BDF8")
                style = Paint.Style.STROKE
                strokeWidth = 4.5f
            }
            canvas.drawCircle(cx, cy, radius, ringPaint)

            val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#94A3B8")
                strokeWidth = 3f
                strokeCap = Paint.Cap.ROUND
            }
            for (i in 0 until 12) {
                val angle = Math.toRadians((i * 30.0) - 90.0)
                val inner = if (i % 3 == 0) radius * 0.74f else radius * 0.85f
                canvas.drawLine(
                    cx + (inner * cos(angle)).toFloat(),
                    cy + (inner * sin(angle)).toFloat(),
                    cx + (radius * 0.93f * cos(angle)).toFloat(),
                    cy + (radius * 0.93f * sin(angle)).toFloat(),
                    tickPaint
                )
            }

            // Hour hand
            val hourAngle = Math.toRadians(((hour24 % 12) + minute / 60.0) * 30.0 - 90.0)
            val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                strokeWidth = 6.5f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(
                cx, cy,
                cx + (radius * 0.50f * cos(hourAngle)).toFloat(),
                cy + (radius * 0.50f * sin(hourAngle)).toFloat(),
                hourPaint
            )

            // Minute hand
            val minAngle = Math.toRadians((minute + second / 60.0) * 6.0 - 90.0)
            val minPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#38BDF8")
                strokeWidth = 4.5f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(
                cx, cy,
                cx + (radius * 0.74f * cos(minAngle)).toFloat(),
                cy + (radius * 0.74f * sin(minAngle)).toFloat(),
                minPaint
            )

            val centerDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#38BDF8")
            }
            canvas.drawCircle(cx, cy, 5.5f, centerDot)

            // Companion digital readout respecting system 12h/24h
            val rightX = width * 0.69f
            val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = if (is24h) 60f else 48f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(timeStr, rightX, cy + 18f, timePaint)

            return bmp
        }
    }
}
