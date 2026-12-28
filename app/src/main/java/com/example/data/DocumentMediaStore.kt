package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Manages embedded media (images & audio recordings) created inside Google Docs–style documents.
 * All assets live under `filesDir/doc_media/` so they survive gallery deletions and pack cleanly
 * into document ZIP exports and full app backups.
 */
object DocumentMediaStore {

    private const val DIR_NAME = "doc_media"
    private const val MAX_IMAGE_DIM = 1600
    private const val JPEG_QUALITY = 85
    private const val PAGE_THEME_PREFS = "adaty_doc_page_themes"

    fun mediaDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { if (!exists()) mkdirs() }

    fun createCameraImageFile(context: Context): File =
        File(mediaDir(context), "doc_img_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")

    fun createAudioFile(context: Context): File =
        File(mediaDir(context), "doc_audio_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.m4a")

    /**
     * Copies and downscales a picked/captured image URI into `filesDir/doc_media/` as a crisp JPEG.
     */
    fun importImageFromUri(context: Context, uri: Uri): File? = runCatching {
        val rawBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, rawBounds) }
        val srcW = rawBounds.outWidth
        val srcH = rawBounds.outHeight
        if (srcW <= 0 || srcH <= 0) {
            // Fallback raw copy if decoder couldn't read bounds
            val dest = createCameraImageFile(context)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            } ?: return null
            return if (dest.exists() && dest.length() > 0L) dest else null
        }
        var sample = 1
        while (srcW / sample > MAX_IMAGE_DIM || srcH / sample > MAX_IMAGE_DIM) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null
        val dest = createCameraImageFile(context)
        FileOutputStream(dest).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        }
        bitmap.recycle()
        dest
    }.getOrNull()

    /**
     * Optimizes an in-place camera photo file so huge camera frames don't slow down editor/PDF export.
     */
    fun optimizeImageFile(file: File): File {
        if (!file.exists() || !file.isFile) return file
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= MAX_IMAGE_DIM && srcH <= MAX_IMAGE_DIM && file.length() < 900_000L) return file
            var sample = 1
            while (srcW / sample > MAX_IMAGE_DIM || srcH / sample > MAX_IMAGE_DIM) {
                sample *= 2
            }
            val decoded = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return file
            val tmp = File(file.parentFile, "${file.name}.tmp")
            FileOutputStream(tmp).use { out ->
                decoded.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            decoded.recycle()
            if (tmp.exists() && tmp.length() > 0L) {
                tmp.renameTo(file)
            }
        }
        return file
    }

    // Per-document paper theme stored cleanly in SharedPreferences (no DB schema migration required)
    const val THEME_WHITE = "WHITE"
    const val THEME_SEPIA = "SEPIA"
    const val THEME_DARK = "DARK"

    fun getPageTheme(context: Context, docId: Long): String {
        if (docId <= 0L) return THEME_WHITE
        val prefs = context.getSharedPreferences(PAGE_THEME_PREFS, Context.MODE_PRIVATE)
        return prefs.getString("doc_$docId", THEME_WHITE) ?: THEME_WHITE
    }

    fun setPageTheme(context: Context, docId: Long, theme: String) {
        if (docId <= 0L) return
        context.getSharedPreferences(PAGE_THEME_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("doc_$docId", theme)
            .apply()
    }

    // Customizable 3 quick-action buttons next to the floating toolbox button
    const val QA_AUDIO = "AUDIO"
    const val QA_CAMERA = "CAMERA"
    const val QA_GALLERY = "GALLERY"
    const val QA_BOLD = "BOLD"
    const val QA_ITALIC = "ITALIC"
    const val QA_UNDERLINE = "UNDERLINE"
    const val QA_HEADING = "HEADING"
    const val QA_CHECKLIST = "CHECKLIST"
    const val QA_BULLET = "BULLET"
    const val QA_NUMBERED = "NUMBERED"
    const val QA_QUOTE = "QUOTE"
    const val QA_DIVIDER = "DIVIDER"

    val ALL_QUICK_ACTIONS = listOf(
        QA_AUDIO, QA_CAMERA, QA_GALLERY,
        QA_BOLD, QA_ITALIC, QA_UNDERLINE,
        QA_HEADING, QA_CHECKLIST, QA_BULLET,
        QA_NUMBERED, QA_QUOTE, QA_DIVIDER
    )

    val DEFAULT_QUICK_ACTIONS = listOf(QA_AUDIO, QA_CAMERA, QA_GALLERY)
    private const val KEY_QUICK_ACTIONS = "doc_quick_actions_v1"

    fun getQuickActions(context: Context): List<String> {
        val raw = context.getSharedPreferences(PAGE_THEME_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_QUICK_ACTIONS, null)
            .orEmpty()
        val parsed = raw.split(",")
            .map { it.trim() }
            .filter { it in ALL_QUICK_ACTIONS }
        return if (parsed.size == 3) parsed else DEFAULT_QUICK_ACTIONS
    }

    fun setQuickActions(context: Context, actions: List<String>) {
        val safe = actions.filter { it in ALL_QUICK_ACTIONS }.take(3)
        if (safe.size != 3) return
        context.getSharedPreferences(PAGE_THEME_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_QUICK_ACTIONS, safe.joinToString(","))
            .apply()
    }
}

/**
 * Lightweight, safe wrapper around Android MediaRecorder for inline voice recording inside documents.
 */
class DocAudioRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    val isRecording: Boolean
        get() = recorder != null

    fun start(): File? {
        cancel()
        val dest = DocumentMediaStore.createAudioFile(context)
        return runCatching {
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
                setOutputFile(dest.absolutePath)
                prepare()
                start()
            }
            recorder = r
            outputFile = dest
            startedAtMs = System.currentTimeMillis()
            dest
        }.onFailure {
            runCatching { dest.delete() }
            release()
        }.getOrNull()
    }

    /** Stops recording and returns Pair(file, durationMs), or null on failure. */
    fun stop(): Pair<File, Long>? {
        val r = recorder ?: return null
        val f = outputFile ?: return null
        val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1000L)
        recorder = null
        outputFile = null
        val ok = runCatching { r.stop() }.isSuccess
        runCatching { r.reset() }
        runCatching { r.release() }
        return if (ok && f.exists() && f.length() > 0L) {
            f to elapsed
        } else {
            runCatching { f.delete() }
            null
        }
    }

    fun cancel() {
        val r = recorder
        val f = outputFile
        recorder = null
        outputFile = null
        if (r != null) {
            runCatching { r.stop() }
            runCatching { r.reset() }
            runCatching { r.release() }
        }
        if (f != null && f.exists()) {
            runCatching { f.delete() }
        }
    }

    fun release() = cancel()
}
