package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.R
import com.example.data.AdatyDatabase
import com.example.data.AdatyRepository
import com.example.data.AppLanguage
import com.example.data.AppSettings
import com.example.data.GoalScope
import com.example.data.GoalTreeEngine
import com.example.data.SettingsStore
import com.example.data.WidgetGoalTreeRow
import com.example.localization.stringsFor
import com.example.util.DateGridHelper
import com.example.util.DateKey
import com.example.util.MonthKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

private fun applyGoalCardChrome(
    context: Context,
    appWidgetManager: AppWidgetManager,
    widgetId: Int,
    views: RemoteViews,
    custom: WidgetCustomStyle,
    pct: Int
) {
    val isLight = custom.isLightBackground()
    val textScale = custom.textScalePercent / 100f
    val opts = appWidgetManager.getAppWidgetOptions(widgetId)
    val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220).coerceAtLeast(150)
    val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140).coerceAtLeast(90)
    val density = context.resources.displayMetrics.density

    val bgBmp = WidgetCardRenderer.renderCardBitmap(context, custom, minW, minH)
    views.setImageViewBitmap(R.id.widget_bg_image, bgBmp)

    val padPx = ((if (custom.compactPadding) 2 else 6) * density).toInt()
    views.setViewPadding(R.id.widget_goals_root, padPx, padPx, padPx, padPx)

    val pillBgRes = if (isLight) R.drawable.widget_ide_badge_bg else R.drawable.widget_dark_pill_subtle
    views.setInt(R.id.btn_prev_period, "setBackgroundResource", pillBgRes)
    views.setInt(R.id.btn_next_period, "setBackgroundResource", pillBgRes)
    views.setInt(R.id.txt_goals_count, "setBackgroundResource", pillBgRes)

    views.setTextColor(R.id.btn_prev_period, custom.secondaryTextColor)
    views.setTextColor(R.id.btn_next_period, custom.secondaryTextColor)
    views.setTextColor(R.id.txt_goals_title, custom.textColor)
    views.setTextViewTextSize(R.id.txt_goals_title, TypedValue.COMPLEX_UNIT_SP, 12f * textScale)
    views.setTextColor(R.id.txt_goals_count, custom.accentColor)
    views.setTextColor(R.id.txt_goals_empty, custom.secondaryTextColor)

    views.setViewVisibility(
        R.id.goals_header_row,
        if (custom.showHeader) View.VISIBLE else View.GONE
    )
    views.setViewVisibility(
        R.id.txt_goals_count,
        if (custom.showSecondaryInfo) View.VISIBLE else View.GONE
    )
    views.setViewVisibility(
        R.id.progress_goals,
        if (custom.showSecondaryInfo) View.VISIBLE else View.GONE
    )
    views.setProgressBar(R.id.progress_goals, 100, pct, false)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        views.setColorStateList(
            R.id.progress_goals,
            "setProgressTintList",
            ColorStateList.valueOf(custom.accentColor)
        )
        views.setColorStateList(
            R.id.progress_goals,
            "setProgressBackgroundTintList",
            ColorStateList.valueOf(WidgetCardRenderer.pillTintForCard(custom))
        )
    }
}

// ======================================================
// 3. MONTH GOALS WIDGET
// ======================================================
class MonthGoalsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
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

        when (action) {
            ACTION_PREV -> if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                WidgetStateStore.setMonthOffset(context, widgetId, WidgetStateStore.getMonthOffset(context, widgetId) - 1)
                val mgr = AppWidgetManager.getInstance(context)
                val pending = goAsync()
                updateWidgets(context, mgr, intArrayOf(widgetId)) {
                    mgr.notifyAppWidgetViewDataChanged(intArrayOf(widgetId), R.id.list_goals)
                    pending.finish()
                }
            }
            ACTION_NEXT -> if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                WidgetStateStore.setMonthOffset(context, widgetId, WidgetStateStore.getMonthOffset(context, widgetId) + 1)
                val mgr = AppWidgetManager.getInstance(context)
                val pending = goAsync()
                updateWidgets(context, mgr, intArrayOf(widgetId)) {
                    mgr.notifyAppWidgetViewDataChanged(intArrayOf(widgetId), R.id.list_goals)
                    pending.finish()
                }
            }
            ACTION_TOGGLE_GOAL -> {
                val goalId = intent.getLongExtra(EXTRA_GOAL_ID, -1L)
                if (goalId <= 0L) return
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as? com.example.AdatyApplication
                        val db = app?.database ?: AdatyDatabase.getInstance(context)
                        val goal = db.goalDao().observeAll().first().firstOrNull { it.id == goalId }
                        if (goal != null) {
                            val settingsStore = app?.settingsStore ?: SettingsStore(context)
                            val repo = app?.repository ?: AdatyRepository(context, db, settingsStore)
                            repo.toggleGoal(goal)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_PREV = "com.example.widget.MGOALS_PREV"
        const val ACTION_NEXT = "com.example.widget.MGOALS_NEXT"
        const val ACTION_TOGGLE_GOAL = "com.example.widget.MGOALS_TOGGLE"
        const val EXTRA_GOAL_ID = "extra_widget_goal_id"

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
                        .getOrDefault(AppSettings())
                    val strings = stringsFor(settings.language)
                    val isRtl = settings.language == AppLanguage.AR

                    for (widgetId in appWidgetIds) {
                        val custom = WidgetStyleStore.getStyle(context, widgetId, WidgetKind.MONTH_GOALS)
                        val offset = WidgetStateStore.getMonthOffset(context, widgetId)
                        val monthKey = MonthKey.current().plusMonths(offset)
                        val monthIso = monthKey.toIsoString()
                        val goals = db.goalDao().getForPeriod(GoalScope.MONTH.name, monthIso)
                        val done = goals.count { it.done }
                        val total = goals.size
                        val pct = if (total > 0) (done * 100) / total else 0

                        val views = RemoteViews(context.packageName, R.layout.widget_goals)
                        applyGoalCardChrome(context, appWidgetManager, widgetId, views, custom, pct)
                        views.setTextViewText(R.id.txt_goals_title, "${strings.monthGoals} • ${strings.monthName(monthKey.month)}")
                        views.setTextViewText(R.id.txt_goals_count, "$done/$total")
                        views.setTextViewText(R.id.txt_goals_empty, strings.widgetNoGoals)

                        val prevIntent = Intent(context, MonthGoalsWidgetProvider::class.java).apply {
                            action = if (isRtl) ACTION_NEXT else ACTION_PREV
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        }
                        val nextIntent = Intent(context, MonthGoalsWidgetProvider::class.java).apply {
                            action = if (isRtl) ACTION_PREV else ACTION_NEXT
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        }
                        views.setOnClickPendingIntent(
                            R.id.btn_prev_period,
                            PendingIntent.getBroadcast(
                                context, widgetId * 70 + 1, prevIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                        )
                        views.setOnClickPendingIntent(
                            R.id.btn_next_period,
                            PendingIntent.getBroadcast(
                                context, widgetId * 70 + 2, nextIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                        )

                        val openPi = PendingIntent.getActivity(
                            context, widgetId * 70 + 3,
                            WidgetDeepLink.buildOpenMainIntent(
                                context = context,
                                target = WidgetDeepLink.TARGET_GOALS,
                                monthIso = monthIso,
                                goalScope = GoalScope.MONTH.name
                            ),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(R.id.txt_goals_title, openPi)

                        val serviceIntent = Intent(context, MonthGoalsRemoteViewsService::class.java).apply {
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                            data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                        }
                        views.setRemoteAdapter(R.id.list_goals, serviceIntent)
                        views.setEmptyView(R.id.list_goals, R.id.txt_goals_empty)

                        val toggleTemplate = Intent(context, MonthGoalsWidgetProvider::class.java).apply {
                            action = ACTION_TOGGLE_GOAL
                        }
                        val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                        views.setPendingIntentTemplate(
                            R.id.list_goals,
                            PendingIntent.getBroadcast(
                                context, widgetId * 70 + 4, toggleTemplate,
                                PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag
                            )
                        )

                        appWidgetManager.updateAppWidget(widgetId, views)
                    }
                } finally {
                    onFinished?.invoke()
                }
            }
        }
    }
}

class MonthGoalsRemoteViewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        return GoalsRemoteViewsFactory(applicationContext, GoalScope.MONTH, widgetId, WidgetKind.MONTH_GOALS)
    }
}

// ======================================================
// 4. WEEK GOALS WIDGET
// ======================================================
class WeekGoalsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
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

        when (action) {
            ACTION_PREV -> if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                WidgetStateStore.setWeekOffset(context, widgetId, WidgetStateStore.getWeekOffset(context, widgetId) - 1)
                val mgr = AppWidgetManager.getInstance(context)
                val pending = goAsync()
                updateWidgets(context, mgr, intArrayOf(widgetId)) {
                    mgr.notifyAppWidgetViewDataChanged(intArrayOf(widgetId), R.id.list_goals)
                    pending.finish()
                }
            }
            ACTION_NEXT -> if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                WidgetStateStore.setWeekOffset(context, widgetId, WidgetStateStore.getWeekOffset(context, widgetId) + 1)
                val mgr = AppWidgetManager.getInstance(context)
                val pending = goAsync()
                updateWidgets(context, mgr, intArrayOf(widgetId)) {
                    mgr.notifyAppWidgetViewDataChanged(intArrayOf(widgetId), R.id.list_goals)
                    pending.finish()
                }
            }
            ACTION_TOGGLE_GOAL -> {
                val goalId = intent.getLongExtra(MonthGoalsWidgetProvider.EXTRA_GOAL_ID, -1L)
                if (goalId <= 0L) return
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as? com.example.AdatyApplication
                        val db = app?.database ?: AdatyDatabase.getInstance(context)
                        val goal = db.goalDao().observeAll().first().firstOrNull { it.id == goalId }
                        if (goal != null) {
                            val settingsStore = app?.settingsStore ?: SettingsStore(context)
                            val repo = app?.repository ?: AdatyRepository(context, db, settingsStore)
                            repo.toggleGoal(goal)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_PREV = "com.example.widget.WGOALS_PREV"
        const val ACTION_NEXT = "com.example.widget.WGOALS_NEXT"
        const val ACTION_TOGGLE_GOAL = "com.example.widget.WGOALS_TOGGLE"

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
                        .getOrDefault(AppSettings())
                    val strings = stringsFor(settings.language)
                    val isRtl = settings.language == AppLanguage.AR

                    for (widgetId in appWidgetIds) {
                        val custom = WidgetStyleStore.getStyle(context, widgetId, WidgetKind.WEEK_GOALS)
                        val offset = WidgetStateStore.getWeekOffset(context, widgetId)
                        val weekKey = DateGridHelper.shiftWeekKey(DateKey.today().toIsoWeekKey(), offset)
                        val wkNum = DateGridHelper.weekNumberFromKey(weekKey)
                        val goals = db.goalDao().getForPeriod(GoalScope.WEEK.name, weekKey)
                        val done = goals.count { it.done }
                        val total = goals.size
                        val pct = if (total > 0) (done * 100) / total else 0

                        val views = RemoteViews(context.packageName, R.layout.widget_goals)
                        applyGoalCardChrome(context, appWidgetManager, widgetId, views, custom, pct)
                        views.setTextViewText(R.id.txt_goals_title, "${strings.weekGoals} • ${strings.weekTitlePrefix} $wkNum")
                        views.setTextViewText(R.id.txt_goals_count, "$done/$total")
                        views.setTextViewText(R.id.txt_goals_empty, strings.widgetNoGoals)

                        val prevIntent = Intent(context, WeekGoalsWidgetProvider::class.java).apply {
                            action = if (isRtl) ACTION_NEXT else ACTION_PREV
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        }
                        val nextIntent = Intent(context, WeekGoalsWidgetProvider::class.java).apply {
                            action = if (isRtl) ACTION_PREV else ACTION_NEXT
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        }
                        views.setOnClickPendingIntent(
                            R.id.btn_prev_period,
                            PendingIntent.getBroadcast(
                                context, widgetId * 90 + 1, prevIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                        )
                        views.setOnClickPendingIntent(
                            R.id.btn_next_period,
                            PendingIntent.getBroadcast(
                                context, widgetId * 90 + 2, nextIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                        )

                        val openPi = PendingIntent.getActivity(
                            context, widgetId * 90 + 3,
                            WidgetDeepLink.buildOpenMainIntent(
                                context = context,
                                target = WidgetDeepLink.TARGET_GOALS,
                                weekKey = weekKey,
                                goalScope = GoalScope.WEEK.name
                            ),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(R.id.txt_goals_title, openPi)

                        val serviceIntent = Intent(context, WeekGoalsRemoteViewsService::class.java).apply {
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                            data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                        }
                        views.setRemoteAdapter(R.id.list_goals, serviceIntent)
                        views.setEmptyView(R.id.list_goals, R.id.txt_goals_empty)

                        val toggleTemplate = Intent(context, WeekGoalsWidgetProvider::class.java).apply {
                            action = ACTION_TOGGLE_GOAL
                        }
                        val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                        views.setPendingIntentTemplate(
                            R.id.list_goals,
                            PendingIntent.getBroadcast(
                                context, widgetId * 90 + 4, toggleTemplate,
                                PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag
                            )
                        )

                        appWidgetManager.updateAppWidget(widgetId, views)
                    }
                } finally {
                    onFinished?.invoke()
                }
            }
        }
    }
}

class WeekGoalsRemoteViewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        return GoalsRemoteViewsFactory(applicationContext, GoalScope.WEEK, widgetId, WidgetKind.WEEK_GOALS)
    }
}

private class GoalsRemoteViewsFactory(
    private val context: Context,
    private val scope: GoalScope,
    private val appWidgetId: Int,
    private val kind: WidgetKind
) : RemoteViewsService.RemoteViewsFactory {

    private var goalRows: List<WidgetGoalTreeRow> = emptyList()
    private var style: WidgetCustomStyle = WidgetStyleStore.defaultForKind(kind)

    override fun onCreate() {}

    override fun onDataSetChanged() {
        style = WidgetStyleStore.getStyle(context, appWidgetId, kind)
        runBlocking(Dispatchers.IO) {
            val app = context.applicationContext as? com.example.AdatyApplication
            val db = app?.database ?: AdatyDatabase.getInstance(context)

            val periodKey = when (scope) {
                GoalScope.MONTH -> MonthKey.current()
                    .plusMonths(WidgetStateStore.getMonthOffset(context, appWidgetId))
                    .toIsoString()
                GoalScope.WEEK -> DateGridHelper.shiftWeekKey(
                    DateKey.today().toIsoWeekKey(),
                    WidgetStateStore.getWeekOffset(context, appWidgetId)
                )
                GoalScope.DAY -> DateKey.today().toIsoString()
                GoalScope.QUARTER -> DateKey.today().toQuarterKey()
                GoalScope.YEAR -> DateKey.today().toYearKey()
                GoalScope.CUSTOM -> "custom"
            }
            val allGoals = db.goalDao().getAll()
            val rawGoals = allGoals.filter { it.scope == scope.name && it.periodKey == periodKey }
            goalRows = GoalTreeEngine.buildWidgetTree(rawGoals, allGoals)
        }
    }

    override fun onDestroy() {
        goalRows = emptyList()
    }

    override fun getCount(): Int = goalRows.size

    override fun getViewAt(position: Int): RemoteViews {
        val row = goalRows.getOrNull(position)
            ?: return RemoteViews(context.packageName, R.layout.widget_item_goal)
        val goal = row.goal
        val isParentVisual = row.depth == 0 || row.hasChildren
        val textScale = style.textScalePercent / 100f
        val treeCols = intArrayOf(
            R.id.tree_col_0,
            R.id.tree_col_1,
            R.id.tree_col_2,
            R.id.tree_col_3
        )

        return RemoteViews(context.packageName, R.layout.widget_item_goal).apply {
            val depth = row.depth.coerceIn(0, treeCols.size)
            for (lvl in treeCols.indices) {
                val colId = treeCols[lvl]
                if (lvl < depth) {
                    if (!style.showTreeLines) {
                        setViewVisibility(colId, View.INVISIBLE)
                    } else {
                        val isDirectParent = lvl == depth - 1
                        if (isDirectParent) {
                            setViewVisibility(colId, View.VISIBLE)
                            setImageViewResource(
                                colId,
                                if (row.hasNextSibling) R.drawable.widget_tree_branch else R.drawable.widget_tree_corner
                            )
                            setInt(colId, "setColorFilter", WidgetCardRenderer.withAlpha(style.secondaryTextColor, 65))
                        } else {
                            val continues = row.ancestorContinues.getOrNull(lvl) == true
                            if (continues) {
                                setViewVisibility(colId, View.VISIBLE)
                                setImageViewResource(colId, R.drawable.widget_tree_vertical)
                                setInt(colId, "setColorFilter", WidgetCardRenderer.withAlpha(style.secondaryTextColor, 65))
                            } else {
                                setViewVisibility(colId, View.INVISIBLE)
                            }
                        }
                    }
                } else {
                    setViewVisibility(colId, View.GONE)
                }
            }

            val rowBgColor = if (goal.done) WidgetCardRenderer.withAlpha(style.accentColor, 16) else Color.TRANSPARENT
            setInt(R.id.widget_goal_row_card, "setBackgroundColor", rowBgColor)

            val checkIconRes = when {
                goal.done -> R.drawable.ic_widget_goal_checked
                isParentVisual -> R.drawable.ic_widget_goal_unchecked_parent
                else -> R.drawable.ic_widget_goal_unchecked_child
            }
            setImageViewResource(R.id.img_goal_checkbox, checkIconRes)
            setInt(
                R.id.img_goal_checkbox,
                "setColorFilter",
                if (goal.done) style.accentColor else style.secondaryTextColor
            )

            setTextViewText(R.id.txt_goal_text, goal.text)
            setTextViewTextSize(
                R.id.txt_goal_text,
                TypedValue.COMPLEX_UNIT_SP,
                (if (isParentVisual) 12f else 11.4f) * textScale
            )
            setTextColor(
                R.id.txt_goal_text,
                if (goal.done) style.secondaryTextColor else style.textColor
            )

            val styleFlags = if (isParentVisual && !goal.done) {
                Paint.ANTI_ALIAS_FLAG or Paint.FAKE_BOLD_TEXT_FLAG
            } else {
                Paint.ANTI_ALIAS_FLAG
            }
            val paintFlags = if (goal.done) styleFlags or Paint.STRIKE_THRU_TEXT_FLAG else styleFlags
            setInt(R.id.txt_goal_text, "setPaintFlags", paintFlags)

            setViewVisibility(R.id.img_goal_linked, if (row.isLinked) View.VISIBLE else View.GONE)
            setInt(R.id.img_goal_linked, "setColorFilter", style.accentColor)

            if (row.hasChildren && style.showSecondaryInfo) {
                setViewVisibility(R.id.txt_goal_children_count, View.VISIBLE)
                setTextViewText(R.id.txt_goal_children_count, "${row.directChildrenDone}/${row.directChildrenTotal}")
                setTextColor(R.id.txt_goal_children_count, style.secondaryTextColor)
                setInt(
                    R.id.txt_goal_children_count,
                    "setBackgroundResource",
                    if (style.isLightBackground()) R.drawable.widget_ide_badge_bg else R.drawable.widget_dark_pill_subtle
                )
            } else {
                setViewVisibility(R.id.txt_goal_children_count, View.GONE)
            }

            val fillIn = Intent().apply {
                putExtra(MonthGoalsWidgetProvider.EXTRA_GOAL_ID, goal.id)
            }
            setOnClickFillInIntent(R.id.widget_goal_row_root, fillIn)
        }
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = goalRows.getOrNull(position)?.goal?.id ?: position.toLong()
    override fun hasStableIds(): Boolean = true
}
