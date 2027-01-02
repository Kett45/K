package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.AdatyApplication
import com.example.cloud.AdatyFirestore
import com.example.cloud.CloudDeviceInfo
import com.example.cloud.CloudDeviceRole
import com.example.cloud.CloudSyncUiState
import com.example.cloud.isGoogleSignInConfigured
import com.example.cloud.onGoogleSignInClicked
import com.example.cloud.signOutGoogle
import com.example.data.AppSettings
import com.example.data.SettingsStore
import com.example.localization.LocalAppStrings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AccountCardShape = RoundedCornerShape(16.dp)
private val AccountButtonShape = RoundedCornerShape(10.dp)
private val AccountBadgeShape = RoundedCornerShape(999.dp)

@Composable
fun AccountSyncCard(
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as? AdatyApplication }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val authConfigured = remember(context) { isGoogleSignInConfigured(context) }
    val firestoreConfigured = remember(context) { AdatyFirestore.isConfigured(context) }
    val firebaseReady = authConfigured && firestoreConfigured

    var currentUser by remember { mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmPromotePrimary by remember { mutableStateOf(false) }
    var pendingUnlinkDevice by remember { mutableStateOf<CloudDeviceInfo?>(null) }
    var expanded by remember { mutableStateOf(false) }
    val myDeviceId = remember(context) { SettingsStore.getOrCreateDeviceId(context) }

    val syncState by (app?.cloudSyncEngine?.uiState ?: flowOf(CloudSyncUiState()))
        .collectAsStateWithLifecycle(initialValue = CloudSyncUiState())
    val settings by (app?.settingsStore?.settingsFlow ?: flowOf(AppSettings()))
        .collectAsStateWithLifecycle(initialValue = AppSettings())

    DisposableEffect(Unit) {
        val auth = runCatching { Firebase.auth }.getOrNull()
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth?.addAuthStateListener(listener)
        onDispose {
            auth?.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    val lastSyncedLabel = remember(syncState.lastSyncedAtMs, strings) {
        if (syncState.lastSyncedAtMs <= 0L) {
            strings.cloudNeverSynced
        } else {
            val formatted = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
                .format(Date(syncState.lastSyncedAtMs))
            String.format(strings.cloudLastSyncedFormat, formatted)
        }
    }

    Surface(
        shape = AccountCardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (user != null) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_account_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact single-row header for both signed-out and signed-in states
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = user != null) { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (user != null && user.photoUrl != null) {
                    AsyncImage(
                        model = user.photoUrl,
                        contentDescription = user.displayName ?: strings.cloudAccountSection,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (user != null) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                    ) {
                        if (user != null) {
                            Text(
                                text = (user.displayName ?: user.email ?: "?").take(1).uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Cloud,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = user?.displayName?.takeIf { it.isNotBlank() } ?: strings.cloudAccountSection,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = AccountBadgeShape,
                            color = when {
                                user != null -> MaterialTheme.colorScheme.primaryContainer
                                firebaseReady -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.errorContainer
                            },
                            modifier = Modifier.testTag("settings_firebase_status_badge")
                        ) {
                            Text(
                                text = when {
                                    user != null -> strings.cloudStatusConnected
                                    firebaseReady -> "OK"
                                    else -> "Offline"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    user != null -> MaterialTheme.colorScheme.onPrimaryContainer
                                    firebaseReady -> MaterialTheme.colorScheme.onSecondaryContainer
                                    else -> MaterialTheme.colorScheme.onErrorContainer
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                        if (user != null && syncState.myDeviceRole != null) {
                            val isPrimary = syncState.myDeviceRole == CloudDeviceRole.PRIMARY
                            Surface(
                                shape = AccountBadgeShape,
                                color = if (isPrimary) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.testTag("settings_device_role_badge")
                            ) {
                                Text(
                                    text = if (isPrimary) "أساسي" else "ثانوي",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPrimary) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = when {
                            user != null && syncState.isSyncing -> strings.cloudSyncingStatus
                            user != null -> user.email?.takeIf { it.isNotBlank() } ?: lastSyncedLabel
                            !firebaseReady -> "Offline-Modus (Firebase fehlt)"
                            else -> lastSyncedLabel
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (user == null) {
                    Button(
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = {
                                    isLoading = false
                                    errorMessage = null
                                    app?.cloudSyncEngine?.triggerFullSync()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading && authConfigured,
                        shape = AccountButtonShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("settings_google_signin_btn")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.cloudSignInGoogleButton,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    IconButton(
                        onClick = { app?.cloudSyncEngine?.triggerFullSync(forceMediaCellular = true) },
                        enabled = !syncState.isSyncing,
                        modifier = Modifier.testTag("settings_sync_now_btn")
                    ) {
                        if (syncState.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Sync,
                                contentDescription = strings.cloudSyncNowButton,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.testTag("settings_account_expand_btn")
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = strings.cloudAccountSection,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (user != null) {
                AnimatedVisibility(visible = expanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudDone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (syncState.isSyncing) strings.cloudSyncingStatus else lastSyncedLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (!syncState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = "${strings.cloudSyncErrorPrefix}: ${syncState.errorMessage}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        CloudOptionSwitchRow(
                            title = strings.cloudMediaSyncToggle,
                            subtitle = strings.cloudMediaSyncDesc,
                            checked = settings.cloudMediaSyncEnabled,
                            onCheckedChange = { checked ->
                                scope.launch { app?.settingsStore?.setCloudMediaSyncEnabled(checked) }
                            },
                            testTag = "settings_cloud_media_sync_toggle"
                        )

                        if (settings.cloudMediaSyncEnabled) {
                            CloudOptionSwitchRow(
                                title = strings.cloudWifiOnlyMediaToggle,
                                subtitle = strings.cloudWifiOnlyMediaDesc,
                                checked = settings.cloudWifiOnlyMedia,
                                onCheckedChange = { checked ->
                                    scope.launch { app?.settingsStore?.setCloudWifiOnlyMedia(checked) }
                                },
                                testTag = "settings_cloud_wifi_only_toggle"
                            )
                        }

                        CloudOptionSwitchRow(
                            title = strings.cloudRemoteAlarmToggle,
                            subtitle = strings.cloudRemoteAlarmDesc,
                            checked = settings.cloudRemoteAlarmEnabled,
                            onCheckedChange = { checked ->
                                scope.launch { app?.settingsStore?.setCloudRemoteAlarmEnabled(checked) }
                            },
                            testTag = "settings_cloud_remote_alarm_toggle"
                        )

                        LinkedDevicesSection(
                            myDeviceId = myDeviceId,
                            myRole = syncState.myDeviceRole,
                            devices = syncState.linkedDevices,
                            isSyncing = syncState.isSyncing,
                            onPromoteThisDevice = { confirmPromotePrimary = true },
                            onRequestUnlink = { device -> pendingUnlinkDevice = device }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { app?.cloudSyncEngine?.resetAndTriggerFullResync(forceMediaCellular = true) },
                                enabled = !syncState.isSyncing,
                                shape = AccountButtonShape,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_full_resync_btn")
                            ) {
                                Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.cloudFullResyncButton,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = { confirmSignOut = true },
                                shape = AccountButtonShape,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_google_signout_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.cloudSignOutButton,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = "${strings.cloudSignInErrorPrefix}: $errorMessage",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(strings.cloudSignOutConfirmTitle) },
            text = { Text(strings.cloudSignOutConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmSignOut = false
                        signOutGoogle(
                            credentialManager = credentialManager,
                            scope = scope,
                            onBeforeSignOut = {
                                app?.cloudSyncEngine?.stopSync()
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("settings_confirm_signout_btn")
                ) {
                    Text(strings.cloudSignOutButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (confirmPromotePrimary) {
        AlertDialog(
            onDismissRequest = { confirmPromotePrimary = false },
            title = { Text("تعيين هذا الجهاز كأساسي") },
            text = {
                Text(
                    "سيصبح هذا الجهاز هو المصدر الأساسي للبيانات والجلسات على السحابة، وسيتم تحويل الجهاز الأساسي السابق إلى جهاز ثانوي مرتبط بنفس الحساب."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmPromotePrimary = false
                        app?.cloudSyncEngine?.promoteThisDeviceToPrimary()
                    },
                    modifier = Modifier.testTag("settings_confirm_promote_primary_btn")
                ) {
                    Text("تأكيد")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmPromotePrimary = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    pendingUnlinkDevice?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingUnlinkDevice = null },
            title = { Text("إلغاء ربط الجهاز") },
            text = { Text("هل تريد إزالة \"${target.deviceName}\" من قائمة الأجهزة المرتبطة بهذا الحساب؟") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingUnlinkDevice = null
                        app?.cloudSyncEngine?.unlinkDevice(target.deviceId)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("settings_confirm_unlink_device_btn")
                ) {
                    Text("إزالة")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUnlinkDevice = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun CloudOptionSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun LinkedDevicesSection(
    myDeviceId: String,
    myRole: CloudDeviceRole?,
    devices: List<CloudDeviceInfo>,
    isSyncing: Boolean,
    onPromoteThisDevice: () -> Unit,
    onRequestUnlink: (CloudDeviceInfo) -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_linked_devices_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Devices,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "الأجهزة المرتبطة",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (devices.isNotEmpty()) {
                    Surface(
                        shape = AccountBadgeShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = devices.size.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Text(
                text = "تُحفظ كل العادات والملاحظات والمستندات والمنبهات وساعة الإيقاف وجلسات الاستخدام والحركة على السحابة من الجهاز الأساسي لتظهر على كل أجهزتك.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (devices.isEmpty()) {
                Text(
                    text = "اضغط على زر المزامنة لتسجيل هذا الجهاز وعرض الأجهزة المرتبطة.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                devices.forEach { device ->
                    val isMine = device.deviceId == myDeviceId
                    val isPrimary = device.role == CloudDeviceRole.PRIMARY
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isPrimary) Icons.Filled.Verified else Icons.Filled.Smartphone,
                            contentDescription = null,
                            tint = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isMine) "${device.deviceName} (هذا الجهاز)" else device.deviceName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isMine || isPrimary) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    shape = AccountBadgeShape,
                                    color = if (isPrimary) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                ) {
                                    Text(
                                        text = if (isPrimary) "أساسي" else "ثانوي",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPrimary) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (device.lastSeenAtMs > 0L) {
                                Text(
                                    text = "آخر نشاط: ${dateFormat.format(Date(device.lastSeenAtMs))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (!isMine) {
                            IconButton(
                                onClick = { onRequestUnlink(device) },
                                modifier = Modifier.testTag("settings_unlink_device_${device.deviceId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "إزالة الجهاز ${device.deviceName}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (myRole == CloudDeviceRole.SECONDARY) {
                OutlinedButton(
                    onClick = onPromoteThisDevice,
                    enabled = !isSyncing,
                    shape = AccountButtonShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_promote_primary_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "تعيين هذا الجهاز كأساسي",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

