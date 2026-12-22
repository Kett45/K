package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.localization.LocalAppStrings
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalAdatyColors

private val NoteCardShape = RoundedCornerShape(20.dp)
private val NoteBlockFocusShape = RoundedCornerShape(10.dp)
private val NoteToolShape = RoundedCornerShape(10.dp)
private val NoteCheckShape = RoundedCornerShape(6.dp)

/**
 * Full Word/Notion-like rich note editor card supporting:
 * - Headings (H1, H2, H3) & normal text
 * - Per-block font size controls (A- / A+)
 * - Bold, Italic, Underline formatting
 * - Bulleted & auto-numbered lists
 * - Interactive ordered checklists with checkboxes & nested sub-tasks (indent/outdent)
 * - Reordering any block or task up/down
 * - Optional fullscreen writing mode for long notes
 */
@Composable
fun RichNoteCard(
    rawNote: String,
    onNoteChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val adatyColors = LocalAdatyColors.current
    val isArabic = LocalLayoutDirection.current == LayoutDirection.Rtl

    var blocks by remember { mutableStateOf(RichNoteCodec.parse(rawNote)) }
    var lastEmitted by remember { mutableStateOf(rawNote) }
    var selectedBlockIndex by remember { mutableIntStateOf(0) }
    var showFullScreen by remember { mutableStateOf(false) }

    // Sync only when external note changes (e.g., date switched or DB loaded)
    LaunchedEffect(rawNote) {
        if (rawNote != lastEmitted) {
            blocks = RichNoteCodec.parse(rawNote)
            lastEmitted = rawNote
            selectedBlockIndex = selectedBlockIndex.coerceIn(0, (blocks.size - 1).coerceAtLeast(0))
        }
    }

    fun commit(updated: List<NoteBlock>) {
        val safe = if (updated.isEmpty()) listOf(NoteBlock()) else updated
        blocks = safe
        val serialized = RichNoteCodec.serialize(safe)
        lastEmitted = serialized
        onNoteChange(serialized)
    }

    val (tasksDone, tasksTotal) = remember(blocks) { RichNoteCodec.countTasks(blocks) }

    Surface(
        shape = NoteCardShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp,
        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("day_note_rich_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Header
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
                        imageVector = Icons.Filled.EditNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.dayNoteTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (tasksTotal > 0) {
                        Surface(
                            shape = CircleShape,
                            color = if (tasksDone == tasksTotal) adatyColors.emeraldSoft
                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = "$tasksDone/$tasksTotal ✓",
                                fontFamily = DisplayFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (tasksDone == tasksTotal) adatyColors.emeraldAccent
                                else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { showFullScreen = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("rich_note_expand_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.OpenInFull,
                        contentDescription = if (isArabic) "تكبير المحرر" else "Vollbild",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            RichNoteEditorBody(
                blocks = blocks,
                selectedIndex = selectedBlockIndex,
                onSelectIndex = { selectedBlockIndex = it },
                onCommit = ::commit,
                isArabic = isArabic,
                isFullScreen = false
            )
        }
    }

    if (showFullScreen) {
        FullScreenRichNoteDialog(
            title = strings.dayNoteTitle,
            blocks = blocks,
            selectedIndex = selectedBlockIndex,
            onSelectIndex = { selectedBlockIndex = it },
            onCommit = ::commit,
            isArabic = isArabic,
            onDismiss = { showFullScreen = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullScreenRichNoteDialog(
    title: String,
    blocks: List<NoteBlock>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onCommit: (List<NoteBlock>) -> Unit,
    isArabic: Boolean,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = strings.close)
                        }
                    },
                    actions = {
                        TextButton(onClick = onDismiss) {
                            Text(strings.save, fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RichNoteEditorBody(
                    blocks = blocks,
                    selectedIndex = selectedIndex,
                    onSelectIndex = onSelectIndex,
                    onCommit = onCommit,
                    isArabic = isArabic,
                    isFullScreen = true
                )
                Spacer(modifier = Modifier.height(60.dp))
            }
        }
    }
}

@Composable
private fun RichNoteEditorBody(
    blocks: List<NoteBlock>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onCommit: (List<NoteBlock>) -> Unit,
    isArabic: Boolean,
    isFullScreen: Boolean
) {
    val haptic = LocalHapticFeedback.current
    val adatyColors = LocalAdatyColors.current
    val safeSelectedIdx = selectedIndex.coerceIn(0, (blocks.size - 1).coerceAtLeast(0))
    val activeBlock = blocks.getOrNull(safeSelectedIdx) ?: NoteBlock()

    fun updateBlock(idx: Int, transform: (NoteBlock) -> NoteBlock) {
        if (idx !in blocks.indices) return
        val mutable = blocks.toMutableList()
        mutable[idx] = transform(mutable[idx])
        onCommit(mutable)
    }

    fun insertBlockAfter(idx: Int, newBlock: NoteBlock) {
        val mutable = blocks.toMutableList()
        val insertPos = (idx + 1).coerceIn(0, mutable.size)
        mutable.add(insertPos, newBlock)
        onCommit(mutable)
        onSelectIndex(insertPos)
    }

    fun moveBlock(idx: Int, delta: Int) {
        val target = idx + delta
        if (idx !in blocks.indices || target !in blocks.indices) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val mutable = blocks.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(target, item)
        onCommit(mutable)
        onSelectIndex(target)
    }

    fun deleteBlock(idx: Int) {
        if (blocks.size <= 1) {
            onCommit(listOf(NoteBlock()))
            onSelectIndex(0)
            return
        }
        if (idx !in blocks.indices) return
        val mutable = blocks.toMutableList()
        mutable.removeAt(idx)
        onCommit(mutable)
        onSelectIndex((idx - 1).coerceAtLeast(0))
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // --- Word-Like Formatting & Task Organization Toolbar ---
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // Block Types: H1 / H2 / H3 / Body / Task / Bullet / Numbered
                ToolbarTextChip(
                    label = "H1",
                    selected = activeBlock.type == NoteBlockType.H1,
                    testTag = "note_tool_h1",
                    onClick = { updateBlock(safeSelectedIdx) { it.copy(type = NoteBlockType.H1) } }
                )
                ToolbarTextChip(
                    label = "H2",
                    selected = activeBlock.type == NoteBlockType.H2,
                    testTag = "note_tool_h2",
                    onClick = { updateBlock(safeSelectedIdx) { it.copy(type = NoteBlockType.H2) } }
                )
                ToolbarTextChip(
                    label = "H3",
                    selected = activeBlock.type == NoteBlockType.H3,
                    testTag = "note_tool_h3",
                    onClick = { updateBlock(safeSelectedIdx) { it.copy(type = NoteBlockType.H3) } }
                )
                ToolbarTextChip(
                    label = "¶",
                    selected = activeBlock.type == NoteBlockType.BODY,
                    testTag = "note_tool_body",
                    onClick = { updateBlock(safeSelectedIdx) { it.copy(type = NoteBlockType.BODY) } }
                )

                ToolbarDivider()

                ToolbarIconBtn(
                    icon = Icons.Filled.CheckBox,
                    contentDesc = if (isArabic) "مهمة بعلامة صح" else "Aufgabe",
                    selected = activeBlock.type == NoteBlockType.TASK,
                    testTag = "note_tool_task",
                    onClick = { updateBlock(safeSelectedIdx) { it.copy(type = NoteBlockType.TASK) } }
                )
                ToolbarIconBtn(
                    icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                    contentDesc = if (isArabic) "قائمة نقطية" else "Liste",
                    selected = activeBlock.type == NoteBlockType.BULLET,
                    testTag = "note_tool_bullet",
                    onClick = { updateBlock(safeSelectedIdx) { it.copy(type = NoteBlockType.BULLET) } }
                )
                ToolbarIconBtn(
                    icon = Icons.Filled.FormatListNumbered,
                    contentDesc = if (isArabic) "قائمة مرقمة" else "Nummerierte Liste",
                    selected = activeBlock.type == NoteBlockType.NUMBERED,
                    testTag = "note_tool_numbered",
                    onClick = { updateBlock(safeSelectedIdx) { it.copy(type = NoteBlockType.NUMBERED) } }
                )

                ToolbarDivider()

                // Font Size Controls: A- / size / A+
                ToolbarTextChip(
                    label = "A-",
                    selected = false,
                    enabled = activeBlock.fontScale > -2,
                    testTag = "note_tool_font_dec",
                    onClick = {
                        updateBlock(safeSelectedIdx) { it.copy(fontScale = (it.fontScale - 1).coerceAtLeast(-2)) }
                    }
                )
                Text(
                    text = "${RichNoteCodec.fontSizeSp(activeBlock).toInt()}",
                    fontFamily = DisplayFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
                ToolbarTextChip(
                    label = "A+",
                    selected = false,
                    enabled = activeBlock.fontScale < 4,
                    testTag = "note_tool_font_inc",
                    onClick = {
                        updateBlock(safeSelectedIdx) { it.copy(fontScale = (it.fontScale + 1).coerceAtMost(4)) }
                    }
                )

                ToolbarDivider()

                // Inline text styling: Bold / Italic / Underline
                ToolbarIconBtn(
                    icon = Icons.Filled.FormatBold,
                    contentDesc = if (isArabic) "عريض" else "Fett",
                    selected = activeBlock.bold,
                    testTag = "note_tool_bold",
                    onClick = { updateBlock(safeSelectedIdx) { it.copy(bold = !it.bold) } }
                )
                ToolbarIconBtn(
                    icon = Icons.Filled.FormatItalic,
                    contentDesc = if (isArabic) "مائل" else "Kursiv",
                    selected = activeBlock.italic,
                    testTag = "note_tool_italic",
                    onClick = { updateBlock(safeSelectedIdx) { it.copy(italic = !it.italic) } }
                )
                ToolbarIconBtn(
                    icon = Icons.Filled.FormatUnderlined,
                    contentDesc = if (isArabic) "تسطير" else "Unterstrichen",
                    selected = activeBlock.underline,
                    testTag = "note_tool_underline",
                    onClick = { updateBlock(safeSelectedIdx) { it.copy(underline = !it.underline) } }
                )

                ToolbarDivider()

                // Nest / Indent & Outdent for sub-tasks hierarchy
                ToolbarIconBtn(
                    icon = Icons.AutoMirrored.Filled.FormatIndentIncrease,
                    contentDesc = if (isArabic) "إدراج كمهمة فرعية" else "Einrücken",
                    selected = false,
                    enabled = activeBlock.indent < 3,
                    testTag = "note_tool_indent",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        updateBlock(safeSelectedIdx) { it.copy(indent = (it.indent + 1).coerceAtMost(3)) }
                    }
                )
                ToolbarIconBtn(
                    icon = Icons.AutoMirrored.Filled.FormatIndentDecrease,
                    contentDesc = if (isArabic) "إخراج للخارج" else "Ausrücken",
                    selected = false,
                    enabled = activeBlock.indent > 0,
                    testTag = "note_tool_outdent",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        updateBlock(safeSelectedIdx) { it.copy(indent = (it.indent - 1).coerceAtLeast(0)) }
                    }
                )

                // Move block Up / Down
                ToolbarIconBtn(
                    icon = Icons.Filled.ArrowUpward,
                    contentDesc = if (isArabic) "تحريك لأعلى" else "Nach oben",
                    selected = false,
                    enabled = safeSelectedIdx > 0,
                    testTag = "note_tool_move_up",
                    onClick = { moveBlock(safeSelectedIdx, -1) }
                )
                ToolbarIconBtn(
                    icon = Icons.Filled.ArrowDownward,
                    contentDesc = if (isArabic) "تحريك لأسفل" else "Nach unten",
                    selected = false,
                    enabled = safeSelectedIdx < blocks.lastIndex,
                    testTag = "note_tool_move_down",
                    onClick = { moveBlock(safeSelectedIdx, 1) }
                )

                ToolbarIconBtn(
                    icon = Icons.Filled.DeleteOutline,
                    contentDesc = if (isArabic) "حذف السطر" else "Löschen",
                    selected = false,
                    tintOverride = MaterialTheme.colorScheme.error,
                    testTag = "note_tool_delete",
                    onClick = { deleteBlock(safeSelectedIdx) }
                )
            }
        }

        // --- Ordered Interactive Blocks Canvas ---
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (isFullScreen) 320.dp else 110.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                var numberedIndex = 0
                blocks.forEachIndexed { idx, block ->
                    if (block.type == NoteBlockType.NUMBERED) numberedIndex++ else numberedIndex = 0
                    val currentNum = numberedIndex
                    val isSelected = idx == safeSelectedIdx
                    val effectiveSp = RichNoteCodec.fontSizeSp(block).sp

                    val baseWeight = when {
                        block.bold -> FontWeight.ExtraBold
                        block.type == NoteBlockType.H1 -> FontWeight.ExtraBold
                        block.type == NoteBlockType.H2 -> FontWeight.Bold
                        block.type == NoteBlockType.H3 -> FontWeight.SemiBold
                        else -> FontWeight.Normal
                    }
                    val textDecor = when {
                        block.type == NoteBlockType.TASK && block.checked && block.underline ->
                            TextDecoration.combine(listOf(TextDecoration.LineThrough, TextDecoration.Underline))
                        block.type == NoteBlockType.TASK && block.checked -> TextDecoration.LineThrough
                        block.underline -> TextDecoration.Underline
                        else -> TextDecoration.None
                    }
                    val textColor = when {
                        block.type == NoteBlockType.TASK && block.checked ->
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                        block.type == NoteBlockType.H1 -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(NoteBlockFocusShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
                                else Color.Transparent
                            )
                            .clickable { onSelectIndex(idx) }
                            .padding(
                                start = (block.indent * 20).dp + 6.dp,
                                end = 6.dp,
                                top = if (block.type in listOf(NoteBlockType.H1, NoteBlockType.H2)) 6.dp else 2.dp,
                                bottom = 2.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Subtle nested connector bar for sub-tasks / indented lines
                        if (block.indent > 0) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(22.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        // Prefix visual: Checkbox / Bullet / Number / Heading accent
                        when (block.type) {
                            NoteBlockType.TASK -> {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            updateBlock(idx) { it.copy(checked = !it.checked) }
                                        }
                                        .testTag("note_task_check_$idx"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(21.dp)
                                            .clip(NoteCheckShape)
                                            .background(if (block.checked) adatyColors.emeraldAccent else Color.Transparent)
                                            .border(
                                                width = 1.6.dp,
                                                color = if (block.checked) adatyColors.emeraldAccent
                                                else MaterialTheme.colorScheme.outline,
                                                shape = NoteCheckShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (block.checked) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(2.dp))
                            }
                            NoteBlockType.BULLET -> {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                            NoteBlockType.NUMBERED -> {
                                Text(
                                    text = "$currentNum.",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = effectiveSp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                            }
                            NoteBlockType.H1 -> {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(22.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            else -> Unit
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            if (block.text.isEmpty()) {
                                val hint = when (block.type) {
                                    NoteBlockType.H1 -> if (isArabic) "عنوان رئيسي..." else "Hauptüberschrift..."
                                    NoteBlockType.H2 -> if (isArabic) "عنوان فرعي..." else "Unterüberschrift..."
                                    NoteBlockType.H3 -> if (isArabic) "عنوان صغير..." else "Abschnitt..."
                                    NoteBlockType.TASK -> if (isArabic) "مهمة جديدة..." else "Aufgabe..."
                                    NoteBlockType.BULLET -> if (isArabic) "نقطة..." else "Punkt..."
                                    NoteBlockType.NUMBERED -> if (isArabic) "خطوة..." else "Schritt..."
                                    NoteBlockType.BODY -> if (isArabic) "اكتب أفكارك هنا..." else "Schreib deine Gedanken hier..."
                                }
                                Text(
                                    text = hint,
                                    fontSize = effectiveSp,
                                    fontWeight = baseWeight,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                )
                            }

                            BasicTextField(
                                value = block.text,
                                onValueChange = { newText ->
                                    if (newText.contains('\n')) {
                                        val parts = newText.split('\n')
                                        val mutable = blocks.toMutableList()
                                        mutable[idx] = mutable[idx].copy(text = parts[0])
                                        val nextType = when (block.type) {
                                            NoteBlockType.H1, NoteBlockType.H2, NoteBlockType.H3 -> NoteBlockType.BODY
                                            else -> block.type
                                        }
                                        val nextIndent = if (nextType == NoteBlockType.BODY) 0 else block.indent
                                        var insertAt = idx + 1
                                        for (p in 1 until parts.size) {
                                            mutable.add(
                                                insertAt,
                                                NoteBlock(type = nextType, text = parts[p], indent = nextIndent)
                                            )
                                            insertAt++
                                        }
                                        onCommit(mutable)
                                        onSelectIndex(insertAt - 1)
                                    } else {
                                        updateBlock(idx) { it.copy(text = newText) }
                                    }
                                },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = effectiveSp,
                                    fontWeight = baseWeight,
                                    fontStyle = if (block.italic) FontStyle.Italic else FontStyle.Normal,
                                    textDecoration = textDecor,
                                    color = textColor,
                                    lineHeight = (effectiveSp.value + 6f).sp
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(
                                    onNext = {
                                        val nextType = when (block.type) {
                                            NoteBlockType.H1, NoteBlockType.H2, NoteBlockType.H3 -> NoteBlockType.BODY
                                            else -> block.type
                                        }
                                        val nextIndent = if (nextType == NoteBlockType.BODY) 0 else block.indent
                                        insertBlockAfter(
                                            idx,
                                            NoteBlock(type = nextType, indent = nextIndent)
                                        )
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { if (it.isFocused) onSelectIndex(idx) }
                                    .testTag(if (idx == 0) "day_note_input" else "note_block_input_$idx")
                            )
                        }
                    }
                }
            }
        }

        // --- Quick Add Block Bar (1-tap insert Task / Heading / Paragraph / Sub-task) ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickAddBlockChip(
                icon = Icons.Filled.CheckBox,
                label = if (isArabic) "مهمة" else "Aufgabe",
                testTag = "note_add_task_btn",
                onClick = { insertBlockAfter(safeSelectedIdx, NoteBlock(type = NoteBlockType.TASK)) }
            )
            QuickAddBlockChip(
                icon = Icons.AutoMirrored.Filled.FormatIndentIncrease,
                label = if (isArabic) "مهمة فرعية" else "Unteraufgabe",
                testTag = "note_add_subtask_btn",
                onClick = {
                    val parentIndent = activeBlock.indent
                    insertBlockAfter(
                        safeSelectedIdx,
                        NoteBlock(type = NoteBlockType.TASK, indent = (parentIndent + 1).coerceAtMost(3))
                    )
                }
            )
            QuickAddBlockChip(
                icon = Icons.Filled.Title,
                label = if (isArabic) "عنوان" else "Überschrift",
                testTag = "note_add_heading_btn",
                onClick = { insertBlockAfter(safeSelectedIdx, NoteBlock(type = NoteBlockType.H2)) }
            )
            QuickAddBlockChip(
                icon = Icons.Filled.Add,
                label = if (isArabic) "فقرة" else "Text",
                testTag = "note_add_body_btn",
                onClick = { insertBlockAfter(safeSelectedIdx, NoteBlock(type = NoteBlockType.BODY)) }
            )
        }
    }
}

@Composable
private fun ToolbarTextChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = NoteToolShape,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                selected -> MaterialTheme.colorScheme.onPrimary
                else -> MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun ToolbarIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    selected: Boolean,
    enabled: Boolean = true,
    tintOverride: Color? = null,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = NoteToolShape,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(36.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    selected -> MaterialTheme.colorScheme.onPrimary
                    tintOverride != null -> tintOverride
                    else -> MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ToolbarDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .width(1.dp)
            .height(20.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
private fun QuickAddBlockChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
        onClick = onClick,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1
            )
        }
    }
}
