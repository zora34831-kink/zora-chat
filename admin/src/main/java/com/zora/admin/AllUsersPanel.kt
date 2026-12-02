package com.zora.adminchat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

@Composable
internal fun AllUsersPanel(onSelect: (String) -> Unit) {
    var users by remember { mutableStateOf<List<DocumentSnapshot>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        val reg = FirebaseFirestore.getInstance().collection("users")
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
            .addSnapshotListener { snap, e ->
                loading = false
                if (e != null) error = "Daftar pengguna: " + zoraErrorMessage(e, "Gagal memuat pengguna.")
                else { error = ""; users = snap?.documents.orEmpty() }
            }
        onDispose { reg.remove() }
    }

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(Brush.linearGradient(listOf(Color(0xE923414B), Color(0xD9142938), Color(0xE91D3A45))))
        .border(1.dp, Color.White.copy(alpha = .22f), RoundedCornerShape(20.dp)).padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("PENGGUNA TERDAFTAR", color = Color(0xFF7CE6D2), fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            Text("${users.size} ditampilkan", color = Color(0xFFB3C8CA), fontSize = 10.sp)
        }
        when {
            loading -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color(0xFF7CE6D2))
            error.isNotBlank() -> Text(error, color = Color(0xFFFFA5A5), fontSize = 12.sp)
            users.isEmpty() -> Text("Belum ada pengguna.", color = Color(0xFFB3C8CA), fontSize = 12.sp)
            else -> users.forEach { user ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(Color(0xD91B3542), Color(0xC8132937))))
                    .border(1.dp, Color.White.copy(alpha = .15f), RoundedCornerShape(14.dp)).padding(11.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(user.getString("displayName").orEmpty().ifBlank { user.getString("username").orEmpty() }, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("@${user.getString("username").orEmpty()} • ${if (user.getBoolean("online") == true) "Online" else "Offline"}", color = Color(0xFFB3C8CA), fontSize = 10.sp)
                        Text("Akun: ${(user.getString("accountStatus") ?: "active").uppercase()}", color = if (user.getString("accountStatus") == "blocked") Color(0xFFFFA5A5) else Color(0xFF7CE6D2), fontSize = 10.sp)
                    }
                    TextButton(onClick = { onSelect(user.id) }) { Text("KELOLA", color = Color(0xFF7CE6D2), fontSize = 10.sp) }
                }
            }
        }
    }
}
