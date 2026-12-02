package com.zora.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.clickable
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
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

private val ChannelDb get() = FirebaseFirestore.getInstance()
private val ChannelMint = Color(0xFF4AB9A8)
private val ChannelPanel = Color(0xFF102630)

private fun Modifier.channelGlass(isDark: Boolean): Modifier {
    val shape = RoundedCornerShape(20.dp)
    return clip(shape)
        .background(Brush.linearGradient(if (isDark)
            listOf(Color(0xE923414B), Color(0xD9142938), Color(0xE91D3A45))
        else listOf(Color(0xF7FFFFFF), Color(0xDDEAF5F7), Color(0xF7FFFFFF))))
        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .34f), ChannelMint.copy(alpha = .20f))), shape)
}

@Composable
internal fun ChannelsSection(me: ZoraUser, isDark: Boolean, main: Color, muted: Color, card: Color) {
    var channels by remember { mutableStateOf<List<DocumentSnapshot>>(emptyList()) }
    var followed by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showCreate by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<DocumentSnapshot?>(null) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    DisposableEffect(me.uid) {
        val channelReg = ChannelDb.collection("channels").orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
            .addSnapshotListener { snap, error ->
                if (error != null) message = "Saluran: " + zoraErrorMessage(error, "Gagal memuat saluran.")
                else channels = snap?.documents.orEmpty()
            }
        val followReg = ChannelDb.collection("channel_follows").whereEqualTo("uid", me.uid)
            .addSnapshotListener { snap, error ->
                if (error != null) message = "Daftar ikuti: " + zoraErrorMessage(error, "Gagal memuat daftar saluran.")
                else followed = snap?.documents.orEmpty().mapNotNull { it.getString("channelId") }.toSet()
            }
        onDispose { channelReg.remove(); followReg.remove() }
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider(color = if (isDark) Color(0xFF183641) else Color(0xFFDCE6EC))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Saluran", color = main, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Ikuti pembaruan dari kreator.", color = muted, fontSize = 11.sp)
            }
            TextButton(onClick = { showCreate = true }) { Text("BUAT", color = ChannelMint) }
        }
        if (channels.isEmpty()) {
            Column(Modifier.fillMaxWidth().channelGlass(isDark).padding(18.dp)) {
                Text("Belum ada saluran", color = main, fontWeight = FontWeight.SemiBold)
                Text("Buat saluran pertama atau ikuti saluran yang tersedia.", color = muted, fontSize = 12.sp)
            }
        } else {
            channels.forEach { channel ->
                val channelId = channel.id
                val isFollowing = followed.contains(channelId)
                Row(Modifier.fillMaxWidth().channelGlass(isDark).clickable { selected = channel }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(if (isDark) listOf(Color(0xDD315965), Color(0xBB1A3542)) else listOf(Color(0xF7FFFFFF), Color(0xDDE4F2F4)))).border(1.dp, Color.White.copy(alpha = .25f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        Text(channel.getString("title").orEmpty().take(1).uppercase(), color = ChannelMint, fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f).padding(start = 11.dp)) {
                        Text(channel.getString("title").orEmpty(), color = main, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(channel.getString("description").orEmpty(), color = muted, fontSize = 11.sp, maxLines = 2)
                    }
                    TextButton(onClick = {
                        val ref = ChannelDb.collection("channel_follows").document("${me.uid}_$channelId")
                        if (isFollowing) ref.delete().addOnSuccessListener { message = "Berhenti mengikuti saluran." }
                            .addOnFailureListener { message = zoraErrorMessage(it, "Gagal berhenti mengikuti.") }
                        else ref.set(mapOf("uid" to me.uid, "channelId" to channelId, "createdAt" to FieldValue.serverTimestamp()))
                            .addOnSuccessListener { message = "Saluran berhasil diikuti." }
                            .addOnFailureListener { message = zoraErrorMessage(it, "Gagal mengikuti saluran.") }
                    }) { Text(if (isFollowing) "Mengikuti" else "Ikuti", color = ChannelMint, fontSize = 11.sp) }
                }
            }
        }
        if (message.isNotBlank()) Text(message, color = muted, fontSize = 11.sp)
    }

    if (showCreate) AlertDialog(
        onDismissRequest = { showCreate = false },
        title = { Text("Buat saluran") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(title, { title = it.take(60) }, label = { Text("Nama saluran") }, singleLine = true)
                OutlinedTextField(description, { description = it.take(240) }, label = { Text("Deskripsi") }, minLines = 2)
            }
        },
        confirmButton = {
            TextButton(enabled = !loading, onClick = {
                if (title.isBlank()) message = "Nama saluran wajib diisi."
                else {
                    loading = true
                    val channelRef = ChannelDb.collection("channels").document()
                    val followRef = ChannelDb.collection("channel_follows").document("${me.uid}_${channelRef.id}")
                    val batch = ChannelDb.batch()
                    batch.set(channelRef, mapOf(
                        "ownerUid" to me.uid, "ownerUsername" to me.username, "title" to title.trim(),
                        "description" to description.trim(), "createdAt" to FieldValue.serverTimestamp()
                    ))
                    batch.set(followRef, mapOf(
                        "uid" to me.uid, "channelId" to channelRef.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    ))
                    batch.commit().addOnSuccessListener {
                        loading = false; showCreate = false; title = ""; description = ""; message = "Saluran berhasil dibuat dan diikuti."
                    }.addOnFailureListener {
                        loading = false; message = zoraErrorMessage(it, "Gagal membuat saluran. Tidak ada perubahan yang disimpan.")
                    }
                }
            }) { Text(if (loading) "MEMBUAT..." else "BUAT") }
        },
        dismissButton = { TextButton(onClick = { showCreate = false }) { Text("BATAL") } },
        containerColor = if (isDark) Color(0xF21A3542) else Color(0xF7F5FAFC),
        shape = RoundedCornerShape(24.dp)
    )

    selected?.let { channel ->
        ChannelDetailDialog(channel = channel, me = me, isDark = isDark, onClose = { selected = null })
    }
}

@Composable
private fun ChannelDetailDialog(channel: DocumentSnapshot, me: ZoraUser, isDark: Boolean, onClose: () -> Unit) {
    var posts by remember { mutableStateOf<List<DocumentSnapshot>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val isOwner = channel.getString("ownerUid") == me.uid
    val main = if (isDark) Color.White else Color(0xFF14283B)
    val muted = if (isDark) Color(0xFFB5C9C9) else Color(0xFF627789)

    DisposableEffect(channel.id) {
        val reg = ChannelDb.collection("channels").document(channel.id).collection("posts")
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
            .addSnapshotListener { snap, e ->
                if (e != null) error = zoraErrorMessage(e, "Gagal memuat postingan.")
                else posts = snap?.documents.orEmpty()
            }
        onDispose { reg.remove() }
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(channel.getString("title").orEmpty(), color = main) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(channel.getString("description").orEmpty(), color = muted, fontSize = 12.sp)
                if (isOwner) {
                    OutlinedTextField(draft, { draft = it.take(2000) }, modifier = Modifier.fillMaxWidth(), label = { Text("Tulis pembaruan saluran") }, minLines = 2)
                    Button(onClick = {
                        if (draft.isNotBlank()) ChannelDb.collection("channels").document(channel.id).collection("posts")
                            .add(mapOf("ownerUid" to me.uid, "text" to draft.trim(), "createdAt" to FieldValue.serverTimestamp()))
                            .addOnSuccessListener { draft = ""; error = "" }
                            .addOnFailureListener { error = zoraErrorMessage(it, "Gagal mengirim pembaruan.") }
                    }, enabled = draft.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("KIRIM PEMBARUAN") }
                }
                if (error.isNotBlank()) Text(error, color = Color(0xFFD85B61), fontSize = 11.sp)
                if (posts.isEmpty()) Text("Belum ada pembaruan.", color = muted, fontSize = 12.sp)
                posts.forEach { post ->
                    Column(Modifier.fillMaxWidth().channelGlass(isDark).padding(12.dp)) {
                        Text(post.getString("text").orEmpty(), color = main, fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("TUTUP") } },
        containerColor = if (isDark) Color(0xF21A3542) else Color(0xF7F5FAFC),
        shape = RoundedCornerShape(24.dp)
    )
}
