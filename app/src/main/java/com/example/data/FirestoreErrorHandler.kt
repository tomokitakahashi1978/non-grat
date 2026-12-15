package com.example.data

import android.util.Log
import com.example.BuildConfig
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
    WRITE("write")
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

    val errorCode = (rootError as? FirebaseFirestoreException)?.code?.name ?: rootError.javaClass.simpleName
    val currentUser = FirebaseAuth.getInstance().currentUser

    val providerIds = currentUser?.providerData
        ?.map { it.providerId }
        ?.distinct()
        ?: emptyList()

    val sanitizedPath = path?.replace(Regex("users/[^/]+"), "users/<redacted>")

    val authInfoJson = JSONObject().apply {
        put("isSignedIn", currentUser != null)
        put("emailVerified", currentUser?.isEmailVerified ?: false)
        put("providerIds", JSONArray(providerIds))
    }

    val errorInfoJson = JSONObject().apply {
        put("errorCode", errorCode)
        put("operationType", operationType.value)
        put("path", sanitizedPath)
        put("authInfo", authInfoJson)
        if (BuildConfig.DEBUG) {
            put("error", rootError.message ?: rootError.toString())
        }
    }

    val jsonString = errorInfoJson.toString()
    if (BuildConfig.DEBUG) {
        Log.e("FirestoreError", "Firestore Error: $jsonString")
    } else {
        Log.e("FirestoreError", "Firestore operation failed: op=${operationType.value}, code=$errorCode")
    }
    return jsonString
}
