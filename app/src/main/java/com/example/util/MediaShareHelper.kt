package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.localization.AppStrings
import java.io.File

/**
 * Shared utility for zero-permission FileProvider sharing of single or multiple
 * voice recordings and photos to external apps.
 */
object MediaShareHelper {

    val PLAYBACK_SPEEDS = listOf(1.0f, 1.5f, 2.0f)

    fun nextSpeed(current: Float): Float {
        val idx = PLAYBACK_SPEEDS.indexOfFirst { kotlin.math.abs(it - current) < 0.05f }
        return if (idx < 0) 1.5f else PLAYBACK_SPEEDS[(idx + 1) % PLAYBACK_SPEEDS.size]
    }

    fun formatSpeedLabel(speed: Float): String = when {
        kotlin.math.abs(speed - 1.5f) < 0.05f -> "1.5x"
        kotlin.math.abs(speed - 2.0f) < 0.05f -> "2x"
        else -> "1x"
    }

    /**
     * Applies playback speed while preserving pitch (API 23+; app minSdk is 24).
     */
    fun applyPlaybackSpeed(player: MediaPlayer?, speed: Float) {
        if (player == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val safeSpeed = speed.coerceIn(0.5f, 2.5f)
                val params = try {
                    player.playbackParams
                } catch (_: Exception) {
                    PlaybackParams()
                }
                params.setSpeed(safeSpeed)
                params.setPitch(1.0f)
                player.playbackParams = params
            }
        }
    }

    private fun toContentUri(context: Context, path: String): Uri? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null
        return runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        }.getOrNull()
    }

    fun shareSingleFile(
        context: Context,
        filePath: String,
        mimeType: String,
        title: String,
        strings: AppStrings
    ): Boolean {
        val uri = toContentUri(context, filePath)
        if (uri == null) {
            Toast.makeText(context, strings.shareNoValidFiles, Toast.LENGTH_SHORT).show()
            return false
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            if (title.isNotBlank()) {
                putExtra(Intent.EXTRA_TITLE, title)
            }
            clipData = ClipData.newRawUri(title.ifBlank { strings.share }, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            context.startActivity(Intent.createChooser(intent, strings.share))
            true
        }.getOrDefault(false)
    }

    fun shareMultipleFiles(
        context: Context,
        filePaths: List<String>,
        mimeType: String,
        strings: AppStrings
    ): Boolean {
        if (filePaths.isEmpty()) {
            Toast.makeText(context, strings.shareNoValidFiles, Toast.LENGTH_SHORT).show()
            return false
        }
        val uris = ArrayList<Uri>()
        var missingCount = 0
        filePaths.forEach { path ->
            val uri = toContentUri(context, path)
            if (uri != null) {
                uris.add(uri)
            } else {
                missingCount++
            }
        }
        if (uris.isEmpty()) {
            Toast.makeText(context, strings.shareNoValidFiles, Toast.LENGTH_SHORT).show()
            return false
        }
        if (missingCount > 0) {
            Toast.makeText(
                context,
                strings.shareSkippedMissingFormat.format(missingCount),
                Toast.LENGTH_SHORT
            ).show()
        }

        if (uris.size == 1) {
            val single = uris.first()
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, single)
                clipData = ClipData.newRawUri(strings.share, single)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            return runCatching {
                context.startActivity(Intent.createChooser(intent, strings.share))
                true
            }.getOrDefault(false)
        }

        val clip = ClipData.newRawUri(strings.share, uris.first()).apply {
            for (i in 1 until uris.size) {
                addItem(ClipData.Item(uris[i]))
            }
        }
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = mimeType
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            context.startActivity(Intent.createChooser(intent, strings.shareSelected))
            true
        }.getOrDefault(false)
    }

    /**
     * Resolves the appropriate Android share Intent MIME type for photos, voice notes, or both.
     */
    fun resolveCombinedMimeType(photoCount: Int, voiceCount: Int): String {
        val hasPhotos = photoCount > 0
        val hasVoices = voiceCount > 0
        return when {
            hasPhotos && hasVoices -> "*/*"
            hasPhotos -> "image/*"
            hasVoices -> "audio/*"
            else -> "*/*"
        }
    }

    /**
     * Shares any combination of photos and voice recordings via a single Android Sharesheet intent.
     */
    fun shareMixedMedia(
        context: Context,
        photoPaths: List<String>,
        voicePaths: List<String>,
        strings: AppStrings
    ): Boolean {
        val combined = photoPaths + voicePaths
        val mimeType = resolveCombinedMimeType(photoPaths.size, voicePaths.size)
        return shareMultipleFiles(
            context = context,
            filePaths = combined,
            mimeType = mimeType,
            strings = strings
        )
    }
}
