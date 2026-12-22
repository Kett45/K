package com.example.cloud

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val AUTH_TAG = "AdatyAuth"

/**
 * Initiates real Google Sign-In via Jetpack Credential Manager and authenticates
 * with Firebase Auth. Reads the OAuth web client ID dynamically from generated
 * google-services resources (`default_web_client_id`) so builds without
 * `google-services.json` still compile cleanly.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit
) {
    scope.launch {
        try {
            val resId = context.resources.getIdentifier(
                "default_web_client_id",
                "string",
                context.packageName
            )
            if (resId == 0) {
                onAuthError("Google Sign-In is not configured in this build")
                return@launch
            }
            val webClientId = context.getString(resId)
            val option = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = context
            )
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(
                    googleIdTokenCredential.idToken,
                    null
                )
                Firebase.auth.signInWithCredential(firebaseCredential).await()
                onAuthSuccess()
            } else {
                onAuthError("Unsupported credential type")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.i(AUTH_TAG, "Google Sign-In cancelled by user")
            onAuthCancelled()
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "No Google credential available", e)
            onAuthError(e.localizedMessage ?: "No Google account found on device")
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign-in failed")
        }
    }
}

/**
 * Signs out of Firebase Auth and clears the cached Credential Manager state.
 */
fun signOutGoogle(
    credentialManager: CredentialManager,
    scope: CoroutineScope
) {
    runCatching { Firebase.auth.signOut() }
    scope.launch {
        runCatching {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }
    }
}
