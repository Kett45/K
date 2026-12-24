package com.example.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File
import java.util.Locale

/**
 * Zero-permission MediaStore exporter (API 29+) that saves newly captured photos
 * to Pictures/Adaty and newly recorded voice notes to Recordings/Adaty (API 31+)
 * or Music/Adaty (API 29-30) without requesting broad storage permissions.
 */
object DeviceMediaExporter {

    private const val ALBUM_FOLDER = "Adaty"
    private const val PHOTOS_RELATIVE_DIR = "Pictures/$ALBUM_FOLDER"

    /**
     * Resolves the scoped audio collection relative path supported by the given Android API level.
     * `Recordings/` is only guaranteed on Android 12 (API 31+); API 29-30 uses `Music/`.
     */
    fun resolveAudioRelativeDir(sdkInt: Int): String {
        return if (sdkInt >= Build.VERSION_CODES.S) {
            "Recordings/$ALBUM_FOLDER"
        } else {
            "Music/$ALBUM_FOLDER"
        }
    }

    /**
     * Sanitizes a display filename for MediaStore while keeping Arabic/Unicode letters,
     * digits, spaces, underscores, and hyphens, stripping unsafe path characters.
     */
    fun sanitizeFileName(raw: String?, fallbackPrefix: String, extension: String): String {
        val cleanExt = extension.trim().trimStart('.').lowercase(Locale.US).ifEmpty { "bin" }
        val base = raw
            ?.trim()
            ?.replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), "_")
            ?.replace(Regex("""\s+"""), " ")
            ?.trim(' ', '.', '_')
            .orEmpty()
            .let { candidate ->
                if (candidate.lowercase(Locale.US).endsWith(".$cleanExt")) {
                    candidate.dropLast(cleanExt.length + 1).trim(' ', '.', '_')
                } else {
                    candidate
                }
            }
            .take(64)
            .trim(' ', '.', '_')
        val safeBase = base.ifEmpty { fallbackPrefix.trim().ifEmpty { "adaty_media" } }
        return "$safeBase.$cleanExt"
    }

    fun exportPhotoToGallery(
        context: Context,
        sourceFile: File,
        displayName: String? = null
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        if (!sourceFile.exists() || !sourceFile.isFile || sourceFile.length() <= 0L) return null

        val fileName = sanitizeFileName(
            raw = displayName ?: sourceFile.nameWithoutExtension,
            fallbackPrefix = "adaty_photo_${System.currentTimeMillis()}",
            extension = "jpg"
        )
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, PHOTOS_RELATIVE_DIR)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        return writeToMediaStore(
            context = context,
            collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values = values,
            sourceFile = sourceFile,
            pendingKey = MediaStore.Images.Media.IS_PENDING
        )
    }

    fun exportAudioToDevice(
        context: Context,
        sourceFile: File,
        displayName: String? = null
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        if (!sourceFile.exists() || !sourceFile.isFile || sourceFile.length() <= 0L) return null

        val fileName = sanitizeFileName(
            raw = displayName ?: sourceFile.nameWithoutExtension,
            fallbackPrefix = "adaty_voice_${System.currentTimeMillis()}",
            extension = "m4a"
        )
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
            put(MediaStore.Audio.Media.RELATIVE_PATH, resolveAudioRelativeDir(Build.VERSION.SDK_INT))
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        return writeToMediaStore(
            context = context,
            collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            values = values,
            sourceFile = sourceFile,
            pendingKey = MediaStore.Audio.Media.IS_PENDING
        )
    }

    private fun writeToMediaStore(
        context: Context,
        collection: Uri,
        values: ContentValues,
        sourceFile: File,
        pendingKey: String
    ): Uri? {
        val resolver = context.contentResolver
        val insertedUri = runCatching { resolver.insert(collection, values) }.getOrNull()
            ?: return null

        val copied = runCatching {
            val out = resolver.openOutputStream(insertedUri) ?: error("Null OutputStream")
            out.use { output ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(output)
                }
            }
            val completeValues = ContentValues().apply {
                put(pendingKey, 0)
            }
            resolver.update(insertedUri, completeValues, null, null)
            true
        }.getOrDefault(false)

        if (!copied) {
            runCatching { resolver.delete(insertedUri, null, null) }
            return null
        }
        return insertedUri
    }
}
