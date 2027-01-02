package com.example.cloud

import android.os.Build
import androidx.compose.runtime.Immutable

enum class CloudDeviceRole {
    PRIMARY,
    SECONDARY;

    companion object {
        fun fromStored(raw: String?): CloudDeviceRole? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

@Immutable
data class CloudDeviceInfo(
    val deviceId: String,
    val deviceName: String,
    val role: CloudDeviceRole,
    val linkedAtMs: Long,
    val lastSeenAtMs: Long
)

data class ResolvedDeviceAssignment(
    val myRole: CloudDeviceRole,
    val primaryDeviceId: String
)

/**
 * Pure, unit-testable policy for resolving Primary vs Secondary device roles
 * inside a user's Firestore account. The first device linked becomes PRIMARY
 * automatically; subsequent devices link as SECONDARY until explicitly promoted.
 */
object CloudDeviceRolePolicy {

    fun friendlyDeviceName(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val raw = when {
            model.isBlank() && manufacturer.isBlank() -> "Android Device"
            model.startsWith(manufacturer, ignoreCase = true) -> model
            manufacturer.isBlank() -> model
            else -> "$manufacturer $model"
        }
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }.take(120)
    }

    fun resolveRole(
        existingDevices: List<CloudDeviceInfo>,
        myDeviceId: String
    ): ResolvedDeviceAssignment {
        val existingPrimary = existingDevices
            .filter { it.role == CloudDeviceRole.PRIMARY }
            .minByOrNull { it.linkedAtMs }

        return when {
            existingPrimary == null -> ResolvedDeviceAssignment(
                myRole = CloudDeviceRole.PRIMARY,
                primaryDeviceId = myDeviceId
            )
            existingPrimary.deviceId == myDeviceId -> ResolvedDeviceAssignment(
                myRole = CloudDeviceRole.PRIMARY,
                primaryDeviceId = myDeviceId
            )
            else -> ResolvedDeviceAssignment(
                myRole = CloudDeviceRole.SECONDARY,
                primaryDeviceId = existingPrimary.deviceId
            )
        }
    }

    /**
     * Primary device is authoritative for device-scoped wellbeing/movement day bundles
     * so secondary devices always display Primary's full session history without clobbering it.
     */
    fun canPushAuthoritativeSessions(myRole: CloudDeviceRole?): Boolean =
        myRole == null || myRole == CloudDeviceRole.PRIMARY

    fun shouldAcceptRemoteSessions(myRole: CloudDeviceRole?): Boolean =
        myRole == CloudDeviceRole.SECONDARY
}
