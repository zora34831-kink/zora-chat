package com.zora.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

@Composable
internal fun AccountStatusScreen(
    me: ZoraUser,
    isDark: Boolean,
    notice: String,
    onAppeal: (String) -> Unit,
    onRegisterNewAccount: () -> Unit
) {
    val bg = if (isDark) Color(0xFF0A1220) else Color(0xFFF1F6F8)
    val panel = if (isDark) Color(0xE6172B43) else Color(0xF7FFFFFF)
    val main = if (isDark) Color(0xFFF1F8F6) else Color(0xFF14283B)
    val muted = if (isDark) Color(0xFFB7C8D8) else Color(0xFF627789)
    val accent = Color(0xFF7DD3FC)
    val blocked = me.accountStatus == "blocked"
    var appealText by remember(me.uid) { mutableStateOf("") }
    var pending by remember(me.uid) { mutableStateOf(false) }
    var sending by remember(me.uid) { mutableStateOf(false) }

    DisposableEffect(me.uid, blocked) {
        if (blocked) {
            pending = false
            onDispose { }
        } else {
            val reg = FirebaseFirestore.getInstance().collection("appeals")
                .document(me.uid)
                .addSnapshotListener { snap, _ ->
                    // A submitted appeal is one-time: keep the form locked even after an admin decision.
                    pending = snap?.exists() == true
                    if (pending) sending = false
                }
            onDispose { reg.remove() }
        }
    }

    LaunchedEffect(notice) {
        if (notice.contains("berhasil", true) || notice.contains("gagal", true)) sending = false
    }

    val title = when {
        blocked -> "AKUN DIBLOKIR PERMANEN"
        pending -> "BANDING SUDAH DIKIRIM"
        else -> "AKUN DITANGGUHKAN SEMENTARA"
    }
    val description = when {
        blocked -> "Akses akun ZORA CHAT telah dihentikan berdasarkan keputusan administrator."
        pending -> "Permohonan banding sudah tercatat. Pengiriman ulang dinonaktifkan; tunggu keputusan administrator."
        else -> "Akses ZORA CHAT untuk sementara dibatasi sampai masa penangguhan berakhir."
    }
    val statusColor = when {
        blocked -> Color(0xFFB9787B)
        pending -> Color(0xFF729AA8)
        else -> Color(0xFFB89562)
    }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(if (isDark) listOf(Color(0xFF1B2D49), bg) else listOf(Color(0xFFEAF2FA), bg)))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("ZORA CHAT", color = accent, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp, fontSize = 12.sp)
        Spacer(Modifier.height(22.dp))
        Box(
            Modifier.size(82.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(statusColor.copy(alpha = .24f), statusColor.copy(alpha = .08f), panel.copy(alpha = .45f))))
                .border(1.dp, statusColor.copy(alpha = .55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when { blocked -> Icons.Filled.Block; pending -> Icons.Filled.Schedule; else -> Icons.Filled.WarningAmber },
                contentDescription = when { blocked -> "Akun diblokir"; pending -> "Banding sudah dikirim"; else -> "Akun ditangguhkan" },
                tint = statusColor,
                modifier = Modifier.size(38.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            title,
            color = main,
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = .2.sp,
            textAlign = TextAlign.Center,
            lineHeight = 27.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(description, color = muted, fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))

        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(if (isDark) listOf(Color(0xE51F3049), Color(0xE51A2940), Color(0xE5223550)) else listOf(Color(0xF7FFFFFF), Color(0xFFF0F5FA), Color(0xF7FFFFFF))))
                .border(1.dp, if (isDark) Color.White.copy(alpha = .10f) else Color(0xFFD5E1EC).copy(alpha = .55f), RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Text("INFORMASI AKUN", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Status", color = muted, fontSize = 12.sp)
                Text(
                    when { blocked -> "Diblokir permanen"; pending -> "Banding sudah dikirim"; else -> "Ditangguhkan sementara" },
                    color = statusColor, fontSize = 11.sp, fontWeight = FontWeight.Bold
                )
            }
            HorizontalDivider(color = muted.copy(alpha = .2f))
            Text("KETERANGAN", color = muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(me.suspensionReason.ifBlank { "Belum ada keterangan tambahan dari administrator." }, color = main, fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp)
            if (!blocked && me.suspendedUntil != null) {
                HorizontalDivider(color = muted.copy(alpha = .2f))
                Text("Masa penangguhan berakhir", color = muted, fontSize = 11.sp)
                Text(me.suspendedUntil.toDate().toString(), color = main, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(16.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(if (isDark) listOf(Color(0xE51F3049), Color(0xE51A2940), Color(0xE5223550)) else listOf(Color(0xF7FFFFFF), Color(0xFFF0F5FA), Color(0xF7FFFFFF))))
                .border(1.dp, if (isDark) Color.White.copy(alpha = .10f) else Color(0xFFD5E1EC).copy(alpha = .55f), RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            when {
                blocked -> {
                    Text("PEMULIHAN AKUN", color = statusColor, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(
                        "Akun ini diblokir permanen. Jika ingin menggunakan ZORA CHAT kembali, daftarkan akun baru menggunakan akun Google yang berbeda. Tombol ini akan mengeluarkan akun yang diblokir dan membuka halaman login Google.",
                        color = muted, fontSize = 12.sp, lineHeight = 19.sp
                    )
                    Button(
                        onClick = onRegisterNewAccount,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF477FB5))
                    ) {
                        Text("DAFTARKAN AKUN BARU", fontWeight = FontWeight.Bold)
                    }
                    Text("Akun yang diblokir tetap tersimpan dan tidak akan dihapus.", color = muted, fontSize = 11.sp)
                }
                pending -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color(0xFF729AA8), strokeWidth = 2.dp)
                        Text("BANDING TERCATAT", color = Color(0xFF729AA8), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }
                    Text(
                        "Banding sudah tercatat pada akun ini. Lu tidak bisa mengirim banding kedua, termasuk jika status pemeriksaan berubah. Tunggu keputusan administrator.",
                        color = muted, fontSize = 12.sp, lineHeight = 19.sp
                    )
                }
                else -> {
                    Text("PENGAJUAN BANDING", color = main, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Jelaskan dengan sopan mengapa keputusan ini perlu ditinjau kembali.", color = muted, fontSize = 12.sp, lineHeight = 18.sp)
                    OutlinedTextField(
                        value = appealText,
                        onValueChange = { appealText = it.take(1200) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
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
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF477FB5))
                    ) {
                        Text(if (sending) "MENGIRIM BANDING..." else "KIRIM PENGAJUAN", fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (notice.isNotBlank()) {
                Text(notice, color = if (notice.contains("gagal", true)) Color(0xFFB9787B) else accent, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("ZORA CHAT • ACCOUNT SECURITY", color = muted.copy(alpha = .75f), fontSize = 10.sp, letterSpacing = 1.sp)
    }
}
