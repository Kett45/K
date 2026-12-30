package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.DocAudioRecorder
import com.example.data.DocumentEntity
import com.example.data.DocumentMediaStore
import com.example.localization.LocalAppStrings
import com.example.ui.components.DocInlineAudioBlock
import com.example.ui.components.DocInlineImageBlock
import com.example.ui.components.DocLiveRecordingBar
import com.example.ui.components.DocumentSaveRules
import com.example.ui.components.NoteBlock
import com.example.ui.components.NoteBlockType
import com.example.ui.components.RichNoteCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val InkSwatches = listOf(
    null,
    "#1E293B",
    "#0F766E",
    "#2563EB",
    "#4F46E5",
    "#9333EA",
    "#DC2626",
    "#D97706",
    "#16A34A"
)

private val HighlightSwatches = listOf(
    null,
    "#FEF08A",
    "#BBF7D0",
    "#BAE6FD",
    "#FBCFE8",
    "#DDD6FE",
    "#FED7AA"
)

private fun parseHexOrNull(raw: String?): Color? {
    if (raw.isNullOrBlank()) return null
    return runCatching { Color(android.graphics.Color.parseColor(raw)) }.getOrNull()
}

private fun composeFontFamily(name: String): FontFamily = when (name) {
    NoteBlock.FONT_SERIF -> FontFamily.Serif
    NoteBlock.FONT_MONO -> FontFamily.Monospace
    NoteBlock.FONT_CURSIVE -> FontFamily.Cursive
    else -> FontFamily.SansSerif
}

private fun textDirectionFor(text: String, fallbackRtl: Boolean): TextDirection {
    for (ch in text) {
        when (Character.getDirectionality(ch)) {
            Character.DIRECTIONALITY_RIGHT_TO_LEFT,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return TextDirection.Rtl
            Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return TextDirection.Ltr
        }
    }
    return if (fallbackRtl) TextDirection.Rtl else TextDirection.Ltr
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocEditorScreen(
    document: DocumentEntity,
    isRtl: Boolean,
    onBack: (DocumentEntity?) -> Unit,
    onSave: (DocumentEntity) -> Unit,
    onSaveAndExit: (DocumentEntity) -> Unit,
    onExport: (DocumentEntity, String) -> Unit,
    onOpenSchedule: (DocumentEntity) -> Unit,
    onDelete: (DocumentEntity) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val initialEditableTitle = remember(document.id, document.title) {
        DocumentSaveRules.effectiveTitle(document.title)
    }
    var title by remember(document.id) { mutableStateOf(initialEditableTitle) }
    var category by remember(document.id) { mutableStateOf(document.category) }
    var pinned by remember(document.id) { mutableStateOf(document.pinned) }
    var blocks by remember(document.id) { mutableStateOf(RichNoteCodec.parse(document.content)) }
    val initialContentKey = remember(document.id) {
        DocumentSaveRules.normalizedContentKey(initialEditableTitle, RichNoteCodec.parse(document.content))
    }
    val initialCategory = remember(document.id) { document.category.trim() }
    val initialPinned = remember(document.id) { document.pinned }
    var isExiting by remember(document.id) { mutableStateOf(false) }
    var selectedIdx by remember(document.id) { mutableIntStateOf(0) }
    var externalSyncVersion by remember(document.id) { mutableIntStateOf(0) }
    var pendingFocusBlockId by remember(document.id) { mutableStateOf<String?>(null) }
    var pageTheme by remember(document.id) {
        mutableStateOf(DocumentMediaStore.getPageTheme(context, document.id))
    }
    var quickActions by remember { mutableStateOf(DocumentMediaStore.getQuickActions(context)) }

    // Undo / Redo snapshot stacks (capped at 40 for memory efficiency)
    val undoStack = remember(document.id) { mutableStateListOf<List<NoteBlock>>() }
    val redoStack = remember(document.id) { mutableStateListOf<List<NoteBlock>>() }

    var showToolbox by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showPageThemeDialog by remember { mutableStateOf(false) }
    var showWordCountDialog by remember { mutableStateOf(false) }
    var showQuickActionsDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    // Inline media capture / recording state
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var replaceImageIndex by remember { mutableStateOf<Int?>(null) }
    val audioRecorder = remember { DocAudioRecorder(context) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }

    DisposableEffect(Unit) {
        onDispose { audioRecorder.release() }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingElapsedMs = 0L
            val started = System.currentTimeMillis()
            while (isRecording) {
                recordingElapsedMs = (System.currentTimeMillis() - started).coerceAtLeast(0L)
                delay(200L)
            }
        }
    }

    fun snapshotDoc(): DocumentEntity = document.copy(
        title = DocumentSaveRules.effectiveTitle(title),
        category = category.trim(),
        pinned = pinned,
        content = RichNoteCodec.serialize(blocks),
        updatedAt = System.currentTimeMillis()
    )

    fun hasUnsavedChanges(): Boolean {
        val currentKey = DocumentSaveRules.normalizedContentKey(title, blocks)
        return currentKey != initialContentKey ||
            category.trim() != initialCategory ||
            pinned != initialPinned
    }

    fun maybeAutoSave() {
        val snap = snapshotDoc()
        if (DocumentSaveRules.isWorthSaving(title, blocks)) {
            onSave(snap)
        }
    }

    fun commitBlocks(next: List<NoteBlock>, recordUndo: Boolean = true) {
        val safe = if (next.isEmpty()) listOf(NoteBlock()) else next
        if (recordUndo && safe != blocks) {
            undoStack.add(blocks)
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
        }
        blocks = safe
        selectedIdx = selectedIdx.coerceIn(0, safe.lastIndex)
    }

    fun performUndo() {
        if (undoStack.isEmpty()) return
        redoStack.add(blocks)
        blocks = undoStack.removeAt(undoStack.lastIndex)
        selectedIdx = selectedIdx.coerceIn(0, blocks.lastIndex)
        externalSyncVersion++
    }

    fun performRedo() {
        if (redoStack.isEmpty()) return
        undoStack.add(blocks)
        blocks = redoStack.removeAt(redoStack.lastIndex)
        selectedIdx = selectedIdx.coerceIn(0, blocks.lastIndex)
        externalSyncVersion++
    }

    fun insertBlockAfterSelected(newBlock: NoteBlock) {
        val mutable = blocks.toMutableList()
        val insertAt = (selectedIdx + 1).coerceIn(0, mutable.size)
        mutable.add(insertAt, newBlock)
        // Always ensure a writable body block exists right after media/divider for smooth typing
        if ((newBlock.isMedia() || newBlock.type == NoteBlockType.DIVIDER) &&
            (insertAt == mutable.lastIndex || mutable[insertAt + 1].isMedia())
        ) {
            mutable.add(insertAt + 1, NoteBlock(type = NoteBlockType.BODY))
        }
        commitBlocks(mutable)
        selectedIdx = insertAt
        maybeAutoSave()
    }

    fun updateBlock(idx: Int, recordUndo: Boolean = true, transform: (NoteBlock) -> NoteBlock) {
        if (idx !in blocks.indices) return
        val mutable = blocks.toMutableList()
        mutable[idx] = transform(mutable[idx])
        commitBlocks(mutable, recordUndo = recordUndo)
    }

    fun moveBlock(from: Int, to: Int) {
        if (from !in blocks.indices || to !in blocks.indices || from == to) return
        val mutable = blocks.toMutableList()
        val item = mutable.removeAt(from)
        mutable.add(to, item)
        commitBlocks(mutable)
        selectedIdx = to
    }

    fun deleteBlock(idx: Int) {
        if (idx !in blocks.indices) return
        val mutable = blocks.toMutableList()
        mutable.removeAt(idx)
        commitBlocks(mutable.ifEmpty { listOf(NoteBlock()) })
        selectedIdx = (idx - 1).coerceIn(0, (blocks.size - 1).coerceAtLeast(0))
    }

    // Gallery photo picker (zero storage permission)
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val targetReplace = replaceImageIndex
        replaceImageIndex = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val savedFile = withContext(Dispatchers.IO) {
                DocumentMediaStore.importImageFromUri(context, uri)
            }
            if (savedFile != null) {
                if (targetReplace != null && targetReplace in blocks.indices) {
                    updateBlock(targetReplace) { it.copy(mediaPath = savedFile.absolutePath) }
                    maybeAutoSave()
                } else {
                    insertBlockAfterSelected(
                        NoteBlock(type = NoteBlockType.IMAGE, mediaPath = savedFile.absolutePath)
                    )
                }
            } else {
                onShowMessage(if (isRtl) "تعذر استيراد الصورة" else "Bild konnte nicht geladen werden")
            }
        }
    }

    // Camera capture launcher
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val file = pendingCameraFile
        pendingCameraFile = null
        if (!success || file == null) {
            runCatching { file?.delete() }
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val optimized = withContext(Dispatchers.IO) { DocumentMediaStore.optimizeImageFile(file) }
            insertBlockAfterSelected(
                NoteBlock(type = NoteBlockType.IMAGE, mediaPath = optimized.absolutePath)
            )
        }
    }

    fun launchCameraNow() {
        runCatching {
            val file = DocumentMediaStore.createCameraImageFile(context)
            pendingCameraFile = file
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraLauncher.launch(uri)
        }.onFailure {
            runCatching { pendingCameraFile?.delete() }
            pendingCameraFile = null
            onShowMessage(if (isRtl) "تعذر فتح الكاميرا" else "Kamera nicht verfügbar")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCameraNow()
        else onShowMessage(if (isRtl) "يلزم إذن الكاميرا لالتقاط صورة" else "Kameraberechtigung erforderlich")
    }

    fun requestCamera() {
        val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (ok) launchCameraNow()
        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    // Inline audio recording launcher
    fun startRecordingNow() {
        val f = audioRecorder.start()
        if (f != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            isRecording = true
        } else {
            onShowMessage(if (isRtl) "تعذر بدء التسجيل الصوتي" else "Aufnahme konnte nicht gestartet werden")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRecordingNow()
        else onShowMessage(if (isRtl) "يلزم إذن الميكروفون للتسجيل" else "Mikrofonberechtigung erforderlich")
    }

    fun requestStartRecording() {
        val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (ok) startRecordingNow()
        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun executeQuickAction(actionKey: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        when (actionKey) {
            DocumentMediaStore.QA_AUDIO -> requestStartRecording()
            DocumentMediaStore.QA_CAMERA -> requestCamera()
            DocumentMediaStore.QA_GALLERY -> {
                replaceImageIndex = null
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
            DocumentMediaStore.QA_BOLD -> updateBlock(selectedIdx) { it.copy(bold = !it.bold) }
            DocumentMediaStore.QA_ITALIC -> updateBlock(selectedIdx) { it.copy(italic = !it.italic) }
            DocumentMediaStore.QA_UNDERLINE -> updateBlock(selectedIdx) { it.copy(underline = !it.underline) }
            DocumentMediaStore.QA_HEADING -> updateBlock(selectedIdx) {
                val next = when (it.type) {
                    NoteBlockType.BODY -> NoteBlockType.H1
                    NoteBlockType.H1 -> NoteBlockType.H2
                    NoteBlockType.H2 -> NoteBlockType.H3
                    else -> NoteBlockType.BODY
                }
                it.copy(type = next)
            }
            DocumentMediaStore.QA_CHECKLIST -> updateBlock(selectedIdx) {
                it.copy(type = if (it.type == NoteBlockType.TASK) NoteBlockType.BODY else NoteBlockType.TASK)
            }
            DocumentMediaStore.QA_BULLET -> updateBlock(selectedIdx) {
                it.copy(type = if (it.type == NoteBlockType.BULLET) NoteBlockType.BODY else NoteBlockType.BULLET)
            }
            DocumentMediaStore.QA_NUMBERED -> updateBlock(selectedIdx) {
                it.copy(type = if (it.type == NoteBlockType.NUMBERED) NoteBlockType.BODY else NoteBlockType.NUMBERED)
            }
            DocumentMediaStore.QA_QUOTE -> updateBlock(selectedIdx) {
                it.copy(type = if (it.type == NoteBlockType.QUOTE) NoteBlockType.BODY else NoteBlockType.QUOTE)
            }
            DocumentMediaStore.QA_DIVIDER -> insertBlockAfterSelected(NoteBlock(type = NoteBlockType.DIVIDER))
        }
    }

    fun handleSaveAndExit() {
        if (isExiting) return
        val snap = snapshotDoc()
        if (!DocumentSaveRules.isWorthSaving(title, blocks)) {
            onShowMessage(
                if (isRtl) "أدخل 3 أحرف على الأقل لحفظ المستند"
                else "Mindestens 3 Zeichen zum Speichern"
            )
            return
        }
        isExiting = true
        if (isRecording) {
            audioRecorder.cancel()
            isRecording = false
        }
        onSaveAndExit(snap)
    }

    fun handleBack() {
        if (isExiting) return
        isExiting = true
        if (isRecording) {
            audioRecorder.cancel()
            isRecording = false
        }
        val snap = snapshotDoc()
        val worthSaving = DocumentSaveRules.isWorthSaving(title, blocks)
        when {
            worthSaving && (document.id == 0L || hasUnsavedChanges()) -> onBack(snap)
            worthSaving -> onBack(null)
            document.id == 0L -> onBack(null)
            else -> {
                onShowMessage(
                    if (isRtl) "لم يتم حفظ التعديل: أقل من 3 أحرف"
                    else "Änderung verworfen: mind. 3 Zeichen"
                )
                onBack(null)
            }
        }
    }

    BackHandler(onBack = ::handleBack)

    // Paper canvas colors by selected theme
    val paperBg: Color
    val inkColor: Color
    val mutedColor: Color
    val paperBorder: Color
    val mediaCardBg: Color
    when (pageTheme) {
        DocumentMediaStore.THEME_SEPIA -> {
            paperBg = Color(0xFFFBF6EC)
            inkColor = Color(0xFF2E261E)
            mutedColor = Color(0xFF7B6D5D)
            paperBorder = Color(0xFFD8CCB8)
            mediaCardBg = Color(0xFFF2E9D9)
        }
        DocumentMediaStore.THEME_DARK -> {
            paperBg = Color(0xFF171B23)
            inkColor = Color(0xFFE6EBF2)
            mutedColor = Color(0xFF8B95A5)
            paperBorder = Color(0xFF2A313E)
            mediaCardBg = Color(0xFF202632)
        }
        else -> {
            paperBg = Color(0xFFFFFFFF)
            inkColor = Color(0xFF1C2430)
            mutedColor = Color(0xFF6B7686)
            paperBorder = Color(0xFFDCE3EC)
            mediaCardBg = Color(0xFFF3F6FA)
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        containerColor = paperBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(onClick = ::handleBack, modifier = Modifier.testTag("doc_editor_back_btn")) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.back
                        )
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = ::performUndo,
                            enabled = undoStack.isNotEmpty(),
                            modifier = Modifier.testTag("doc_editor_undo_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = strings.undo)
                        }
                        IconButton(
                            onClick = ::performRedo,
                            enabled = redoStack.isNotEmpty(),
                            modifier = Modifier.testTag("doc_editor_redo_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Redo,
                                contentDescription = if (isRtl) "إعادة" else "Wiederholen"
                            )
                        }
                    }
                },
                actions = {
                    Box {
                        IconButton(
                            onClick = { showExportMenu = true },
                            modifier = Modifier.testTag("doc_editor_export_btn")
                        ) {
                            Icon(
                                Icons.Filled.Share,
                                contentDescription = if (isRtl) "تصدير ومشاركة" else "Exportieren"
                            )
                        }
                        DropdownMenu(
                            expanded = showExportMenu,
                            onDismissRequest = { showExportMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Word (.docx)") },
                                onClick = { showExportMenu = false; onExport(snapshotDoc(), "docx") }
                            )
                            DropdownMenuItem(
                                text = { Text("PDF (.pdf)") },
                                onClick = { showExportMenu = false; onExport(snapshotDoc(), "pdf") }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isRtl) "حزمة كاملة (.zip) + صور وصوت" else "Komplett-Paket (.zip)") },
                                onClick = { showExportMenu = false; onExport(snapshotDoc(), "zip") }
                            )
                            DropdownMenuItem(
                                text = { Text("Text (.txt)") },
                                onClick = { showExportMenu = false; onExport(snapshotDoc(), "txt") }
                            )
                        }
                    }

                    TextButton(
                        onClick = ::handleSaveAndExit,
                        enabled = !isExiting,
                        modifier = Modifier.testTag("doc_editor_save_btn")
                    ) {
                        Text(strings.save, fontWeight = FontWeight.Bold)
                    }

                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier.testTag("doc_editor_more_btn")
                        ) {
                            Icon(Icons.Filled.MoreVert, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (isRtl) "التصنيف" else "Kategorie") },
                                onClick = { showMoreMenu = false; showCategoryDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isRtl) "جدولة الأيام" else "Zeitplan") },
                                leadingIcon = { Icon(Icons.Filled.CalendarMonth, null, Modifier.size(18.dp)) },
                                onClick = { showMoreMenu = false; onOpenSchedule(snapshotDoc()) }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (pinned) (if (isRtl) "إلغاء التثبيت" else "Lösen")
                                        else (if (isRtl) "تثبيت المستند" else "Anheften")
                                    )
                                },
                                leadingIcon = { Icon(Icons.Filled.PushPin, null, Modifier.size(18.dp)) },
                                onClick = {
                                    showMoreMenu = false
                                    pinned = !pinned
                                    maybeAutoSave()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isRtl) "مظهر الصفحة" else "Seitenfarbe") },
                                onClick = { showMoreMenu = false; showPageThemeDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isRtl) "الأزرار السريعة (3)" else "Schnelltasten (3)") },
                                onClick = { showMoreMenu = false; showQuickActionsDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isRtl) "إحصاءات الكلمات" else "Wortanzahl") },
                                onClick = { showMoreMenu = false; showWordCountDialog = true }
                            )
                            if (document.id > 0L) {
                                DropdownMenuItem(
                                    text = { Text(strings.delete, color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.DeleteOutline,
                                            null,
                                            Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = { showMoreMenu = false; showDeleteConfirm = true }
                                )
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (!isRecording) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 3 customizable 1-tap quick-action buttons beside the main toolbox FAB
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 4.dp,
                        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            quickActions.forEachIndexed { qIdx, actionKey ->
                                val isMic = actionKey == DocumentMediaStore.QA_AUDIO
                                IconButton(
                                    onClick = { executeQuickAction(actionKey) },
                                    modifier = Modifier.testTag("doc_quick_action_$qIdx")
                                ) {
                                    Icon(
                                        imageVector = quickActionIcon(actionKey),
                                        contentDescription = quickActionLabel(actionKey, isRtl),
                                        tint = if (isMic) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                    FloatingActionButton(
                        onClick = { showToolbox = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = CircleShape,
                        modifier = Modifier.testTag("doc_editor_fab_tools")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = if (isRtl) "أدوات المستند" else "Werkzeuge"
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(paperBg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                        // Metadata pills row (category + recurrence)
                        if (category.isNotBlank() || document.isScheduled()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (category.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                    ) {
                                        Text(
                                            text = category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (document.isScheduled()) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    ) {
                                        Text(
                                            text = document.recurrenceSummary(isRtl),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Borderless Docs Title directly on the paper
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (title.isEmpty()) {
                                Text(
                                    text = if (isRtl) "مستند بدون عنوان" else "Unbenanntes Dokument",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = mutedColor.copy(alpha = 0.65f)
                                )
                            }
                            BasicTextField(
                                value = title,
                                onValueChange = { title = it },
                                textStyle = TextStyle(
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = inkColor,
                                    textDirection = textDirectionFor(title, isRtl)
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("doc_editor_title_input")
                            )
                        }

                        HorizontalDivider(color = paperBorder, thickness = 0.8.dp)
                        Spacer(modifier = Modifier.height(2.dp))

                        // Editable blocks list (with auto-numbering and stable block.id keying)
                        var numberedSeq = 0
                        blocks.forEachIndexed { idx, block ->
                            if (block.type == NoteBlockType.NUMBERED) numberedSeq++ else numberedSeq = 0
                            val displayNumber = numberedSeq
                            val isSelected = idx == selectedIdx

                            key(block.id) {
                                when (block.type) {
                                    NoteBlockType.DIVIDER -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectedIdx = idx }
                                                .padding(vertical = 8.dp)
                                        ) {
                                            HorizontalDivider(
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else paperBorder,
                                                thickness = if (isSelected) 2.dp else 1.2.dp
                                            )
                                        }
                                    }

                                    NoteBlockType.IMAGE -> {
                                        DocInlineImageBlock(
                                            block = block,
                                            selected = isSelected,
                                            isArabic = isRtl,
                                            inkColor = inkColor,
                                            mutedColor = mutedColor,
                                            borderColor = paperBorder,
                                            onSelect = { selectedIdx = idx },
                                            onCaptionChange = { cap ->
                                                val ci = blocks.indexOfFirst { it.id == block.id }
                                                if (ci >= 0) {
                                                    updateBlock(ci, recordUndo = false) {
                                                        it.copy(mediaCaption = cap, text = cap)
                                                    }
                                                }
                                            },
                                            onReplaceImage = {
                                                val ci = blocks.indexOfFirst { it.id == block.id }
                                                replaceImageIndex = if (ci >= 0) ci else idx
                                                galleryLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            onMoveUp = if (idx > 0) ({ moveBlock(idx, idx - 1) }) else null,
                                            onMoveDown = if (idx < blocks.lastIndex) ({ moveBlock(idx, idx + 1) }) else null,
                                            onDelete = {
                                                val ci = blocks.indexOfFirst { it.id == block.id }
                                                if (ci >= 0) deleteBlock(ci)
                                            }
                                        )
                                    }

                                    NoteBlockType.AUDIO -> {
                                        DocInlineAudioBlock(
                                            block = block,
                                            selected = isSelected,
                                            isArabic = isRtl,
                                            inkColor = inkColor,
                                            mutedColor = mutedColor,
                                            cardBg = mediaCardBg,
                                            borderColor = paperBorder,
                                            onSelect = { selectedIdx = idx },
                                            onCaptionChange = { cap ->
                                                val ci = blocks.indexOfFirst { it.id == block.id }
                                                if (ci >= 0) {
                                                    updateBlock(ci, recordUndo = false) {
                                                        it.copy(mediaCaption = cap, text = cap)
                                                    }
                                                }
                                            },
                                            onMoveUp = if (idx > 0) ({ moveBlock(idx, idx - 1) }) else null,
                                            onMoveDown = if (idx < blocks.lastIndex) ({ moveBlock(idx, idx + 1) }) else null,
                                            onDelete = {
                                                val ci = blocks.indexOfFirst { it.id == block.id }
                                                if (ci >= 0) deleteBlock(ci)
                                            }
                                        )
                                    }

                                    else -> {
                                        DocTextBlockRow(
                                            block = block,
                                            numberIndex = displayNumber,
                                            selected = isSelected,
                                            showBodyPlaceholder = blocks.size == 1 && idx == 0,
                                            externalSyncVersion = externalSyncVersion,
                                            shouldRequestFocus = pendingFocusBlockId == block.id,
                                            onFocusRequested = {
                                                if (pendingFocusBlockId == block.id) {
                                                    pendingFocusBlockId = null
                                                }
                                            },
                                            isRtl = isRtl,
                                            inkColor = inkColor,
                                            mutedColor = mutedColor,
                                            quoteBarColor = MaterialTheme.colorScheme.primary,
                                            onFocus = {
                                                val ci = blocks.indexOfFirst { it.id == block.id }
                                                if (ci >= 0) selectedIdx = ci
                                            },
                                            onToggleCheck = {
                                                val ci = blocks.indexOfFirst { it.id == block.id }
                                                if (ci >= 0) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    updateBlock(ci) { it.copy(checked = !it.checked) }
                                                }
                                            },
                                            onTextChange = { nextText ->
                                                val ci = blocks.indexOfFirst { it.id == block.id }
                                                if (ci >= 0) {
                                                    updateBlock(ci, recordUndo = false) { it.copy(text = nextText) }
                                                }
                                            },
                                            onSplitLines = { firstLine, restLines ->
                                                val ci = blocks.indexOfFirst { it.id == block.id }
                                                if (ci >= 0) {
                                                    val current = blocks[ci]
                                                    val mutable = blocks.toMutableList()
                                                    mutable[ci] = current.copy(text = firstLine)
                                                    val nextType = when (current.type) {
                                                        NoteBlockType.BULLET, NoteBlockType.NUMBERED, NoteBlockType.TASK -> current.type
                                                        else -> NoteBlockType.BODY
                                                    }
                                                    var lastNewId: String? = null
                                                    restLines.forEachIndexed { off, line ->
                                                        val created = NoteBlock(
                                                            type = nextType,
                                                            text = line,
                                                            indent = current.indent,
                                                            fontFamily = current.fontFamily,
                                                            textColor = current.textColor,
                                                            align = current.align
                                                        )
                                                        lastNewId = created.id
                                                        mutable.add(ci + 1 + off, created)
                                                    }
                                                    commitBlocks(mutable)
                                                    selectedIdx = (ci + restLines.size).coerceIn(0, mutable.lastIndex)
                                                    pendingFocusBlockId = lastNewId
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(96.dp))
            }

            // Live audio recording overlay bar inside the document
            AnimatedVisibility(
                visible = isRecording,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                DocLiveRecordingBar(
                    elapsedMs = recordingElapsedMs,
                    isArabic = isRtl,
                    onCancel = {
                        audioRecorder.cancel()
                        isRecording = false
                    },
                    onStopAndInsert = {
                        val result = audioRecorder.stop()
                        isRecording = false
                        if (result != null) {
                            val (file, durMs) = result
                            val defaultCap = if (isRtl) "تسجيل صوتي" else "Sprachaufnahme"
                            insertBlockAfterSelected(
                                NoteBlock(
                                    type = NoteBlockType.AUDIO,
                                    mediaPath = file.absolutePath,
                                    mediaDurationMs = durMs,
                                    mediaCaption = defaultCap,
                                    text = defaultCap
                                )
                            )
                        }
                    }
                )
            }
        }
    }

    // Complete 3-Tab Toolbox Modal Bottom Sheet opened by the single Floating Action Button
    if (showToolbox) {
        val currentBlock = blocks.getOrNull(selectedIdx) ?: NoteBlock()
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showToolbox = false },
            sheetState = sheetState,
            modifier = Modifier.testTag("doc_tools_sheet")
        ) {
            DocToolboxSheetContent(
                block = currentBlock,
                isRtl = isRtl,
                canMoveUp = selectedIdx > 0,
                canMoveDown = selectedIdx < blocks.lastIndex,
                onUpdateBlock = { transform -> updateBlock(selectedIdx, transform = transform) },
                onMoveUp = { moveBlock(selectedIdx, selectedIdx - 1) },
                onMoveDown = { moveBlock(selectedIdx, selectedIdx + 1) },
                onDeleteBlock = {
                    deleteBlock(selectedIdx)
                    showToolbox = false
                },
                onInsertDivider = {
                    insertBlockAfterSelected(NoteBlock(type = NoteBlockType.DIVIDER))
                    showToolbox = false
                },
                onInsertCamera = {
                    showToolbox = false
                    requestCamera()
                },
                onInsertGallery = {
                    showToolbox = false
                    replaceImageIndex = null
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onInsertAudio = {
                    showToolbox = false
                    requestStartRecording()
                }
            )
        }
    }

    if (showCategoryDialog) {
        var draft by remember { mutableStateOf(category) }
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            title = { Text(if (isRtl) "التصنيف" else "Kategorie") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    placeholder = { Text(if (isRtl) "عمل، دراسة، يوميات..." else "Arbeit, Studium...") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    category = draft.trim()
                    showCategoryDialog = false
                    maybeAutoSave()
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCategoryDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showPageThemeDialog) {
        AlertDialog(
            onDismissRequest = { showPageThemeDialog = false },
            title = { Text(if (isRtl) "مظهر الصفحة" else "Seitenfarbe") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple(DocumentMediaStore.THEME_WHITE, if (isRtl) "أبيض ورقي" else "Papierweiß", Color.White),
                        Triple(DocumentMediaStore.THEME_SEPIA, if (isRtl) "سيبيا دافئ" else "Warmes Sepia", Color(0xFFFBF6EC)),
                        Triple(DocumentMediaStore.THEME_DARK, if (isRtl) "داكن مريح" else "Dunkel", Color(0xFF171B23))
                    ).forEach { (key, label, swatch) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (pageTheme == key) 2.dp else 1.dp,
                                color = if (pageTheme == key) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            onClick = {
                                pageTheme = key
                                if (document.id > 0L) DocumentMediaStore.setPageTheme(context, document.id, key)
                                showPageThemeDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(1.dp, Color.Gray.copy(alpha = 0.4f), CircleShape)
                                )
                                Text(label, modifier = Modifier.weight(1f))
                                if (pageTheme == key) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPageThemeDialog = false }) { Text(strings.close) }
            }
        )
    }

    if (showWordCountDialog) {
        val (words, chars) = RichNoteCodec.countWordsAndChars(blocks)
        val (imgs, auds) = RichNoteCodec.countMedia(blocks)
        AlertDialog(
            onDismissRequest = { showWordCountDialog = false },
            title = { Text(if (isRtl) "إحصاءات المستند" else "Dokumentstatistik") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (isRtl) "الكلمات: $words" else "Wörter: $words")
                    Text(if (isRtl) "الأحرف: $chars" else "Zeichen: $chars")
                    Text(if (isRtl) "الفقرات: ${blocks.size}" else "Blöcke: ${blocks.size}")
                    Text(if (isRtl) "الصور: $imgs | التسجيلات الصوتية: $auds" else "Bilder: $imgs | Audio: $auds")
                }
            },
            confirmButton = {
                TextButton(onClick = { showWordCountDialog = false }) { Text(strings.close) }
            }
        )
    }

    if (showQuickActionsDialog) {
        QuickActionsPickerDialog(
            current = quickActions,
            isRtl = isRtl,
            onSave = { updated ->
                quickActions = updated
                DocumentMediaStore.setQuickActions(context, updated)
                showQuickActionsDialog = false
            },
            onDismiss = { showQuickActionsDialog = false }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.delete) },
            text = { Text(if (isRtl) "هل تريد حذف هذا المستند؟" else "Dieses Dokument löschen?") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(document)
                }) { Text(strings.delete, color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun DocTextBlockRow(
    block: NoteBlock,
    numberIndex: Int,
    selected: Boolean,
    showBodyPlaceholder: Boolean,
    externalSyncVersion: Int,
    shouldRequestFocus: Boolean,
    onFocusRequested: () -> Unit,
    isRtl: Boolean,
    inkColor: Color,
    mutedColor: Color,
    quoteBarColor: Color,
    onFocus: () -> Unit,
    onToggleCheck: () -> Unit,
    onTextChange: (String) -> Unit,
    onSplitLines: (String, List<String>) -> Unit
) {
    // Key strictly on block.id so typing NEVER resets IME composition or cursor!
    var tfv by remember(block.id) {
        mutableStateOf(TextFieldValue(block.text, TextRange(block.text.length)))
    }
    val currentBlockText by rememberUpdatedState(block.text)
    LaunchedEffect(externalSyncVersion) {
        if (externalSyncVersion > 0 && tfv.text != currentBlockText) {
            tfv = TextFieldValue(currentBlockText, TextRange(currentBlockText.length))
        }
    }
    val focusRequester = remember(block.id) { FocusRequester() }
    LaunchedEffect(shouldRequestFocus) {
        if (shouldRequestFocus) {
            runCatching { focusRequester.requestFocus() }
            onFocusRequested()
        }
    }
    val highlightBg = parseHexOrNull(block.highlightColor) ?: Color.Transparent
    val resolvedInk = parseHexOrNull(block.textColor)
        ?: if (block.type == NoteBlockType.TASK && block.checked) mutedColor else inkColor
    val fontSizeSp = RichNoteCodec.fontSizeSp(block).sp
    val isHeading = block.type == NoteBlockType.H1 || block.type == NoteBlockType.H2 || block.type == NoteBlockType.H3
    val fontWeight = if (block.bold || isHeading) FontWeight.Bold else FontWeight.Normal
    val fontStyle = if (block.italic || block.type == NoteBlockType.QUOTE) FontStyle.Italic else FontStyle.Normal
    val decorations = buildList {
        if (block.underline) add(TextDecoration.Underline)
        if (block.strike || (block.type == NoteBlockType.TASK && block.checked)) add(TextDecoration.LineThrough)
    }
    val textDecoration = if (decorations.isEmpty()) TextDecoration.None else TextDecoration.combine(decorations)
    val align = when (block.align) {
        NoteBlock.ALIGN_CENTER -> TextAlign.Center
        NoteBlock.ALIGN_END -> TextAlign.End
        else -> TextAlign.Start
    }

    val startIndentDp = (block.indent.coerceIn(0, 3) * 18).dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startIndentDp)
            .then(
                if (block.type == NoteBlockType.QUOTE) {
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(quoteBarColor.copy(alpha = 0.08f))
                        .padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
                } else Modifier
            )
            .then(
                if (selected && block.type != NoteBlockType.BODY && block.type != NoteBlockType.QUOTE) {
                    Modifier.background(quoteBarColor.copy(alpha = 0.05f), RoundedCornerShape(6.dp))
                } else Modifier
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (block.type == NoteBlockType.QUOTE) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(24.dp)
                    .background(quoteBarColor, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        when (block.type) {
            NoteBlockType.BULLET -> {
                Text(
                    text = "•",
                    fontSize = fontSizeSp,
                    fontWeight = FontWeight.Bold,
                    color = resolvedInk,
                    modifier = Modifier.padding(end = 8.dp, top = 1.dp)
                )
            }
            NoteBlockType.NUMBERED -> {
                Text(
                    text = "$numberIndex.",
                    fontSize = fontSizeSp,
                    fontWeight = FontWeight.SemiBold,
                    color = resolvedInk,
                    modifier = Modifier.padding(end = 6.dp, top = 1.dp)
                )
            }
            NoteBlockType.TASK -> {
                Box(
                    modifier = Modifier
                        .padding(end = 8.dp, top = 3.dp)
                        .size(20.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (block.checked) quoteBarColor else Color.Transparent)
                        .border(1.5.dp, if (block.checked) quoteBarColor else mutedColor, RoundedCornerShape(5.dp))
                        .clickable(onClick = onToggleCheck),
                    contentAlignment = Alignment.Center
                ) {
                    if (block.checked) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
            else -> Unit
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .background(highlightBg, RoundedCornerShape(4.dp))
                .padding(horizontal = if (highlightBg != Color.Transparent) 4.dp else 0.dp)
        ) {
            if (tfv.text.isEmpty() && (block.type != NoteBlockType.BODY || showBodyPlaceholder)) {
                Text(
                    text = when (block.type) {
                        NoteBlockType.H1 -> if (isRtl) "عنوان رئيسي" else "Überschrift 1"
                        NoteBlockType.H2 -> if (isRtl) "عنوان فرعي" else "Überschrift 2"
                        NoteBlockType.H3 -> if (isRtl) "عنوان صغير" else "Überschrift 3"
                        NoteBlockType.QUOTE -> if (isRtl) "اقتباس..." else "Zitat..."
                        NoteBlockType.TASK -> if (isRtl) "مهمة..." else "Aufgabe..."
                        NoteBlockType.BODY -> if (isRtl) "ابدأ الكتابة هنا..." else "Hier schreiben..."
                        else -> if (isRtl) "عنصر..." else "Punkt..."
                    },
                    fontSize = fontSizeSp,
                    fontFamily = composeFontFamily(block.fontFamily),
                    fontStyle = fontStyle,
                    color = mutedColor.copy(alpha = 0.5f),
                    textAlign = align,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            BasicTextField(
                value = tfv,
                onValueChange = { nv ->
                    if (nv.text.contains('\n')) {
                        val normalized = nv.text.replace("\r\n", "\n")
                        val parts = normalized.split('\n')
                        val first = parts.first()
                        val rest = parts.drop(1)
                        tfv = TextFieldValue(first, TextRange(first.length))
                        onSplitLines(first, rest)
                    } else {
                        tfv = nv
                        if (nv.text != currentBlockText) {
                            onTextChange(nv.text)
                        }
                    }
                },
                textStyle = TextStyle(
                    fontSize = fontSizeSp,
                    fontFamily = composeFontFamily(block.fontFamily),
                    fontWeight = fontWeight,
                    fontStyle = fontStyle,
                    textDecoration = textDecoration,
                    color = resolvedInk,
                    textAlign = align,
                    lineHeight = (fontSizeSp.value * 1.4f).sp,
                    textDirection = textDirectionFor(tfv.text, isRtl)
                ),
                cursorBrush = SolidColor(quoteBarColor),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { if (it.isFocused) onFocus() }
            )
        }
    }
}

@Composable
private fun DocToolboxSheetContent(
    block: NoteBlock,
    isRtl: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onUpdateBlock: ((NoteBlock) -> NoteBlock) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDeleteBlock: () -> Unit,
    onInsertDivider: () -> Unit,
    onInsertCamera: () -> Unit,
    onInsertGallery: () -> Unit,
    onInsertAudio: () -> Unit
) {
    var tabIdx by remember { mutableIntStateOf(0) }
    val tabs = if (isRtl) listOf("النص والخط", "الفقرة والقوائم", "إدراج")
    else listOf("Text & Schrift", "Absatz & Liste", "Einfügen")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 18.dp)
    ) {
        TabRow(selectedTabIndex = tabIdx) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = tabIdx == idx,
                    onClick = { tabIdx = idx },
                    text = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("doc_tool_tab_$idx")
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (tabIdx) {
                0 -> {
                    // Heading / style pills
                    Text(
                        text = if (isRtl) "نمط السطر" else "Stil",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            NoteBlockType.BODY to (if (isRtl) "فقرة" else "Normal"),
                            NoteBlockType.H1 to "H1",
                            NoteBlockType.H2 to "H2",
                            NoteBlockType.H3 to "H3",
                            NoteBlockType.QUOTE to (if (isRtl) "اقتباس" else "Zitat")
                        ).forEach { (type, label) ->
                            val active = block.type == type
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant,
                                onClick = { onUpdateBlock { it.copy(type = type) } },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        label,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Font family pills
                    Text(
                        text = if (isRtl) "نوع الخط" else "Schriftart",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            NoteBlock.FONT_SANS to "Sans",
                            NoteBlock.FONT_SERIF to "Serif",
                            NoteBlock.FONT_MONO to "Mono",
                            NoteBlock.FONT_CURSIVE to "Cursive"
                        ).forEach { (key, label) ->
                            val active = block.fontFamily == key
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant,
                                onClick = { onUpdateBlock { it.copy(fontFamily = key) } },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("doc_font_$key")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontFamily = composeFontFamily(key),
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Formatting toggles: B I U S
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        FormatToggleChip(block.bold, Icons.Filled.FormatBold, "Bold") {
                            onUpdateBlock { it.copy(bold = !it.bold) }
                        }
                        FormatToggleChip(block.italic, Icons.Filled.FormatItalic, "Italic") {
                            onUpdateBlock { it.copy(italic = !it.italic) }
                        }
                        FormatToggleChip(block.underline, Icons.Filled.FormatUnderlined, "Underline") {
                            onUpdateBlock { it.copy(underline = !it.underline) }
                        }
                        FormatToggleChip(block.strike, Icons.Filled.FormatStrikethrough, "Strike") {
                            onUpdateBlock { it.copy(strike = !it.strike) }
                        }
                    }

                    // Size slider
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${RichNoteCodec.fontSizeSp(block).toInt()} pt",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(46.dp)
                        )
                        Slider(
                            value = block.fontScale.toFloat(),
                            onValueChange = { v -> onUpdateBlock { it.copy(fontScale = v.toInt().coerceIn(-2, 4)) } },
                            valueRange = -2f..4f,
                            steps = 5,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Text color swatches
                    Text(
                        text = if (isRtl) "لون النص" else "Textfarbe",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        InkSwatches.forEach { hex ->
                            ColorSwatchDot(
                                color = parseHexOrNull(hex) ?: MaterialTheme.colorScheme.onSurface,
                                selected = block.textColor.equals(hex, ignoreCase = true) ||
                                    (hex == null && block.textColor == null),
                                isDefault = hex == null,
                                onClick = { onUpdateBlock { it.copy(textColor = hex) } }
                            )
                        }
                    }

                    // Highlight swatches
                    Text(
                        text = if (isRtl) "تظليل الخلفية" else "Hervorhebung",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HighlightSwatches.forEach { hex ->
                            ColorSwatchDot(
                                color = parseHexOrNull(hex) ?: Color.Transparent,
                                selected = block.highlightColor.equals(hex, ignoreCase = true) ||
                                    (hex == null && block.highlightColor == null),
                                isDefault = hex == null,
                                onClick = { onUpdateBlock { it.copy(highlightColor = hex) } }
                            )
                        }
                    }
                }

                1 -> {
                    Text(
                        text = if (isRtl) "المحاذاة" else "Ausrichtung",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FormatToggleChip(
                            block.align == NoteBlock.ALIGN_START,
                            if (isRtl) Icons.AutoMirrored.Filled.FormatAlignRight else Icons.AutoMirrored.Filled.FormatAlignLeft,
                            "Start"
                        ) { onUpdateBlock { it.copy(align = NoteBlock.ALIGN_START) } }
                        FormatToggleChip(
                            block.align == NoteBlock.ALIGN_CENTER,
                            Icons.Filled.FormatAlignCenter,
                            "Center"
                        ) { onUpdateBlock { it.copy(align = NoteBlock.ALIGN_CENTER) } }
                        FormatToggleChip(
                            block.align == NoteBlock.ALIGN_END,
                            if (isRtl) Icons.AutoMirrored.Filled.FormatAlignLeft else Icons.AutoMirrored.Filled.FormatAlignRight,
                            "End"
                        ) { onUpdateBlock { it.copy(align = NoteBlock.ALIGN_END) } }
                    }

                    Text(
                        text = if (isRtl) "القوائم والمسافة البادئة" else "Listen & Einzug",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        FormatToggleChip(block.type == NoteBlockType.BULLET, Icons.AutoMirrored.Filled.FormatListBulleted, "Bullet") {
                            onUpdateBlock {
                                it.copy(type = if (it.type == NoteBlockType.BULLET) NoteBlockType.BODY else NoteBlockType.BULLET)
                            }
                        }
                        FormatToggleChip(block.type == NoteBlockType.NUMBERED, Icons.Filled.FormatListNumbered, "Numbered") {
                            onUpdateBlock {
                                it.copy(type = if (it.type == NoteBlockType.NUMBERED) NoteBlockType.BODY else NoteBlockType.NUMBERED)
                            }
                        }
                        FormatToggleChip(block.type == NoteBlockType.TASK, Icons.Filled.CheckBox, "Checklist") {
                            onUpdateBlock {
                                it.copy(type = if (it.type == NoteBlockType.TASK) NoteBlockType.BODY else NoteBlockType.TASK)
                            }
                        }
                        FormatToggleChip(block.type == NoteBlockType.QUOTE, Icons.Filled.FormatQuote, "Quote") {
                            onUpdateBlock {
                                it.copy(type = if (it.type == NoteBlockType.QUOTE) NoteBlockType.BODY else NoteBlockType.QUOTE)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IconButton(onClick = { onUpdateBlock { it.copy(indent = (it.indent - 1).coerceAtLeast(0)) } }) {
                            Icon(Icons.AutoMirrored.Filled.FormatIndentDecrease, contentDescription = "Outdent")
                        }
                        IconButton(onClick = { onUpdateBlock { it.copy(indent = (it.indent + 1).coerceAtMost(3)) } }) {
                            Icon(Icons.AutoMirrored.Filled.FormatIndentIncrease, contentDescription = "Indent")
                        }
                        IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Move Up")
                        }
                        IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "Move Down")
                        }
                        IconButton(onClick = onDeleteBlock) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                else -> {
                    InsertActionTile(
                        icon = Icons.Filled.Mic,
                        title = if (isRtl) "تسجيل صوتي داخل المستند" else "Sprachaufnahme im Dokument",
                        subtitle = if (isRtl) "يُضاف كمشغّل صوتي مدمج" else "Als eingebetteter Audio-Player",
                        testTag = "doc_insert_audio_btn",
                        onClick = onInsertAudio
                    )
                    InsertActionTile(
                        icon = Icons.Filled.CameraAlt,
                        title = if (isRtl) "التقاط صورة بالكاميرا" else "Foto aufnehmen",
                        subtitle = if (isRtl) "تُحفظ وتُدرج مباشرة داخل المستند" else "Direkt im Dokument einfügen",
                        testTag = "doc_insert_camera_btn",
                        onClick = onInsertCamera
                    )
                    InsertActionTile(
                        icon = Icons.Filled.Image,
                        title = if (isRtl) "إدراج صورة من المعرض" else "Bild aus Galerie",
                        subtitle = if (isRtl) "بدون أذونات تخزين" else "Sicherer Foto-Picker",
                        testTag = "doc_insert_gallery_btn",
                        onClick = onInsertGallery
                    )
                    InsertActionTile(
                        icon = Icons.Filled.HorizontalRule,
                        title = if (isRtl) "إدراج فاصل أفقي" else "Trennlinie einfügen",
                        subtitle = if (isRtl) "لتقسيم المستند إلى أقسام واضحة" else "Abschnitte trennen",
                        testTag = "doc_insert_divider_btn",
                        onClick = onInsertDivider
                    )
                }
            }
        }
    }
}

@Composable
private fun FormatToggleChip(
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        onClick = onClick,
        modifier = Modifier.size(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun ColorSwatchDot(
    color: Color,
    selected: Boolean,
    isDefault: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (isDefault && color == Color.Transparent) MaterialTheme.colorScheme.surfaceVariant else color)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.5f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isDefault) {
                Text("A", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            } else if (selected) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun InsertActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun quickActionIcon(key: String): androidx.compose.ui.graphics.vector.ImageVector = when (key) {
    DocumentMediaStore.QA_AUDIO -> Icons.Filled.Mic
    DocumentMediaStore.QA_CAMERA -> Icons.Filled.CameraAlt
    DocumentMediaStore.QA_GALLERY -> Icons.Filled.Image
    DocumentMediaStore.QA_BOLD -> Icons.Filled.FormatBold
    DocumentMediaStore.QA_ITALIC -> Icons.Filled.FormatItalic
    DocumentMediaStore.QA_UNDERLINE -> Icons.Filled.FormatUnderlined
    DocumentMediaStore.QA_HEADING -> Icons.Filled.Title
    DocumentMediaStore.QA_CHECKLIST -> Icons.Filled.CheckBox
    DocumentMediaStore.QA_BULLET -> Icons.AutoMirrored.Filled.FormatListBulleted
    DocumentMediaStore.QA_NUMBERED -> Icons.Filled.FormatListNumbered
    DocumentMediaStore.QA_QUOTE -> Icons.Filled.FormatQuote
    DocumentMediaStore.QA_DIVIDER -> Icons.Filled.HorizontalRule
    else -> Icons.Filled.Mic
}

private fun quickActionLabel(key: String, isRtl: Boolean): String = when (key) {
    DocumentMediaStore.QA_AUDIO -> if (isRtl) "تسجيل صوت" else "Aufnahme"
    DocumentMediaStore.QA_CAMERA -> if (isRtl) "كاميرا" else "Kamera"
    DocumentMediaStore.QA_GALLERY -> if (isRtl) "معرض الصور" else "Galerie"
    DocumentMediaStore.QA_BOLD -> if (isRtl) "عريض" else "Fett"
    DocumentMediaStore.QA_ITALIC -> if (isRtl) "مائل" else "Kursiv"
    DocumentMediaStore.QA_UNDERLINE -> if (isRtl) "تسطير" else "Unterstr."
    DocumentMediaStore.QA_HEADING -> if (isRtl) "عنوان" else "Überschr."
    DocumentMediaStore.QA_CHECKLIST -> if (isRtl) "مهام" else "Checkliste"
    DocumentMediaStore.QA_BULLET -> if (isRtl) "نقاط" else "Liste"
    DocumentMediaStore.QA_NUMBERED -> if (isRtl) "ترقيم" else "Nummeriert"
    DocumentMediaStore.QA_QUOTE -> if (isRtl) "اقتباس" else "Zitat"
    DocumentMediaStore.QA_DIVIDER -> if (isRtl) "فاصل" else "Linie"
    else -> key
}

@Composable
private fun QuickActionsPickerDialog(
    current: List<String>,
    isRtl: Boolean,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var slot1 by remember { mutableStateOf(current.getOrElse(0) { DocumentMediaStore.QA_AUDIO }) }
    var slot2 by remember { mutableStateOf(current.getOrElse(1) { DocumentMediaStore.QA_CAMERA }) }
    var slot3 by remember { mutableStateOf(current.getOrElse(2) { DocumentMediaStore.QA_GALLERY }) }
    var activeSlot by remember { mutableIntStateOf(0) }

    val selectedKey = when (activeSlot) {
        0 -> slot1
        1 -> slot2
        else -> slot3
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isRtl) "تخصيص الأزرار السريعة" else "Schnelltasten wählen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isRtl) "اختر زرًا ثم حدّد الوظيفة للضغط السريع بجانب الزر العائم:"
                    else "Wähle einen Platz und dann die gewünschte Aktion:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(slot1, slot2, slot3).forEachIndexed { idx, key ->
                        val active = activeSlot == idx
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (active) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            onClick = { activeSlot = idx },
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = quickActionIcon(key),
                                    contentDescription = null,
                                    tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DocumentMediaStore.ALL_QUICK_ACTIONS.forEach { key ->
                        val chosen = selectedKey == key
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (chosen) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            else Color.Transparent,
                            onClick = {
                                when (activeSlot) {
                                    0 -> slot1 = key
                                    1 -> slot2 = key
                                    else -> slot3 = key
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = quickActionIcon(key),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = quickActionLabel(key, isRtl),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                                if (chosen) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(listOf(slot1, slot2, slot3)) }) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
