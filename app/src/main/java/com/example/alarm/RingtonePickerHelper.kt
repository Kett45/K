package com.example.alarm

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build

object RingtonePickerHelper {

    fun buildRingtonePickerIntent(
        currentUriString: String?,
        title: String
    ): Intent {
        val existingUri = currentUriString
            ?.takeIf { it.isNotBlank() && it.startsWith("content://") }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

        return Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(
                RingtoneManager.EXTRA_RINGTONE_TYPE,
                RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_RINGTONE
            )
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, title)
            putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, defaultUri)
            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri ?: defaultUri)
        }
    }

    fun extractPickedRingtoneUri(data: Intent?): Uri? {
        if (data == null) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }
    }

    fun resolveRingtoneTitle(
        context: Context,
        uriString: String?,
        fallbackTitle: String
    ): String {
        val uri = uriString
            ?.takeIf { it.isNotBlank() && it.startsWith("content://") }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: return fallbackTitle
        return runCatching {
            RingtoneManager.getRingtone(context, uri)?.getTitle(context)?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: fallbackTitle
    }
}

class RingtonePreviewPlayer(context: Context) {
    private val appContext = context.applicationContext
    private var activeRingtone: Ringtone? = null

    fun isPlaying(): Boolean = runCatching { activeRingtone?.isPlaying == true }.getOrDefault(false)

    fun start(uriString: String?): Boolean {
        stop()
        val uri = uriString
            ?.takeIf { it.isNotBlank() && it.startsWith("content://") }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: return false

        return runCatching {
            val ringtone = RingtoneManager.getRingtone(appContext, uri) ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                ringtone.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.isLooping = false
            }
            activeRingtone = ringtone
            ringtone.play()
            true
        }.getOrDefault(false)
    }

    fun stop() {
        runCatching { activeRingtone?.stop() }
        activeRingtone = null
    }
}
