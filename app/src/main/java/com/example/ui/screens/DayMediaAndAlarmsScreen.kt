package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.DayPhotoEntity
import com.example.data.HabitEntity
import com.example.data.ReminderEntity
import com.example.data.VoiceNoteEntity
import com.example.localization.LocalAppStrings
import com.example.ui.DayUiState
import com.example.ui.components.DaySecondarySkeletonCard
import com.example.ui.components.DayVoiceNotesSection
import com.example.ui.components.habitIconFor
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalAdatyColors
import com.example.util.DateKey
import com.example.util.MediaShareHelper
import com.example.util.formatTimeMinutes
import java.io.File

private val HubShape20 = RoundedCornerShape(20.dp)
private val HubShape14 = RoundedCornerShape(14.dp)
private val HubShape12 = RoundedCornerShape(12.dp)
private val HubShape10 = RoundedCornerShape(10.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayMediaAndAlarmsScreen(
    uiState: DayUiState,
    onBack: () -> Unit,
    onShiftDate: (Int) -> Unit,
    onJumpToday: () -> Unit,
    onCreateCameraPhotoFile: (String) -> File,
    onAddCameraPhoto: (String, File) -> Unit,
    onAddGalleryPhoto: (String, Uri) -> Unit,
    onDeletePhoto: (DayPhotoEntity) -> Unit,
    onRenameVoiceNote: (VoiceNoteEntity, String) -> Unit,
    onDeleteVoiceNote: (VoiceNoteEntity) -> Unit,
    onEditHabit: (HabitEntity) -> Unit,
    onOpenClock: () -> Unit
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val currentContext = LocalContext.current

    val dateKey = uiState.selectedDate
    val dateIso = dateKey.toIsoString()
    val today = remember { DateKey.today() }
    val isFriday = dateKey.isFriday()

    val dayReminders = remember(dateIso, uiState.habits, uiState.remindersByHabitId) {
        uiState.habits
            .filter { it.active && it.appliesToDate(dateIso) }
            .mapNotNull { habit ->
                val reminder = uiState.remindersByHabitId[habit.id]
                if (reminder != null && reminder.enabled) habit to reminder else null
            }
            .sortedBy { it.second.timeMinutes }
    }

    var previewPhoto by remember { mutableStateOf<DayPhotoEntity?>(null) }
    var isMediaSelectionMode by remember { mutableStateOf(false) }
    var selectedPhotoIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var selectedVoiceIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    LaunchedEffect(uiState.dayPhotos, uiState.dayVoiceNotes) {
        val validPhotoIds = uiState.dayPhotos.map { it.id }.toSet()
        val validVoiceIds = uiState.dayVoiceNotes.map { it.id }.toSet()
        selectedPhotoIds = selectedPhotoIds.intersect(validPhotoIds)
        selectedVoiceIds = selectedVoiceIds.intersect(validVoiceIds)
        if (isMediaSelectionMode && uiState.dayPhotos.isEmpty() && uiState.dayVoiceNotes.isEmpty()) {
            isMediaSelectionMode = false
        }
    }

    val clearMediaSelection = {
        isMediaSelectionMode = false
        selectedPhotoIds = emptySet()
        selectedVoiceIds = emptySet()
    }

    BackHandler(enabled = isMediaSelectionMode) {
        clearMediaSelection()
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                TopAppBar(
                    title = {
                        Text(
                            text = strings.dayHubTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (isMediaSelectionMode) clearMediaSelection() else onBack()
                            },
                            modifier = Modifier.testTag("day_hub_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.close
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )

                // Sticky day switcher inside the Media & Alarms Hub
                Surface(
                    shape = HubShape14,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                        .testTag("day_hub_date_switcher")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = { onShiftDate(-1) },
                            modifier = Modifier.testTag("day_hub_prev_day_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Prev day",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${strings.weekdayFull(dateKey.isoDayOfWeek())}, ${dateKey.day} ${strings.monthName(dateKey.month)} ${dateKey.year}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFriday) adatyColors.fridayText else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (dateKey != today) {
                                Surface(
                                    shape = HubShape10,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    onClick = onJumpToday,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("day_hub_today_btn")
                                ) {
                                    Text(
                                        text = strings.today,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = { onShiftDate(1) },
                            modifier = Modifier.testTag("day_hub_next_day_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next day",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = if (isMediaSelectionMode) 96.dp else 32.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "hub_photos", contentType = "day_photos_card") {
                    if (!uiState.isMediaLoaded) {
                        DaySecondarySkeletonCard(heightDp = 96)
                    } else {
                        DayPhotosCard(
                            dateIso = dateIso,
                            dayPhotos = uiState.dayPhotos,
                            onCreateCameraPhotoFile = onCreateCameraPhotoFile,
                            onAddCameraPhoto = onAddCameraPhoto,
                            onAddGalleryPhoto = onAddGalleryPhoto,
                            onDeletePhoto = onDeletePhoto,
                            onPreviewPhoto = { previewPhoto = it },
                            isSelectionMode = isMediaSelectionMode,
                            selectedPhotoIds = selectedPhotoIds,
                            onEnterSelectionMode = { isMediaSelectionMode = true },
                            onTogglePhotoSelection = { id ->
                                selectedPhotoIds = if (id in selectedPhotoIds) {
                                    selectedPhotoIds - id
                                } else {
                                    selectedPhotoIds + id
                                }
                            },
                            onClearSelection = clearMediaSelection
                        )
                    }
                }

                item(key = "hub_voice_notes", contentType = "day_voice_notes") {
                    if (!uiState.isMediaLoaded) {
                        DaySecondarySkeletonCard(heightDp = 80)
                    } else {
                        DayVoiceNotesSection(
                            voiceNotes = uiState.dayVoiceNotes,
                            onRename = onRenameVoiceNote,
                            onDelete = onDeleteVoiceNote,
                            externalSelectionMode = isMediaSelectionMode,
                            externalSelectedIds = selectedVoiceIds,
                            onEnterSelectionMode = { isMediaSelectionMode = true },
                            onToggleSelection = { id ->
                                selectedVoiceIds = if (id in selectedVoiceIds) {
                                    selectedVoiceIds - id
                                } else {
                                    selectedVoiceIds + id
                                }
                            },
                            onClearSelection = clearMediaSelection
                        )
                    }
                }

                item(key = "hub_alarms", contentType = "day_alarms_card") {
                    DayAlarmsSectionCard(
                        reminders = dayReminders,
                        onEditHabit = onEditHabit,
                        onOpenClock = onOpenClock
                    )
                }
            }

            val totalMediaItems = uiState.dayPhotos.size + uiState.dayVoiceNotes.size
            val totalSelectedMedia = selectedPhotoIds.size + selectedVoiceIds.size
            val allMediaSelected = totalMediaItems > 0 && totalSelectedMedia == totalMediaItems
            AnimatedVisibility(
                visible = isMediaSelectionMode,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Surface(
                    shape = HubShape20,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("day_unified_media_share_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = clearMediaSelection,
                            modifier = Modifier.testTag("day_media_clear_selection_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = strings.clearSelection,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = strings.selectedCountFormat.format(totalSelectedMedia),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                if (allMediaSelected) {
                                    selectedPhotoIds = emptySet()
                                    selectedVoiceIds = emptySet()
                                } else {
                                    selectedPhotoIds = uiState.dayPhotos.map { it.id }.toSet()
                                    selectedVoiceIds = uiState.dayVoiceNotes.map { it.id }.toSet()
                                }
                            },
                            modifier = Modifier.testTag("day_media_select_all_btn")
                        ) {
                            Text(
                                text = if (allMediaSelected) strings.clearSelection else strings.selectAll,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        Button(
                            onClick = {
                                val photoPaths = uiState.dayPhotos
                                    .filter { it.id in selectedPhotoIds }
                                    .map { it.filePath }
                                val voicePaths = uiState.dayVoiceNotes
                                    .filter { it.id in selectedVoiceIds }
                                    .map { it.filePath }
                                MediaShareHelper.shareMixedMedia(
                                    context = currentContext,
                                    photoPaths = photoPaths,
                                    voicePaths = voicePaths,
                                    strings = strings
                                )
                            },
                            enabled = totalSelectedMedia > 0,
                            shape = CircleShape,
                            modifier = Modifier.testTag("day_media_share_selected_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = strings.shareSelected,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${strings.share} ($totalSelectedMedia)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    previewPhoto?.let { photo ->
        FullScreenPhotoDialog(
            photo = photo,
            onDismiss = { previewPhoto = null },
            onDelete = {
                onDeletePhoto(photo)
                previewPhoto = null
            }
        )
    }
}

@Composable
private fun DayAlarmsSectionCard(
    reminders: List<Pair<HabitEntity, ReminderEntity>>,
    onEditHabit: (HabitEntity) -> Unit,
    onOpenClock: () -> Unit
) {
    val strings = LocalAppStrings.current

    Surface(
        shape = HubShape20,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("day_hub_alarms_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Alarm,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${strings.dayAlarmsSectionTitle} (${reminders.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (reminders.isEmpty()) {
                Text(
                    text = strings.dayAlarmsEmptyHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    reminders.forEach { (habit, reminder) ->
                        val accent = Color(habit.colorHex)
                        Surface(
                            shape = HubShape14,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                            border = BorderStroke(0.8.dp, accent.copy(alpha = 0.35f)),
                            onClick = { onEditHabit(habit) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("day_hub_reminder_${habit.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(HubShape10)
                                        .background(accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = habitIconFor(habit.iconKey),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = habit.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (reminder.vibrate) Icons.Filled.Vibration else Icons.Filled.NotificationsOff,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (reminder.vibrate) strings.clockAlarmVibrate else strings.soundSystem,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Text(
                                    text = formatTimeMinutes(reminder.timeMinutes),
                                    fontFamily = DisplayFontFamily,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenClock,
                shape = HubShape12,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("day_hub_open_clock_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.Alarm,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.openClockAlarmsButton, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayPhotosCard(
    dateIso: String,
    dayPhotos: List<DayPhotoEntity>,
    onCreateCameraPhotoFile: (String) -> File,
    onAddCameraPhoto: (String, File) -> Unit,
    onAddGalleryPhoto: (String, Uri) -> Unit,
    onDeletePhoto: (DayPhotoEntity) -> Unit,
    onPreviewPhoto: (DayPhotoEntity) -> Unit,
    isSelectionMode: Boolean,
    selectedPhotoIds: Set<Long>,
    onEnterSelectionMode: () -> Unit,
    onTogglePhotoSelection: (Long) -> Unit,
    onClearSelection: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedFile = pendingCameraFile
        if (success && capturedFile != null && capturedFile.exists()) {
            onAddCameraPhoto(dateIso, capturedFile)
        }
        pendingCameraFile = null
    }

    val launchCameraCapture = {
        runCatching {
            val file = onCreateCameraPhotoFile(dateIso)
            pendingCameraFile = file
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            takePictureLauncher.launch(uri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        }
    }

    val pickGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAddGalleryPhoto(dateIso, uri)
        }
    }

    Surface(
        shape = HubShape20,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.52f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("day_photos_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoCamera,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSelectionMode) {
                            strings.selectedCountFormat.format(selectedPhotoIds.size)
                        } else {
                            "${strings.dayPhotosTitle} (${dayPhotos.size})"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dayPhotos.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                if (isSelectionMode) {
                                    onClearSelection()
                                } else {
                                    onEnterSelectionMode()
                                }
                            },
                            modifier = Modifier.testTag("day_photos_select_mode_btn")
                        ) {
                            Icon(
                                imageVector = if (isSelectionMode) Icons.Filled.Close else Icons.Filled.Checklist,
                                contentDescription = if (isSelectionMode) strings.clearSelection else strings.selectMode,
                                tint = if (isSelectionMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (!isSelectionMode) {
                        FilledTonalButton(
                            onClick = {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    launchCameraCapture()
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            shape = HubShape10,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("day_photo_camera_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoCamera,
                                contentDescription = "Kamera",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Kamera", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                pickGalleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = HubShape10,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("day_photo_gallery_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoLibrary,
                                contentDescription = "Galerie",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Galerie", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (dayPhotos.isEmpty()) {
                Text(
                    text = "Halte besondere Momente oder Fortschritte dieses Tages per Kamera oder Galerie fest.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = dayPhotos,
                        key = { it.id },
                        contentType = { "photo_thumb" }
                    ) { photo ->
                        val isSelected = photo.id in selectedPhotoIds
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(HubShape14)
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.2.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)
                                    },
                                    shape = HubShape14
                                )
                                .combinedClickable(
                                    onClick = {
                                        if (isSelectionMode) {
                                            onTogglePhotoSelection(photo.id)
                                        } else {
                                            onPreviewPhoto(photo)
                                        }
                                    },
                                    onLongClick = {
                                        onEnterSelectionMode()
                                        if (!isSelected) onTogglePhotoSelection(photo.id)
                                    }
                                )
                                .testTag("day_photo_thumb_${photo.id}")
                        ) {
                            LocalPhotoThumbnail(
                                filePath = photo.filePath,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isSelectionMode) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            if (isSelected) Color.Black.copy(alpha = 0.25f) else Color.Transparent
                                        )
                                )
                                Icon(
                                    imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = strings.selectMode,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.White,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(22.dp)
                                )
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.65f),
                                    onClick = { onDeletePhoto(photo) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .minimumInteractiveComponentSize()
                                        .padding(4.dp)
                                        .size(24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = strings.delete,
                                            tint = Color(0xFFFF5252),
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
