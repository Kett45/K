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
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.widget.RemoteViews
import com.example.AdatyApplication
import com.example.R
import com.example.alarm.AlarmScheduler
import com.example.clock.ClockMath
import com.example.data.AppLanguage
import com.example.data.ClockFaceStyle
import com.example.util.formatTimeMinutes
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
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))
                if (ids.isNotEmpty()) {
                    updateWidgets(context, mgr, ids)
                }
            }
        }
    }

    companion object {
        const val ACTION_CYCLE_CLOCK_STYLE = "com.example.widget.ACTION_CYCLE_CLOCK_STYLE"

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

            // Compute earliest upcoming alarm across standalone clock alarms & habit alarms
            val standaloneAlarms = repo.clock.clockAlarmsFlow.first()
            val habitReminders = repo.remindersFlow.first()

            val nextStandalone: List<Pair<String, Long>> = standaloneAlarms
                .filter { it.enabled }
                .mapNotNull { alarm ->
                    val trigger = ClockMath.computeNextClockAlarmTriggerMillis(alarm, now)
                        ?: return@mapNotNull null
                    Pair(formatTimeMinutes(alarm.timeMinutes), trigger)
                }

            val nextHabit: List<Pair<String, Long>> = habitReminders
                .filter { it.enabled }
                .mapNotNull { rem ->
                    val trigger = AlarmScheduler.computeNextTriggerMillis(
                        timeMinutes = rem.timeMinutes,
                        daysMask = rem.daysOfWeekMask,
                        nowMillis = now
                    ) ?: return@mapNotNull null
                    Pair(formatTimeMinutes(rem.timeMinutes), trigger)
                }

            val earliest = (nextStandalone + nextHabit).minByOrNull { it.second }
            val nextAlarmText = if (earliest != null) {
                "⏰ ${earliest.first}"
            } else {
                if (isArabic) "لا يوجد منبه" else "Kein Wecker"
            }

            val styleLabel = when (style) {
                ClockFaceStyle.DIGITAL_MODERN -> if (isArabic) "🎨 رقمية" else "🎨 Digital"
                ClockFaceStyle.ANALOG_CLASSIC -> if (isArabic) "🎨 عقارب" else "🎨 Analog"
                ClockFaceStyle.MINIMAL_CLEAN -> if (isArabic) "🎨 هادئة" else "🎨 Minimal"
                ClockFaceStyle.NEON_NIGHT -> if (isArabic) "🎨 نيون" else "🎨 Neon"
            }

            val bitmap = renderClockFaceBitmap(style = style, nowMillis = now, isArabic = isArabic)

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_clock)

                views.setImageViewBitmap(R.id.img_clock_face, bitmap)
                views.setTextViewText(R.id.tv_clock_next_alarm, nextAlarmText)
                views.setTextViewText(R.id.btn_clock_style, styleLabel)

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
                views.setOnClickPendingIntent(R.id.img_clock_face, openClockPi)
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

        private fun renderClockFaceBitmap(
            style: ClockFaceStyle,
            nowMillis: Long,
            isArabic: Boolean
        ): Bitmap {
            val width = 520
            val height = 300
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val minute = cal.get(Calendar.MINUTE)
            val second = cal.get(Calendar.SECOND)
            val timeStr = String.format(Locale.US, "%02d:%02d", hour, minute)
            val locale = if (isArabic) Locale("ar") else Locale.GERMAN
            val dateStr = SimpleDateFormat("EEEE، d MMM", locale).format(Date(nowMillis))

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = RectF(4f, 4f, width - 4f, height - 4f)

            when (style) {
                ClockFaceStyle.DIGITAL_MODERN -> {
                    bgPaint.shader = LinearGradient(
                        0f, 0f, width.toFloat(), height.toFloat(),
                        intArrayOf(Color.parseColor("#0F172A"), Color.parseColor("#1E293B")),
                        null,
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawRoundRect(rect, 36f, 36f, bgPaint)

                    val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = 104f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText(timeStr, width / 2f, height / 2f + 34f, timePaint)

                    val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#94A3B8")
                        textSize = 26f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText(dateStr, width / 2f, height - 34f, datePaint)
                }

                ClockFaceStyle.ANALOG_CLASSIC -> {
                    bgPaint.color = Color.parseColor("#0F172A")
                    canvas.drawRoundRect(rect, 36f, 36f, bgPaint)

                    val cx = width * 0.32f
                    val cy = height * 0.56f
                    val radius = min(width, height) * 0.34f

                    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#38BDF8")
                        this.style = Paint.Style.STROKE
                        strokeWidth = 5f
                    }
                    canvas.drawCircle(cx, cy, radius, ringPaint)

                    val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#94A3B8")
                        strokeWidth = 3f
                        strokeCap = Paint.Cap.ROUND
                    }
                    for (i in 0 until 12) {
                        val angle = Math.toRadians((i * 30.0) - 90.0)
                        val inner = if (i % 3 == 0) radius * 0.78f else radius * 0.86f
                        val sx = cx + (inner * cos(angle)).toFloat()
                        val sy = cy + (inner * sin(angle)).toFloat()
                        val ex = cx + (radius * 0.95f * cos(angle)).toFloat()
                        val ey = cy + (radius * 0.95f * sin(angle)).toFloat()
                        canvas.drawLine(sx, sy, ex, ey, tickPaint)
                    }

                    // Hour hand
                    val hourAngle = Math.toRadians(((hour % 12) + minute / 60.0) * 30.0 - 90.0)
                    val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        strokeWidth = 7f
                        strokeCap = Paint.Cap.ROUND
                    }
                    canvas.drawLine(
                        cx, cy,
                        cx + (radius * 0.52f * cos(hourAngle)).toFloat(),
                        cy + (radius * 0.52f * sin(hourAngle)).toFloat(),
                        hourPaint
                    )

                    // Minute hand
                    val minAngle = Math.toRadians((minute + second / 60.0) * 6.0 - 90.0)
                    val minPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#38BDF8")
                        strokeWidth = 5f
                        strokeCap = Paint.Cap.ROUND
                    }
                    canvas.drawLine(
                        cx, cy,
                        cx + (radius * 0.76f * cos(minAngle)).toFloat(),
                        cy + (radius * 0.76f * sin(minAngle)).toFloat(),
                        minPaint
                    )

                    val centerDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#38BDF8")
                    }
                    canvas.drawCircle(cx, cy, 6f, centerDot)

                    // Right side digital + date
                    val rightX = width * 0.70f
                    val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = 62f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText(timeStr, rightX, cy + 10f, timePaint)

                    val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#94A3B8")
                        textSize = 22f
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText(dateStr, rightX, cy + 48f, datePaint)
                }

                ClockFaceStyle.MINIMAL_CLEAN -> {
                    bgPaint.color = Color.parseColor("#18181B")
                    canvas.drawRoundRect(rect, 36f, 36f, bgPaint)

                    val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#F4F4F5")
                        textSize = 96f
                        typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText(timeStr, width / 2f, height / 2f + 30f, timePaint)

                    val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#A1A1AA")
                        textSize = 24f
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText(dateStr, width / 2f, height - 36f, datePaint)
                }

                ClockFaceStyle.NEON_NIGHT -> {
                    bgPaint.color = Color.parseColor("#070B19")
                    canvas.drawRoundRect(rect, 36f, 36f, bgPaint)

                    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#00F5D4")
                        this.style = Paint.Style.STROKE
                        strokeWidth = 3.5f
                    }
                    canvas.drawRoundRect(rect, 36f, 36f, borderPaint)

                    val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#00F5D4")
                        textSize = 104f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                        setShadowLayer(14f, 0f, 0f, Color.parseColor("#00BBF9"))
                    }
                    canvas.drawText(timeStr, width / 2f, height / 2f + 34f, timePaint)

                    val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#00BBF9")
                        textSize = 24f
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText(dateStr, width / 2f, height - 34f, datePaint)
                }
            }

            return bmp
        }
    }
}
