package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AdatyApplication
import com.example.R
import com.example.data.AdatyDatabase
import com.example.data.AppSettings
import com.example.data.ClockFaceStyle
import com.example.data.PdfDocumentEntity
import com.example.ui.components.AdatyOutlinedButton
import com.example.ui.components.AdatyPrimaryButton
import com.example.ui.theme.AdatyTheme
import com.example.ui.wellbeing.LocalWellbeingPalette
import com.example.ui.wellbeing.ProvideWellbeingPalette
import kotlin.math.roundToInt

class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        val explicitKind = intent.getStringExtra(EXTRA_WIDGET_KIND)?.let { WidgetKind.fromKey(it) }
        val isLauncherConfigure = intent.action == AppWidgetManager.ACTION_APPWIDGET_CONFIGURE &&
            appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID

        if (isLauncherConfigure) {
            setResult(
                RESULT_CANCELED,
                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            )
        }

        val kind = explicitKind ?: detectKind(this, appWidgetId) ?: WidgetKind.CLOCK
        val initialStyle = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            WidgetStyleStore.getStyle(this, appWidgetId, kind)
        } else {
            WidgetStyleStore.getDefaultStyle(this, kind)
        }

        val app = application as? AdatyApplication

        setContent {
            val settings by (app?.settingsStore?.settingsFlow?.collectAsState(initial = AppSettings())
                ?: remember { mutableStateOf(AppSettings()) })

            AdatyTheme(
                themeMode = settings.themeMode,
                fontStyle = settings.fontStyle
            ) {
                ProvideWellbeingPalette {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        WidgetConfigScreen(
                            kind = kind,
                            appWidgetId = appWidgetId,
                            initialStyle = initialStyle,
                            hasSpecificInstance = appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID,
                            isLauncherConfigure = isLauncherConfigure,
                            onCancel = { finish() },
                            onSave = { finalStyle, applyToAll ->
                                persistAndRefresh(
                                    context = this@WidgetConfigActivity,
                                    appWidgetId = appWidgetId,
                                    kind = kind,
                                    style = finalStyle,
                                    applyToAllOfKind = applyToAll
                                )
                                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                    setResult(
                                        RESULT_OK,
                                        Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                    )
                                } else {
                                    setResult(RESULT_OK)
                                }
                                finish()
                            }
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_WIDGET_KIND = "extra_widget_kind"

        fun createLaunchIntent(
            context: Context,
            appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
            kind: WidgetKind
        ): Intent = Intent(context, WidgetConfigActivity::class.java).apply {
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            putExtra(EXTRA_WIDGET_KIND, kind.key)
        }

        fun detectKind(context: Context, appWidgetId: Int): WidgetKind? {
            if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return null
            val info = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId) ?: return null
            val cls = info.provider.className
            return when {
                cls.endsWith("ClockWidgetProvider") -> WidgetKind.CLOCK
                cls.endsWith("MonthCalendarWidgetProvider") -> WidgetKind.MONTH_CALENDAR
                cls.endsWith("TodayHabitsWidgetProvider") -> WidgetKind.TODAY_HABITS
                cls.endsWith("MonthGoalsWidgetProvider") -> WidgetKind.MONTH_GOALS
                cls.endsWith("WeekGoalsWidgetProvider") -> WidgetKind.WEEK_GOALS
                cls.endsWith("PdfReaderWidgetProvider") -> WidgetKind.PDF_READER
                else -> null
            }
        }

        fun providerClassFor(kind: WidgetKind): Class<*> = when (kind) {
            WidgetKind.CLOCK -> ClockWidgetProvider::class.java
            WidgetKind.MONTH_CALENDAR -> MonthCalendarWidgetProvider::class.java
            WidgetKind.TODAY_HABITS -> TodayHabitsWidgetProvider::class.java
            WidgetKind.MONTH_GOALS -> MonthGoalsWidgetProvider::class.java
            WidgetKind.WEEK_GOALS -> WeekGoalsWidgetProvider::class.java
            WidgetKind.PDF_READER -> PdfReaderWidgetProvider::class.java
        }

        fun activeIdsFor(context: Context, kind: WidgetKind): IntArray =
            AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, providerClassFor(kind)))

        private fun persistAndRefresh(
            context: Context,
            appWidgetId: Int,
            kind: WidgetKind,
            style: WidgetCustomStyle,
            applyToAllOfKind: Boolean
        ) {
            val clean = style.clamped()
            val mgr = AppWidgetManager.getInstance(context)
            val allIds = activeIdsFor(context, kind)

            if (applyToAllOfKind) {
                WidgetStyleStore.saveDefaultStyle(context, kind, clean)
                allIds.forEach { id -> WidgetStyleStore.saveStyle(context, id, kind, clean) }
            } else if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                WidgetStyleStore.saveStyle(context, appWidgetId, kind, clean)
            } else {
                WidgetStyleStore.saveDefaultStyle(context, kind, clean)
            }

            val targetIds = when {
                applyToAllOfKind -> allIds
                appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID -> intArrayOf(appWidgetId)
                else -> allIds
            }

            if (targetIds.isEmpty()) return

            when (kind) {
                WidgetKind.CLOCK -> ClockWidgetProvider.updateWidgets(context, mgr, targetIds)
                WidgetKind.MONTH_CALENDAR -> MonthCalendarWidgetProvider.updateWidgets(context, mgr, targetIds)
                WidgetKind.TODAY_HABITS -> {
                    TodayHabitsWidgetProvider.updateWidgets(context, mgr, targetIds) {
                        mgr.notifyAppWidgetViewDataChanged(targetIds, R.id.list_today_habits)
                    }
                }
                WidgetKind.MONTH_GOALS -> {
                    MonthGoalsWidgetProvider.updateWidgets(context, mgr, targetIds) {
                        mgr.notifyAppWidgetViewDataChanged(targetIds, R.id.list_goals)
                    }
                }
                WidgetKind.WEEK_GOALS -> {
                    WeekGoalsWidgetProvider.updateWidgets(context, mgr, targetIds) {
                        mgr.notifyAppWidgetViewDataChanged(targetIds, R.id.list_goals)
                    }
                }
                WidgetKind.PDF_READER -> PdfReaderWidgetProvider.updateWidgets(context, mgr, targetIds)
            }
        }
    }
}

@Composable
private fun WidgetConfigScreen(
    kind: WidgetKind,
    appWidgetId: Int,
    initialStyle: WidgetCustomStyle,
    hasSpecificInstance: Boolean,
    isLauncherConfigure: Boolean,
    onCancel: () -> Unit,
    onSave: (WidgetCustomStyle, Boolean) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val pal = LocalWellbeingPalette.current
    var style by remember(kind) { mutableStateOf(initialStyle.clamped()) }
    var backdrop by remember { mutableStateOf(WallpaperBackdrop.OCEAN) }
    val pdfDocs by remember(context, kind) {
        if (kind == WidgetKind.PDF_READER) {
            AdatyDatabase.getInstance(context).pdfDocumentDao().observeAll()
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList<PdfDocumentEntity>())
        }
    }.collectAsState(initial = emptyList())
    var selectedPdfId by remember(context, appWidgetId, kind) {
        mutableStateOf(
            if (kind == WidgetKind.PDF_READER) {
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    PdfWidgetStateStore.getPdfIdForWidget(context, appWidgetId)
                } else {
                    PdfWidgetStateStore.getDefaultPdfId(context)
                }
            } else 0L
        )
    }
    var applyToAll by remember { mutableStateOf(!hasSpecificInstance) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("widget_config_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "رجوع",
                    tint = pal.textPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "تخصيص ${kind.titleAr}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = pal.textPrimary
                )
                Text(
                    text = if (isLauncherConfigure) "اختر الألوان والشفافية قبل إضافة الودجت"
                    else kind.subtitleAr,
                    style = MaterialTheme.typography.labelSmall,
                    color = pal.textSecondary
                )
            }
            IconButton(
                onClick = { style = WidgetStyleStore.defaultForKind(kind) },
                modifier = Modifier.testTag("widget_config_reset_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "إعادة ضبط الافتراضي",
                    tint = pal.bluePrimary
                )
            }
        }

        // Scrollable Customization Content
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Preview Stage over switchable wallpaper
            WallpaperPreviewStage(
                backdrop = backdrop,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("widget_config_preview_stage")
            ) {
                WidgetPreviewCard(
                    kind = kind,
                    style = style,
                    compact = false
                )
            }

            if (kind == WidgetKind.PDF_READER) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = pal.surface,
                    border = BorderStroke(1.dp, pal.border)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "اختيار ملف الـ PDF المعروض",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = pal.textPrimary
                        )
                        if (pdfDocs.isEmpty()) {
                            Text(
                                text = "لا توجد ملفات مرفوعة بعد. افتح «مكتبة الـ PDF» داخل التطبيق لإضافة كتاب أو ملخص.",
                                style = MaterialTheme.typography.bodySmall,
                                color = pal.textSecondary
                            )
                        } else {
                            pdfDocs.forEach { doc ->
                                val isSelected = doc.id == selectedPdfId || (selectedPdfId == 0L && doc == pdfDocs.first())
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) pal.bluePrimary.copy(alpha = 0.14f) else Color.Transparent,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) pal.bluePrimary else pal.border
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedPdfId = doc.id
                                            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                                PdfWidgetStateStore.setPdfIdForWidget(context, appWidgetId, doc.id)
                                            } else {
                                                PdfWidgetStateStore.setDefaultPdfId(context, doc.id)
                                            }
                                            WidgetUpdater.refreshPdfWidgets(context)
                                        }
                                        .testTag("widget_config_pdf_${doc.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = doc.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = pal.textPrimary
                                            )
                                            Text(
                                                text = "صفحة ${doc.currentPage + 1} من ${doc.pageCount}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = pal.textSecondary
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "مختار",
                                                tint = pal.bluePrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Wallpaper Backdrop Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "خلفية المعاينة:",
                    style = MaterialTheme.typography.labelMedium,
                    color = pal.textSecondary,
                    fontWeight = FontWeight.SemiBold
                )
                WallpaperBackdrop.entries.forEach { option ->
                    val selected = backdrop == option
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) pal.bluePrimary else pal.surface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) pal.bluePrimary else pal.border
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { backdrop = option }
                            .testTag("backdrop_${option.key}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = option.labelAr,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) pal.onBluePrimary else pal.textPrimary
                            )
                        }
                    }
                }
            }

            // Quick Style Presets
            ConfigSectionCard(title = "أنماط جاهزة سريعة") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WidgetCustomStyle.PRESETS.forEach { preset ->
                        val isSelected = style.presetId == preset.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) pal.blueContainer else pal.surfaceSubtle,
                            border = BorderStroke(
                                width = if (isSelected) 1.8.dp else 1.dp,
                                color = if (isSelected) pal.bluePrimary else pal.border
                            ),
                            modifier = Modifier
                                .height(56.dp)
                                .clickable {
                                    style = preset.style.copy(
                                        clockStyleName = style.clockStyleName,
                                        showHeader = style.showHeader,
                                        showSecondaryInfo = style.showSecondaryInfo,
                                        showQuickAdd = style.showQuickAdd,
                                        showStreakBadges = style.showStreakBadges,
                                        showTreeLines = style.showTreeLines,
                                        compactPadding = style.compactPadding,
                                        textScalePercent = style.textScalePercent
                                    )
                                }
                                .testTag("preset_${preset.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Color(
                                                WidgetCardRenderer.withAlpha(
                                                    preset.style.backgroundColor,
                                                    preset.style.opacityPercent.coerceAtLeast(18)
                                                )
                                            )
                                        )
                                        .border(
                                            width = 1.5.dp,
                                            color = Color(preset.style.accentColor),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = Color(preset.style.accentColor),
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = preset.titleAr,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) pal.onBlueContainer else pal.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Clock Face Style selector (only for CLOCK widget)
            if (kind == WidgetKind.CLOCK) {
                ConfigSectionCard(title = "شكل الساعة") {
                    val activeFace = style.effectiveClockStyle(ClockFaceStyle.DIGITAL_MODERN)
                    val faces = listOf(
                        ClockFaceStyle.DIGITAL_MODERN to "رقمي",
                        ClockFaceStyle.ANALOG_CLASSIC to "عقارب",
                        ClockFaceStyle.MINIMAL_CLEAN to "هادئ",
                        ClockFaceStyle.NEON_NIGHT to "نيون"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        faces.forEach { (face, label) ->
                            val selected = activeFace == face
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) pal.bluePrimary else pal.surfaceSubtle,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (selected) pal.bluePrimary else pal.border
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable {
                                        style = style.copy(clockStyleName = face.name)
                                    }
                                    .testTag("clock_face_${face.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) pal.onBluePrimary else pal.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Transparency, Corner Radius, Text Scale
            ConfigSectionCard(title = "الشفافية والمقاسات") {
                LabeledSliderRow(
                    title = "شفافية الخلفية (الوضوح)",
                    valueLabel = "${style.opacityPercent}%",
                    value = style.opacityPercent.toFloat(),
                    range = 0f..100f,
                    testTag = "slider_opacity",
                    onValueChange = {
                        style = style.copy(
                            presetId = "custom",
                            opacityPercent = it.roundToInt()
                        )
                    }
                )
                HorizontalDivider(color = pal.border.copy(alpha = 0.45f))
                LabeledSliderRow(
                    title = "انحناء الزوايا",
                    valueLabel = "${style.cornerRadiusDp}dp",
                    value = style.cornerRadiusDp.toFloat(),
                    range = 8f..32f,
                    testTag = "slider_radius",
                    onValueChange = {
                        style = style.copy(
                            presetId = "custom",
                            cornerRadiusDp = it.roundToInt()
                        )
                    }
                )
                HorizontalDivider(color = pal.border.copy(alpha = 0.45f))
                LabeledSliderRow(
                    title = "حجم الخط داخل الودجت",
                    valueLabel = "${style.textScalePercent}%",
                    value = style.textScalePercent.toFloat(),
                    range = 80f..125f,
                    testTag = "slider_text_scale",
                    onValueChange = {
                        style = style.copy(textScalePercent = it.roundToInt())
                    }
                )
            }

            // Colors Card
            ConfigSectionCard(title = "الألوان") {
                Text("لون الخلفية", style = MaterialTheme.typography.labelMedium, color = pal.textSecondary)
                Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    ColorSwatchRow(
                        colors = WidgetCustomStyle.BG_SWATCHES,
                        selectedColor = style.backgroundColor,
                        onSelect = { bg ->
                            val autoIsLight = WidgetCustomStyle(backgroundColor = bg).isLightBackground()
                            style = style.copy(
                                presetId = "custom",
                                backgroundColor = bg,
                                textColor = if (autoIsLight) android.graphics.Color.parseColor("#0F172A")
                                else android.graphics.Color.parseColor("#F1F5F9"),
                                secondaryTextColor = if (autoIsLight) android.graphics.Color.parseColor("#475569")
                                else android.graphics.Color.parseColor("#94A3B8")
                            )
                        }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text("اللون المميز (التركيز والأزرار)", style = MaterialTheme.typography.labelMedium, color = pal.textSecondary)
                Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    ColorSwatchRow(
                        colors = WidgetCustomStyle.ACCENT_SWATCHES,
                        selectedColor = style.accentColor,
                        onSelect = { accent ->
                            style = style.copy(presetId = "custom", accentColor = accent)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text("لون النصوص", style = MaterialTheme.typography.labelMedium, color = pal.textSecondary)
                Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    ColorSwatchRow(
                        colors = WidgetCustomStyle.TEXT_SWATCHES,
                        selectedColor = style.textColor,
                        onSelect = { tc ->
                            style = style.copy(
                                presetId = "custom",
                                textColor = tc,
                                secondaryTextColor = WidgetCardRenderer.withAlpha(tc, 72)
                            )
                        }
                    )
                }
            }

            // Border Customization Card
            ConfigSectionCard(title = "الإطار الخارجي") {
                ToggleRow(
                    title = "إظهار إطار حول الودجت",
                    checked = style.borderEnabled,
                    testTag = "toggle_border",
                    onCheckedChange = { style = style.copy(presetId = "custom", borderEnabled = it) }
                )
                if (style.borderEnabled) {
                    LabeledSliderRow(
                        title = "سُمك الإطار",
                        valueLabel = "${style.borderWidthDp}dp",
                        value = style.borderWidthDp.toFloat(),
                        range = 1f..3f,
                        steps = 1,
                        testTag = "slider_border_width",
                        onValueChange = {
                            style = style.copy(presetId = "custom", borderWidthDp = it.roundToInt())
                        }
                    )
                    LabeledSliderRow(
                        title = "شفافية الإطار",
                        valueLabel = "${style.borderOpacityPercent}%",
                        value = style.borderOpacityPercent.toFloat(),
                        range = 10f..100f,
                        testTag = "slider_border_opacity",
                        onValueChange = {
                            style = style.copy(presetId = "custom", borderOpacityPercent = it.roundToInt())
                        }
                    )
                    Text("لون الإطار", style = MaterialTheme.typography.labelMedium, color = pal.textSecondary)
                    Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        ColorSwatchRow(
                            colors = WidgetCustomStyle.BORDER_SWATCHES,
                            selectedColor = style.borderColor,
                            onSelect = { bc ->
                                style = style.copy(presetId = "custom", borderColor = bc)
                            }
                        )
                    }
                }
            }

            // Element Visibility & Details
            ConfigSectionCard(title = "تفاصيل العرض") {
                ToggleRow(
                    title = "إظهار الشريط العلوي (العنوان)",
                    checked = style.showHeader,
                    testTag = "toggle_header",
                    onCheckedChange = { style = style.copy(showHeader = it) }
                )
                ToggleRow(
                    title = when (kind) {
                        WidgetKind.CLOCK -> "إظهار التاريخ"
                        WidgetKind.MONTH_CALENDAR -> "إظهار عمود أرقام الأسابيع"
                        WidgetKind.TODAY_HABITS -> "إظهار عداد التقدم والفترات"
                        else -> "إظهار شريط وعداد التقدم"
                    },
                    checked = style.showSecondaryInfo,
                    testTag = "toggle_secondary",
                    onCheckedChange = { style = style.copy(showSecondaryInfo = it) }
                )
                if (kind == WidgetKind.CLOCK || kind == WidgetKind.MONTH_CALENDAR || kind == WidgetKind.TODAY_HABITS) {
                    ToggleRow(
                        title = "إظهار زر الإضافة السريعة (+)",
                        checked = style.showQuickAdd,
                        testTag = "toggle_quick_add",
                        onCheckedChange = { style = style.copy(showQuickAdd = it) }
                    )
                }
                if (kind == WidgetKind.TODAY_HABITS) {
                    ToggleRow(
                        title = "إظهار شارات سلسلة الأيام (اللهب)",
                        checked = style.showStreakBadges,
                        testTag = "toggle_streaks",
                        onCheckedChange = { style = style.copy(showStreakBadges = it) }
                    )
                }
                if (kind == WidgetKind.MONTH_GOALS || kind == WidgetKind.WEEK_GOALS) {
                    ToggleRow(
                        title = "إظهار خطوط التفرع الشجري",
                        checked = style.showTreeLines,
                        testTag = "toggle_tree_lines",
                        onCheckedChange = { style = style.copy(showTreeLines = it) }
                    )
                }
                ToggleRow(
                    title = "مسافات مدمجة (تناسب المساحات الصغيرة)",
                    checked = style.compactPadding,
                    testTag = "toggle_compact",
                    onCheckedChange = { style = style.copy(compactPadding = it) }
                )
                HorizontalDivider(color = pal.border.copy(alpha = 0.45f))
                ToggleRow(
                    title = "تطبيق التنسيق على كل ودجت من نفس النوع",
                    checked = applyToAll,
                    testTag = "toggle_apply_all",
                    onCheckedChange = { applyToAll = it }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Sticky Bottom Save Bar
        Surface(
            color = pal.surface,
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, pal.border.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdatyOutlinedButton(
                    text = "إلغاء",
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(0.35f)
                        .testTag("widget_config_cancel_btn")
                )
                AdatyPrimaryButton(
                    text = if (isLauncherConfigure) "حفظ وإضافة الودجت" else "حفظ وتطبيق",
                    icon = Icons.Filled.Check,
                    onClick = { onSave(style, applyToAll) },
                    modifier = Modifier
                        .weight(0.65f)
                        .testTag("widget_config_save_btn")
                )
            }
        }
    }
}

@Composable
private fun ConfigSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val pal = LocalWellbeingPalette.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = pal.surface,
        border = BorderStroke(1.dp, pal.border.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = pal.textPrimary
            )
            content()
        }
    }
}

@Composable
private fun LabeledSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    testTag: String,
    steps: Int = 0,
    onValueChange: (Float) -> Unit
) {
    val pal = LocalWellbeingPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = pal.textPrimary
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = pal.blueContainer
            ) {
                Text(
                    text = valueLabel,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = pal.onBlueContainer,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val pal = LocalWellbeingPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = pal.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
