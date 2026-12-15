package com.example.online

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE, UPDATE, DELETE, LIST, GET, WRITE
}

fun handleFirestoreError(
    e: Throwable,
    operationType: OperationType,
    path: String?,
    auth: FirebaseAuth
): Nothing {
    val currentUser = auth.currentUser
    val providerData = JSONArray()
    currentUser?.providerData?.forEach { info ->
        providerData.put(
            JSONObject().apply {
                put("providerId", info.providerId)
                put("displayName", info.displayName ?: JSONObject.NULL)
                put("email", info.email ?: JSONObject.NULL)
                put("photoUrl", info.photoUrl?.toString() ?: JSONObject.NULL)
            }
        )
    }

    val errInfo = JSONObject().apply {
        put("error", e.message ?: "Unknown Firestore error")
        put("operationType", operationType.name.lowercase())
        put("path", path ?: JSONObject.NULL)
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", currentUser?.uid ?: JSONObject.NULL)
                put("email", currentUser?.email ?: JSONObject.NULL)
                put("emailVerified", currentUser?.isEmailVerified ?: false)
                put("isAnonymous", currentUser?.isAnonymous ?: false)
                put("tenantId", currentUser?.tenantId ?: JSONObject.NULL)
                put("providerInfo", providerData)
            }
        )
    }

    Log.e("FirestoreError", errInfo.toString())
    throw RuntimeException("Firestore Error: $errInfo", e)
}
