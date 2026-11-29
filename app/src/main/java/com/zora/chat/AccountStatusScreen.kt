package com.zora.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

@Composable
internal fun AccountStatusScreen(
    me: ZoraUser,
    isDark: Boolean,
    notice: String,
    onAppeal: (String) -> Unit
) {
    val bg = if (isDark) Color(0xFF07151C) else Color(0xFFF3F7FA)
    val panel = if (isDark) Color(0xFF102630) else Color.White
    val main = if (isDark) Color(0xFFF1F8F6) else Color(0xFF14283B)
    val muted = if (isDark) Color(0xFFB5C9C9) else Color(0xFF627789)
    var appealText by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf(false) }
    var latestStatus by remember { mutableStateOf("") }
    val blocked = me.accountStatus == "blocked"
    val expired = me.suspendedUntil?.toDate()?.time?.let { it <= System.currentTimeMillis() } == true

    DisposableEffect(me.uid) {
        val reg = FirebaseFirestore.getInstance().collection("appeals")
            .whereEqualTo("uid", me.uid).orderBy("createdAt", Query.Direction.DESCENDING).limit(1)
            .addSnapshotListener { snap, _ ->
                latestStatus = snap?.documents?.firstOrNull()?.getString("status").orEmpty()
                pending = latestStatus == "pending"
            }
        onDispose { reg.remove() }
    }

    LaunchedEffect(me.uid, me.accountStatus, me.suspendedUntil) {
        if (me.accountStatus == "suspended" && expired) {
            FirebaseFirestore.getInstance().collection("users").document(me.uid)
                .update(mapOf("accountStatus" to "active", "suspensionReason" to "", "suspendedUntil" to null))
        }
    }

    Column(
        Modifier.fillMaxSize().background(bg).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("ZORA CHAT", color = Color(0xFF3CA99B), fontWeight = FontWeight.Bold, letterSpacing = 3.sp, fontSize = 12.sp)
        Spacer(Modifier.height(22.dp))
        Text(
            if (blocked) "AKUN INI DIBLOKIR SECARA PERMANEN" else "AKUN INI DITANGGUHKAN SEMENTARA",
            color = main, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(22.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("ALASAN TINDAKAN", color = Color(0xFF3CA99B), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(me.suspensionReason.ifBlank { "Silakan hubungi administrator untuk informasi lebih lanjut." }, color = muted, fontSize = 13.sp)
            if (!blocked && me.suspendedUntil != null) {
                Text("Berakhir: ${me.suspendedUntil.toDate()}", color = muted, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        if (pending) {
            Text("AKUN SEDANG PROSES BANDING", color = Color(0xFF3CA99B), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Banding sudah dikirim. Tunggu keputusan administrator.", color = muted, fontSize = 12.sp)
        } else {
            Text("AJUKAN BANDING", color = main, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            OutlinedTextField(
                value = appealText, onValueChange = { appealText = it.take(1200) },
                modifier = Modifier.fillMaxWidth(), minLines = 4,
                label = { Text("Jelaskan alasan banding (minimal 10 karakter)") },
                enabled = !blocked || latestStatus != "approved"
            )
            Button(
                onClick = { if (appealText.trim().length >= 10) onAppeal(appealText) },
                enabled = appealText.trim().length >= 10,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(15.dp)
            ) { Text("KIRIM BANDING") }
        }
        if (notice.isNotBlank()) Text(notice, color = muted, fontSize = 12.sp)
    }
}
