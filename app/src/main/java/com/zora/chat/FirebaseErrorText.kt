package com.zora.chat

internal fun zoraErrorMessage(error: Throwable?, fallback: String): String {
    val raw = error?.localizedMessage.orEmpty()
    return when {
        raw.contains("PERMISSION_DENIED", true) || raw.contains("permission denied", true) ->
            "Akses Firebase ditolak. Periksa akun yang digunakan dan aturan keamanan Firebase."
        raw.contains("FAILED_PRECONDITION", true) || raw.contains("failed precondition", true) || raw.contains("requires an index", true) ->
            "Database belum siap. Periksa indeks Firestore dan pastikan proses pembuatannya sudah selesai."
        raw.contains("UNAVAILABLE", true) || raw.contains("network", true) ->
            "Koneksi ke Firebase terputus. Periksa internet lalu coba lagi."
        else -> fallback
    }
}
