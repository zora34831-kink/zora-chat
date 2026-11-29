package com.zora.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun AccountRestoredScreen(isDark: Boolean, onContinue: () -> Unit) {
    val bg = if (isDark) Color(0xFF07151C) else Color(0xFFF3F7FA)
    val panel = if (isDark) Color(0xFF102630) else Color.White
    val main = if (isDark) Color(0xFFF1F8F6) else Color(0xFF14283B)
    val muted = if (isDark) Color(0xFFB5C9C9) else Color(0xFF627789)
    Column(Modifier.fillMaxSize().background(bg).padding(25.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("ZORA CHAT", color = Color(0xFF3CA99B), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
        Spacer(Modifier.height(22.dp))
        Text("AKUN INI SUDAH DIPULIHKAN", color = main, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(22.dp)).padding(20.dp)) {
            Text("Banding atau pemeriksaan akun telah diselesaikan. Akun lu sekarang bisa digunakan kembali.", color = muted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(20.dp))
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(15.dp)) {
            Text("LANJUTKAN KE ZORA CHAT")
        }
    }
}
