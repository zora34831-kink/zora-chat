package com.zora.adminchat

internal fun zoraErrorMessage(error: Throwable?, fallback: String): String {
    val raw = error?.localizedMessage.orEmpty()
    return when {
        raw.contains("PERMISSION_DENIED", true) || raw.contains("permission denied", true) ->
            "Akses Firebase ditolak. Pastikan akun admin aktif dan aturan keamanan Firebase sudah dipublikasikan."
        raw.contains("FAILED_PRECONDITION", true) || raw.contains("failed precondition", true) || raw.contains("requires an index", true) ->
            "Database belum siap. Periksa indeks Firestore dan pastikan proses pembuatannya sudah selesai."
        raw.contains("UNAVAILABLE", true) || raw.contains("network", true) ->
            "Koneksi ke Firebase terputus. Periksa internet lalu coba lagi."
        else -> fallback
    }
}
