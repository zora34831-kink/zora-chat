package com.zora.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun AccountRestoredScreen(isDark: Boolean, onContinue: () -> Unit) {
    val bg = if (isDark) Color(0xFF07151C) else Color(0xFFF1F6F8)
    val panel = if (isDark) Color(0xE6152B35) else Color(0xF7FFFFFF)
    val main = if (isDark) Color(0xFFF1F8F6) else Color(0xFF14283B)
    val muted = if (isDark) Color(0xFFB5C9C9) else Color(0xFF627789)
    val accent = Color(0xFF57D7C3)
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(if (isDark) listOf(Color(0xFF153B3B), bg) else listOf(Color(0xFFE2F3EF), bg)))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("ZORA CHAT", color = accent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp)
        Spacer(Modifier.height(28.dp))
        Box(
            Modifier.size(104.dp).clip(CircleShape)
                .background(Color(0xFF39B99A).copy(alpha = .16f))
                .border(1.dp, Color(0xFF6CE0BF).copy(alpha = .55f), CircleShape),
            contentAlignment = Alignment.Center
        ) { Text("✓", color = accent, fontSize = 55.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(24.dp))
        Text("AKUN INI SUDAH DIPULIHKAN", color = main, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(10.dp))
        Text("Pemeriksaan akun telah selesai", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp)).background(panel)
                .border(1.dp, if (isDark) Color.White.copy(alpha = .12f) else Color(0xFFB8D2D9).copy(alpha = .6f), RoundedCornerShape(25.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("AKSES DIPULIHKAN", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Text("Akun lu sudah bisa digunakan kembali. Chat, profil, dan fitur ZORA CHAT dapat diakses seperti biasa.", color = muted, fontSize = 13.sp, lineHeight = 20.sp)
        }
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(17.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF168F88))
        ) { Text("LANJUTKAN KE ZORA CHAT", fontWeight = FontWeight.Bold) }
    }
}
