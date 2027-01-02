package com.example.ui.screens

import android.app.TimePickerDialog
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.AppFontStyle
import com.example.data.SlotEntity
import com.example.data.ThemeMode
import com.example.localization.LocalAppStrings
import com.example.ui.SettingsUiState
import com.example.ui.components.AccountSyncCard
import com.example.ui.components.AlarmReadinessCard
import com.example.ui.components.AdatyArtEmblem
import com.example.ui.components.AdatyOutlinedButton
import com.example.ui.components.AdatyPrimaryButton
import com.example.ui.components.AdatySecondaryButton
import com.example.ui.components.ScreenContentSkeleton
import com.example.ui.components.localizedSlotName
import com.example.ui.theme.FredokaFontFamily
import com.example.util.formatTimeMinutes
import com.example.widget.WidgetGalleryDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BackupStampFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
}

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onSetDefaultSleepWake: (Int, Int) -> Unit,
    onSetDifferentSleepPerDay: (Boolean) -> Unit,
    onSetSleepWakeForDay: (Int, Int, Int) -> Unit,
    onAddSlot: (String, Int) -> Unit,
    onUpdateSlot: (SlotEntity) -> Unit,
    onMoveSlot: (List<SlotEntity>, Int, Int) -> Unit,
    onDeleteSlot: (SlotEntity) -> Unit,
    onSetNightlySummary: (Boolean, Int) -> Unit = { _, _ -> },
    onCreateFullBackup: (Uri) -> Unit = {},
    onRestoreFullBackup: (Uri) -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onOpenPdfLibrary: () -> Unit = {},
    onSetFontStyle: (AppFontStyle) -> Unit = {},
    onSetThemeMode: (ThemeMode) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val settings = uiState.settings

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
    var showThemeDialog by remember { mutableStateOf(false) }
    var showWidgetGallery by remember { mutableStateOf(false) }

    if (!uiState.isLoaded) {
        ScreenContentSkeleton(cardHeights = listOf(42, 160, 148, 180))
        return
    }

    androidx.compose.foundation.lazy.LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 14.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "settings_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(
                        width = 0.8.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.testTag("settings_version_badge")
                ) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} · ${BuildConfig.VERSION_CODE}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // --- Google Account & Cloud Sync (Compact) ---
        item(key = "settings_account_card") {
            AccountSyncCard()
        }

        // --- Appearance / Theme Mode Selector (System / Light / Dark) ---
        item(key = "settings_theme_card") {
            val currentThemeLabel = when (settings.themeMode) {
                ThemeMode.SYSTEM -> "تبع النظام"
                ThemeMode.LIGHT -> "فاتح"
                ThemeMode.DARK -> "داكن"
            }
            val currentThemeIcon = when (settings.themeMode) {
                ThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                ThemeMode.LIGHT -> Icons.Filled.LightMode
                ThemeMode.DARK -> Icons.Filled.DarkMode
            }
            SettingsCard(title = "المظهر", icon = Icons.Filled.Palette) {
                OutlinedButton(
                    onClick = { showThemeDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_theme_mode_button")
                ) {
                    Icon(
                        imageVector = currentThemeIcon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "مظهر التطبيق",
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Start
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = currentThemeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // --- Widgets Gallery & Live Customization ---
        item(key = "settings_widgets_card") {
            SettingsCard(title = "الودجت والتخصيص", icon = Icons.Filled.Widgets) {
                Text(
                    text = "تصفح جميع الودجت بشكلها الحقيقي وخصص الألوان والشفافية والتفاصيل",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { showWidgetGallery = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_open_widgets_gallery_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Widgets,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "معرض وتخصيص الودجت",
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Start
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "6 ودجت",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenPdfLibrary,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_open_pdf_library_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "مكتبة الـ PDF (ويدجت القراءة)",
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Start
                    )
                }
            }
        }

        // --- Instant Full-Screen Alarm Readiness Diagnostics ---
        item(key = "settings_alarm_readiness_card") {
            AlarmReadinessCard()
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

                AdatyOutlinedButton(
                    text = strings.addSlot,
                    icon = Icons.Filled.Add,
                    onClick = { addingSlot = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_add_slot_btn")
                )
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

        // --- Full Backup & Restore (SAF single ZIP file) ---
        item(key = "settings_backup_card") {
            SettingsCard(title = strings.backupSectionTitle, icon = Icons.Filled.Backup) {
                AdatyPrimaryButton(
                    text = strings.backupCreateButton,
                    icon = Icons.Filled.Backup,
                    onClick = {
                        val stamp = (BackupStampFormatter.get() ?: SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)).format(Date())
                        createBackupLauncher.launch("adaty_backup_$stamp.zip")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_backup_create_btn")
                )

                AdatySecondaryButton(
                    text = strings.backupRestoreButton,
                    icon = Icons.Filled.Restore,
                    onClick = {
                        openBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_backup_restore_btn")
                )
            }
        }

        // --- Glowing Neon Button at Bottom of Settings: Analysen & Medienarchiv ---
        item(key = "settings_analytics_archive_card") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 0.dp,
                border = BorderStroke(
                    width = 1.5.dp,
                    color = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_analytics_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AdatyArtEmblem(
                            drawableRes = R.drawable.img_btn_analytics_calm,
                            contentDescription = null,
                            size = 40.dp
                        )
                        Text(
                            text = "Analysen & Medienarchiv",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "Alle Tage, Gewohnheiten, aufgenommenen Fotos und Sprachaufnahmen in einem frei wählbaren Zeitraum übersichtlich durchsuchen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AdatyPrimaryButton(
                        text = "Analysen & Medienarchiv öffnen",
                        icon = Icons.Filled.CheckCircle,
                        onClick = onOpenAnalytics,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_open_analytics_btn")
                    )
                }
            }
        }

        item(key = "settings_version_footer") {
            Text(
                text = "${strings.appName} · Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 8.dp)
                    .testTag("settings_version_footer")
            )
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

    // Theme Mode Selection Dialog (System / Light / Dark)
    if (showThemeDialog) {
        ThemeModePickerDialog(
            selectedMode = settings.themeMode,
            onDismiss = { showThemeDialog = false },
            onSelectMode = { mode ->
                onSetThemeMode(mode)
                showThemeDialog = false
            }
        )
    }

    // Widgets Gallery & Customization Dialog
    if (showWidgetGallery) {
        WidgetGalleryDialog(onDismiss = { showWidgetGallery = false })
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
private fun ThemeModePickerDialog(
    selectedMode: ThemeMode,
    onDismiss: () -> Unit,
    onSelectMode: (ThemeMode) -> Unit
) {
    val options = remember {
        listOf(
            Triple(ThemeMode.SYSTEM, "تبع النظام (الافتراضي)", "يتطابق تلقائياً مع إعدادات الجهاز"),
            Triple(ThemeMode.LIGHT, "فاتح", "مظهر هادئ ومريح للنهار"),
            Triple(ThemeMode.DARK, "داكن", "خلفية عميقة لراحة العين ليلاً")
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "اختيار مظهر التطبيق",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (mode, title, subtitle) ->
                    val isSelected = selectedMode == mode
                    val icon = when (mode) {
                        ThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                        ThemeMode.LIGHT -> Icons.Filled.LightMode
                        ThemeMode.DARK -> Icons.Filled.DarkMode
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectMode(mode) }
                            .testTag("theme_option_${mode.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            RadioButton(
                                selected = isSelected,
                                onClick = { onSelectMode(mode) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    border = BorderStroke(
                        width = 0.8.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.size(30.dp)
                ) {
                    androidx.compose.foundation.layout.Box(
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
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
