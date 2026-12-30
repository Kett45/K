package com.example

import com.example.cloud.CloudSyncPolicy
import com.example.cloud.RemoteAlarmSyncPolicy
import com.example.cloud.RemoteAlertStatus
import com.example.cloud.SharedAlertSnapshot
import com.example.data.ClockAlertKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteAlarmSyncPolicyTest {

    private fun baseSnapshot(
        status: RemoteAlertStatus = RemoteAlertStatus.RINGING,
        deviceId: String = "dev_a",
        updatedBy: String = "dev_a",
        startedAtMs: Long = 1_000_000L,
        actionAtMs: Long = 0L,
        suppressedUntilMs: Long = 0L,
        snoozeMinutes: Int = 5,
        snoozeUsedCount: Int = 0,
        isSnoozeAttempt: Boolean = false
    ) = SharedAlertSnapshot(
        alertId = "occ_clock_alarm_alarm_shared_1",
        deviceId = deviceId,
        alertKind = ClockAlertKind.CLOCK_ALARM,
        entitySyncId = "alarm_shared_1",
        habitSyncId = "habit_shared_1",
        label = "Morning Wake",
        emoji = "⏰",
        status = status,
        habitIdLocal = 42L,
        snoozeMinutes = snoozeMinutes,
        snoozeUsedCount = snoozeUsedCount,
        isSnoozeAttempt = isSnoozeAttempt,
        startedAtMs = startedAtMs,
        actionAtMs = actionAtMs,
        suppressedUntilMs = suppressedUntilMs,
        updatedByDeviceId = updatedBy
    )

    @Test
    fun buildSharedAlertId_usesSharedSyncIdAndMatchesSafeRuleRegex() {
        val idA = RemoteAlarmSyncPolicy.buildSharedAlertId(
            kind = ClockAlertKind.CLOCK_ALARM,
            entitySyncId = "clock_alarm_9f8e7d6c",
            fallbackLabel = "Wake",
            fallbackMinuteOfDay = 420
        )
        val idB = RemoteAlarmSyncPolicy.buildSharedAlertId(
            kind = ClockAlertKind.CLOCK_ALARM,
            entitySyncId = "clock_alarm_9f8e7d6c",
            fallbackLabel = "Wake Renamed",
            fallbackMinuteOfDay = 420
        )
        assertEquals(idA, idB)
        assertTrue(idA.matches(Regex("^[a-zA-Z0-9_-]{1,128}$")))

        val fallback = RemoteAlarmSyncPolicy.buildSharedAlertId(
            kind = ClockAlertKind.HABIT_REMINDER,
            entitySyncId = null,
            fallbackLabel = "  Drink Water ",
            fallbackMinuteOfDay = 600
        )
        val fallbackSame = RemoteAlarmSyncPolicy.buildSharedAlertId(
            kind = ClockAlertKind.HABIT_REMINDER,
            entitySyncId = "",
            fallbackLabel = "drink water",
            fallbackMinuteOfDay = 600
        )
        assertEquals(fallback, fallbackSame)
        assertNotEquals(idA, fallback)
        assertTrue(fallback.matches(Regex("^[a-zA-Z0-9_-]{1,128}$")))
    }

    @Test
    fun suppressionWindow_blocksDismissedAndDoneForTenMinutesThenReleases() {
        val actionAt = 10_000_000L
        val suppressedUntil = RemoteAlarmSyncPolicy.computeSuppressedUntilMs(
            status = RemoteAlertStatus.DISMISSED,
            actionAtMs = actionAt
        )
        assertEquals(actionAt + 10L * 60_000L, suppressedUntil)

        val dismissedSnap = baseSnapshot(
            status = RemoteAlertStatus.DISMISSED,
            updatedBy = "dev_a",
            actionAtMs = actionAt,
            suppressedUntilMs = suppressedUntil
        )

        // 30 seconds later: suppressed
        assertEquals(
            RemoteAlertStatus.DISMISSED,
            RemoteAlarmSyncPolicy.shouldSuppressBeforeRing(
                snapshot = dismissedSnap,
                isSnoozeAttempt = false,
                currentSnoozeUsedCount = 0,
                nowMs = actionAt + 30_000L
            )
        )
        // 9 min 59 sec later: still suppressed (even for snooze attempt)
        assertEquals(
            RemoteAlertStatus.DISMISSED,
            RemoteAlarmSyncPolicy.shouldSuppressBeforeRing(
                snapshot = dismissedSnap,
                isSnoozeAttempt = true,
                currentSnoozeUsedCount = 1,
                nowMs = suppressedUntil - 1_000L
            )
        )
        // At/after 10 minutes: allowed to ring again
        assertNull(
            RemoteAlarmSyncPolicy.shouldSuppressBeforeRing(
                snapshot = dismissedSnap,
                isSnoozeAttempt = false,
                currentSnoozeUsedCount = 0,
                nowMs = suppressedUntil
            )
        )

        val doneSnap = dismissedSnap.copy(status = RemoteAlertStatus.DONE)
        assertEquals(
            RemoteAlertStatus.DONE,
            RemoteAlarmSyncPolicy.shouldSuppressBeforeRing(
                snapshot = doneSnap,
                isSnoozeAttempt = false,
                currentSnoozeUsedCount = 0,
                nowMs = actionAt + 5 * 60_000L
            )
        )
    }

    @Test
    fun snoozeSuppression_blocksLateOriginalRingButAllowsScheduledSnoozeRing() {
        val actionAt = 10_000_000L
        val snoozeSnap = baseSnapshot(
            status = RemoteAlertStatus.SNOOZED,
            updatedBy = "dev_a",
            actionAtMs = actionAt,
            suppressedUntilMs = RemoteAlarmSyncPolicy.computeSuppressedUntilMs(RemoteAlertStatus.SNOOZED, actionAt),
            snoozeMinutes = 5,
            snoozeUsedCount = 1
        )

        // Phone B wakes up late with the original alarm -> suppressed and mirrored as SNOOZED
        assertEquals(
            RemoteAlertStatus.SNOOZED,
            RemoteAlarmSyncPolicy.shouldSuppressBeforeRing(
                snapshot = snoozeSnap,
                isSnoozeAttempt = false,
                currentSnoozeUsedCount = 0,
                nowMs = actionAt + 10_000L
            )
        )

        // 5 minutes later, the scheduled snooze ring arrives (isSnoozeAttempt = true, usedCount = 1) -> allowed!
        assertNull(
            RemoteAlarmSyncPolicy.shouldSuppressBeforeRing(
                snapshot = snoozeSnap,
                isSnoozeAttempt = true,
                currentSnoozeUsedCount = 1,
                nowMs = actionAt + 5 * 60_000L
            )
        )
    }

    @Test
    fun joinExistingRingingCycle_skipsDuplicateWriteWithinTwoMinutes() {
        val ringingSnap = baseSnapshot(status = RemoteAlertStatus.RINGING, startedAtMs = 5_000_000L)
        assertTrue(RemoteAlarmSyncPolicy.shouldJoinExistingRingingCycle(ringingSnap, 5_000_000L + 5_000L))
        assertTrue(RemoteAlarmSyncPolicy.shouldJoinExistingRingingCycle(ringingSnap, 5_000_000L + 90_000L))
        // Yesterday's stale RINGING doc should NOT be joined — re-arm it instead
        assertFalse(RemoteAlarmSyncPolicy.shouldJoinExistingRingingCycle(ringingSnap, 5_000_000L + 5 * 60_000L))
        assertFalse(RemoteAlarmSyncPolicy.shouldJoinExistingRingingCycle(null, 5_000_000L))
    }

    @Test
    fun shouldApplyRemoteCommand_ignoresSelfAndStaleCommands() {
        val snapFromOther = baseSnapshot(
            status = RemoteAlertStatus.DISMISSED,
            updatedBy = "dev_a",
            startedAtMs = 10_000_000L,
            actionAtMs = 10_005_000L,
            suppressedUntilMs = 10_605_000L
        )
        assertEquals(
            RemoteAlertStatus.DISMISSED,
            RemoteAlarmSyncPolicy.shouldApplyRemoteCommand(
                snapshot = snapFromOther,
                myDeviceId = "dev_b",
                localRingStartedAtMs = 10_002_000L,
                isSnoozeAttempt = false,
                currentSnoozeUsedCount = 0,
                nowMs = 10_006_000L
            )
        )
        // Same device should ignore its own update
        assertNull(
            RemoteAlarmSyncPolicy.shouldApplyRemoteCommand(
                snapshot = snapFromOther,
                myDeviceId = "dev_a",
                localRingStartedAtMs = 10_002_000L,
                isSnoozeAttempt = false,
                currentSnoozeUsedCount = 0,
                nowMs = 10_006_000L
            )
        )
        // Old expired dismissal should NOT stop today's fresh ring
        val expiredSnap = baseSnapshot(
            status = RemoteAlertStatus.DISMISSED,
            updatedBy = "dev_a",
            startedAtMs = 1_000_000L,
            actionAtMs = 1_005_000L,
            suppressedUntilMs = 1_605_000L
        )
        assertNull(
            RemoteAlarmSyncPolicy.shouldApplyRemoteCommand(
                snapshot = expiredSnap,
                myDeviceId = "dev_b",
                localRingStartedAtMs = 86_400_000L,
                isSnoozeAttempt = false,
                currentSnoozeUsedCount = 0,
                nowMs = 86_405_000L
            )
        )
    }

    @Test
    fun shouldPublishDecision_preventsEchoAndTestWrites() {
        assertTrue(RemoteAlarmSyncPolicy.shouldPublishDecision(isFromRemote = false, isTest = false))
        assertFalse(RemoteAlarmSyncPolicy.shouldPublishDecision(isFromRemote = true, isTest = false))
        assertFalse(RemoteAlarmSyncPolicy.shouldPublishDecision(isFromRemote = false, isTest = true))
    }

    @Test
    fun cloudSyncPolicy_handlesDeltaWatermarksCooldownAndContentHashDirtyCheck() {
        assertNull(CloudSyncPolicy.computeIncrementalQueryAfterMs(0L))
        assertEquals(40_000L, CloudSyncPolicy.computeIncrementalQueryAfterMs(100_000L))
        assertEquals(0L, CloudSyncPolicy.computeIncrementalQueryAfterMs(10_000L))

        assertEquals(500_000L, CloudSyncPolicy.nextPullWatermarkMs(400_000L, 500_000L))
        assertEquals(500_000L, CloudSyncPolicy.nextPullWatermarkMs(500_000L, 200_000L))

        assertTrue(CloudSyncPolicy.shouldRunAutoSync(0L, 10_000L))
        assertFalse(CloudSyncPolicy.shouldRunAutoSync(100_000L, 200_000L))
        assertTrue(CloudSyncPolicy.shouldRunAutoSync(100_000L, 100_000L + CloudSyncPolicy.AUTO_SYNC_COOLDOWN_MS))

        // Unchanged synced record skipped (0 reads, 0 writes)
        assertFalse(
            CloudSyncPolicy.shouldPushStructuredRecord(
                lastSyncedStatus = "SYNCED",
                lastSyncedHash = "abc123",
                currentPayloadHash = "abc123",
                deleted = false,
                isForceFullResync = false
            )
        )
        // Edited record detected via hash change
        assertTrue(
            CloudSyncPolicy.shouldPushStructuredRecord(
                lastSyncedStatus = "SYNCED",
                lastSyncedHash = "abc123",
                currentPayloadHash = "def456",
                deleted = false,
                isForceFullResync = false
            )
        )
        // Brand-new local record always pushed
        assertTrue(
            CloudSyncPolicy.shouldPushStructuredRecord(
                lastSyncedStatus = "LOCAL_ONLY",
                lastSyncedHash = null,
                currentPayloadHash = "abc123",
                deleted = false,
                isForceFullResync = false
            )
        )
        // Full resync pushes even matching hash
        assertTrue(
            CloudSyncPolicy.shouldPushStructuredRecord(
                lastSyncedStatus = "SYNCED",
                lastSyncedHash = "abc123",
                currentPayloadHash = "abc123",
                deleted = false,
                isForceFullResync = true
            )
        )
    }
}
