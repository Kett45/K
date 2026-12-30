package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.core.content.ContextCompat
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

// ======================================================
// 3. MONTH GOALS WIDGET
// ======================================================
class MonthGoalsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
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
                    val offset = WidgetStateStore.getMonthOffset(context, widgetId)
                    val monthKey = MonthKey.current().plusMonths(offset)
                    val monthIso = monthKey.toIsoString()
                    val goals = db.goalDao().getForPeriod(GoalScope.MONTH.name, monthIso)
                    val done = goals.count { it.done }
                    val total = goals.size
                    val pct = if (total > 0) (done * 100) / total else 0

                    val views = RemoteViews(context.packageName, R.layout.widget_goals)
                    views.setTextViewText(R.id.txt_goals_title, "${strings.monthGoals} • ${strings.monthName(monthKey.month)}")
                    views.setTextViewText(R.id.txt_goals_count, "$done/$total")
                    views.setProgressBar(R.id.progress_goals, 100, pct, false)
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
                        context,
                        widgetId * 70 + 3,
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
        return GoalsRemoteViewsFactory(applicationContext, GoalScope.MONTH, widgetId)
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

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetStateStore.clearWidget(context, it) }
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
                    val offset = WidgetStateStore.getWeekOffset(context, widgetId)
                    val weekKey = DateGridHelper.shiftWeekKey(DateKey.today().toIsoWeekKey(), offset)
                    val wkNum = DateGridHelper.weekNumberFromKey(weekKey)
                    val goals = db.goalDao().getForPeriod(GoalScope.WEEK.name, weekKey)
                    val done = goals.count { it.done }
                    val total = goals.size
                    val pct = if (total > 0) (done * 100) / total else 0

                    val views = RemoteViews(context.packageName, R.layout.widget_goals)
                    views.setTextViewText(R.id.txt_goals_title, "${strings.weekGoals} • ${strings.weekTitlePrefix} $wkNum")
                    views.setTextViewText(R.id.txt_goals_count, "$done/$total")
                    views.setProgressBar(R.id.progress_goals, 100, pct, false)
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
                        context,
                        widgetId * 90 + 3,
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
        return GoalsRemoteViewsFactory(applicationContext, GoalScope.WEEK, widgetId)
    }
}

private class GoalsRemoteViewsFactory(
    private val context: Context,
    private val scope: GoalScope,
    private val appWidgetId: Int
) : RemoteViewsService.RemoteViewsFactory {

    private var goalRows: List<WidgetGoalTreeRow> = emptyList()

    override fun onCreate() {}

    override fun onDataSetChanged() {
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
        val treeCols = intArrayOf(
            R.id.tree_col_0,
            R.id.tree_col_1,
            R.id.tree_col_2,
            R.id.tree_col_3
        )

        return RemoteViews(context.packageName, R.layout.widget_item_goal).apply {
            // Draw real vector tree guide lines outside the goal card
            val depth = row.depth.coerceIn(0, treeCols.size)
            for (lvl in treeCols.indices) {
                val colId = treeCols[lvl]
                if (lvl < depth) {
                    val isDirectParent = lvl == depth - 1
                    if (isDirectParent) {
                        setViewVisibility(colId, View.VISIBLE)
                        setImageViewResource(
                            colId,
                            if (row.hasNextSibling) R.drawable.widget_tree_branch else R.drawable.widget_tree_corner
                        )
                    } else {
                        val continues = row.ancestorContinues.getOrNull(lvl) == true
                        if (continues) {
                            setViewVisibility(colId, View.VISIBLE)
                            setImageViewResource(colId, R.drawable.widget_tree_vertical)
                        } else {
                            setViewVisibility(colId, View.INVISIBLE)
                        }
                    }
                } else {
                    setViewVisibility(colId, View.GONE)
                }
            }

            val rowBgRes = if (goal.done) R.drawable.widget_ide_row_done_bg else 0
            setInt(R.id.widget_goal_row_card, "setBackgroundResource", rowBgRes)

            val checkIconRes = when {
                goal.done -> R.drawable.ic_widget_goal_checked
                isParentVisual -> R.drawable.ic_widget_goal_unchecked_parent
                else -> R.drawable.ic_widget_goal_unchecked_child
            }
            setImageViewResource(R.id.img_goal_checkbox, checkIconRes)

            setTextViewText(R.id.txt_goal_text, goal.text)
            setTextViewTextSize(
                R.id.txt_goal_text,
                android.util.TypedValue.COMPLEX_UNIT_SP,
                if (isParentVisual) 12f else 11.4f
            )
            val textColor = ContextCompat.getColor(
                context,
                if (goal.done) R.color.widget_ide_text_muted else R.color.widget_ide_text
            )
            setTextColor(R.id.txt_goal_text, textColor)

            val styleFlags = if (isParentVisual && !goal.done) {
                Paint.ANTI_ALIAS_FLAG or Paint.FAKE_BOLD_TEXT_FLAG
            } else {
                Paint.ANTI_ALIAS_FLAG
            }
            val paintFlags = if (goal.done) {
                styleFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                styleFlags
            }
            setInt(R.id.txt_goal_text, "setPaintFlags", paintFlags)

            // Synced link icon badge
            setViewVisibility(
                R.id.img_goal_linked,
                if (row.isLinked) View.VISIBLE else View.GONE
            )

            // Direct children counter badge on parent goals
            if (row.hasChildren) {
                setViewVisibility(R.id.txt_goal_children_count, View.VISIBLE)
                setTextViewText(
                    R.id.txt_goal_children_count,
                    "${row.directChildrenDone}/${row.directChildrenTotal}"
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
