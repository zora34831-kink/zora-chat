package com.zora.adminchat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.Date

private val ModBg = Color(0xFF07131B)
private val ModPanel = Color(0xFF132A35)
private val ModMint = Color(0xFF7CE6D2)
private val ModSoft = Color(0xFFB3C8CA)

private fun Modifier.zoraModerationGlass(): Modifier {
    val shape = RoundedCornerShape(20.dp)
    return this.clip(shape)
        .background(Brush.linearGradient(listOf(Color(0xD923414B), Color(0xB9142938), Color(0xD91D3A45))))
        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .30f), ModMint.copy(alpha = .20f), Color.White.copy(alpha = .07f))), shape)
}
private val modDb get() = FirebaseFirestore.getInstance()

@Composable
internal fun ModerationScreen(adminUid: String, onMessage: (String) -> Unit) {
    var username by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("24") }
    var working by remember { mutableStateOf(false) }
    var selectedUid by remember { mutableStateOf("") }
    var selectedName by remember { mutableStateOf("") }
    var accountStatus by remember { mutableStateOf("active") }
    var appeals by remember { mutableStateOf<List<DocumentSnapshot>>(emptyList()) }
    var violations by remember { mutableStateOf<List<DocumentSnapshot>>(emptyList()) }
    var violationName by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf("ringan") }
    var action by remember { mutableStateOf("peringatan") }
    var violationDuration by remember { mutableStateOf("24") }
    var logItems by remember { mutableStateOf<List<DocumentSnapshot>>(emptyList()) }

    DisposableEffect(Unit) {
        val a = modDb.collection("appeals").whereEqualTo("status", "pending").limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) onMessage("Banding: " + zoraErrorMessage(error, "Gagal memuat banding."))
                else appeals = snap?.documents.orEmpty()
            }
        val l = modDb.collection("moderation_logs").orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
            .addSnapshotListener { snap, error ->
                if (error != null) onMessage("Riwayat: " + zoraErrorMessage(error, "Gagal memuat riwayat."))
                else logItems = snap?.documents.orEmpty()
            }
        val v = modDb.collection("violations").orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
            .addSnapshotListener { snap, error ->
                if (error != null) onMessage("Aturan: " + zoraErrorMessage(error, "Gagal memuat aturan."))
                else violations = snap?.documents.orEmpty()
            }
        onDispose { a.remove(); v.remove(); l.remove() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.fillMaxWidth().zoraModerationGlass().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("PENCARIAN & TINDAKAN AKUN", color = ModMint, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
            OutlinedTextField(username, { username = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }.take(20) },
                modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Username pengguna") }, leadingIcon = { Text("@") })
            Button(onClick = {
                if (username.length < 3) onMessage("Username minimal 3 karakter.")
                else {
                    working = true
                    modDb.collection("usernames").document(username).get().addOnSuccessListener { nameDoc ->
                        val uid = nameDoc.getString("uid")
                        if (uid.isNullOrBlank()) { working = false; onMessage("Username tidak ditemukan."); selectedUid = "" }
                        else modDb.collection("users").document(uid).get().addOnSuccessListener { user ->
                            working = false
                            if (!user.exists()) { selectedUid = ""; onMessage("Profil tidak ditemukan.") }
                            else {
                                selectedUid = uid
                                selectedName = user.getString("displayName").orEmpty().ifBlank { username }
                                accountStatus = user.getString("accountStatus") ?: "active"
                                reason = user.getString("suspensionReason").orEmpty()
                                onMessage("Akun ditemukan.")
                            }
                        }.addOnFailureListener { working = false; onMessage(zoraErrorMessage(it, "Gagal memuat profil.")) }
                    }.addOnFailureListener { working = false; onMessage(zoraErrorMessage(it, "Pencarian gagal.")) }
                }
            }, enabled = !working, modifier = Modifier.fillMaxWidth()) { Text(if (working) "MENCARI..." else "CARI PENGGUNA") }

            if (selectedUid.isNotBlank()) {
                Text("$selectedName  •  @$username", fontWeight = FontWeight.Bold)
                Text("Status akun: ${accountStatus.uppercase()}", color = ModMint, fontSize = 12.sp)
                OutlinedTextField(reason, { reason = it.take(300) }, modifier = Modifier.fillMaxWidth(), label = { Text("Alasan tindakan") }, minLines = 2)
                OutlinedTextField(duration, { duration = it.filter(Char::isDigit).take(5) }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Durasi penangguhan (jam)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                Button(onClick = {
                    val hours = duration.toLongOrNull()
                    if (reason.isBlank() || hours == null || hours !in 1..8760) onMessage("Isi alasan dan durasi 1–8760 jam.")
                    else {
                        working = true
                        val until = Timestamp(Date(System.currentTimeMillis() + hours * 3_600_000L))
                        val userRef = modDb.collection("users").document(selectedUid)
                        val logRef = modDb.collection("moderation_logs").document()
                        val batch = modDb.batch()
                        batch.update(userRef, mapOf(
                            "accountStatus" to "suspended", "suspensionReason" to reason.trim(), "suspendedUntil" to until,
                            "moderatedAt" to FieldValue.serverTimestamp(), "moderatedBy" to adminUid
                        ))
                        batch.set(logRef, mapOf("uid" to selectedUid, "action" to "suspend", "reason" to reason.trim(),
                            "durationHours" to hours, "adminUid" to adminUid, "createdAt" to FieldValue.serverTimestamp()))
                        batch.commit().addOnSuccessListener {
                            working = false; accountStatus = "suspended"; onMessage("Akun ditangguhkan selama $hours jam.")
                        }.addOnFailureListener { working = false; onMessage(zoraErrorMessage(it, "Gagal menangguhkan akun dan mencatat riwayat.")) }
                    }
                }, enabled = !working, modifier = Modifier.fillMaxWidth()) { Text("TANGGUHKAN SEMENTARA") }
                Button(onClick = {
                    if (reason.isBlank()) onMessage("Isi alasan pemblokiran.")
                    else {
                        working = true
                        val userRef = modDb.collection("users").document(selectedUid)
                        val logRef = modDb.collection("moderation_logs").document()
                        val batch = modDb.batch()
                        batch.update(userRef, mapOf(
                            "accountStatus" to "blocked", "suspensionReason" to reason.trim(), "suspendedUntil" to null,
                            "moderatedAt" to FieldValue.serverTimestamp(), "moderatedBy" to adminUid
                        ))
                        batch.set(logRef, mapOf("uid" to selectedUid, "action" to "block", "reason" to reason.trim(),
                            "adminUid" to adminUid, "createdAt" to FieldValue.serverTimestamp()))
                        batch.commit().addOnSuccessListener {
                            working = false; accountStatus = "blocked"; onMessage("Akun diblokir permanen.")
                        }.addOnFailureListener { working = false; onMessage(zoraErrorMessage(it, "Gagal memblokir akun dan mencatat riwayat.")) }
                    }
                }, enabled = !working, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B353B))) { Text("BLOKIR PERMANEN") }
                OutlinedButton(onClick = {
                    working = true
                    val userRef = modDb.collection("users").document(selectedUid)
                    val logRef = modDb.collection("moderation_logs").document()
                    val batch = modDb.batch()
                    batch.update(userRef, mapOf(
                        "accountStatus" to "active", "suspensionReason" to "", "suspendedUntil" to null, "restoredNotice" to true,
                        "moderatedAt" to FieldValue.serverTimestamp(), "moderatedBy" to adminUid
                    ))
                    batch.set(logRef, mapOf("uid" to selectedUid, "action" to "restore", "adminUid" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp()))
                    batch.commit().addOnSuccessListener {
                        working = false; accountStatus = "active"; onMessage("Akun berhasil dipulihkan.")
                    }.addOnFailureListener { working = false; onMessage(zoraErrorMessage(it, "Gagal memulihkan akun dan mencatat riwayat.")) }
                }, enabled = !working, modifier = Modifier.fillMaxWidth()) { Text("PULIHKAN AKUN") }
            }
        }

        Column(Modifier.fillMaxWidth().zoraModerationGlass().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("PENGAJUAN BANDING", color = ModMint, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
            if (appeals.isEmpty()) Text("Tidak ada banding yang menunggu.", color = ModSoft, fontSize = 12.sp)
            appeals.forEach { appeal ->
                Column(Modifier.fillMaxWidth().zoraModerationGlass().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("@${appeal.getString("username").orEmpty()}", fontWeight = FontWeight.Bold)
                    Text(appeal.getString("message").orEmpty(), color = ModSoft, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val uid = appeal.getString("uid").orEmpty()
                            if (uid.isBlank()) {
                                onMessage("Data banding tidak valid.")
                            } else {
                                modDb.collection("users").document(uid).get()
                                    .addOnSuccessListener { user ->
                                        val appealRef = appeal.reference
                                        val logRef = modDb.collection("moderation_logs").document()
                                        val batch = modDb.batch()
                                        if (!user.exists() || user.getString("accountStatus") != "suspended") {
                                            batch.update(appealRef, mapOf(
                                                "status" to "closed", "reviewedBy" to adminUid,
                                                "reviewedAt" to FieldValue.serverTimestamp()
                                            ))
                                            batch.set(logRef, mapOf(
                                                "uid" to uid, "action" to "appeal_closed", "adminUid" to adminUid,
                                                "createdAt" to FieldValue.serverTimestamp()
                                            ))
                                            batch.commit()
                                                .addOnSuccessListener { onMessage("Banding ditutup. Akun tidak lagi ditangguhkan; blokir permanen tidak dapat dipulihkan melalui banding.") }
                                                .addOnFailureListener { onMessage(zoraErrorMessage(it, "Gagal menutup banding dan mencatat riwayat.")) }
                                        } else {
                                            batch.update(modDb.collection("users").document(uid), mapOf(
                                                "accountStatus" to "active", "suspensionReason" to "",
                                                "suspendedUntil" to null, "restoredNotice" to true,
                                                "moderatedAt" to FieldValue.serverTimestamp(), "moderatedBy" to adminUid
                                            ))
                                            batch.update(appealRef, mapOf(
                                                "status" to "approved", "reviewedBy" to adminUid,
                                                "reviewedAt" to FieldValue.serverTimestamp()
                                            ))
                                            batch.set(logRef, mapOf(
                                                "uid" to uid, "action" to "appeal_approved", "adminUid" to adminUid,
                                                "createdAt" to FieldValue.serverTimestamp()
                                            ))
                                            batch.commit()
                                                .addOnSuccessListener { onMessage("Banding disetujui dan akun dipulihkan.") }
                                                .addOnFailureListener { onMessage(zoraErrorMessage(it, "Gagal memulihkan akun, memproses banding, atau mencatat riwayat.")) }
                                        }
                                    }.addOnFailureListener { onMessage(zoraErrorMessage(it, "Gagal memeriksa status akun.")) }
                            }
                        }) { Text("SETUJUI") }
                        OutlinedButton(onClick = {
                            val logRef = modDb.collection("moderation_logs").document()
                            val batch = modDb.batch()
                            batch.update(appeal.reference, mapOf(
                                "status" to "rejected", "reviewedBy" to adminUid,
                                "reviewedAt" to FieldValue.serverTimestamp()
                            ))
                            batch.set(logRef, mapOf(
                                "uid" to appeal.getString("uid").orEmpty(), "action" to "appeal_rejected",
                                "adminUid" to adminUid, "createdAt" to FieldValue.serverTimestamp()
                            ))
                            batch.commit()
                                .addOnSuccessListener { onMessage("Banding ditolak.") }
                                .addOnFailureListener { onMessage(zoraErrorMessage(it, "Gagal menolak banding dan mencatat riwayat.")) }
                        }) { Text("TOLAK") }
                    }
                }
            }
        }

        Column(Modifier.fillMaxWidth().zoraModerationGlass().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("PENGELOLA JENIS PELANGGARAN", color = ModMint, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
            OutlinedTextField(violationName, { violationName = it.take(80) }, modifier = Modifier.fillMaxWidth(), label = { Text("Nama pelanggaran") }, singleLine = true)
            Text("Tingkat", color = ModSoft, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("ringan", "sedang", "berat").forEach { level ->
                    FilterChip(selected = severity == level, onClick = { severity = level }, label = { Text(level.uppercase()) })
                }
            }
            Text("Tindakan", color = ModSoft, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("peringatan", "suspend", "block").forEach { value ->
                    FilterChip(selected = action == value, onClick = { action = value }, label = { Text(value.uppercase()) })
                }
            }
            OutlinedTextField(violationDuration, { violationDuration = it.filter(Char::isDigit).take(5) }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Durasi jam untuk penangguhan") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            Button(onClick = {
                val hours = violationDuration.toLongOrNull() ?: 24L
                if (violationName.isBlank() || hours !in 1..8760) onMessage("Nama dan durasi aturan harus valid.")
                else {
                    modDb.collection("violations").add(mapOf("name" to violationName.trim(), "severity" to severity, "action" to action,
                        "durationHours" to hours, "enabled" to true, "createdAt" to FieldValue.serverTimestamp(), "createdBy" to adminUid))
                        .addOnSuccessListener { violationName = ""; onMessage("Aturan pelanggaran ditambahkan.") }
                        .addOnFailureListener { onMessage(zoraErrorMessage(it, "Gagal menambah aturan.")) }
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("TAMBAH ATURAN") }
            violations.forEach { item ->
                Row(Modifier.fillMaxWidth().zoraModerationGlass().padding(10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.getString("name").orEmpty(), fontWeight = FontWeight.SemiBold)
                        Text("${item.getString("severity").orEmpty()} • ${item.getString("action").orEmpty()}", color = ModSoft, fontSize = 11.sp)
                    }
                    Switch(checked = item.getBoolean("enabled") != false, onCheckedChange = { item.reference.update("enabled", it) })
                    TextButton(enabled = item.getBoolean("enabled") != false, onClick = {
                        if (selectedUid.isBlank()) onMessage("Cari pengguna pada bagian Tindakan Akun terlebih dahulu.")
                        else {
                            val selectedAction = item.getString("action") ?: "peringatan"
                            val ruleName = item.getString("name").orEmpty()
                            val hours = item.getLong("durationHours") ?: 24L
                            val userRef = modDb.collection("users").document(selectedUid)
                            val payload = when (selectedAction) {
                                "suspend" -> mapOf("accountStatus" to "suspended", "suspensionReason" to ruleName,
                                    "suspendedUntil" to Timestamp(Date(System.currentTimeMillis() + hours * 3_600_000L)),
                                    "moderatedAt" to FieldValue.serverTimestamp(), "moderatedBy" to adminUid)
                                "block" -> mapOf("accountStatus" to "blocked", "suspensionReason" to ruleName,
                                    "suspendedUntil" to null, "moderatedAt" to FieldValue.serverTimestamp(), "moderatedBy" to adminUid)
                                else -> mapOf("lastWarning" to ruleName, "lastWarningAt" to FieldValue.serverTimestamp(),
                                    "warningCount" to FieldValue.increment(1))
                            }
                            userRef.update(payload).addOnSuccessListener {
                                modDb.collection("moderation_logs").add(mapOf("uid" to selectedUid, "action" to "violation_$selectedAction",
                                    "reason" to ruleName, "adminUid" to adminUid, "createdAt" to FieldValue.serverTimestamp()))
                                onMessage("Aturan '$ruleName' diterapkan ke akun.")
                            }.addOnFailureListener { onMessage(zoraErrorMessage(it, "Gagal menerapkan aturan.")) }
                        }
                    }) { Text("TERAPKAN", color = ModMint) }
                    TextButton(onClick = { item.reference.delete() }) { Text("Hapus") }
                }
            }
        }

        Column(Modifier.fillMaxWidth().zoraModerationGlass().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("RIWAYAT TINDAKAN ADMIN", color = ModMint, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
            if (logItems.isEmpty()) Text("Belum ada riwayat tindakan.", color = ModSoft, fontSize = 12.sp)
            logItems.forEach { log ->
                Column(Modifier.fillMaxWidth().zoraModerationGlass().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(log.getString("action").orEmpty().uppercase(), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Text("UID: ${log.getString("uid").orEmpty()}", color = ModSoft, fontSize = 10.sp)
                    if (!log.getString("reason").isNullOrBlank()) Text(log.getString("reason").orEmpty(), color = ModSoft, fontSize = 11.sp)
                }
            }
        }
    }
}
