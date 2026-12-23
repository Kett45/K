package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.example.cloud.CloudSyncUiState
import com.example.cloud.isGoogleSignInConfigured
import com.example.cloud.onGoogleSignInClicked
import com.example.cloud.signOutGoogle
import com.example.data.AppSettings
import com.example.localization.LocalAppStrings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AccountCardShape = RoundedCornerShape(22.dp)
private val AccountButtonShape = RoundedCornerShape(14.dp)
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
                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (user != null) Icons.Filled.CloudDone else Icons.Filled.Cloud,
                        contentDescription = null,
                        tint = if (user != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = strings.cloudAccountSection,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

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
                            firebaseReady -> "Firebase bereit"
                            else -> "Firebase fehlt"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            user != null -> MaterialTheme.colorScheme.onPrimaryContainer
                            firebaseReady -> MaterialTheme.colorScheme.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.onErrorContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (user == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = strings.cloudSignInDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!firebaseReady) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = 0.8.dp,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_firebase_missing_notice")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Nur Offline-Modus (Firebase fehlt)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Text(
                                text = "Dieser Build wurde ohne Firebase-Konfiguration erstellt. Füge GOOGLE_SERVICES_JSON_BASE64 und KEYSTORE_BASE64 in GitHub Secrets hinzu und starte den Build neu.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Google Sign-In: ${if (authConfigured) "Bereit" else "Fehlt"} · Firestore: ${if (firestoreConfigured) "Bereit" else "Fehlt"}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_google_signin_btn")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.cloudSigningIn, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.cloudSignInGoogleButton, fontWeight = FontWeight.Bold)
                    }
                }

                Text(
                    text = strings.cloudFreePlanNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val photoUrl = user.photoUrl
                    if (photoUrl != null) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = user.displayName ?: strings.cloudAccountSection,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Text(
                                text = (user.displayName ?: user.email ?: "?")
                                    .take(1)
                                    .uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user.displayName?.takeIf { it.isNotBlank() } ?: strings.cloudAccountSection,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        user.email?.takeIf { it.isNotBlank() }?.let { email ->
                            Text(
                                text = email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (syncState.isSyncing) strings.cloudSyncingStatus else lastSyncedLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { app?.cloudSyncEngine?.triggerFullSync(forceMediaCellular = true) },
                        enabled = !syncState.isSyncing,
                        shape = AccountButtonShape,
                        modifier = Modifier.testTag("settings_sync_now_btn")
                    ) {
                        if (syncState.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(strings.cloudSyncNowButton, fontWeight = FontWeight.Bold)
                    }
                }

                if (!syncState.errorMessage.isNullOrBlank()) {
                    Text(
                        text = "${strings.cloudSyncErrorPrefix}: ${syncState.errorMessage}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Toggle: Media Sync (chunked 512 KiB Blob)
                CloudOptionSwitchRow(
                    title = strings.cloudMediaSyncToggle,
                    subtitle = strings.cloudMediaSyncDesc,
                    checked = settings.cloudMediaSyncEnabled,
                    onCheckedChange = { checked ->
                        scope.launch { app?.settingsStore?.setCloudMediaSyncEnabled(checked) }
                    },
                    testTag = "settings_cloud_media_sync_toggle"
                )

                // Toggle: Wi-Fi-only media sync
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

                // Toggle: Remote Alarm Control across devices
                CloudOptionSwitchRow(
                    title = strings.cloudRemoteAlarmToggle,
                    subtitle = strings.cloudRemoteAlarmDesc,
                    checked = settings.cloudRemoteAlarmEnabled,
                    onCheckedChange = { checked ->
                        scope.launch { app?.settingsStore?.setCloudRemoteAlarmEnabled(checked) }
                    },
                    testTag = "settings_cloud_remote_alarm_toggle"
                )

                Text(
                    text = strings.cloudFreePlanNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = { confirmSignOut = true },
                    shape = AccountButtonShape,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_google_signout_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.cloudSignOutButton, fontWeight = FontWeight.SemiBold)
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = "${strings.cloudSignInErrorPrefix}: $errorMessage",
                    style = MaterialTheme.typography.bodySmall,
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
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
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
