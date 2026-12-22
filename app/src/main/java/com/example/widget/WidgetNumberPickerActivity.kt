package com.example.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.AdatyDatabase
import com.example.data.AdatyRepository
import com.example.data.AppLanguage
import com.example.data.AppSettings
import com.example.data.HabitEntity
import com.example.data.SettingsStore
import com.example.localization.LocalAppStrings
import com.example.localization.stringsFor
import com.example.ui.components.NumberHabitDialog
import com.example.ui.theme.AdatyTheme
import com.example.util.DateKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Transparent floating dialog opened directly over the home screen when tapping
 * a Number habit in the Today Habits widget, then immediately returns to home screen.
 */
class WidgetNumberPickerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val habitId = intent.getLongExtra(TodayHabitsWidgetProvider.EXTRA_HABIT_ID, -1L)
        val dateIso = intent.getStringExtra(TodayHabitsWidgetProvider.EXTRA_DATE_ISO)
            ?: DateKey.today().toIsoString()

        if (habitId <= 0L) {
            finish()
            return
        }

        val app = applicationContext as? com.example.AdatyApplication
        val db = app?.database ?: AdatyDatabase.getInstance(applicationContext)
        val settingsStore = app?.settingsStore ?: SettingsStore(applicationContext)
        val repo = app?.repository ?: AdatyRepository(applicationContext, db, settingsStore)

        setContent {
            val settings by settingsStore.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
            val strings = stringsFor(settings.language)
            val direction = if (settings.language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
            val scope = rememberCoroutineScope()

            var habit by remember { mutableStateOf<HabitEntity?>(null) }
            var currentValue by remember { mutableStateOf<Double?>(null) }
            var loaded by remember { mutableStateOf(false) }

            LaunchedEffect(habitId) {
                withContext(Dispatchers.IO) {
                    habit = db.habitDao().getById(habitId)
                    currentValue = db.dayEntryDao().getEntry(dateIso, habitId)?.numberValue
                }
                loaded = true
                if (habit == null) finish()
            }

            CompositionLocalProvider(
                LocalAppStrings provides strings,
                LocalLayoutDirection provides direction
            ) {
                AdatyTheme(themeMode = settings.themeMode) {
                    val h = habit
                    if (loaded && h != null) {
                        NumberHabitDialog(
                            habit = h,
                            currentValue = currentValue,
                            onDismiss = { finish() },
                            onConfirmValue = { newVal ->
                                scope.launch {
                                    repo.setNumberHabitValue(dateIso, h, newVal)
                                    finish()
                                }
                            },
                            onSavePresets = { csv ->
                                scope.launch {
                                    repo.updateHabitPresets(h, csv)
                                    habit = h.copy(numberPresetsCsv = csv)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
