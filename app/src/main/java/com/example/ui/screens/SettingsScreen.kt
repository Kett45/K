package com.example.ui.screens

import android.Manifest
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneLocked
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.alarm.AlarmScheduler
import com.example.data.AppLanguage
import com.example.data.ClockFaceStyle
import com.example.data.DayGoalsPosition
import com.example.data.DisplayScalePreset
import com.example.data.FirstDayMode
import com.example.data.FreezeMode
import com.example.data.SlotEntity
import com.example.data.ThemeMode
import com.example.data.UiVisibilitySettings
import com.example.export.ExportScope
import com.example.localization.LocalAppStrings
import com.example.ui.AdatyUiState
import com.example.ui.components.DisplayScaleSettingsCard
import com.example.ui.components.VisibilitySettingsCard
import com.example.ui.components.localizedSlotName
import com.example.ui.theme.FredokaFontFamily
import com.example.util.formatTimeMinutes
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PermissionsSnapshot(
    val notificationsGranted: Boolean = true,
    val exactAlarmGranted: Boolean = true,
    val fullScreenGranted: Boolean = true,
    val micGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false
)

private fun readPermissionsSnapshot(context: Context): PermissionsSnapshot {
    val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    } else true

    val exactGranted = AlarmScheduler.canScheduleExact(context)

    val fullScreenGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.canUseFullScreenIntent()
    } else true

    val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val batteryOk = pm.isIgnoringBatteryOptimizations(context.packageName)

    return PermissionsSnapshot(
        notificationsGranted = notifGranted,
        exactAlarmGranted = exactGranted,
        fullScreenGranted = fullScreenGranted,
        micGranted = micGranted,
        batteryUnrestricted = batteryOk
    )
}

@Composable
fun SettingsScreen(
    uiState: AdatyUiState,
    screenWidthDp: Float = 390f,
    baseDensity: Density = LocalDensity.current,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDisplayScalePreset: (DisplayScalePreset) -> Unit = {},
    onSetCustomUiScale: (Float, Float) -> Unit = { _, _ -> },
    onSetCustomFontScale: (Float, Float) -> Unit = { _, _ -> },
    onResetDisplayScaleToAuto: () -> Unit = {},
    onUpdateVisibility: ((UiVisibilitySettings) -> UiVisibilitySettings) -> Unit = {},
    onShowAllElements: () -> Unit = {},
    onSetFirstDayMode: (FirstDayMode) -> Unit,
    onSetDayGoalsPosition: (DayGoalsPosition) -> Unit,
    onSetDefaultSleepWake: (Int, Int) -> Unit,
    onSetDifferentSleepPerDay: (Boolean) -> Unit,
    onSetSleepWakeForDay: (Int, Int, Int) -> Unit,
    onAddSlot: (String, Int) -> Unit,
    onUpdateSlot: (SlotEntity) -> Unit,
    onMoveSlot: (List<SlotEntity>, Int, Int) -> Unit,
    onDeleteSlot: (SlotEntity) -> Unit,
    onTestAlarm: () -> Unit,
    onSetFreezeMode: (FreezeMode) -> Unit = {},
    onSetNightlySummary: (Boolean, Int) -> Unit = { _, _ -> },
    onExportZip: (ExportScope) -> Unit = {},
    onCopyForAi: (ExportScope) -> Unit = {},
    onCreateFullBackup: (Uri) -> Unit = {},
    onRestoreFullBackup: (Uri) -> Unit = {},
    onSetClockFaceStyle: (ClockFaceStyle) -> Unit = {},
    onOpenClock: () -> Unit = {},
    onOpenGuide: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val settings = uiState.settings

    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    var perms by remember { mutableStateOf(PermissionsSnapshot()) }
    val refreshPermissionsAsync = remember(context) {
        {
            coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                val snapshot = readPermissionsSnapshot(context)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    perms = snapshot
                }
            }
        }
    }
    LifecycleResumeEffect(Unit) {
        refreshPermissionsAsync()
        onPauseOrDispose { }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { refreshPermissionsAsync() }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { refreshPermissionsAsync() }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) onCreateFullBackup(uri)
    }

    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingRestoreUri = uri
    }

    var editingSlot by remember { mutableStateOf<SlotEntity?>(null) }
    var addingSlot by remember { mutableStateOf(false) }
    var slotToDelete by remember { mutableStateOf<SlotEntity?>(null) }
    var testAlarmNotice by remember { mutableStateOf(false) }
    var exportScope by remember { mutableStateOf(ExportScope.ALL) }

    androidx.compose.foundation.lazy.LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 14.dp,
            bottom = 106.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "settings_header") {
            Text(
                text = strings.settingsTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        // --- Clock Hub & Home-Screen Clock Widget Face Style ---
        item(key = "settings_clock_card") {
            SettingsCard(title = strings.settingsClockSection, icon = Icons.Filled.Alarm) {
                Text(
                    text = strings.clockFaceStyleSection,
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        ClockFaceStyle.DIGITAL_MODERN to strings.clockStyleDigitalModern,
                        ClockFaceStyle.ANALOG_CLASSIC to strings.clockStyleAnalogClassic,
                        ClockFaceStyle.MINIMAL_CLEAN to strings.clockStyleMinimalClean,
                        ClockFaceStyle.NEON_NIGHT to strings.clockStyleNeonNight
                    ).forEach { (style, label) ->
                        val selected = settings.clockFaceStyle == style
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            onClick = { onSetClockFaceStyle(style) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_clock_style_${style.name.lowercase()}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                Text(
                    text = strings.clockWidgetTapHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = onOpenClock,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_open_clock_btn")
                ) {
                    Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.settingsOpenClockButton, fontWeight = FontWeight.Bold)
                }
            }
        }

        // --- Language ---
        item(key = "settings_language_card") {
            SettingsCard(title = strings.languageSection, icon = Icons.Filled.Language) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = settings.language == AppLanguage.AR,
                        onClick = { onSetLanguage(AppLanguage.AR) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("settings_lang_ar")
                    ) { Text(strings.languageArabic, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                    SegmentedButton(
                        selected = settings.language == AppLanguage.DE,
                        onClick = { onSetLanguage(AppLanguage.DE) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("settings_lang_de")
                    ) { Text(strings.languageGerman, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                }
            }
        }

        // --- Theme ---
        item(key = "settings_theme_card") {
            SettingsCard(title = strings.themeSection, icon = Icons.Filled.Palette) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = settings.themeMode == ThemeMode.SYSTEM,
                        onClick = { onSetThemeMode(ThemeMode.SYSTEM) },
                        shape = SegmentedButtonDefaults.itemShape(0, 3),
                        modifier = Modifier.testTag("settings_theme_system")
                    ) { Text(strings.themeSystem, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                    SegmentedButton(
                        selected = settings.themeMode == ThemeMode.LIGHT,
                        onClick = { onSetThemeMode(ThemeMode.LIGHT) },
                        shape = SegmentedButtonDefaults.itemShape(1, 3),
                        modifier = Modifier.testTag("settings_theme_light")
                    ) { Text(strings.themeLight, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                    SegmentedButton(
                        selected = settings.themeMode == ThemeMode.DARK,
                        onClick = { onSetThemeMode(ThemeMode.DARK) },
                        shape = SegmentedButtonDefaults.itemShape(2, 3),
                        modifier = Modifier.testTag("settings_theme_dark")
                    ) { Text(strings.themeDark, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                }
            }
        }

        // --- Display Size, Font Scaling & Accessibility ---
        item(key = "settings_display_scale_card") {
            DisplayScaleSettingsCard(
                settings = settings,
                screenWidthDp = screenWidthDp,
                baseDensity = baseDensity,
                onSelectPreset = onSetDisplayScalePreset,
                onSetCustomUiScale = onSetCustomUiScale,
                onSetCustomFontScale = onSetCustomFontScale,
                onResetToAuto = onResetDisplayScaleToAuto
            )
        }

        // --- Element Visibility Customization ---
        item(key = "settings_visibility_card") {
            VisibilitySettingsCard(
                visibility = settings.visibility,
                onUpdateVisibility = onUpdateVisibility,
                onShowAll = onShowAllElements
            )
        }

        // --- Calendar & Goals Preferences ---
        item(key = "settings_calendar_card") {
            SettingsCard(title = strings.calendarSection, icon = Icons.Filled.Schedule) {
                Text(text = strings.firstDayOfWeekLabel, style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        FirstDayMode.AUTO to strings.firstDayAuto,
                        FirstDayMode.SATURDAY to strings.firstDaySaturday,
                        FirstDayMode.MONDAY to strings.firstDayMonday
                    ).forEach { (mode, label) ->
                        val selected = settings.firstDayMode == mode
                        OutlinedButton(
                            onClick = { onSetFirstDayMode(mode) },
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                HorizontalDivider()

                Text(text = strings.dayGoalsPositionLabel, style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = settings.dayGoalsPosition == DayGoalsPosition.TOP,
                        onClick = { onSetDayGoalsPosition(DayGoalsPosition.TOP) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text(strings.positionAboveHabits) }
                    SegmentedButton(
                        selected = settings.dayGoalsPosition == DayGoalsPosition.BOTTOM,
                        onClick = { onSetDayGoalsPosition(DayGoalsPosition.BOTTOM) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text(strings.positionBelowHabits) }
                }
            }
        }

        // --- Sleep & Wake Schedule ---
        item(key = "settings_sleep_card") {
            SettingsCard(title = strings.sleepSection, icon = Icons.Filled.Bedtime) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SleepWakeTimeChip(
                        label = strings.sleepTimeLabel,
                        minutes = settings.defaultSleepMinutes,
                        icon = Icons.Filled.Bedtime,
                        onPick = { newMin -> onSetDefaultSleepWake(newMin, settings.defaultWakeMinutes) },
                        modifier = Modifier.weight(1f)
                    )
                    SleepWakeTimeChip(
                        label = strings.wakeTimeLabel,
                        minutes = settings.defaultWakeMinutes,
                        icon = Icons.Filled.WbSunny,
                        onPick = { newMin -> onSetDefaultSleepWake(settings.defaultSleepMinutes, newMin) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.differentPerWeekday,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = settings.differentSleepPerDay,
                        onCheckedChange = onSetDifferentSleepPerDay
                    )
                }

                if (settings.differentSleepPerDay) {
                    HorizontalDivider()
                    val daysOrder = listOf(6, 7, 1, 2, 3, 4, 5)
                    daysOrder.forEach { isoDay ->
                        val sched = settings.perDaySleep[isoDay]
                        val sleepMin = sched?.sleepMinutes ?: settings.defaultSleepMinutes
                        val wakeMin = sched?.wakeMinutes ?: settings.defaultWakeMinutes
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.weekdayFull(isoDay),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, h, m -> onSetSleepWakeForDay(isoDay, h * 60 + m, wakeMin) },
                                    sleepMin / 60,
                                    sleepMin % 60,
                                    true
                                ).show()
                            }) {
                                Text(
                                    text = "🌙 ${formatTimeMinutes(sleepMin)}",
                                    fontFamily = FredokaFontFamily
                                )
                            }
                            TextButton(onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, h, m -> onSetSleepWakeForDay(isoDay, sleepMin, h * 60 + m) },
                                    wakeMin / 60,
                                    wakeMin % 60,
                                    true
                                ).show()
                            }) {
                                Text(
                                    text = "☀️ ${formatTimeMinutes(wakeMin)}",
                                    fontFamily = FredokaFontFamily
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- Day Slots Manager ---
        item(key = "settings_slots_card") {
            SettingsCard(title = strings.slotsSection, icon = Icons.Filled.AccessTime) {
                uiState.slots.forEachIndexed { idx, slot ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = localizedSlotName(slot, strings),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = formatTimeMinutes(slot.timeMinutes),
                                fontFamily = FredokaFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (idx > 0) {
                            IconButton(onClick = { onMoveSlot(uiState.slots, idx, idx - 1) }) {
                                Icon(Icons.Filled.ArrowUpward, contentDescription = strings.moveUp, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (idx < uiState.slots.lastIndex) {
                            IconButton(onClick = { onMoveSlot(uiState.slots, idx, idx + 1) }) {
                                Icon(Icons.Filled.ArrowDownward, contentDescription = strings.moveDown, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = { editingSlot = slot }) {
                            Icon(Icons.Filled.Edit, contentDescription = strings.edit, modifier = Modifier.size(18.dp))
                        }
                        if (uiState.slots.size > 1) {
                            IconButton(onClick = { slotToDelete = slot }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = strings.delete,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    if (idx < uiState.slots.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }

                OutlinedButton(
                    onClick = { addingSlot = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_add_slot_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.addSlot)
                }
            }
        }

        // --- Permissions & Alarm Reliability ---
        item(key = "settings_permissions_card") {
            SettingsCard(title = strings.permissionsSection, icon = Icons.Filled.Alarm) {
                PermissionStatusRow(
                    icon = Icons.Filled.Notifications,
                    title = strings.permNotificationsTitle,
                    description = strings.permNotificationsDesc,
                    granted = perms.notificationsGranted,
                    actionLabel = strings.grantButton,
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            openAppDetailsSettings(context)
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                PermissionStatusRow(
                    icon = Icons.Filled.Alarm,
                    title = strings.permExactAlarmTitle,
                    description = strings.permExactAlarmDesc,
                    granted = perms.exactAlarmGranted,
                    actionLabel = strings.openSettingsButton,
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            runCatching { context.startActivity(intent) }
                                .onFailure { openAppDetailsSettings(context) }
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                PermissionStatusRow(
                    icon = Icons.Filled.PhoneLocked,
                    title = strings.permFullScreenTitle,
                    description = strings.permFullScreenDesc,
                    granted = perms.fullScreenGranted,
                    actionLabel = strings.openSettingsButton,
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            runCatching { context.startActivity(intent) }
                                .onFailure { openAppDetailsSettings(context) }
                        } else {
                            openAppDetailsSettings(context)
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                PermissionStatusRow(
                    icon = Icons.Filled.Mic,
                    title = strings.permMicTitle,
                    description = strings.permMicDesc,
                    granted = perms.micGranted,
                    actionLabel = strings.grantButton,
                    onAction = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                PermissionStatusRow(
                    icon = Icons.Filled.BatteryChargingFull,
                    title = strings.permBatteryTitle,
                    description = strings.permBatteryDesc,
                    granted = perms.batteryUnrestricted,
                    actionLabel = strings.openSettingsButton,
                    onAction = {
                        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        runCatching { context.startActivity(intent) }
                            .onFailure { openAppDetailsSettings(context) }
                    }
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = {
                        onTestAlarm()
                        testAlarmNotice = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_test_alarm_btn")
                ) {
                    Icon(Icons.Filled.Alarm, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.testAlarmButton, fontWeight = FontWeight.Bold)
                }

                if (testAlarmNotice) {
                    Text(
                        text = strings.testAlarmScheduled,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // --- Streak Freeze Protection Mode ---
        item(key = "settings_freeze_card") {
            SettingsCard(title = strings.freezeSectionTitle, icon = Icons.Filled.AcUnit) {
                listOf(
                    Triple(FreezeMode.HYBRID, strings.freezeModeHybrid, strings.freezeModeHybridDesc),
                    Triple(FreezeMode.MONTHLY_LIMIT, strings.freezeModeMonthly, strings.freezeModeMonthlyDesc),
                    Triple(FreezeMode.MANUAL_ONLY, strings.freezeModeManual, strings.freezeModeManualDesc)
                ).forEach { (mode, title, desc) ->
                    val selected = settings.freezeMode == mode
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        onClick = { onSetFreezeMode(mode) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_freeze_${mode.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // --- Nightly Summary Notification ---
        item(key = "settings_nightly_card") {
            SettingsCard(title = strings.nightlySummarySection, icon = Icons.Filled.Notifications) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.nightlySummaryToggle,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = settings.nightlySummaryEnabled,
                        onCheckedChange = { enabled ->
                            onSetNightlySummary(enabled, settings.nightlySummaryMinutes)
                        },
                        modifier = Modifier.testTag("settings_nightly_toggle")
                    )
                }
                if (settings.nightlySummaryEnabled) {
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, h, m -> onSetNightlySummary(true, h * 60 + m) },
                                settings.nightlySummaryMinutes / 60,
                                settings.nightlySummaryMinutes % 60,
                                true
                            ).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.AccessTime, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${strings.nightlySummaryTime}: ${formatTimeMinutes(settings.nightlySummaryMinutes)}",
                            fontFamily = FredokaFontFamily
                        )
                    }
                }
            }
        }

        // --- Export & Copy for AI ---
        item(key = "settings_export_card") {
            SettingsCard(title = strings.exportSectionTitle, icon = Icons.Filled.Archive) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = exportScope == ExportScope.ALL,
                        onClick = { exportScope = ExportScope.ALL },
                        shape = SegmentedButtonDefaults.itemShape(0, 3)
                    ) { Text(strings.exportScopeAll, maxLines = 1) }
                    SegmentedButton(
                        selected = exportScope == ExportScope.MONTH,
                        onClick = { exportScope = ExportScope.MONTH },
                        shape = SegmentedButtonDefaults.itemShape(1, 3)
                    ) { Text(strings.exportScopeMonth, maxLines = 1) }
                    SegmentedButton(
                        selected = exportScope == ExportScope.LAST_30_DAYS,
                        onClick = { exportScope = ExportScope.LAST_30_DAYS },
                        shape = SegmentedButtonDefaults.itemShape(2, 3)
                    ) { Text(strings.exportScopeLast30, maxLines = 1) }
                }

                Button(
                    onClick = { onExportZip(exportScope) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_export_zip_btn")
                ) {
                    Icon(Icons.Filled.Archive, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.exportZipButton, fontWeight = FontWeight.Bold)
                }

                FilledTonalButton(
                    onClick = { onCopyForAi(exportScope) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_copy_ai_btn")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.copyForAiButton, fontWeight = FontWeight.Bold)
                }
            }
        }

        // --- Full Backup & Restore (SAF single ZIP file) ---
        item(key = "settings_backup_card") {
            SettingsCard(title = strings.backupSectionTitle, icon = Icons.Filled.Backup) {
                Button(
                    onClick = {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                        createBackupLauncher.launch("adaty_backup_$stamp.zip")
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_backup_create_btn")
                ) {
                    Icon(Icons.Filled.Backup, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.backupCreateButton, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        openBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_backup_restore_btn")
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.backupRestoreButton, fontWeight = FontWeight.Bold)
                }
            }
        }

        // --- Quick Guide ---
        item(key = "settings_guide_card") {
            SettingsCard(title = strings.guideSectionTitle, icon = Icons.Filled.HelpOutline) {
                OutlinedButton(
                    onClick = onOpenGuide,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_open_guide_btn")
                ) {
                    Icon(Icons.Filled.HelpOutline, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.guideOpenButton)
                }
            }
        }
    }

    // Confirm Backup Restore
    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text(strings.backupRestoreConfirmTitle) },
            text = { Text(strings.backupRestoreConfirmBody) },
            confirmButton = {
                Button(onClick = {
                    onRestoreFullBackup(uri)
                    pendingRestoreUri = null
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) { Text(strings.cancel) }
            }
        )
    }

    // Add / Edit Slot Dialog
    if (addingSlot || editingSlot != null) {
        val target = editingSlot
        SlotEditorDialog(
            initialName = target?.let { localizedSlotName(it, strings) } ?: "",
            initialMinutes = target?.timeMinutes ?: (16 * 60),
            isEditing = target != null,
            onDismiss = {
                addingSlot = false
                editingSlot = null
            },
            onSave = { slotName, slotMinutes ->
                if (target != null) {
                    onUpdateSlot(target.copy(name = slotName, timeMinutes = slotMinutes, defaultKey = null))
                } else {
                    onAddSlot(slotName, slotMinutes)
                }
                addingSlot = false
                editingSlot = null
            }
        )
    }

    // Delete Slot Confirm
    slotToDelete?.let { slot ->
        AlertDialog(
            onDismissRequest = { slotToDelete = null },
            title = { Text(strings.deleteSlotConfirmTitle) },
            text = { Text("${localizedSlotName(slot, strings)}\n${strings.deleteSlotConfirmBody}") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteSlot(slot)
                    slotToDelete = null
                }) { Text(strings.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { slotToDelete = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.5.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            content()
        }
    }
}

@Composable
private fun SleepWakeTimeChip(
    label: String,
    minutes: Int,
    icon: ImageVector,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    FilledTonalButton(
        onClick = {
            TimePickerDialog(
                context,
                { _, h, m -> onPick(h * 60 + m) },
                minutes / 60,
                minutes % 60,
                true
            ).show()
        },
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.labelMedium)
            }
            Text(
                text = formatTimeMinutes(minutes),
                fontFamily = FredokaFontFamily,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = if (granted) strings.statusGranted else strings.statusActionNeeded,
                    tint = if (granted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!granted) {
            FilledTonalButton(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun SlotEditorDialog(
    initialName: String,
    initialMinutes: Int,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var name by remember { mutableStateOf(initialName) }
    var minutes by remember { mutableIntStateOf(initialMinutes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) strings.editSlot else strings.addSlot) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.slotNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        TimePickerDialog(
                            context,
                            { _, h, m -> minutes = h * 60 + m },
                            minutes / 60,
                            minutes % 60,
                            true
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AccessTime, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${strings.slotTimeLabel}: ${formatTimeMinutes(minutes)}")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name.trim(), minutes) },
                enabled = name.isNotBlank()
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

private fun openAppDetailsSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
    }
    runCatching { context.startActivity(intent) }
}
