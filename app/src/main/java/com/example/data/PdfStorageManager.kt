package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

sealed interface PdfImportResult {
    data class Success(val entity: PdfDocumentEntity) : PdfImportResult
    data class Error(val messageAr: String, val messageDe: String) : PdfImportResult
}

object PdfStorageManager {
    private const val TAG = "PdfStorageManager"
    private const val PDF_DIR_NAME = "pdfs"

    // Safe cap for RemoteViews Bitmap memory limits on One UI / Android (~3-4 MB max per bitmap)
    const val WIDGET_MAX_WIDTH_PX = 900
    const val WIDGET_MAX_HEIGHT_PX = 1280
    const val READER_MAX_WIDTH_PX = 1440

    private val renderLock = Any()

    fun pdfDirectory(context: Context): File {
        return File(context.filesDir, PDF_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    suspend fun importPdfFromUri(
        context: Context,
        sourceUri: Uri,
        dao: PdfDocumentDao
    ): PdfImportResult = withContext(Dispatchers.IO) {
        val rawName = queryDisplayName(context, sourceUri)
            ?.substringBeforeLast('.')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "مستند PDF"
        val destFile = File(pdfDirectory(context), "pdf_${UUID.randomUUID()}.pdf")
        try {
            val input = context.contentResolver.openInputStream(sourceUri)
                ?: return@withContext PdfImportResult.Error(
                    messageAr = "تعذّر فتح ملف الـ PDF المختار.",
                    messageDe = "Ausgewählte PDF-Datei konnte nicht geöffnet werden."
                )
            var bytesCopied = 0L
            input.use { inStream ->
                FileOutputStream(destFile).use { outStream ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = inStream.read(buffer)
                        if (read <= 0) break
                        outStream.write(buffer, 0, read)
                        bytesCopied += read
                    }
                    outStream.flush()
                }
            }

            if (bytesCopied <= 0L || !destFile.exists()) {
                destFile.delete()
                return@withContext PdfImportResult.Error(
                    messageAr = "الملف المختار فارغ.",
                    messageDe = "Die ausgewählte Datei ist leer."
                )
            }

            val pageCount = readPageCount(destFile)
            if (pageCount <= 0) {
                destFile.delete()
                return@withContext PdfImportResult.Error(
                    messageAr = "تعذّر قراءة ملف الـ PDF. تأكد أنه غير تالف أو محمي بكلمة مرور.",
                    messageDe = "PDF konnte nicht gelesen werden (beschädigt oder passwortgeschützt)."
                )
            }

            val now = System.currentTimeMillis()
            val draft = PdfDocumentEntity(
                title = rawName,
                localPath = destFile.absolutePath,
                pageCount = pageCount,
                currentPage = 0,
                bookmarkPage = 0,
                fileSizeBytes = bytesCopied,
                addedAt = now,
                lastOpenedAt = now
            )
            val newId = dao.insert(draft)
            PdfImportResult.Success(draft.copy(id = newId))
        } catch (e: SecurityException) {
            destFile.delete()
            Log.e(TAG, "Security error importing PDF", e)
            PdfImportResult.Error(
                messageAr = "تعذّر قراءة الملف بسبب قيود الأذونات.",
                messageDe = "Zugriff auf die PDF-Datei wurde verweigert."
            )
        } catch (e: Throwable) {
            destFile.delete()
            Log.e(TAG, "Error importing PDF", e)
            PdfImportResult.Error(
                messageAr = "حدث خطأ أثناء استيراد ملف الـ PDF. قد يكون الملف محمياً بكلمة مرور أو غير مدعوم.",
                messageDe = "Fehler beim Importieren der PDF-Datei."
            )
        }
    }

    fun readPageCount(file: File): Int {
        if (!file.exists() || !file.canRead()) return 0
        return synchronized(renderLock) {
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        renderer.pageCount
                    }
                }
            }.getOrDefault(0)
        }
    }

    /**
     * Renders a single PDF page onto a white opaque bitmap sized safely within maxWidthPx / maxHeightPx.
     * Uses ARGB_8888 for PdfRenderer compatibility (required by Android PdfRenderer API).
     */
    fun renderPageBitmap(
        localPath: String,
        pageIndex: Int,
        maxWidthPx: Int = WIDGET_MAX_WIDTH_PX,
        maxHeightPx: Int = WIDGET_MAX_HEIGHT_PX
    ): Bitmap? {
        val file = File(localPath)
        if (!file.exists() || !file.canRead()) return null
        return synchronized(renderLock) {
            try {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val count = renderer.pageCount
                        if (count <= 0) return@synchronized null
                        val safeIdx = pageIndex.coerceIn(0, count - 1)
                        renderer.openPage(safeIdx).use { page ->
                            val srcW = max(1, page.width)
                            val srcH = max(1, page.height)
                            val scaleW = maxWidthPx.toFloat() / srcW.toFloat()
                            val scaleH = maxHeightPx.toFloat() / srcH.toFloat()
                            val scale = min(scaleW, scaleH).coerceIn(0.2f, 3.0f)
                            val outW = max(1, (srcW * scale).roundToInt()).coerceAtMost(maxWidthPx)
                            val outH = max(1, (srcH * scale).roundToInt()).coerceAtMost(maxHeightPx)
                            val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                            Canvas(bitmap).drawColor(Color.WHITE)
                            page.render(
                                bitmap,
                                null,
                                null,
                                PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                            )
                            bitmap
                        }
                    }
                }
            } catch (e: Throwable) {
                Log.e(TAG, "Failed rendering PDF page $pageIndex from $localPath", e)
                null
            }
        }
    }

    /**
     * Converts an ARGB_8888 rendered page to RGB_565 (half memory!) for RemoteViews IPC safety.
     */
    fun renderWidgetPageBitmap(
        localPath: String,
        pageIndex: Int,
        maxWidthPx: Int = WIDGET_MAX_WIDTH_PX,
        maxHeightPx: Int = WIDGET_MAX_HEIGHT_PX
    ): Bitmap? {
        val rendered = renderPageBitmap(localPath, pageIndex, maxWidthPx, maxHeightPx) ?: return null
        return try {
            val compact = rendered.copy(Bitmap.Config.RGB_565, false)
            if (compact != null) {
                rendered.recycle()
                compact
            } else {
                rendered
            }
        } catch (e: Throwable) {
            rendered
        }
    }

    suspend fun deletePdf(doc: PdfDocumentEntity, dao: PdfDocumentDao) = withContext(Dispatchers.IO) {
        dao.delete(doc)
        runCatching {
            val file = File(doc.localPath)
            if (file.exists()) file.delete()
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format("%.0f KB", kb)
        val mb = kb / 1024.0
        return String.format("%.1f MB", mb)
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }
}
