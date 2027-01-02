package com.example.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.webkit.URLUtil

enum class FollowUpType {
    NONE,
    URL,
    LOCAL_VIDEO,
    LOCAL_AUDIO;

    companion object {
        fun fromName(raw: String?): FollowUpType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

data class FollowUpSpec(
    val type: FollowUpType = FollowUpType.NONE,
    val uri: String? = null,
    val label: String? = null
) {
    val isActive: Boolean
        get() = type != FollowUpType.NONE && !uri.isNullOrBlank()

    fun displayTitle(isArabic: Boolean): String {
        val cleanLabel = label?.trim().orEmpty()
        if (cleanLabel.isNotEmpty()) return cleanLabel
        return when (type) {
            FollowUpType.URL -> uri?.trim().orEmpty().removePrefix("https://").removePrefix("http://").take(40)
            FollowUpType.LOCAL_VIDEO -> if (isArabic) "فيديو مرفق" else "Angehängtes Video"
            FollowUpType.LOCAL_AUDIO -> if (isArabic) "ملف صوتي مرفق" else "Angehängtes Audio"
            FollowUpType.NONE -> ""
        }
    }
}

sealed interface FollowUpLaunchResult {
    data object Launched : FollowUpLaunchResult
    data object Empty : FollowUpLaunchResult
    data class Failed(val messageAr: String, val messageDe: String) : FollowUpLaunchResult
}

object FollowUpHelper {
    private const val TAG = "FollowUpHelper"

    /**
     * Normalizes a user-typed web link (adds https:// if missing) and rejects unsafe schemes.
     * Returns null when invalid or unsupported.
     */
    private val SCHEME_PREFIX_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")

    fun normalizeWebUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
        val candidate = if (SCHEME_PREFIX_REGEX.containsMatchIn(trimmed)) {
            val lower = trimmed.lowercase()
            if (!lower.startsWith("https://") && !lower.startsWith("http://")) return null
            trimmed
        } else {
            "https://$trimmed"
        }
        val parsed = runCatching { Uri.parse(candidate) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase() ?: return null
        if (scheme != "https" && scheme != "http") return null
        val host = parsed.host?.lowercase()?.trim().orEmpty()
        if (host.isEmpty() || (!host.contains('.') && host != "localhost")) return null
        return candidate
    }

    /**
     * Launches the attached follow-up destination (URL, local video, or local audio).
     * Intended to run from a foreground Activity (e.g. AlarmActivity right on Dismiss)
     * so Android 14+ allows seamless hand-off without background-launch blocking.
     */
    fun buildLaunchIntent(spec: FollowUpSpec): Intent? {
        if (!spec.isActive) return null
        val rawUri = spec.uri?.trim().orEmpty()
        if (rawUri.isEmpty()) return null
        return when (spec.type) {
            FollowUpType.NONE -> null
            FollowUpType.URL -> {
                val normalized = normalizeWebUrl(rawUri) ?: return null
                Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            FollowUpType.LOCAL_VIDEO -> {
                val uri = Uri.parse(rawUri)
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "video/*")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            FollowUpType.LOCAL_AUDIO -> {
                val uri = Uri.parse(rawUri)
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "audio/*")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }
    }

    fun launch(context: Context, spec: FollowUpSpec): FollowUpLaunchResult {
        if (!spec.isActive) return FollowUpLaunchResult.Empty
        val intent = buildLaunchIntent(spec)
            ?: return FollowUpLaunchResult.Failed(
                messageAr = "الرابط أو الملف المرفق غير صالح.",
                messageDe = "Der angehängte Link oder die Datei ist ungültig."
            )
        return try {
            context.startActivity(intent)
            FollowUpLaunchResult.Launched
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No app available to open follow-up ${spec.type}", e)
            FollowUpLaunchResult.Failed(
                messageAr = "لا يوجد تطبيق متاح لفتح هذا النوع من المحتوى.",
                messageDe = "Keine passende App zum Öffnen dieses Inhalts gefunden."
            )
        } catch (e: SecurityException) {
            Log.w(TAG, "Permission lost for follow-up ${spec.type}", e)
            FollowUpLaunchResult.Failed(
                messageAr = "فُقدت صلاحية الوصول إلى الملف. يرجى إعادة اختياره من إعدادات المنبه.",
                messageDe = "Dateizugriff verloren. Bitte in den Wecker-Einstellungen neu auswählen."
            )
        } catch (e: Throwable) {
            Log.e(TAG, "Failed launching follow-up ${spec.type}", e)
            FollowUpLaunchResult.Failed(
                messageAr = "تعذّر فتح المحتوى المرفق.",
                messageDe = "Der angehängte Inhalt konnte nicht geöffnet werden."
            )
        }
    }

    fun takePersistableReadPermission(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }
}
