package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DocumentEntity
import com.example.ui.components.AdatyArtOrbButton
import com.example.export.DocumentExporter
import com.example.localization.LocalAppStrings
import com.example.ui.DocumentsUiState
import com.example.ui.components.DocumentSaveRules
import com.example.ui.components.RichNoteCodec
import com.example.ui.components.ScreenContentSkeleton
import com.example.util.DateKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicLong

private val DocCardShape = RoundedCornerShape(16.dp)
private val DocPillShape = RoundedCornerShape(999.dp)

@Composable
fun DocumentsScreen(
    uiState: DocumentsUiState,
    initialDocId: Long? = null,
    onInitialDocConsumed: () -> Unit = {},
    onBack: () -> Unit,
    onSaveDocument: (DocumentEntity, ((Long) -> Unit)?) -> Unit,
    onDeleteDocument: (DocumentEntity) -> Unit,
    onOpenPdfLibrary: () -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var editingDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var editorSessionSeq by remember { mutableIntStateOf(0) }
    val activeDocIdRef = remember(editorSessionSeq) { AtomicLong(editingDoc?.id ?: 0L) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var menuDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var scheduleDoc by remember { mutableStateOf<DocumentEntity?>(null) }

    fun openDoc(doc: DocumentEntity) {
        editorSessionSeq++
        editingDoc = doc
    }

    LaunchedEffect(initialDocId, uiState.documents) {
        if (initialDocId != null && initialDocId > 0L) {
            val found = uiState.documents.firstOrNull { it.id == initialDocId }
            if (found != null) {
                openDoc(found)
                onInitialDocConsumed()
            }
        }
    }

    fun exportAndShare(doc: DocumentEntity, format: String) {
        scope.launch {
            runCatching {
                val (file, mime) = withContext(Dispatchers.IO) {
                    when (format) {
                        "docx" -> DocumentExporter.exportDocx(context, doc) to
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                        "pdf" -> DocumentExporter.exportPdf(context, doc) to "application/pdf"
                        "zip" -> DocumentExporter.exportZipBundle(context, doc) to "application/zip"
                        else -> DocumentExporter.exportTxt(context, doc) to "text/plain"
                    }
                }
                DocumentExporter.shareFile(
                    context = context,
                    file = file,
                    mimeType = mime,
                    chooserTitle = doc.title.ifBlank { "Dokument" }
                )
            }.onFailure {
                onShowMessage(if (isRtl) "تعذر تصدير المستند" else "Export fehlgeschlagen")
            }
        }
    }

    // Active Google Docs–style editor
    val activeDoc = editingDoc
    if (activeDoc != null) {
        fun saveWithTrackedId(saved: DocumentEntity, afterSaved: ((Long) -> Unit)? = null) {
            val trackedId = activeDocIdRef.get()
            val stamped = saved.copy(id = trackedId)
            if (!DocumentSaveRules.isWorthSaving(stamped)) return
            onSaveDocument(stamped) { newId ->
                if (newId > 0L) {
                    activeDocIdRef.compareAndSet(0L, newId)
                }
                afterSaved?.invoke(newId)
            }
        }

        DocEditorScreen(
            document = activeDoc,
            isRtl = isRtl,
            onBack = { saved ->
                if (saved != null) {
                    saveWithTrackedId(saved)
                }
                editingDoc = null
            },
            onSave = { saved ->
                saveWithTrackedId(saved)
            },
            onSaveAndExit = { saved ->
                saveWithTrackedId(saved)
                onShowMessage(if (isRtl) "تم حفظ المستند" else "Gespeichert")
                editingDoc = null
            },
            onExport = { saved, format ->
                val stamped = saved.copy(id = activeDocIdRef.get())
                saveWithTrackedId(stamped)
                exportAndShare(stamped, format)
            },
            onOpenSchedule = { saved ->
                val stamped = saved.copy(id = activeDocIdRef.get())
                saveWithTrackedId(stamped)
                scheduleDoc = stamped
            },
            onDelete = { docToDelete ->
                val trackedId = activeDocIdRef.get()
                onDeleteDocument(
                    if (trackedId > 0L) docToDelete.copy(id = trackedId) else docToDelete
                )
                editingDoc = null
            },
            onShowMessage = onShowMessage
        )

        scheduleDoc?.let { target ->
            DocumentScheduleDialog(
                document = target,
                isRtl = isRtl,
                onSave = { updated ->
                    saveWithTrackedId(updated)
                    scheduleDoc = null
                },
                onDismiss = { scheduleDoc = null }
            )
        }
        return
    }

    BackHandler(onBack = onBack)

    if (!uiState.isLoaded) {
        ScreenContentSkeleton(cardHeights = listOf(56, 88, 88, 88))
        return
    }

    val categories = remember(uiState.documents) {
        uiState.documents.mapNotNull { it.category.trim().takeIf(String::isNotEmpty) }.distinct().sorted()
    }
    val filteredDocs = remember(uiState.documents, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        uiState.documents.filter { doc ->
            val catOk = selectedCategory == null || doc.category.equals(selectedCategory, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                doc.title.lowercase().contains(q) ||
                doc.category.lowercase().contains(q) ||
                RichNoteCodec.toPlainReadableText(doc.content).lowercase().contains(q)
            catOk && queryOk
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            AdatyArtOrbButton(
                drawableRes = R.drawable.img_btn_focus_add,
                contentDescription = if (isRtl) "مستند جديد" else "Neues Dokument",
                onClick = {
                    openDoc(
                        DocumentEntity(
                            title = "",
                            content = "",
                            category = selectedCategory.orEmpty(),
                            repeatType = "UNSCHEDULED"
                        )
                    )
                },
                size = 58.dp,
                modifier = Modifier.testTag("docs_add_btn")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("docs_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                    }
                    Text(
                        text = if (isRtl) "المستندات (Docs)" else "Dokumente",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onOpenPdfLibrary,
                        modifier = Modifier.testTag("docs_open_pdf_library_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureAsPdf,
                            contentDescription = "مكتبة الـ PDF",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(if (isRtl) "بحث في المستندات..." else "Dokumente suchen...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = strings.cancel)
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .testTag("docs_search_input")
                )

                if (categories.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CategoryFilterPill(
                            label = if (isRtl) "الكل" else "Alle",
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null }
                        )
                        categories.forEach { cat ->
                            CategoryFilterPill(
                                label = cat,
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) null else cat }
                            )
                        }
                    }
                }
            }

            if (filteredDocs.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                            modifier = Modifier.size(54.dp)
                        )
                        Text(
                            text = if (isRtl) "لا توجد مستندات بعد" else "Noch keine Dokumente",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isRtl) "اضغط + لإنشاء مستند بتنسيق Google Docs مع صور وتسجيلات صوتية"
                            else "Tippe auf +, um ein Dokument mit Bildern & Audio zu erstellen",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredDocs, key = { it.id }) { doc ->
                        val preview = remember(doc.content) {
                            RichNoteCodec.toPlainReadableText(doc.content).replace('\n', ' ').trim()
                        }
                        val firstThumb = remember(doc.content) {
                            RichNoteCodec.firstImagePath(doc.content)?.let(::File)?.takeIf { it.exists() }
                        }
                        val (imgCount, audioCount) = remember(doc.content) {
                            RichNoteCodec.countMedia(doc.content)
                        }

                        Surface(
                            shape = DocCardShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = 0.9.dp,
                                color = if (doc.pinned) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            onClick = { openDoc(doc) },
                            modifier = Modifier.fillMaxWidth().testTag("doc_card_${doc.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (firstThumb != null) {
                                    AsyncImage(
                                        model = firstThumb,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(62.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.Description,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        if (doc.pinned) {
                                            Icon(
                                                Icons.Filled.PushPin,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Text(
                                            text = doc.title.ifBlank { if (isRtl) "مستند بدون عنوان" else "Unbenanntes Dokument" },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    }
                                    if (preview.isNotEmpty()) {
                                        Text(
                                            text = preview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (doc.category.isNotBlank()) {
                                            MetaBadge(doc.category, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                        }
                                        if (doc.isScheduled()) {
                                            MetaBadge(
                                                doc.recurrenceSummary(isRtl),
                                                MaterialTheme.colorScheme.primaryContainer,
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        if (imgCount > 0) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Icon(Icons.Filled.Image, null, Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text("$imgCount", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        if (audioCount > 0) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Icon(Icons.Filled.Mic, null, Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text("$audioCount", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }

                                Box {
                                    IconButton(
                                        onClick = { menuDoc = doc },
                                        modifier = Modifier.testTag("doc_menu_btn_${doc.id}")
                                    ) {
                                        Icon(Icons.Filled.MoreVert, contentDescription = null)
                                    }
                                    DropdownMenu(
                                        expanded = menuDoc?.id == doc.id,
                                        onDismissRequest = { menuDoc = null }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(if (isRtl) "جدولة الأيام" else "Zeitplan") },
                                            leadingIcon = { Icon(Icons.Filled.CalendarMonth, null, Modifier.size(18.dp)) },
                                            onClick = { menuDoc = null; scheduleDoc = doc }
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    if (doc.pinned) (if (isRtl) "إلغاء التثبيت" else "Lösen")
                                                    else (if (isRtl) "تثبيت" else "Anheften")
                                                )
                                            },
                                            leadingIcon = { Icon(Icons.Filled.PushPin, null, Modifier.size(18.dp)) },
                                            onClick = { menuDoc = null; onSaveDocument(doc.copy(pinned = !doc.pinned), null) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Word (.docx)") },
                                            leadingIcon = { Icon(Icons.Filled.Share, null, Modifier.size(18.dp)) },
                                            onClick = { menuDoc = null; exportAndShare(doc, "docx") }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("PDF (.pdf)") },
                                            leadingIcon = { Icon(Icons.Filled.Share, null, Modifier.size(18.dp)) },
                                            onClick = { menuDoc = null; exportAndShare(doc, "pdf") }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (isRtl) "حزمة كاملة (.zip)" else "Komplett-Paket (.zip)") },
                                            leadingIcon = { Icon(Icons.Filled.Share, null, Modifier.size(18.dp)) },
                                            onClick = { menuDoc = null; exportAndShare(doc, "zip") }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(if (isRtl) "نسخ" else "Duplizieren") },
                                            leadingIcon = { Icon(Icons.Filled.ContentCopy, null, Modifier.size(18.dp)) },
                                            onClick = {
                                                menuDoc = null
                                                val baseTitle = doc.title.ifBlank { if (isRtl) "مستند بدون عنوان" else "Unbenanntes Dokument" }
                                                onSaveDocument(
                                                    doc.copy(
                                                        id = 0,
                                                        title = "$baseTitle (${if (isRtl) "نسخة" else "Kopie"})",
                                                        createdAt = System.currentTimeMillis(),
                                                        updatedAt = System.currentTimeMillis()
                                                    ),
                                                    null
                                                )
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.delete, color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = { Icon(Icons.Filled.Delete, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) },
                                            onClick = { menuDoc = null; onDeleteDocument(doc) }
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

    scheduleDoc?.let { target ->
        DocumentScheduleDialog(
            document = target,
            isRtl = isRtl,
            onSave = { updated ->
                onSaveDocument(updated, null)
                scheduleDoc = null
            },
            onDismiss = { scheduleDoc = null }
        )
    }
}

@Composable
private fun CategoryFilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = DocPillShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MetaBadge(text: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color) {
    Surface(shape = DocPillShape, color = bg) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun DocumentScheduleDialog(
    document: DocumentEntity,
    isRtl: Boolean,
    onSave: (DocumentEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var enabled by remember { mutableStateOf(document.isScheduled()) }
    var repeatType by remember {
        mutableStateOf(if (document.repeatType == "UNSCHEDULED") "WEEKLY" else document.repeatType)
    }
    var daysMask by remember {
        mutableIntStateOf(if (document.repeatDaysMask != 0) document.repeatDaysMask else DocumentEntity.fridayMask())
    }
    var startDate by remember {
        mutableStateOf(document.startDate?.takeIf { it.isNotBlank() } ?: DateKey.today().toIsoString())
    }
    var endDate by remember { mutableStateOf(document.endDate.orEmpty()) }
    var hasEndDate by remember { mutableStateOf(!document.endDate.isNullOrBlank()) }

    val dayLabels = if (isRtl) listOf("إث", "ثل", "أر", "خم", "جم", "سب", "أح")
    else listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isRtl) "جدولة المستند" else "Dokument planen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (isRtl) "إظهار في أيام محددة" else "An bestimmten Tagen anzeigen")
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                if (enabled) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "NONE" to (if (isRtl) "يوم واحد" else "Einmal"),
                            "DAILY" to (if (isRtl) "يومي" else "Täglich"),
                            "WEEKLY" to (if (isRtl) "أسبوعي" else "Wöchentl."),
                            "MONTHLY" to (if (isRtl) "شهري" else "Monatl.")
                        ).forEach { (code, label) ->
                            val sel = repeatType == code
                            Surface(
                                shape = DocPillShape,
                                color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                onClick = { repeatType = code },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    Text(label, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    if (repeatType == "WEEKLY") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            (1..7).forEach { day ->
                                val bit = 1 shl (day - 1)
                                val active = (daysMask and bit) != 0
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { daysMask = daysMask xor bit }
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = dayLabels[day - 1],
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (active) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text(if (isRtl) "تاريخ البداية (YYYY-MM-DD)" else "Startdatum (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isRtl) "تاريخ نهاية محدد" else "Enddatum festlegen")
                        Switch(checked = hasEndDate, onCheckedChange = { hasEndDate = it })
                    }
                    if (hasEndDate) {
                        OutlinedTextField(
                            value = endDate,
                            onValueChange = { endDate = it },
                            label = { Text(if (isRtl) "تاريخ النهاية (YYYY-MM-DD)" else "Enddatum (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val updated = if (!enabled) {
                    document.copy(repeatType = "UNSCHEDULED", startDate = null, endDate = null, repeatDaysMask = 0)
                } else {
                    document.copy(
                        repeatType = repeatType,
                        repeatDaysMask = if (repeatType == "WEEKLY") daysMask else 0,
                        startDate = startDate.trim().ifBlank { DateKey.today().toIsoString() },
                        endDate = if (hasEndDate) endDate.trim().takeIf { it.length == 10 } else null
                    )
                }
                onSave(updated)
            }) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
