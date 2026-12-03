package com.zora.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

@Composable
internal fun GroupMembersDialog(
    isDark: Boolean,
    chatId: String,
    memberIds: List<String>,
    admins: List<String>,
    currentUid: String,
    onClose: () -> Unit
) {
    var members by remember { mutableStateOf<List<ZoraUser>>(emptyList()) }
    var liveIds by remember(chatId) { mutableStateOf(memberIds) }
    var creatorUid by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    val isAdmin = currentUid in admins
    val panel = if (isDark) Color(0xFF142338) else Color.White
    val main = if (isDark) Color.White else Color(0xFF14283B)
    val muted = if (isDark) Color(0xFFB7C8D8) else Color(0xFF627789)

    DisposableEffect(chatId) {
        val reg = FirebaseFirestore.getInstance().collection("chats").document(chatId)
            .addSnapshotListener { doc, _ ->
                if (doc != null && doc.exists()) {
                    liveIds = (doc.get("memberIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
                    creatorUid = doc.getString("createdBy").orEmpty()
                }
            }
        onDispose { reg.remove() }
    }

    LaunchedEffect(liveIds) {
        val tasks = liveIds.map { FirebaseFirestore.getInstance().collection("users").document(it).get() }
        com.google.android.gms.tasks.Tasks.whenAllSuccess<com.google.firebase.firestore.DocumentSnapshot>(tasks)
            .addOnSuccessListener { docs ->
                members = docs.filter { it.exists() }.map { d ->
                    val privacy = d.get("privacySettings") as? Map<*, *>
                    ZoraUser(
                        uid = d.id, username = d.getString("username").orEmpty(),
                        displayName = d.getString("displayName").orEmpty(), photoUrl = d.getString("photoUrl").orEmpty(),
                        verified = d.getBoolean("verified") == true,
                        online = d.getBoolean("online") == true && (privacy?.get("showOnline") as? Boolean ?: true),
                        lastSeen = if (privacy?.get("showLastSeen") as? Boolean ?: true) d.getTimestamp("lastSeen") else null
                    )
                }
            }
    }

    ZoraAlertDialog(
        onDismissRequest = onClose,
        title = { Text("Anggota grup (${liveIds.size})") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                if (isAdmin) {
                    OutlinedTextField(search, { search = it.lowercase().removePrefix("@").take(20) },
                        modifier = Modifier.fillMaxWidth(), label = { Text("Username untuk ditambahkan") }, singleLine = true)
                    Button(onClick = {
                        if (search.length < 3) message = "Username minimal 3 karakter."
                        else {
                            working = true
                            FirebaseFirestore.getInstance().collection("usernames").document(search).get()
                                .addOnSuccessListener { doc ->
                                    val uid = doc.getString("uid")
                                    if (uid.isNullOrBlank()) { working = false; message = "Username tidak ditemukan." }
                                    else if (uid in liveIds) { working = false; message = "Pengguna sudah menjadi anggota." }
                                    else FirebaseFirestore.getInstance().collection("chats").document(chatId)
                                        .update("memberIds", FieldValue.arrayUnion(uid))
                                        .addOnSuccessListener { working = false; search = ""; message = "Anggota berhasil ditambahkan." }
                                        .addOnFailureListener { working = false; message = zoraErrorMessage(it, "Gagal menambahkan anggota.") }
                                }.addOnFailureListener { working = false; message = zoraErrorMessage(it, "Pencarian gagal.") }
                        }
                    }, enabled = !working, modifier = Modifier.fillMaxWidth()) { Text(if (working) "MEMPROSES..." else "TAMBAH ANGGOTA") }
                }
                members.forEach { user ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(if (isDark) listOf(Color(0xE9233048), Color(0xD9142035)) else listOf(Color(0xF7FFFFFF), Color(0xDDEAF5F7))))
                            .border(1.dp, Color.White.copy(alpha = if (isDark) .18f else .70f), RoundedCornerShape(16.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(CircleShape).background(Brush.linearGradient(if (isDark) listOf(Color(0xDD315A87), Color(0xBB1D3554)) else listOf(Color(0xF7FFFFFF), Color(0xDDE4F2F4)))).border(1.dp, Color.White.copy(alpha = .25f), CircleShape), contentAlignment = Alignment.Center) {
                            Text(user.displayName.take(1).uppercase().ifBlank { "Z" }, color = if (isDark) Color(0xFF7DD3FC) else Color(0xFF477FB5), fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f).padding(start = 9.dp)) {
                            Text(user.displayName.ifBlank { user.username }, color = main, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("@${user.username}${if (user.uid in admins) " • Admin" else ""}", color = muted, fontSize = 10.sp)
                        }
                        if (isAdmin && user.uid != creatorUid && user.uid != currentUid && user.uid !in admins) {
                            TextButton(onClick = {
                                FirebaseFirestore.getInstance().collection("chats").document(chatId)
                                    .update("memberIds", FieldValue.arrayRemove(user.uid))
                                    .addOnSuccessListener { message = "Anggota dikeluarkan dari grup." }
                                    .addOnFailureListener { message = zoraErrorMessage(it, "Gagal mengeluarkan anggota.") }
                            }) { Text("Keluarkan", color = Color(0xFFFFA5A5), fontSize = 10.sp) }
                        }
                    }
                }
                if (message.isNotBlank()) Text(message, color = if (isDark) Color(0xFF7DD3FC) else Color(0xFF477FB5), fontSize = 11.sp)
            }
        },
        dismissButton = {
            if (currentUid in liveIds && currentUid != creatorUid) {
                TextButton(enabled = !working, onClick = {
                    working = true
                    val updates = mutableMapOf<String, Any>(
                        "memberIds" to FieldValue.arrayRemove(currentUid)
                    )
                    if (currentUid in admins) updates["admins"] = FieldValue.arrayRemove(currentUid)
                    FirebaseFirestore.getInstance().collection("chats").document(chatId)
                        .update(updates)
                        .addOnSuccessListener { working = false; onClose() }
                        .addOnFailureListener { working = false; message = zoraErrorMessage(it, "Gagal keluar dari grup.") }
                }) { Text("KELUAR GRUP", color = Color(0xFFFFA5A5)) }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("SELESAI") } }
    )
}
