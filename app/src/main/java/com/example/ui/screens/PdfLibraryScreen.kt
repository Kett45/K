package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AdatyDatabase
import com.example.data.PdfDocumentEntity
import com.example.data.PdfImportResult
import com.example.data.PdfStorageManager
import com.example.ui.components.AdatyDangerButton
import com.example.ui.components.AdatyOutlinedButton
import com.example.ui.components.AdatyPrimaryButton
import com.example.ui.components.AdatySecondaryButton
import com.example.widget.PdfWidgetStateStore
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun PdfLibraryScreen(
    initialPdfId: Long? = null,
    onInitialPdfConsumed: () -> Unit = {},
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember(context) { AdatyDatabase.getInstance(context).pdfDocumentDao() }
    val docs by dao.observeAll().collectAsStateWithLifecycle(initialValue = emptyList())

    var activeDocId by remember { mutableStateOf<Long?>(null) }
    var activeWidgetPdfId by remember { mutableStateOf(PdfWidgetStateStore.getDefaultPdfId(context)) }
    var isImporting by remember { mutableStateOf(false) }
    var renamingDoc by remember { mutableStateOf<PdfDocumentEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deletingDoc by remember { mutableStateOf<PdfDocumentEntity?>(null) }

    LaunchedEffect(initialPdfId, docs) {
        if (initialPdfId != null && initialPdfId > 0L) {
            if (docs.any { it.id == initialPdfId }) {
                activeDocId = initialPdfId
                onInitialPdfConsumed()
            }
        }
    }

    val activeDoc = remember(activeDocId, docs) {
        activeDocId?.let { id -> docs.firstOrNull { it.id == id } }
    }

    val openPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isImporting = true
        scope.launch {
            val result = PdfStorageManager.importPdfFromUri(context, uri, dao)
            isImporting = false
            when (result) {
                is PdfImportResult.Success -> {
                    if (activeWidgetPdfId <= 0L) {
                        PdfWidgetStateStore.setDefaultPdfId(context, result.entity.id)
                        activeWidgetPdfId = result.entity.id
                        WidgetUpdater.refreshPdfWidgets(context)
                    }
                    onShowMessage("تم إضافة «${result.entity.title}» (${result.entity.pageCount} صفحة)")
                }
                is PdfImportResult.Error -> {
                    onShowMessage(result.messageAr)
                }
            }
        }
    }

    if (activeDoc != null) {
        PdfReaderView(
            doc = activeDoc,
            isWidgetActive = activeDoc.id == activeWidgetPdfId,
            onBack = { activeDocId = null },
            onPageChanged = { newPage ->
                scope.launch(Dispatchers.IO) {
                    dao.updateCurrentPage(activeDoc.id, newPage)
                    if (activeDoc.id == activeWidgetPdfId) {
                        WidgetUpdater.refreshPdfWidgets(context)
                    }
                }
            },
            onSetBookmark = { newBookmark ->
                scope.launch(Dispatchers.IO) {
                    dao.updateCurrentAndBookmarkPage(activeDoc.id, newBookmark)
                    WidgetUpdater.refreshPdfWidgets(context)
                }
                onShowMessage("تم تثبيت علامة القراءة عند صفحة ${newBookmark + 1}")
            },
            onSetOnWidget = {
                PdfWidgetStateStore.setDefaultPdfId(context, activeDoc.id)
                activeWidgetPdfId = activeDoc.id
                WidgetUpdater.refreshPdfWidgets(context)
                onShowMessage("تم عرض «${activeDoc.title}» على ويدجت القراءة")
            }
        )
        return
    }

    BackHandler(onBack = onBack)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars))
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("pdf_library_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "رجوع"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "مكتبة الـ PDF",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "تُنسَخ الملفات داخل التطبيق لتعمل الويدجت دائماً",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                    enabled = !isImporting,
                    modifier = Modifier.testTag("pdf_library_upload_icon_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.UploadFile,
                        contentDescription = "إضافة ملف PDF",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (isImporting) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )
                Text(
                    text = "جاري نسخ ملف الـ PDF وحساب عدد الصفحات...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            if (docs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.PictureAsPdf,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                            Text(
                                text = "لا توجد ملفات PDF بعد",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "ارفع كتاباً أو ملخصاً ليظهر كصفحة قراءة كاملة على الشاشة الرئيسية مع أزرار تقليب وحفظ آخر صفحة وصلت إليها.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            AdatyPrimaryButton(
                                text = "رفع أول ملف PDF",
                                onClick = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                                icon = Icons.Filled.UploadFile,
                                enabled = !isImporting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pdf_empty_upload_button")
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "upload_cta") {
                        AdatySecondaryButton(
                            text = "إضافة ملف PDF جديد",
                            onClick = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                            icon = Icons.Filled.UploadFile,
                            enabled = !isImporting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pdf_add_button")
                        )
                    }

                    items(docs, key = { it.id }) { doc ->
                        val isOnWidget = doc.id == activeWidgetPdfId
                        val progress = if (doc.pageCount > 0) {
                            ((doc.currentPage + 1).toFloat() / doc.pageCount.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (isOnWidget) 1.5.dp else 1.dp,
                                color = if (isOnWidget) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { activeDocId = doc.id }
                                .testTag("pdf_doc_card_${doc.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isOnWidget) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.PictureAsPdf,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = doc.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "صفحة ${doc.currentPage + 1} من ${doc.pageCount} • علامة: ${doc.bookmarkPage + 1} • ${PdfStorageManager.formatFileSize(doc.fileSizeBytes)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (isOnWidget) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Widgets,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "معروض حالياً على ويدجت القراءة",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }

                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AdatyOutlinedButton(
                                        text = if (isOnWidget) "محدَّث بالويدجت" else "عرض على الويدجت",
                                        onClick = {
                                            PdfWidgetStateStore.setDefaultPdfId(context, doc.id)
                                            activeWidgetPdfId = doc.id
                                            WidgetUpdater.refreshPdfWidgets(context)
                                            onShowMessage("تم تعيين «${doc.title}» لويدجت القراءة")
                                        },
                                        icon = Icons.Filled.Widgets,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pdf_pin_widget_${doc.id}")
                                    )
                                    IconButton(
                                        onClick = {
                                            renamingDoc = doc
                                            renameText = doc.title
                                        },
                                        modifier = Modifier.testTag("pdf_rename_${doc.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "إعادة تسمية"
                                        )
                                    }
                                    IconButton(
                                        onClick = { deletingDoc = doc },
                                        modifier = Modifier.testTag("pdf_delete_${doc.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "حذف",
                                            tint = MaterialTheme.colorScheme.error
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

    val toRename = renamingDoc
    if (toRename != null) {
        AlertDialog(
            onDismissRequest = { renamingDoc = null },
            title = { Text("إعادة تسمية الملف") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("العنوان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                AdatyPrimaryButton(
                    text = "حفظ",
                    onClick = {
                        val trimmed = renameText.trim()
                        if (trimmed.isNotEmpty()) {
                            scope.launch(Dispatchers.IO) {
                                dao.rename(toRename.id, trimmed)
                                WidgetUpdater.refreshPdfWidgets(context)
                            }
                        }
                        renamingDoc = null
                    },
                    modifier = Modifier.testTag("pdf_rename_confirm")
                )
            },
            dismissButton = {
                TextButton(onClick = { renamingDoc = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    val toDelete = deletingDoc
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingDoc = null },
            title = { Text("حذف ملف الـ PDF؟") },
            text = { Text("سيتم حذف النسخة المحفوظة من «${toDelete.title}» داخل التطبيق نهائياً.") },
            confirmButton = {
                AdatyDangerButton(
                    text = "حذف",
                    onClick = {
                        scope.launch {
                            if (activeWidgetPdfId == toDelete.id) {
                                PdfWidgetStateStore.setDefaultPdfId(context, 0L)
                                activeWidgetPdfId = 0L
                            }
                            PdfStorageManager.deletePdf(toDelete, dao)
                            WidgetUpdater.refreshPdfWidgets(context)
                            onShowMessage("تم حذف «${toDelete.title}»")
                        }
                        deletingDoc = null
                    },
                    modifier = Modifier.testTag("pdf_delete_confirm")
                )
            },
            dismissButton = {
                TextButton(onClick = { deletingDoc = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun PdfReaderView(
    doc: PdfDocumentEntity,
    isWidgetActive: Boolean,
    onBack: () -> Unit,
    onPageChanged: (Int) -> Unit,
    onSetBookmark: (Int) -> Unit,
    onSetOnWidget: () -> Unit
) {
    BackHandler(onBack = onBack)
    val maxPage = (doc.pageCount - 1).coerceAtLeast(0)
    var currentPage by remember(doc.id) { mutableIntStateOf(doc.currentPage.coerceIn(0, maxPage)) }
    var renderedBitmap by remember(doc.id) { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember(doc.id) { mutableStateOf(true) }
    var renderFailed by remember(doc.id) { mutableStateOf(false) }

    var scale by remember(currentPage) { mutableFloatStateOf(1f) }
    var offset by remember(currentPage) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(doc.localPath, currentPage) {
        isRendering = true
        renderFailed = false
        val bmp = withContext(Dispatchers.IO) {
            PdfStorageManager.renderPageBitmap(
                localPath = doc.localPath,
                pageIndex = currentPage,
                maxWidthPx = PdfStorageManager.READER_MAX_WIDTH_PX,
                maxHeightPx = 2200
            )
        }
        renderedBitmap = bmp
        renderFailed = (bmp == null)
        isRendering = false
    }

    fun goTo(page: Int) {
        val clamped = page.coerceIn(0, maxPage)
        if (clamped != currentPage) {
            currentPage = clamped
            onPageChanged(clamped)
        }
    }

    val isBookmarked = currentPage == doc.bookmarkPage

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars))
        ) {
            // Reader top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("pdf_reader_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "رجوع"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "صفحة ${currentPage + 1} من ${doc.pageCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { onSetBookmark(currentPage) },
                    modifier = Modifier.testTag("pdf_reader_bookmark")
                ) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = "علامة وصلت إلى هنا",
                        tint = if (isBookmarked) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onSetOnWidget,
                    modifier = Modifier.testTag("pdf_reader_pin_widget")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Widgets,
                        contentDescription = "عرض على الويدجت",
                        tint = if (isWidgetActive) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Zoomable page viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .pointerInput(currentPage) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.1f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.0f
                                }
                            }
                        )
                    }
                    .pointerInput(currentPage) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 3.5f)
                            scale = newScale
                            if (newScale > 1.05f) {
                                offset = Offset(
                                    x = (offset.x + pan.x).coerceIn(-600f, 600f),
                                    y = (offset.y + pan.y).coerceIn(-900f, 900f)
                                )
                            } else {
                                offset = Offset.Zero
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val bmp = renderedBitmap
                when {
                    isRendering -> CircularProgressIndicator()
                    renderFailed || bmp == null -> {
                        Text(
                            text = "تعذّر عرض هذه الصفحة من ملف الـ PDF.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    else -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .padding(12.dp)
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y
                                )
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "صفحة ${currentPage + 1}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            // Bottom page controls
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (doc.bookmarkPage != currentPage && doc.bookmarkPage in 0..maxPage) {
                        TextButton(
                            onClick = { goTo(doc.bookmarkPage) },
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .testTag("pdf_jump_to_bookmark")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bookmark,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("العودة إلى العلامة (صفحة ${doc.bookmarkPage + 1})")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { goTo(currentPage - 1) },
                            enabled = currentPage > 0,
                            modifier = Modifier.testTag("pdf_reader_prev")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.NavigateNext,
                                contentDescription = "الصفحة السابقة"
                            )
                        }
                        if (maxPage > 0) {
                            Slider(
                                value = currentPage.toFloat(),
                                onValueChange = { currentPage = it.roundToInt().coerceIn(0, maxPage) },
                                onValueChangeFinished = { onPageChanged(currentPage) },
                                valueRange = 0f..maxPage.toFloat(),
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        IconButton(
                            onClick = { goTo(currentPage + 1) },
                            enabled = currentPage < maxPage,
                            modifier = Modifier.testTag("pdf_reader_next")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.NavigateBefore,
                                contentDescription = "الصفحة التالية"
                            )
                        }
                    }
                }
            }
        }
    }
}
