package com.zora.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

private val ChannelDb get() = FirebaseFirestore.getInstance()
private val ChannelAccent = Color(0xFF7DD3FC)

private fun Modifier.channelGlass(isDark: Boolean): Modifier {
    val shape = RoundedCornerShape(20.dp)
    return clip(shape)
        .background(Brush.linearGradient(if (isDark)
            listOf(Color(0xE9233048), Color(0xD9142035), Color(0xE9253650))
        else listOf(Color(0xF7FFFFFF), Color(0xDDEAF3FA), Color(0xF7FFFFFF))))
        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .34f), ChannelAccent.copy(alpha = .22f))), shape)
}

@Composable
internal fun ChannelsSection(me: ZoraUser, isDark: Boolean, main: Color, muted: Color, card: Color) {
    var channels by remember { mutableStateOf<List<DocumentSnapshot>>(emptyList()) }
    var followed by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selected by remember { mutableStateOf<DocumentSnapshot?>(null) }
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
        HorizontalDivider(color = if (isDark) Color(0xFF263750) else Color(0xFFDCE6EC))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Saluran", color = main, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Pembaruan resmi dari admin ZORA.", color = muted, fontSize = 11.sp)
            }
        }
        if (channels.isEmpty()) {
            Column(Modifier.fillMaxWidth().channelGlass(isDark).padding(18.dp)) {
                Text("Belum ada saluran", color = main, fontWeight = FontWeight.SemiBold)
                Text("Saluran resmi akan muncul di sini.", color = muted, fontSize = 12.sp)
            }
        } else {
            channels.forEach { channel ->
                val channelId = channel.id
                val isFollowing = followed.contains(channelId)
                Row(Modifier.fillMaxWidth().channelGlass(isDark).clickable { selected = channel }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(Color(0xDD3B5C83), Color(0xBB1B2B43))))
                        .border(1.dp, Color.White.copy(alpha = .25f), RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                        Text(channel.getString("title").orEmpty().take(1).uppercase(), color = ChannelAccent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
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
                    }) { Text(if (isFollowing) "Diikuti" else "Ikuti", color = ChannelAccent, fontSize = 11.sp) }
                }
            }
        }
        if (message.isNotBlank()) Text(message, color = muted, fontSize = 11.sp)
    }

    selected?.let { channel ->
        ChannelDetailDialog(channel = channel, me = me, isDark = isDark, onClose = { selected = null })
    }
}

@Composable
private fun ChannelDetailDialog(channel: DocumentSnapshot, me: ZoraUser, isDark: Boolean, onClose: () -> Unit) {
    var posts by remember { mutableStateOf<List<DocumentSnapshot>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    var isAdmin by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val main = if (isDark) Color(0xFFF4F8FF) else Color(0xFF14283B)
    val muted = if (isDark) Color(0xFFB7C8D8) else Color(0xFF627789)
    val background = if (isDark) Color(0xF21A2A40) else Color(0xF7F5FAFC)

    DisposableEffect(channel.id, me.uid) {
        val adminReg = ChannelDb.collection("admins").document(me.uid).addSnapshotListener { doc, _ ->
            isAdmin = doc?.getBoolean("active") == true
        }
        val reg = ChannelDb.collection("channels").document(channel.id).collection("posts")
            .orderBy("createdAt", Query.Direction.ASCENDING).limit(100)
            .addSnapshotListener { snap, e ->
                if (e != null) error = zoraErrorMessage(e, "Gagal memuat postingan.")
                else posts = snap?.documents.orEmpty()
            }
        onDispose { adminReg.remove(); reg.remove() }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp).heightIn(max = 680.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(background, background.copy(alpha = .94f), ChannelAccent.copy(alpha = if (isDark) .08f else .05f))))
                .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .38f), ChannelAccent.copy(alpha = .28f), Color.White.copy(alpha = .08f))), RoundedCornerShape(28.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(channel.getString("title").orEmpty(), color = main, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("SALURAN RESMI • ZORA ADMIN", color = ChannelAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
                TextButton(onClick = onClose) { Text("TUTUP", color = ChannelAccent) }
            }
            Text(channel.getString("description").orEmpty(), color = muted, fontSize = 12.sp)
            HorizontalDivider(color = Color.White.copy(alpha = .14f))
            if (error.isNotBlank()) Text(error, color = Color(0xFFFFB4AB), fontSize = 11.sp)
            LazyColumn(Modifier.weight(1f, fill = false).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                if (posts.isEmpty()) item { Text("Belum ada pembaruan.", color = muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 20.dp)) }
                items(posts, key = { it.id }) { post ->
                    val editing = editingId == post.id
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                        Column(Modifier.fillMaxWidth(.92f).channelGlass(isDark).padding(13.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("ZORA ADMIN", color = ChannelAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                                if (isAdmin && !editing) TextButton(onClick = { editingId = post.id; draft = post.getString("text").orEmpty() }) {
                                    Text("EDIT", color = ChannelAccent, fontSize = 10.sp)
                                }
                            }
                            if (editing) {
                                OutlinedTextField(value = draft, onValueChange = { draft = it.take(4000) }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 6)
                                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                    TextButton(onClick = { editingId = null; draft = "" }) { Text("BATAL") }
                                    TextButton(enabled = draft.isNotBlank() && !saving, onClick = {
                                        saving = true
                                        ChannelDb.collection("channels").document(channel.id).collection("posts").document(post.id)
                                            .update(mapOf("text" to draft.trim(), "editedAt" to FieldValue.serverTimestamp()))
                                            .addOnSuccessListener { saving = false; editingId = null; draft = "" }
                                            .addOnFailureListener { saving = false; error = zoraErrorMessage(it, "Gagal mengedit pembaruan.") }
                                    }) { Text(if (saving) "MENYIMPAN…" else "SIMPAN", color = ChannelAccent) }
                                }
                            } else {
                                Text(post.getString("text").orEmpty(), color = main, fontSize = 14.sp, lineHeight = 20.sp)
                                Spacer(Modifier.height(6.dp))
                                val edited = post.getTimestamp("editedAt") != null
                                Text(
                                    (post.getTimestamp("createdAt")?.toDate()?.let {
                                        java.text.SimpleDateFormat("dd MMM • HH:mm", java.util.Locale("id", "ID")).format(it)
                                    } ?: "Baru saja") + if (edited) " • diedit" else "",
                                    color = muted, fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
            }
            if (isAdmin) {
                HorizontalDivider(color = Color.White.copy(alpha = .14f))
                OutlinedTextField(
                    value = draft.takeIf { editingId == null }.orEmpty(),
                    onValueChange = { if (editingId == null) draft = it.take(4000) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Tulis pembaruan saluran…") },
                    shape = RoundedCornerShape(18.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    maxLines = 4
                )
                Button(
                    onClick = {
                        val text = draft.trim()
                        if (text.isNotEmpty() && !saving) {
                            saving = true
                            ChannelDb.collection("channels").document(channel.id).collection("posts").add(mapOf(
                                "text" to text, "adminUid" to me.uid, "createdAt" to FieldValue.serverTimestamp()
                            )).addOnSuccessListener { saving = false; draft = "" }
                                .addOnFailureListener { saving = false; error = zoraErrorMessage(it, "Gagal mengirim pembaruan.") }
                        }
                    },
                    enabled = draft.isNotBlank() && editingId == null && !saving,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) { Text(if (saving) "MENGIRIM…" else "KIRIM PEMBARUAN") }
            } else {
                Text("Hanya admin yang dapat mengirim atau mengedit pembaruan.", color = muted, fontSize = 11.sp)
            }
        }
    }
}
