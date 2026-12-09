package com.zora.adminchat

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

private val Bg = Color(0xFF080D1D)
private val Panel = Color(0xFF111A2D)
private val Mint = Color(0xFFA5B4FC)
private val Soft = Color(0xFFB9C4DC)

private fun Modifier.zoraAdminGlass(): Modifier {
    val shape = RoundedCornerShape(20.dp)
    return this.clip(shape)
        .background(Brush.linearGradient(listOf(Color(0xD9232E49), Color(0xB8141D33), Color(0xD925304A))))
        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .32f), Mint.copy(alpha = .22f), Color.White.copy(alpha = .08f))), shape)
}
private val db get() = FirebaseFirestore.getInstance()

private data class ManagedUser(
    val uid: String,
    val username: String,
    val displayName: String,
    val verified: Boolean
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AdminApp(this) }
    }
}

@Composable
private fun AdminApp(activity: ComponentActivity) {
    var message by remember { mutableStateOf("Masuk menggunakan akun admin yang sudah diizinkan.") }
    var authorized by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var usernameQuery by remember { mutableStateOf("") }
    var managedUser by remember { mutableStateOf<ManagedUser?>(null) }
    var working by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf("users") }

    var infoTitle by remember { mutableStateOf("") }
    var updateInfo by remember { mutableStateOf("") }
    var updateLink by remember { mutableStateOf("") }
    var minimumVersionName by remember { mutableStateOf("1.1.0") }
    var minimumVersionCode by remember { mutableStateOf("2") }
    var popupEnabled by remember { mutableStateOf(true) }
    var chatLockEnabled by remember { mutableStateOf(true) }
    var showPreviewPopup by remember { mutableStateOf(false) }
    var configLoading by remember { mutableStateOf(false) }
    val adminUid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    val webClientIdRes = remember { activity.resources.getIdentifier("default_web_client_id", "string", activity.packageName) }

    DisposableEffect(authorized) {
        if (!authorized) {
            onDispose { }
        } else {
            configLoading = true
            val reg = db.collection("app_config").document("update").addSnapshotListener { doc, error ->
                configLoading = false
                if (error != null) {
                    message = "Pengaturan update: " + zoraErrorMessage(error, "Gagal memuat pengaturan.")
                } else if (doc != null && doc.exists()) {
                    infoTitle = doc.getString("keterangan").orEmpty()
                    updateInfo = doc.getString("updateInfo").orEmpty()
                    updateLink = doc.getString("updateLink").orEmpty()
                    minimumVersionName = doc.getString("minimumVersionName") ?: "1.1.0"
                    minimumVersionCode = (doc.getLong("minimumVersionCode") ?: 2L).toString()
                    popupEnabled = doc.getBoolean("popupEnabled") ?: true
                    chatLockEnabled = doc.getBoolean("chatLockEnabled") ?: true
                }
            }
            onDispose { reg.remove() }
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            try {
                val account = GoogleSignIn.getSignedInAccountFromIntent(result.data).getResult(ApiException::class.java)
                val token = account.idToken
                if (token.isNullOrBlank()) {
                    message = "Token Google tidak tersedia. Periksa konfigurasi OAuth Firebase."
                } else {
                    checking = true
                    val credential = GoogleAuthProvider.getCredential(token, null)
                    FirebaseAuth.getInstance().signInWithCredential(credential)
                        .addOnSuccessListener { auth ->
                            val uid = auth.user?.uid ?: return@addOnSuccessListener
                            db.collection("admins").document(uid).get()
                                .addOnSuccessListener { doc ->
                                    authorized = doc.exists() && doc.getBoolean("active") == true
                                    checking = false
                                    message = if (authorized) "Akses admin aktif." else "Akun ini belum terdaftar sebagai admin aktif."
                                    if (!authorized) FirebaseAuth.getInstance().signOut()
                                }
                                .addOnFailureListener {
                                    checking = false
                                    message = "Pemeriksaan admin: " + zoraErrorMessage(it, "Gagal memeriksa izin.")
                                    FirebaseAuth.getInstance().signOut()
                                }
                        }
                        .addOnFailureListener {
                            checking = false
                            message = zoraErrorMessage(it, "Login gagal.")
                        }
                }
            } catch (e: Exception) {
                checking = false
                message = zoraErrorMessage(e, "Login Google gagal.")
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Mint, onPrimary = Bg, background = Bg, surface = Panel,
        onBackground = Color.White, onSurface = Color.White, secondary = Soft
    )) {
        Surface(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding(), color = Bg) {
            if (!authorized) {
                Column(
                    Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF202B43), Bg))).padding(24.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("ZORA", color = Mint, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
                        Text("ADMIN", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Pusat pengelolaan", color = Soft)
                    }
                    Column(
                        Modifier.fillMaxWidth().zoraAdminGlass().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("Verifikasi administrator", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text(message, color = Soft, fontSize = 13.sp)
                        Button(
                            onClick = {
                                if (webClientIdRes == 0) {
                                    message = "OAuth Google belum disiapkan. Aktifkan Google Sign-In dan tambahkan SHA-1 di Firebase."
                                } else {
                                    val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                                        .requestEmail().requestIdToken(activity.getString(webClientIdRes)).build()
                                    launcher.launch(GoogleSignIn.getClient(activity, options).signInIntent)
                                }
                            },
                            enabled = !checking,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) { Text(if (checking) "Memeriksa akses..." else "Masuk sebagai admin") }
                    }
                    Text("ZORA ADMIN • RESTRICTED ACCESS", color = Color(0xFF7E8BA8), fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                }
            } else {
                Column(
                    Modifier.fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0xFF111A30), Bg)))
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("ZORA ADMIN", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text(when(page) { "users" -> "Kelola akun"; "moderation" -> "Moderasi & banding"; "channels" -> "Kelola saluran"; "reports" -> "Pusat laporan"; else -> "Informasi & update" }, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = {
                            FirebaseAuth.getInstance().signOut()
                            GoogleSignIn.getClient(activity, GoogleSignInOptions.DEFAULT_SIGN_IN).signOut()
                            authorized = false
                            managedUser = null
                            usernameQuery = ""
                            message = "Sesi admin berakhir."
                        }) { Text("Keluar") }
                    }
                    val adminTabs = listOf(
                        "users" to "PENGGUNA",
                        "moderation" to "MODERASI",
                        "reports" to "LAPORAN",
                        "channels" to "SALURAN",
                        "info" to "INFORMASI"
                    )
                    BoxWithConstraints(
                        Modifier.fillMaxWidth()
                            .zoraAdminGlass()
                            .border(1.dp, Color.White.copy(alpha = .10f), RoundedCornerShape(17.dp))
                            .padding(4.dp)
                    ) {
                        val tabWidth = maxWidth / adminTabs.size
                        val selectedIndex = adminTabs.indexOfFirst { it.first == page }.coerceAtLeast(0)
                        val slideOffset by animateDpAsState(
                            targetValue = tabWidth * selectedIndex,
                            animationSpec = tween(400, easing = FastOutSlowInEasing),
                            label = "admin-navigation-indicator"
                        )
                        Box(
                            Modifier.offset(x = slideOffset).width(tabWidth).height(42.dp)
                                .padding(horizontal = 2.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF465B91), Color(0xFF26314D))
                                    )
                                )
                        )
                        Row(Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically) {
                            adminTabs.forEach { (key, label) ->
                                TextButton(
                                    onClick = { page = key },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    colors = ButtonDefaults.textButtonColors(
                                        contentColor = if (page == key) Mint else Soft
                                    )
                                ) {
                                    Text(label, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    if (page == "users") {
                        Column(
                            Modifier.fillMaxWidth().zoraAdminGlass().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            Text("Pencarian pengguna", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                            OutlinedTextField(
                                value = usernameQuery,
                                onValueChange = { usernameQuery = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }.take(20) },
                                modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Username") },
                                leadingIcon = { Text("@", color = Mint) }, shape = RoundedCornerShape(14.dp)
                            )
                            Button(
                                onClick = {
                                    val name = usernameQuery.trim()
                                    if (name.length < 3) {
                                        message = "Masukkan username minimal 3 karakter."
                                        managedUser = null
                                    } else {
                                        working = true
                                        managedUser = null
                                        db.collection("usernames").document(name).get()
                                            .addOnSuccessListener { usernameDoc ->
                                                val uid = usernameDoc.getString("uid")
                                                if (uid.isNullOrBlank()) {
                                                    working = false
                                                    message = "Username @$name tidak ditemukan."
                                                } else db.collection("users").document(uid).get()
                                                    .addOnSuccessListener { userDoc ->
                                                        working = false
                                                        if (!userDoc.exists()) message = "Data profil tidak ditemukan."
                                                        else {
                                                            managedUser = ManagedUser(uid, userDoc.getString("username").orEmpty(),
                                                                userDoc.getString("displayName").orEmpty(), userDoc.getBoolean("verified") == true)
                                                            message = "Akun ditemukan."
                                                        }
                                                    }.addOnFailureListener {
                                                        working = false
                                                        message = zoraErrorMessage(it, "Gagal memuat akun.")
                                                    }
                                            }.addOnFailureListener {
                                                working = false
                                                message = zoraErrorMessage(it, "Pencarian gagal.")
                                            }
                                    }
                                },
                                enabled = !working, modifier = Modifier.fillMaxWidth().height(47.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text(if (working) "Memproses..." else "Cari pengguna") }
                        }
                        AllUsersPanel(onSelect = { uid ->
                            working = true
                            db.collection("users").document(uid).get().addOnSuccessListener { doc ->
                                working = false
                                if (doc.exists()) {
                                    managedUser = ManagedUser(uid, doc.getString("username").orEmpty(),
                                        doc.getString("displayName").orEmpty(), doc.getBoolean("verified") == true)
                                    usernameQuery = doc.getString("username").orEmpty()
                                    message = "Pengguna dipilih dari daftar."
                                }
                            }.addOnFailureListener { working = false; message = zoraErrorMessage(it, "Gagal memuat pengguna.") }
                        })
                        managedUser?.let { user ->
                            Column(Modifier.fillMaxWidth().zoraAdminGlass().padding(17.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("HASIL PENCARIAN", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                                Text(user.displayName.ifBlank { user.username }, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text("@${user.username}", color = Soft, fontSize = 13.sp)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Verified badge", modifier = Modifier.weight(1f))
                                    Text(if (user.verified) "Aktif" else "Nonaktif", color = if (user.verified) Mint else Soft, fontSize = 12.sp)
                                }
                                Button(
                                    onClick = {
                                        working = true
                                        val next = !user.verified
                                        db.collection("users").document(user.uid).update("verified", next)
                                            .addOnSuccessListener {
                                                managedUser = user.copy(verified = next)
                                                working = false
                                                message = if (next) "Verified badge berhasil diaktifkan." else "Verified badge berhasil dicabut."
                                            }.addOnFailureListener {
                                                working = false
                                                message = zoraErrorMessage(it, "Gagal mengubah verified badge.")
                                            }
                                    },
                                    enabled = !working, modifier = Modifier.fillMaxWidth().height(47.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) { Text(if (user.verified) "Cabut verified badge" else "Berikan verified badge") }
                            }
                        }
                    } else if (page == "info") {
                        Column(Modifier.fillMaxWidth().zoraAdminGlass().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(11.dp)) {
                            Text("INFORMASI UPDATE APK", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                            OutlinedTextField(value = infoTitle, onValueChange = { infoTitle = it.take(80) },
                                modifier = Modifier.fillMaxWidth(), label = { Text("KETERANGAN") }, singleLine = true)
                            OutlinedTextField(value = updateInfo, onValueChange = { updateInfo = it.take(1500) },
                                modifier = Modifier.fillMaxWidth(), label = { Text("UPDATE VERSI / INFO LAINNYA") }, minLines = 3)
                            OutlinedTextField(value = updateLink, onValueChange = { updateLink = it.take(500) },
                                modifier = Modifier.fillMaxWidth(), label = { Text("LINK UPDATE") }, singleLine = true)
                            Divider(color = Color(0xFF354779))
                            Text("PENGATURAN VERSI", fontWeight = FontWeight.Bold, color = Mint, fontSize = 11.sp)
                            OutlinedTextField(value = minimumVersionName, onValueChange = { minimumVersionName = it.take(24) },
                                modifier = Modifier.fillMaxWidth(), label = { Text("Nama versi minimum (contoh 1.5.0)") }, singleLine = true)
                            OutlinedTextField(value = minimumVersionCode, onValueChange = { minimumVersionCode = it.filter(Char::isDigit).take(9) },
                                modifier = Modifier.fillMaxWidth(), label = { Text("Kode versi minimum (versionCode)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                            Divider(color = Color(0xFF354779))
                            SettingToggle("POPUP INFORMASI UPDATE", "Tampilkan popup pada pengguna versi lama.", popupEnabled) { popupEnabled = it }
                            SettingToggle("KUNCI CHAT VERSI LAMA", "Pengguna di bawah versi minimum tidak bisa membuka chat.", chatLockEnabled) { chatLockEnabled = it }
                            OutlinedButton(onClick = { showPreviewPopup = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                                Text("PRATINJAU POPUP INFORMASI")
                            }
                            Button(
                                onClick = {
                                    val code = minimumVersionCode.toLongOrNull()
                                    if (infoTitle.isBlank() || updateInfo.isBlank() || updateLink.isBlank() || minimumVersionName.isBlank() || code == null || code < 1) {
                                        message = "Lengkapi keterangan, info, link, dan kode versi minimum yang valid."
                                    } else if (!updateLink.startsWith("https://") && !updateLink.startsWith("http://")) {
                                        message = "Link update harus diawali https:// atau http://."
                                    } else {
                                        working = true
                                        val data = mapOf(
                                            "keterangan" to infoTitle.trim(),
                                            "updateInfo" to updateInfo.trim(),
                                            "updateLink" to updateLink.trim(),
                                            "minimumVersionName" to minimumVersionName.trim(),
                                            "minimumVersionCode" to code,
                                            "popupEnabled" to popupEnabled,
                                            "chatLockEnabled" to chatLockEnabled,
                                            "updatedAt" to FieldValue.serverTimestamp(),
                                            "updatedBy" to adminUid
                                        )
                                        db.collection("app_config").document("update").set(data, SetOptions.merge())
                                            .addOnSuccessListener {
                                                working = false
                                                message = "Pengaturan update berhasil disimpan dan disebarkan."
                                            }.addOnFailureListener {
                                                working = false
                                                message = zoraErrorMessage(it, "Gagal menyimpan pengaturan.")
                                            }
                                    }
                                },
                                enabled = !working && !configLoading,
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(15.dp)
                            ) { Text(if (working) "Menyimpan..." else "SIMPAN PENGATURAN UPDATE") }
                            if (configLoading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Mint)
                        }
                    }
                    if (page == "moderation") ModerationScreen(adminUid = adminUid, onMessage = { message = it })
                    if (page == "reports") AdminReportsPanel(adminUid = adminUid, onMessage = { message = it })
                    if (page == "channels") AdminChannelsPanel(adminUid = adminUid, onMessage = { message = it })
                    Text(message, color = Soft, fontSize = 12.sp)
                    Text("ZORA CHAT • ADMIN TOOLS", color = Color(0xFF7E8BA8), fontSize = 10.sp, letterSpacing = 1.2.sp)
                }
            }
            if (authorized && showPreviewPopup) Dialog(
                onDismissRequest = { showPreviewPopup = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Column(
                    Modifier.fillMaxWidth().widthIn(max = 340.dp).padding(horizontal = 22.dp)
                        .zoraAdminGlass().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text("ⓘ  ZORA CHAT • INFORMASI", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Text(infoTitle.ifBlank { "Judul informasi update" }, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Versi minimum: " + minimumVersionName.ifBlank { "—" }, color = Mint, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Text(updateInfo.ifBlank { "Isi informasi update akan tampil di sini." }, color = Soft, fontSize = 12.sp, lineHeight = 17.sp)
                    if (chatLockEnabled) Text("Chat dikunci sampai aplikasi diperbarui.", color = Color(0xFFFFB0A8), fontSize = 11.sp)
                    Button(onClick = { showPreviewPopup = false }, modifier = Modifier.fillMaxWidth().height(42.dp), shape = RoundedCornerShape(14.dp)) {
                        Text("TUTUP PRATINJAU", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggle(title: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(description, color = Soft, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}


@Composable
private fun AdminReportsPanel(adminUid: String, onMessage: (String) -> Unit) {
    var reports by remember { mutableStateOf<List<com.google.firebase.firestore.DocumentSnapshot>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    DisposableEffect(Unit) {
        val reg = db.collection("reports")
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener { snap, error ->
                loading = false
                if (error != null) onMessage("Laporan: " + zoraErrorMessage(error, "Gagal memuat laporan."))
                else reports = snap?.documents.orEmpty()
            }
        onDispose { reg.remove() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.fillMaxWidth().zoraAdminGlass().padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("PUSAT LAPORAN PENGGUNA", color = Mint, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.2.sp)
            Text("Periksa laporan, tindak lanjuti, lalu tandai statusnya.", color = Soft, fontSize = 12.sp)
            Text("Jumlah laporan: ${reports.size}", color = Mint, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Mint)
        else if (reports.isEmpty()) Text("Belum ada laporan masuk.", color = Soft, fontSize = 13.sp)
        reports.forEach { report ->
            val status = report.getString("status").orEmpty()
            Column(Modifier.fillMaxWidth().zoraAdminGlass().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("LAPORAN #${report.id.take(8)}", color = Mint, fontWeight = FontWeight.Bold, fontSize = 10.sp, modifier = Modifier.weight(1f))
                    Text(when (status) { "open" -> "Baru"; "reviewed" -> "Ditinjau"; "closed" -> "Selesai"; else -> status }, color = Soft, fontSize = 10.sp)
                }
                Text("Akun dilaporkan: @${report.getString("targetUsername").orEmpty()}", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("ID akun: ${report.getString("targetUid").orEmpty()}", color = Soft, fontSize = 10.sp)
                Text("Pelapor: ${report.getString("reporterUid").orEmpty()}", color = Soft, fontSize = 10.sp)
                Text(report.getString("reason").orEmpty(), color = Color.White, fontSize = 12.sp)
                if (status != "closed") Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = status != "reviewed", onClick = {
                        db.collection("reports").document(report.id).update(mapOf(
                            "status" to "reviewed", "reviewedBy" to adminUid, "reviewedAt" to FieldValue.serverTimestamp()
                        )).addOnSuccessListener { onMessage("Laporan ditandai sudah ditinjau.") }
                            .addOnFailureListener { onMessage(zoraErrorMessage(it, "Gagal memperbarui laporan.")) }
                    }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text("TANDAI DITINJAU") }
                    Button(onClick = {
                        db.collection("reports").document(report.id).update(mapOf(
                            "status" to "closed", "reviewedBy" to adminUid, "reviewedAt" to FieldValue.serverTimestamp()
                        )).addOnSuccessListener { onMessage("Laporan ditutup.") }
                            .addOnFailureListener { onMessage(zoraErrorMessage(it, "Gagal menutup laporan.")) }
                    }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text("TUTUP LAPORAN") }
                }
            }
        }
    }
}

@Composable
private fun AdminChannelsPanel(adminUid: String, onMessage: (String) -> Unit) {
    var channels by remember { mutableStateOf<List<com.google.firebase.firestore.DocumentSnapshot>>(emptyList()) }
    var posts by remember { mutableStateOf<List<com.google.firebase.firestore.DocumentSnapshot>>(emptyList()) }
    var selectedId by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf("") }
    var editingPostId by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val reg = db.collection("channels").orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null) onMessage("Saluran: " + zoraErrorMessage(error, "Gagal memuat saluran."))
                else channels = snap?.documents.orEmpty()
            }
        onDispose { reg.remove() }
    }
    DisposableEffect(selectedId) {
        if (selectedId.isBlank()) {
            posts = emptyList()
            onDispose { }
        } else {
            val reg = db.collection("channels").document(selectedId).collection("posts")
                .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .addSnapshotListener { snap, error ->
                    if (error != null) onMessage("Pembaruan saluran: " + zoraErrorMessage(error, "Gagal memuat pembaruan."))
                    else posts = snap?.documents.orEmpty()
                }
            onDispose { reg.remove() }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.fillMaxWidth().zoraAdminGlass().padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("BUAT / EDIT SALURAN", color = Mint, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.2.sp)
            OutlinedTextField(title, { title = it.take(60) }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Nama saluran") }, singleLine = true)
            OutlinedTextField(description, { description = it.take(240) }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Deskripsi") }, minLines = 2)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy && title.isNotBlank() && selectedId.isBlank(), onClick = {
                    busy = true
                    val ref = db.collection("channels").document()
                    ref.set(mapOf("ownerUid" to adminUid, "ownerUsername" to "zora_admin",
                        "title" to title.trim(), "description" to description.trim(),
                        "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()))
                        .addOnSuccessListener { busy = false; selectedId = ref.id; onMessage("Saluran berhasil dibuat.") }
                        .addOnFailureListener { busy = false; onMessage(zoraErrorMessage(it, "Gagal membuat saluran.")) }
                }, modifier = Modifier.weight(1f)) { Text("BUAT") }
                Button(enabled = !busy && selectedId.isNotBlank() && title.isNotBlank(), onClick = {
                    busy = true
                    db.collection("channels").document(selectedId).update(mapOf(
                        "title" to title.trim(), "description" to description.trim(),
                        "updatedAt" to FieldValue.serverTimestamp()))
                        .addOnSuccessListener { busy = false; onMessage("Informasi saluran diperbarui.") }
                        .addOnFailureListener { busy = false; onMessage(zoraErrorMessage(it, "Gagal mengedit saluran.")) }
                }, modifier = Modifier.weight(1f)) { Text("SIMPAN EDIT") }
            }
            if (selectedId.isNotBlank()) TextButton(onClick = {
                selectedId = ""; title = ""; description = ""; draft = ""; editingPostId = ""
            }) { Text("SALURAN BARU / BATAL PILIH", color = Mint) }
        }

        Column(Modifier.fillMaxWidth().zoraAdminGlass().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("DAFTAR SALURAN", color = Mint, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.2.sp)
            if (channels.isEmpty()) Text("Belum ada saluran.", color = Soft, fontSize = 12.sp)
            channels.forEach { item ->
                TextButton(onClick = {
                    selectedId = item.id
                    title = item.getString("title").orEmpty()
                    description = item.getString("description").orEmpty()
                    draft = ""; editingPostId = ""
                }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(item.getString("title").orEmpty(), modifier = Modifier.weight(1f), color = Color.White)
                        Text(if (selectedId == item.id) "DIPILIH" else "EDIT", color = Mint, fontSize = 10.sp)
                    }
                }
            }
        }

        if (selectedId.isNotBlank()) {
            Column(Modifier.fillMaxWidth().zoraAdminGlass().padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(if (editingPostId.isBlank()) "KIRIM PEMBARUAN" else "EDIT PEMBARUAN", color = Mint,
                    fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.2.sp)
                OutlinedTextField(draft, { draft = it.take(4000) }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Tulis pesan saluran") }, minLines = 3)
                Button(enabled = !busy && draft.isNotBlank(), onClick = {
                    busy = true
                    val channelRef = db.collection("channels").document(selectedId)
                    val done: (String) -> Unit = { onMessage(it); busy = false; draft = ""; editingPostId = "" }
                    val fail: (Exception) -> Unit = { busy = false; onMessage(zoraErrorMessage(it, "Gagal menyimpan pembaruan.")) }
                    if (editingPostId.isBlank()) {
                        channelRef.collection("posts").add(mapOf("adminUid" to adminUid, "text" to draft.trim(),
                            "createdAt" to FieldValue.serverTimestamp(), "editedAt" to null))
                            .addOnSuccessListener { done("Pembaruan berhasil dikirim.") }.addOnFailureListener(fail)
                    } else {
                        channelRef.collection("posts").document(editingPostId).update(mapOf(
                            "text" to draft.trim(), "editedAt" to FieldValue.serverTimestamp()))
                            .addOnSuccessListener { done("Pembaruan berhasil diedit.") }.addOnFailureListener(fail)
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text(if (editingPostId.isBlank()) "KIRIM PEMBARUAN" else "SIMPAN EDIT") }
                if (editingPostId.isNotBlank()) TextButton(onClick = { editingPostId = ""; draft = "" }) {
                    Text("BATAL EDIT", color = Soft)
                }
                Divider(color = Color(0xFF354779))
                Text("RIWAYAT PEMBARUAN", color = Mint, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                if (posts.isEmpty()) Text("Belum ada pesan.", color = Soft, fontSize = 12.sp)
                posts.forEach { post ->
                    Column(Modifier.fillMaxWidth().zoraAdminGlass().padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(post.getString("text").orEmpty(), color = Color.White, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { editingPostId = post.id; draft = post.getString("text").orEmpty() }) {
                                Text("EDIT", color = Mint, fontSize = 10.sp)
                            }
                            TextButton(onClick = {
                                post.reference.delete().addOnSuccessListener { onMessage("Pembaruan dihapus.") }
                                    .addOnFailureListener { onMessage(zoraErrorMessage(it, "Gagal menghapus pembaruan.")) }
                            }) { Text("HAPUS", color = Color(0xFFFFA5A5), fontSize = 10.sp) }
                        }
                    }
                }
            }
        }
    }
}
