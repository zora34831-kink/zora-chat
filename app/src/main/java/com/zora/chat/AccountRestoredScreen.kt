package com.zora.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun AccountRestoredScreen(isDark: Boolean, onContinue: () -> Unit) {
    val bg = if (isDark) Color(0xFF0A1220) else Color(0xFFF1F6F8)
    val panel = if (isDark) Color(0xE6172B43) else Color(0xF7FFFFFF)
    val main = if (isDark) Color(0xFFF1F8F6) else Color(0xFF14283B)
    val muted = if (isDark) Color(0xFFB7C8D8) else Color(0xFF627789)
    val accent = Color(0xFF7DD3FC)

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(if (isDark) listOf(Color(0xFF1B2D49), bg) else listOf(Color(0xFFEAF2FA), bg)))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("ZORA CHAT", color = accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp)
        Spacer(Modifier.height(28.dp))
        Box(
            Modifier.size(104.dp).clip(CircleShape)
                .background(Brush.linearGradient(if (isDark) listOf(Color(0xAA315A87), Color(0x88233F64)) else listOf(Color(0xDFFFFFFF), Color(0xDDEAF3FA))))
                .border(1.dp, Color(0xFF7DD3FC).copy(alpha = .55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = "Akun dipulihkan", tint = accent, modifier = Modifier.size(58.dp))
        }
        Spacer(Modifier.height(22.dp))
        Text(
            "AKUN INI TELAH DIPULIHKAN",
            color = main,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            lineHeight = 28.sp
        )
        Spacer(Modifier.height(9.dp))
        Text("Pemeriksaan akun telah selesai", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(22.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp))
                .background(Brush.linearGradient(if (isDark) listOf(Color(0xE51F3049), Color(0xE51A2940), Color(0xE5223550)) else listOf(Color(0xF7FFFFFF), Color(0xFFF0F5FA), Color(0xF7FFFFFF))))
                .border(1.dp, if (isDark) Color.White.copy(alpha = .12f) else Color(0xFFD5E1EC).copy(alpha = .6f), RoundedCornerShape(25.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Text("AKSES DIPULIHKAN", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Text("Admin telah memulihkan akun lu. Untuk keamanan, sesi lama akan ditutup dan kamu harus masuk ulang menggunakan Google sebelum membuka chat.", color = muted, fontSize = 13.sp, lineHeight = 20.sp)
            Text("STATUS: AKTIF KEMBALI", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(17.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF477FB5))
        ) {
            Text("MASUK ULANG DENGAN GOOGLE", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(14.dp))
        Text("ZORA CHAT • ACCOUNT SECURITY", color = muted.copy(alpha = .75f), fontSize = 10.sp, letterSpacing = 1.sp)
    }
}
