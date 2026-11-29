package com.zora.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
    val bg = if (isDark) Color(0xFF07151C) else Color(0xFFF1F6F8)
    val panel = if (isDark) Color(0xE6152B35) else Color(0xF7FFFFFF)
    val main = if (isDark) Color(0xFFF1F8F6) else Color(0xFF14283B)
    val muted = if (isDark) Color(0xFFB5C9C9) else Color(0xFF627789)
    val accent = Color(0xFF57D7C3)
    val blocked = me.accountStatus == "blocked"
    val title = if (blocked) "AKUN DITANGGUHKAN PERMANEN" else "AKUN DITANGGUHKAN SEMENTARA"
    val icon = if (blocked) "⛔" else "⚠️"
    var appealText by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var latestStatus by remember { mutableStateOf("") }

    DisposableEffect(me.uid) {
        val reg = FirebaseFirestore.getInstance().collection("appeals")
            .whereEqualTo("uid", me.uid).orderBy("createdAt", Query.Direction.DESCENDING).limit(1)
            .addSnapshotListener { snap, _ ->
                latestStatus = snap?.documents?.firstOrNull()?.getString("status").orEmpty()
                pending = latestStatus == "pending"
                if (pending) sending = false
            }
        onDispose { reg.remove() }
    }

    LaunchedEffect(notice) {
        if (notice.contains("berhasil", true) || notice.contains("gagal", true)) sending = false
    }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(if (isDark) listOf(Color(0xFF15313A), bg) else listOf(Color(0xFFE1F0F3), bg)))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("ZORA CHAT", color = accent, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp, fontSize = 12.sp)
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.size(88.dp).clip(CircleShape)
                .background(if (blocked) Color(0xFF8C343D).copy(alpha = .22f) else Color(0xFFE3A63A).copy(alpha = .17f))
                .border(1.dp, if (blocked) Color(0xFFDA737B).copy(alpha = .5f) else Color(0xFFE9BE65).copy(alpha = .55f), CircleShape),
            contentAlignment = Alignment.Center
        ) { Text(icon, fontSize = 39.sp) }
        Spacer(Modifier.height(20.dp))
        Text(title, color = main, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = .2.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            if (blocked) "Akses akun dinonaktifkan sampai administrator meninjau dan memutuskan banding."
            else "Untuk sementara, akses ke ZORA CHAT dibatasi sampai masa penangguhan berakhir.",
            color = muted, fontSize = 13.sp, lineHeight = 19.sp
        )
        Spacer(Modifier.height(22.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(panel)
                .border(1.dp, if (isDark) Color.White.copy(alpha = .10f) else Color(0xFFB8D2D9).copy(alpha = .55f), RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("DETAIL TINDAKAN", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text("Alasan penangguhan", color = muted, fontSize = 11.sp)
            Text(me.suspensionReason.ifBlank { "Belum ada keterangan tambahan dari administrator." }, color = main, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (!blocked && me.suspendedUntil != null) {
                HorizontalDivider(color = muted.copy(alpha = .2f))
                Text("Masa penangguhan berakhir", color = muted, fontSize = 11.sp)
                Text(me.suspendedUntil.toDate().toString(), color = main, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(if (blocked) "STATUS: PERMANEN" else "STATUS: SEMENTARA", color = if (blocked) Color(0xFFFF8D95) else Color(0xFFE8BD68), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(18.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(panel)
                .border(1.dp, if (isDark) Color.White.copy(alpha = .10f) else Color(0xFFB8D2D9).copy(alpha = .55f), RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            if (pending) {
                Text("🕒  AKUN SEDANG PROSES BANDING", color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text("Banding lu sudah diterima. Tunggu hasil pemeriksaan administrator; status akan diperbarui otomatis.", color = muted, fontSize = 12.sp, lineHeight = 18.sp)
            } else {
                Text("AJUKAN BANDING", color = main, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Jelaskan dengan sopan mengapa keputusan ini perlu ditinjau kembali.", color = muted, fontSize = 12.sp, lineHeight = 18.sp)
                OutlinedTextField(
                    value = appealText, onValueChange = { appealText = it.take(1200) },
                    modifier = Modifier.fillMaxWidth(), minLines = 4,
                    label = { Text("Tulis alasan banding") },
                    supportingText = { Text("Minimal 10 karakter • ${appealText.length}/1200") },
                    enabled = !sending,
                    shape = RoundedCornerShape(16.dp)
                )
                Button(
                    onClick = {
                        if (appealText.trim().length >= 10 && !pending && !sending) {
                            sending = true
                            onAppeal(appealText)
                        }
                    },
                    enabled = appealText.trim().length >= 10 && !pending && !sending,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF168F88))
                ) { Text(if (sending) "MENGIRIM BANDING..." else "KIRIM BANDING", fontWeight = FontWeight.Bold) }
            }
            if (notice.isNotBlank()) Text(notice, color = if (notice.contains("gagal", true)) Color(0xFFFF8D95) else accent, fontSize = 12.sp)
        }
        Spacer(Modifier.height(16.dp))
        Text("Jika ada kekeliruan, sampaikan penjelasan melalui formulir banding.", color = muted, fontSize = 11.sp)
    }
}
