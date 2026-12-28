package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.firestore.FirestoreCachedQueryStore
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "Auth"

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val activityContext = context.findActivity() ?: context
            val cred = credentialManager.getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                withContext(NonCancellable + Dispatchers.Main) { onAuthSuccess() }
            } else {
                withContext(Dispatchers.Main) { onUnauthenticated() }
            }
        } catch (ce: CancellationException) {
            if (Firebase.auth.currentUser != null) {
                withContext(NonCancellable + Dispatchers.Main) { onAuthSuccess() }
            }
            throw ce
        } catch (e: Exception) {
            Log.d(AUTH_TAG, "Silent auto sign-in skipped: ${e.javaClass.simpleName}: ${e.message}")
            withContext(Dispatchers.Main) { onUnauthenticated() }
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In कॉन्फ़िगरेशन उपलब्ध नहीं है (default_web_client_id missing)।")
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("साइन-इन के लिए Activity उपलब्ध नहीं है।")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                withContext(NonCancellable + Dispatchers.Main) { onAuthSuccess() }
            } else {
                withContext(Dispatchers.Main) {
                    onAuthError("अमान्य क्रेडेंशियल प्रकार प्राप्त हुआ। कृपया पुनः प्रयास करें।")
                }
            }
        } catch (ce: CancellationException) {
            if (Firebase.auth.currentUser != null) {
                withContext(NonCancellable + Dispatchers.Main) { onAuthSuccess() }
            }
            throw ce
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            withContext(Dispatchers.Main) { onAuthCancelled() }
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "No Google credentials found on device: ${e.message}", e)
            withContext(Dispatchers.Main) {
                onAuthError("इस डिवाइस पर कोई Google खाता नहीं मिला। कृपया Google साइन-इन पॉपअप में अपना खाता जोड़ें या पुनः प्रयास करें।")
            }
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.e(AUTH_TAG, "Credential provider configuration error: ${e.message}", e)
            withContext(Dispatchers.Main) {
                onAuthError("Google Play Services Credential Provider उपलब्ध नहीं है। कृपया Play Services अपडेट या सक्षम करें।")
            }
        } catch (e: GetCredentialException) {
            Log.e(AUTH_TAG, "Google Sign-In GetCredentialException (${e.type})", e)
            withContext(Dispatchers.Main) {
                onAuthError(e.errorMessage?.toString() ?: e.localizedMessage ?: "Google साइन-इन विफल रहा। कृपया पुनः प्रयास करें।")
            }
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            withContext(Dispatchers.Main) {
                onAuthError(e.localizedMessage ?: "Google साइन-इन विफल रहा। कृपया पुनः प्रयास करें।")
            }
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                com.example.data.migration.DatabaseProviderManager.onUserSignOut()
                com.example.data.migration.HostingerSyncManager.onUserSignOut()
                FirestoreCachedQueryStore.clearMemoryCache()
                Firebase.auth.signOut()
                withContext(Dispatchers.Main) { onSignOutComplete() }
            }
        }
    }
}
