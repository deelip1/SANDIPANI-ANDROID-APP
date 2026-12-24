package com.example.data.firestore

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun Throwable.isFirestorePermissionDenied(): Boolean {
    val causes = generateSequence(this) { it.cause }
    return causes.any { err ->
        (err is FirebaseFirestoreException && err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) ||
            err.message.orEmpty().contains("PERMISSION_DENIED", ignoreCase = true) ||
            err.message.orEmpty().contains("Missing or insufficient permissions", ignoreCase = true)
    }
}

fun Throwable.isFirestoreQuotaExceeded(): Boolean =
    FirestoreCacheConfigurator.isQuotaExceededThrowable(this)

fun Throwable.toFriendlyAdminFirestoreError(
    fallbackMessage: String,
    collectionHint: String? = null
): String {
    if (isFirestoreQuotaExceeded()) {
        FirestoreCacheConfigurator.markQuotaExceeded()
        return FirestoreCacheConfigurator.QUOTA_EXCEEDED_TOAST
    }
    if (isFirestorePermissionDenied()) {
        val hintSuffix = collectionHint?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        return "Firestore अनुमति त्रुटि / Permission Denied$hintSuffix: कृपया Principal/Admin खाते से लॉग-इन सुनिश्चित करें तथा Firebase Console → Firestore Database → Rules में नवीनतम firestore.rules प्रकाशित (Publish) करें।"
    }
    return localizedMessage?.takeIf { it.isNotBlank() } ?: fallbackMessage
}
