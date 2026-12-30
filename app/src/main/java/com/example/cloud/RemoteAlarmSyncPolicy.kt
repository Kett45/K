package com.example.cloud

import com.example.data.ClockAlertKind
import java.security.MessageDigest

/**
 * Snapshot of a shared cross-device alarm occurrence document in Firestore.
 */
data class SharedAlertSnapshot(
    val alertId: String,
    val deviceId: String,
    val alertKind: ClockAlertKind,
    val entitySyncId: String,
    val habitSyncId: String,
    val label: String,
    val emoji: String,
    val status: RemoteAlertStatus,
    val habitIdLocal: Long,
    val snoozeMinutes: Int,
    val snoozeUsedCount: Int,
    val isSnoozeAttempt: Boolean,
    val startedAtMs: Long,
    val actionAtMs: Long,
    val suppressedUntilMs: Long,
    val updatedByDeviceId: String
)

/**
 * Pure, unit-testable policy governing shared cross-device alarm IDs, 10-minute
 * post-action suppression, snooze-cycle differentiation, and echo prevention.
 */
object RemoteAlarmSyncPolicy {
    /** Suppression window after Dismiss / Done / original Snooze (10 minutes). */
    const val SUPPRESSION_WINDOW_MS: Long = 10L * 60_000L

    /** If another device started ringing within this window, join as listener without overwriting. */
    const val ACTIVE_RING_JOIN_WINDOW_MS: Long = 2L * 60_000L

    /** Clock skew tolerance between two user phones. */
    const val CLOCK_SKEW_TOLERANCE_MS: Long = 2L * 60_000L

    /** Stale cutoff for displaying the in-app remote ringing banner. */
    const val BANNER_STALE_CUTOFF_MS: Long = 6L * 60_000L

    /** Fail-open timeout for pre-ring Firestore check so offline alarms always ring. */
    const val PRE_RING_CHECK_TIMEOUT_MS: Long = 1_800L

    private val SAFE_ID_REGEX = Regex("[^a-zA-Z0-9_-]")

    fun buildSharedAlertId(
        kind: ClockAlertKind,
        entitySyncId: String?,
        fallbackLabel: String,
        fallbackMinuteOfDay: Int = -1
    ): String {
        val cleanSync = entitySyncId
            ?.trim()
            ?.replace(SAFE_ID_REGEX, "_")
            ?.take(88)
            .orEmpty()
        if (cleanSync.isNotBlank()) {
            return "occ_${kind.name.lowercase()}_$cleanSync".take(120)
        }
        val normalizedLabel = fallbackLabel.trim().lowercase().ifBlank { "default" }
        val hash = sha256Hex("${kind.name}|$normalizedLabel|$fallbackMinuteOfDay").take(16)
        return "occ_${kind.name.lowercase()}_fb_$hash"
    }

    fun computeSuppressedUntilMs(
        status: RemoteAlertStatus,
        actionAtMs: Long
    ): Long = when (status) {
        RemoteAlertStatus.RINGING -> 0L
        RemoteAlertStatus.DISMISSED,
        RemoteAlertStatus.DONE,
        RemoteAlertStatus.SNOOZED -> (actionAtMs + SUPPRESSION_WINDOW_MS).coerceAtLeast(0L)
    }

    /**
     * Checks BEFORE playing sound/vibration whether a recent decision from the other device
     * should suppress this incoming ring and mirror the exact same outcome locally.
     */
    fun shouldSuppressBeforeRing(
        snapshot: SharedAlertSnapshot?,
        isSnoozeAttempt: Boolean,
        currentSnoozeUsedCount: Int,
        nowMs: Long
    ): RemoteAlertStatus? {
        if (snapshot == null || snapshot.status == RemoteAlertStatus.RINGING) return null
        if (snapshot.suppressedUntilMs <= nowMs) return null
        return when (snapshot.status) {
            RemoteAlertStatus.DISMISSED,
            RemoteAlertStatus.DONE -> snapshot.status
            RemoteAlertStatus.SNOOZED -> {
                // Allow the actual scheduled snooze ring to fire once its turn arrives,
                // while still suppressing late original rings or superseded snooze attempts.
                if (isSnoozeAttempt && currentSnoozeUsedCount >= snapshot.snoozeUsedCount && snapshot.snoozeUsedCount > 0) {
                    null
                } else {
                    RemoteAlertStatus.SNOOZED
                }
            }
            RemoteAlertStatus.RINGING -> null
        }
    }

    /**
     * True when the other device already activated the current ringing cycle recently,
     * allowing this device to attach its single-document listener with zero extra writes.
     */
    fun shouldJoinExistingRingingCycle(
        snapshot: SharedAlertSnapshot?,
        nowMs: Long
    ): Boolean {
        if (snapshot == null || snapshot.status != RemoteAlertStatus.RINGING) return false
        val ageMs = nowMs - snapshot.startedAtMs
        return ageMs in -CLOCK_SKEW_TOLERANCE_MS..ACTIVE_RING_JOIN_WINDOW_MS
    }

    /**
     * Decides whether a real-time snapshot update from Firestore should stop this ringing
     * alarm and apply the remote device's action locally.
     */
    fun shouldApplyRemoteCommand(
        snapshot: SharedAlertSnapshot?,
        myDeviceId: String,
        localRingStartedAtMs: Long,
        isSnoozeAttempt: Boolean,
        currentSnoozeUsedCount: Int,
        nowMs: Long
    ): RemoteAlertStatus? {
        if (snapshot == null || snapshot.status == RemoteAlertStatus.RINGING) return null
        if (snapshot.updatedByDeviceId.isBlank() || snapshot.updatedByDeviceId == myDeviceId) return null

        val isFreshForThisCycle = snapshot.actionAtMs >= (localRingStartedAtMs - CLOCK_SKEW_TOLERANCE_MS) ||
            snapshot.suppressedUntilMs > nowMs
        if (!isFreshForThisCycle) return null

        if (snapshot.status == RemoteAlertStatus.SNOOZED &&
            isSnoozeAttempt &&
            currentSnoozeUsedCount >= snapshot.snoozeUsedCount &&
            snapshot.snoozeUsedCount > 0
        ) {
            return null
        }
        return snapshot.status
    }

    /** Anti-echo guard: never publish a command back to Firestore when applying a remote command. */
    fun shouldPublishDecision(isFromRemote: Boolean, isTest: Boolean): Boolean =
        !isFromRemote && !isTest

    fun isBannerAlertFresh(startedAtMs: Long, nowMs: Long): Boolean =
        (nowMs - startedAtMs) in -CLOCK_SKEW_TOLERANCE_MS..BANNER_STALE_CUTOFF_MS

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val chars = CharArray(digest.size * 2)
        val hex = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            chars[i * 2] = hex[v ushr 4]
            chars[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(chars)
    }
}
