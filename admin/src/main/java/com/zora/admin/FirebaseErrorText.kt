package com.zora.adminchat

import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException

internal fun zoraErrorMessage(error: Throwable?, fallback: String): String {
    val raw = error?.localizedMessage.orEmpty()
    val code = (error as? FirebaseFirestoreException)?.code?.name ?: error?.javaClass?.simpleName.orEmpty()
    val project = runCatching { FirebaseApp.getInstance().options.projectId }.getOrNull() ?: "unknown"
    val authState = if (FirebaseAuth.getInstance().currentUser != null) "login" else "tanpa-login"
    return when {
        raw.contains("PERMISSION_DENIED", true) || raw.contains("permission denied", true) ->
            "Akses Firestore ditolak ($code). Project: $project • Auth: $authState. Detail: ${raw.take(180)}"
        raw.contains("FAILED_PRECONDITION", true) || raw.contains("failed precondition", true) || raw.contains("requires an index", true) ->
            "Database belum siap ($code). Periksa indeks Firestore. Detail: ${raw.take(180)}"
        raw.contains("UNAVAILABLE", true) || raw.contains("network", true) ->
            "Koneksi ke Firebase terputus ($code). Periksa internet."
        else -> if (raw.isNotBlank()) "$fallback ($code): ${raw.take(180)}" else fallback
    }
}
