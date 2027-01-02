package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import com.example.data.ClockFaceStyle
import org.json.JSONObject
import kotlin.math.roundToInt

enum class WidgetKind(
    val key: String,
    val titleAr: String,
    val subtitleAr: String
) {
    CLOCK(
        key = "clock",
        titleAr = "ودجت الساعة والمنبه",
        subtitleAr = "ساعة رقمية أو عقارب مع التاريخ وزر إضافة منبه"
    ),
    MONTH_CALENDAR(
        key = "month_calendar",
        titleAr = "ودجت تقويم الشهر",
        subtitleAr = "شبكة أيام الشهر مع إبراز اليوم وأرقام الأسابيع"
    ),
    TODAY_HABITS(
        key = "today_habits",
        titleAr = "ودجت عادات اليوم",
        subtitleAr = "قائمة تفاعلية لعادات اليوم مع شارات السلسلة"
    ),
    MONTH_GOALS(
        key = "month_goals",
        titleAr = "ودجت أهداف الشهر",
        subtitleAr = "شجرة أهداف الشهر مع شريط التقدم والإنجاز"
    ),
    WEEK_GOALS(
        key = "week_goals",
        titleAr = "ودجت أهداف الأسبوع",
        subtitleAr = "أهداف الأسبوع الحالي بتنظيم شجري واضح"
    ),
    PDF_READER(
        key = "pdf_reader",
        titleAr = "ودجت قارئ الـ PDF",
        subtitleAr = "عرض صفحة كاملة من ملف PDF مع أزرار تقليب وحفظ علامة القراءة"
    );

    companion object {
        fun fromKey(raw: String?): WidgetKind =
            entries.firstOrNull { it.key == raw } ?: CLOCK
    }
}

data class WidgetStylePreset(
    val id: String,
    val titleAr: String,
    val style: WidgetCustomStyle
)

data class WidgetCustomStyle(
    val presetId: String = "calm_blue",
    val backgroundColor: Int = Color.parseColor("#0F172A"),
    val opacityPercent: Int = 92,
    val textColor: Int = Color.parseColor("#F1F5F9"),
    val secondaryTextColor: Int = Color.parseColor("#94A3B8"),
    val accentColor: Int = Color.parseColor("#38BDF8"),
    val borderEnabled: Boolean = true,
    val borderColor: Int = Color.parseColor("#38BDF8"),
    val borderWidthDp: Int = 1,
    val borderOpacityPercent: Int = 35,
    val cornerRadiusDp: Int = 20,
    val textScalePercent: Int = 100,
    val showHeader: Boolean = true,
    val showSecondaryInfo: Boolean = true,
    val showQuickAdd: Boolean = true,
    val showStreakBadges: Boolean = true,
    val showTreeLines: Boolean = true,
    val compactPadding: Boolean = false,
    val clockStyleName: String? = null
) {
    fun clamped(): WidgetCustomStyle = copy(
        opacityPercent = opacityPercent.coerceIn(0, 100),
        borderWidthDp = borderWidthDp.coerceIn(1, 3),
        borderOpacityPercent = borderOpacityPercent.coerceIn(10, 100),
        cornerRadiusDp = cornerRadiusDp.coerceIn(8, 32),
        textScalePercent = textScalePercent.coerceIn(80, 125)
    )

    fun effectiveClockStyle(fallback: ClockFaceStyle): ClockFaceStyle {
        val raw = clockStyleName ?: return fallback
        return runCatching { ClockFaceStyle.valueOf(raw) }.getOrDefault(fallback)
    }

    fun isLightBackground(): Boolean {
        val lum = (0.299 * Color.red(backgroundColor) +
            0.587 * Color.green(backgroundColor) +
            0.114 * Color.blue(backgroundColor)) / 255.0
        return lum > 0.62
    }

    fun toJson(): String = JSONObject().apply {
        put("presetId", presetId)
        put("bg", backgroundColor)
        put("opacity", opacityPercent)
        put("text", textColor)
        put("secText", secondaryTextColor)
        put("accent", accentColor)
        put("borderEnabled", borderEnabled)
        put("borderColor", borderColor)
        put("borderWidth", borderWidthDp)
        put("borderOpacity", borderOpacityPercent)
        put("radius", cornerRadiusDp)
        put("textScale", textScalePercent)
        put("showHeader", showHeader)
        put("showSecondary", showSecondaryInfo)
        put("showQuickAdd", showQuickAdd)
        put("showStreak", showStreakBadges)
        put("showTree", showTreeLines)
        put("compact", compactPadding)
        if (clockStyleName != null) put("clockStyle", clockStyleName)
    }.toString()

    companion object {
        fun fromJson(raw: String?): WidgetCustomStyle? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val o = JSONObject(raw)
                WidgetCustomStyle(
                    presetId = o.optString("presetId", "custom"),
                    backgroundColor = o.optInt("bg", Color.parseColor("#0F172A")),
                    opacityPercent = o.optInt("opacity", 92),
                    textColor = o.optInt("text", Color.parseColor("#F1F5F9")),
                    secondaryTextColor = o.optInt("secText", Color.parseColor("#94A3B8")),
                    accentColor = o.optInt("accent", Color.parseColor("#38BDF8")),
                    borderEnabled = o.optBoolean("borderEnabled", true),
                    borderColor = o.optInt("borderColor", Color.parseColor("#38BDF8")),
                    borderWidthDp = o.optInt("borderWidth", 1),
                    borderOpacityPercent = o.optInt("borderOpacity", 35),
                    cornerRadiusDp = o.optInt("radius", 20),
                    textScalePercent = o.optInt("textScale", 100),
                    showHeader = o.optBoolean("showHeader", true),
                    showSecondaryInfo = o.optBoolean("showSecondary", true),
                    showQuickAdd = o.optBoolean("showQuickAdd", true),
                    showStreakBadges = o.optBoolean("showStreak", true),
                    showTreeLines = o.optBoolean("showTree", true),
                    compactPadding = o.optBoolean("compact", false),
                    clockStyleName = if (o.has("clockStyle")) o.optString("clockStyle").takeIf { it.isNotBlank() } else null
                ).clamped()
            }.getOrNull()
        }

        val PRESETS: List<WidgetStylePreset> = listOf(
            WidgetStylePreset(
                id = "calm_blue",
                titleAr = "أزرق هادئ",
                style = WidgetCustomStyle(
                    presetId = "calm_blue",
                    backgroundColor = Color.parseColor("#0F172A"),
                    opacityPercent = 92,
                    textColor = Color.parseColor("#F1F5F9"),
                    secondaryTextColor = Color.parseColor("#94A3B8"),
                    accentColor = Color.parseColor("#38BDF8"),
                    borderEnabled = true,
                    borderColor = Color.parseColor("#38BDF8"),
                    borderWidthDp = 1,
                    borderOpacityPercent = 32,
                    cornerRadiusDp = 20
                )
            ),
            WidgetStylePreset(
                id = "ocean_glass",
                titleAr = "زجاجي داكن",
                style = WidgetCustomStyle(
                    presetId = "ocean_glass",
                    backgroundColor = Color.parseColor("#0C4A6E"),
                    opacityPercent = 48,
                    textColor = Color.parseColor("#FFFFFF"),
                    secondaryTextColor = Color.parseColor("#DBEAFE"),
                    accentColor = Color.parseColor("#7DD3FC"),
                    borderEnabled = true,
                    borderColor = Color.parseColor("#BAE6FD"),
                    borderWidthDp = 1,
                    borderOpacityPercent = 55,
                    cornerRadiusDp = 22
                )
            ),
            WidgetStylePreset(
                id = "frost_light",
                titleAr = "زجاجي فاتح",
                style = WidgetCustomStyle(
                    presetId = "frost_light",
                    backgroundColor = Color.parseColor("#FFFFFF"),
                    opacityPercent = 66,
                    textColor = Color.parseColor("#0F172A"),
                    secondaryTextColor = Color.parseColor("#334155"),
                    accentColor = Color.parseColor("#0369A1"),
                    borderEnabled = true,
                    borderColor = Color.parseColor("#FFFFFF"),
                    borderWidthDp = 1,
                    borderOpacityPercent = 80,
                    cornerRadiusDp = 22
                )
            ),
            WidgetStylePreset(
                id = "pure_light",
                titleAr = "أبيض نقي",
                style = WidgetCustomStyle(
                    presetId = "pure_light",
                    backgroundColor = Color.parseColor("#FFFFFF"),
                    opacityPercent = 96,
                    textColor = Color.parseColor("#1E293B"),
                    secondaryTextColor = Color.parseColor("#475569"),
                    accentColor = Color.parseColor("#0284C7"),
                    borderEnabled = true,
                    borderColor = Color.parseColor("#CBD5E1"),
                    borderWidthDp = 1,
                    borderOpacityPercent = 85,
                    cornerRadiusDp = 20
                )
            ),
            WidgetStylePreset(
                id = "obsidian_deep",
                titleAr = "ليلي عميق",
                style = WidgetCustomStyle(
                    presetId = "obsidian_deep",
                    backgroundColor = Color.parseColor("#060A14"),
                    opacityPercent = 95,
                    textColor = Color.parseColor("#F5FBFF"),
                    secondaryTextColor = Color.parseColor("#8FA9C2"),
                    accentColor = Color.parseColor("#00D4FF"),
                    borderEnabled = true,
                    borderColor = Color.parseColor("#00D4FF"),
                    borderWidthDp = 1,
                    borderOpacityPercent = 40,
                    cornerRadiusDp = 20
                )
            ),
            WidgetStylePreset(
                id = "calm_teal",
                titleAr = "تركواز متزن",
                style = WidgetCustomStyle(
                    presetId = "calm_teal",
                    backgroundColor = Color.parseColor("#062B27"),
                    opacityPercent = 90,
                    textColor = Color.parseColor("#ECFEFF"),
                    secondaryTextColor = Color.parseColor("#99F6E4"),
                    accentColor = Color.parseColor("#2DD4BF"),
                    borderEnabled = true,
                    borderColor = Color.parseColor("#2DD4BF"),
                    borderWidthDp = 1,
                    borderOpacityPercent = 40,
                    cornerRadiusDp = 20
                )
            ),
            WidgetStylePreset(
                id = "transparent_minimal",
                titleAr = "شفاف بالكامل",
                style = WidgetCustomStyle(
                    presetId = "transparent_minimal",
                    backgroundColor = Color.parseColor("#0F172A"),
                    opacityPercent = 0,
                    textColor = Color.parseColor("#FFFFFF"),
                    secondaryTextColor = Color.parseColor("#E2E8F0"),
                    accentColor = Color.parseColor("#38BDF8"),
                    borderEnabled = false,
                    borderColor = Color.parseColor("#FFFFFF"),
                    borderWidthDp = 1,
                    borderOpacityPercent = 25,
                    cornerRadiusDp = 20
                )
            )
        )

        val BG_SWATCHES: List<Int> = listOf(
            Color.parseColor("#0F172A"), // Slate Navy
            Color.parseColor("#0C4A6E"), // Deep Horizon Blue
            Color.parseColor("#060A14"), // Obsidian Black
            Color.parseColor("#1E293B"), // Muted Charcoal Blue
            Color.parseColor("#062B27"), // Calm Deep Teal
            Color.parseColor("#172554"), // Midnight Indigo
            Color.parseColor("#FFFFFF"), // Pure White
            Color.parseColor("#F4F7F9"), // Soft Cloud
            Color.parseColor("#E0F2FE"), // Ice Blue Tint
            Color.parseColor("#1F2937")  // Neutral Graphite
        )

        val ACCENT_SWATCHES: List<Int> = listOf(
            Color.parseColor("#38BDF8"), // Soft Sky Blue
            Color.parseColor("#0284C7"), // Serene Cerulean
            Color.parseColor("#0369A1"), // Deep Horizon
            Color.parseColor("#2DD4BF"), // Soft Teal
            Color.parseColor("#0D9488"), // Balanced Teal
            Color.parseColor("#00D4FF"), // Crisp Cyan
            Color.parseColor("#F59E0B"), // Warm Amber
            Color.parseColor("#818CF8")  // Soft Periwinkle
        )

        val TEXT_SWATCHES: List<Int> = listOf(
            Color.parseColor("#F1F5F9"),
            Color.parseColor("#FFFFFF"),
            Color.parseColor("#DBEAFE"),
            Color.parseColor("#1E293B"),
            Color.parseColor("#0F172A"),
            Color.parseColor("#0C4A6E")
        )

        val BORDER_SWATCHES: List<Int> = listOf(
            Color.parseColor("#38BDF8"),
            Color.parseColor("#BAE6FD"),
            Color.parseColor("#FFFFFF"),
            Color.parseColor("#CBD5E1"),
            Color.parseColor("#2DD4BF"),
            Color.parseColor("#475569")
        )
    }
}

object WidgetStyleStore {
    private const val PREFS_NAME = "adaty_widget_styles"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getStyle(context: Context, appWidgetId: Int, kind: WidgetKind): WidgetCustomStyle {
        val sp = prefs(context)
        val perInstance = WidgetCustomStyle.fromJson(sp.getString("style_id_$appWidgetId", null))
        if (perInstance != null) return perInstance
        val kindDefault = WidgetCustomStyle.fromJson(sp.getString("style_default_${kind.key}", null))
        return kindDefault ?: defaultForKind(kind)
    }

    fun getDefaultStyle(context: Context, kind: WidgetKind): WidgetCustomStyle {
        val sp = prefs(context)
        return WidgetCustomStyle.fromJson(sp.getString("style_default_${kind.key}", null))
            ?: defaultForKind(kind)
    }

    fun saveStyle(context: Context, appWidgetId: Int, kind: WidgetKind, style: WidgetCustomStyle) {
        val clean = style.clamped()
        prefs(context).edit()
            .putString("style_id_$appWidgetId", clean.toJson())
            .putString("style_default_${kind.key}", clean.toJson())
            .apply()
    }

    fun saveDefaultStyle(context: Context, kind: WidgetKind, style: WidgetCustomStyle) {
        prefs(context).edit()
            .putString("style_default_${kind.key}", style.clamped().toJson())
            .apply()
    }

    fun clearStyle(context: Context, appWidgetId: Int) {
        prefs(context).edit().remove("style_id_$appWidgetId").apply()
    }

    fun defaultForKind(kind: WidgetKind): WidgetCustomStyle = when (kind) {
        WidgetKind.TODAY_HABITS -> WidgetCustomStyle.PRESETS.first { it.id == "pure_light" }.style
        else -> WidgetCustomStyle.PRESETS.first { it.id == "calm_blue" }.style
    }
}

/**
 * Renders crisp rounded translucent card bitmaps for RemoteViews backgrounds
 * and small pill/cell badges with exact user opacity, radius, and border width.
 */
object WidgetCardRenderer {

    fun withAlpha(rgbColor: Int, alphaPercent: Int): Int {
        val a = ((alphaPercent.coerceIn(0, 100) / 100f) * 255f).roundToInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(rgbColor), Color.green(rgbColor), Color.blue(rgbColor))
    }

    fun renderCardBitmap(
        context: Context,
        style: WidgetCustomStyle,
        widgetWidthDp: Int,
        widgetHeightDp: Int
    ): Bitmap {
        val wDp = widgetWidthDp.coerceIn(96, 480)
        val hDp = widgetHeightDp.coerceIn(56, 480)
        // Render at ~2px/dp (capped cleanly) so corners stay ultra crisp with low memory footprint
        val scale = (context.resources.displayMetrics.density).coerceIn(1.5f, 2.2f)
        val pxW = (wDp * scale).roundToInt().coerceAtMost(720)
        val pxH = (hDp * scale).roundToInt().coerceAtMost(720)

        val bmp = Bitmap.createBitmap(pxW, pxH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val strokePx = if (style.borderEnabled) (style.borderWidthDp * scale).coerceAtLeast(1.5f) else 0f
        val inset = strokePx / 2f
        val rect = RectF(inset, inset, pxW - inset, pxH - inset)
        val maxRadius = (minOf(rect.width(), rect.height()) / 2f)
        val radiusPx = (style.cornerRadiusDp * scale).coerceIn(4f, maxRadius)

        val bgAlphaColor = withAlpha(style.backgroundColor, style.opacityPercent)
        if (Color.alpha(bgAlphaColor) > 0) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bgAlphaColor
                this.style = Paint.Style.FILL
            }
            canvas.drawRoundRect(rect, radiusPx, radiusPx, fillPaint)
        }

        if (style.borderEnabled && style.borderOpacityPercent > 0) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(style.borderColor, style.borderOpacityPercent)
                this.style = Paint.Style.STROKE
                strokeWidth = strokePx
            }
            canvas.drawRoundRect(rect, radiusPx, radiusPx, borderPaint)
        }

        return bmp
    }

    fun renderRoundedPillBitmap(
        widthPx: Int,
        heightPx: Int,
        radiusPx: Float,
        fillColor: Int,
        strokeColor: Int = Color.TRANSPARENT,
        strokeWidthPx: Float = 0f
    ): Bitmap {
        val w = widthPx.coerceAtLeast(12)
        val h = heightPx.coerceAtLeast(12)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val inset = strokeWidthPx / 2f
        val rect = RectF(inset, inset, w - inset, h - inset)
        val r = radiusPx.coerceIn(2f, minOf(rect.width(), rect.height()) / 2f)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(rect, r, r, fill)

        if (strokeWidthPx > 0f && Color.alpha(strokeColor) > 0) {
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = strokeColor
                style = Paint.Style.STROKE
                strokeWidth = strokeWidthPx
            }
            canvas.drawRoundRect(rect, r, r, stroke)
        }
        return bmp
    }

    fun readableOnColor(bg: Int): Int {
        val lum = (0.299 * Color.red(bg) + 0.587 * Color.green(bg) + 0.114 * Color.blue(bg)) / 255.0
        return if (lum > 0.58) Color.parseColor("#0F172A") else Color.parseColor("#FFFFFF")
    }

    fun pillTintForCard(style: WidgetCustomStyle): Int {
        return if (style.isLightBackground()) {
            withAlpha(Color.parseColor("#0F172A"), if (style.opacityPercent < 35) 18 else 8)
        } else {
            withAlpha(Color.parseColor("#FFFFFF"), if (style.opacityPercent < 35) 22 else 14)
        }
    }

    /** Convenience check so unused imports stay clean in older compilers */
    @Suppress("unused")
    fun placeholderGradient(color: Int): GradientDrawable = GradientDrawable().apply { setColor(color) }
}
