package com.example.cloud

/**
 * Pure, unit-testable policy for incremental delta cloud sync watermarks,
 * clock-skew overlap, and automatic startup sync cooldowns.
 */
object CloudSyncPolicy {
    /** Overlap subtracted from the last pull watermark to absorb cross-device clock skew. */
    const val PULL_SKEW_OVERLAP_MS: Long = 60_000L

    /** Minimum gap between automatic background/startup syncs to protect Firestore read quotas. */
    const val AUTO_SYNC_COOLDOWN_MS: Long = 5L * 60_000L

    /** Returns the lower bound passed to Firestore `whereGreaterThan("updatedAtMs", ...)` or null for full initial pull. */
    fun computeIncrementalQueryAfterMs(lastPullWatermarkMs: Long): Long? {
        if (lastPullWatermarkMs <= 0L) return null
        return (lastPullWatermarkMs - PULL_SKEW_OVERLAP_MS).coerceAtLeast(0L)
    }

    /** Advances the pull watermark monotonically using the newest remote timestamp seen. */
    fun nextPullWatermarkMs(previousWatermarkMs: Long, maxSeenRemoteUpdatedAtMs: Long): Long =
        maxOf(previousWatermarkMs, maxSeenRemoteUpdatedAtMs).coerceAtLeast(0L)

    /** True if an automatic sync should execute now; manual sync always bypasses this cooldown. */
    fun shouldRunAutoSync(lastSyncedAtMs: Long, nowMs: Long): Boolean {
        if (lastSyncedAtMs <= 0L) return true
        val elapsed = nowMs - lastSyncedAtMs
        return elapsed < 0L || elapsed >= AUTO_SYNC_COOLDOWN_MS
    }

    /** True when a structured local record must be pushed to Firestore (hash mismatch or never synced). */
    fun shouldPushStructuredRecord(
        lastSyncedStatus: String,
        lastSyncedHash: String?,
        currentPayloadHash: String,
        deleted: Boolean,
        isForceFullResync: Boolean
    ): Boolean {
        if (deleted) {
            return lastSyncedStatus != "SYNCED" || isForceFullResync
        }
        if (isForceFullResync) return true
        return lastSyncedStatus != "SYNCED" || lastSyncedHash != currentPayloadHash
    }
}
