package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.example.AdatyApplication
import com.example.R
import com.example.data.AppLanguage
import com.example.data.ClockFaceStyle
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

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetStyleStore.clearStyle(context, it) }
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

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_CYCLE_CLOCK_STYLE -> {
                val targetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as AdatyApplication
                        val fallbackStyle = app.repository.settingsFlow.first().clockFaceStyle
                        val styles = ClockFaceStyle.entries
                        val mgr = AppWidgetManager.getInstance(context)
                        val ids = if (targetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            intArrayOf(targetId)
                        } else {
                            mgr.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))
                        }
                        for (id in ids) {
                            val currentCustom = WidgetStyleStore.getStyle(context, id, WidgetKind.CLOCK)
                            val curFace = currentCustom.effectiveClockStyle(fallbackStyle)
                            val nextFace = styles[(styles.indexOf(curFace) + 1) % styles.size]
                            WidgetStyleStore.saveStyle(
                                context,
                                id,
                                WidgetKind.CLOCK,
                                currentCustom.copy(clockStyleName = nextFace.name)
                            )
                        }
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
            val settings = app.repository.settingsFlow.first()
            val isArabic = settings.language == AppLanguage.AR
            val globalFace = settings.clockFaceStyle
            val now = System.currentTimeMillis()
            val is24h = DateFormat.is24HourFormat(context)
            val formatter = if (isArabic) arDateFormatter.get() else deDateFormatter.get()
            val dateStr = formatter?.format(Date(now)).orEmpty()
            val amPmFormat12 = "a"

            for (widgetId in appWidgetIds) {
                val custom = WidgetStyleStore.getStyle(context, widgetId, WidgetKind.CLOCK)
                val face = custom.effectiveClockStyle(globalFace)
                val isLight = custom.isLightBackground()
                val textScale = custom.textScalePercent / 100f

                val styleLabel = when (face) {
                    ClockFaceStyle.DIGITAL_MODERN -> if (isArabic) "رقمي" else "Digital"
                    ClockFaceStyle.ANALOG_CLASSIC -> if (isArabic) "عقارب" else "Analog"
                    ClockFaceStyle.MINIMAL_CLEAN -> if (isArabic) "هادئ" else "Minimal"
                    ClockFaceStyle.NEON_NIGHT -> if (isArabic) "نيون" else "Neon"
                }

                val opts = appWidgetManager.getAppWidgetOptions(widgetId)
                val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180).coerceAtLeast(80)
                val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110).coerceAtLeast(40)

                val views = RemoteViews(context.packageName, R.layout.widget_clock)

                // Custom translucent rounded card bitmap
                val bgBmp = WidgetCardRenderer.renderCardBitmap(context, custom, minW, minH)
                views.setImageViewBitmap(R.id.widget_bg_image, bgBmp)

                val pillBgRes = if (isLight) R.drawable.widget_pill_subtle else R.drawable.widget_dark_pill_subtle
                val plusBgRes = if (isLight) R.drawable.widget_today_plus_button else R.drawable.widget_dark_plus_button
                views.setInt(R.id.btn_clock_style, "setBackgroundResource", pillBgRes)
                views.setInt(R.id.btn_clock_add_alarm, "setBackgroundResource", plusBgRes)
                views.setTextColor(R.id.btn_clock_style, custom.textColor)
                views.setTextColor(R.id.btn_clock_add_alarm, custom.textColor)
                views.setTextViewText(R.id.btn_clock_style, styleLabel)
                views.setTextViewText(R.id.tv_clock_date, dateStr)

                val timeColor = if (face == ClockFaceStyle.NEON_NIGHT) custom.accentColor else custom.textColor
                val subColor = custom.secondaryTextColor
                views.setTextColor(R.id.tv_clock_date, subColor)

                val isCompactHeight = minH < 88
                val isVeryCompact = minH < 64
                val isNarrow = minW < 155
                val density = context.resources.displayMetrics.density
                val basePadH = if (isCompactHeight) 6 else if (minH < 130) 8 else 12
                val basePadV = if (isCompactHeight) 3 else if (minH < 130) 6 else 9
                val padScale = if (custom.compactPadding) 0.68f else 1f
                val padH = (basePadH * padScale * density).toInt()
                val padV = (basePadV * padScale * density).toInt()
                views.setViewPadding(R.id.widget_clock_root, padH, padV, padH, padV)

                views.setViewVisibility(
                    R.id.clock_header_row,
                    if (isCompactHeight || !custom.showHeader) View.GONE else View.VISIBLE
                )
                views.setViewVisibility(
                    R.id.btn_clock_add_alarm,
                    if (custom.showQuickAdd) View.VISIBLE else View.GONE
                )
                views.setViewVisibility(
                    R.id.tv_clock_date,
                    if (!custom.showSecondaryInfo || isVeryCompact || (isCompactHeight && isNarrow)) {
                        View.GONE
                    } else {
                        View.VISIBLE
                    }
                )

                val timeSp = if (isCompactHeight) {
                    min(minW * 0.25f, minH * 0.56f).coerceIn(22f, 38f)
                } else {
                    min(minW * 0.29f, minH * 0.42f).coerceIn(26f, 72f)
                } * textScale
                val amPmSp = (timeSp * 0.26f).coerceIn(9f, 16f)
                val dateSp = (min(minW * 0.08f, 13f).coerceIn(9.5f, 13f)) * textScale
                views.setTextViewTextSize(R.id.tv_clock_time, TypedValue.COMPLEX_UNIT_SP, timeSp)
                views.setTextViewTextSize(R.id.tv_clock_ampm, TypedValue.COMPLEX_UNIT_SP, amPmSp)
                views.setTextViewTextSize(R.id.tv_clock_date, TypedValue.COMPLEX_UNIT_SP, dateSp)

                if (face == ClockFaceStyle.ANALOG_CLASSIC) {
                    val analogBitmap = renderAnalogFaceBitmap(
                        nowMillis = now,
                        is24h = is24h,
                        isArabic = isArabic,
                        style = custom
                    )
                    views.setViewVisibility(R.id.clock_digital_container, View.GONE)
                    views.setViewVisibility(R.id.img_clock_analog, View.VISIBLE)
                    views.setImageViewBitmap(R.id.img_clock_analog, analogBitmap)
                } else {
                    views.setViewVisibility(R.id.clock_digital_container, View.VISIBLE)
                    views.setViewVisibility(R.id.img_clock_analog, View.GONE)
                    views.setTextColor(R.id.tv_clock_time, timeColor)
                    views.setTextColor(R.id.tv_clock_ampm, subColor)
                    views.setCharSequence(R.id.tv_clock_time, "setFormat12Hour", "h:mm")
                    views.setCharSequence(R.id.tv_clock_time, "setFormat24Hour", "HH:mm")
                    views.setCharSequence(R.id.tv_clock_ampm, "setFormat12Hour", amPmFormat12)
                    views.setCharSequence(R.id.tv_clock_ampm, "setFormat24Hour", "")
                    views.setViewVisibility(
                        R.id.tv_clock_ampm,
                        if (is24h) View.GONE else View.VISIBLE
                    )
                }

                // 1. Tap clock body -> open Clock Hub
                val openClockPi = PendingIntent.getActivity(
                    context,
                    910_000 + widgetId,
                    WidgetDeepLink.buildOpenMainIntent(
                        context = context,
                        target = WidgetDeepLink.TARGET_CLOCK
                    ),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_clock_root, openClockPi)
                views.setOnClickPendingIntent(R.id.clock_center_slot, openClockPi)
                views.setOnClickPendingIntent(R.id.tv_clock_date, openClockPi)

                // 2. Tap '+' -> add alarm
                val addAlarmPi = PendingIntent.getActivity(
                    context,
                    920_000 + widgetId,
                    WidgetDeepLink.buildOpenMainIntent(
                        context = context,
                        target = WidgetDeepLink.TARGET_CLOCK,
                        openAddAlarm = true
                    ),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.btn_clock_add_alarm, addAlarmPi)

                // 3. Tap style pill -> cycle face for THIS widget
                val cycleStyleIntent = Intent(context, ClockWidgetProvider::class.java).apply {
                    action = ACTION_CYCLE_CLOCK_STYLE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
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
            isArabic: Boolean,
            style: WidgetCustomStyle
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

            val cx = width * 0.28f
            val cy = height * 0.50f
            val radius = min(width, height) * 0.42f

            val dialBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = WidgetCardRenderer.pillTintForCard(style)
            }
            canvas.drawCircle(cx, cy, radius, dialBgPaint)

            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.accentColor
                this.style = Paint.Style.STROKE
                strokeWidth = 4.5f
            }
            canvas.drawCircle(cx, cy, radius, ringPaint)

            val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.secondaryTextColor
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

            val hourAngle = Math.toRadians(((hour24 % 12) + minute / 60.0) * 30.0 - 90.0)
            val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.textColor
                strokeWidth = 6.5f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(
                cx, cy,
                cx + (radius * 0.50f * cos(hourAngle)).toFloat(),
                cy + (radius * 0.50f * sin(hourAngle)).toFloat(),
                hourPaint
            )

            val minAngle = Math.toRadians((minute + second / 60.0) * 6.0 - 90.0)
            val minPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.accentColor
                strokeWidth = 4.5f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(
                cx, cy,
                cx + (radius * 0.74f * cos(minAngle)).toFloat(),
                cy + (radius * 0.74f * sin(minAngle)).toFloat(),
                minPaint
            )

            val centerDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.accentColor }
            canvas.drawCircle(cx, cy, 5.5f, centerDot)

            val rightX = width * 0.69f
            val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.textColor
                textSize = (if (is24h) 58f else 46f) * (style.textScalePercent / 100f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(timeStr, rightX, cy + 18f, timePaint)

            return bmp
        }
    }
}
