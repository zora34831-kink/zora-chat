package com.zora.chat

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

private val Ink = Color(0xFF07151C)
private val Panel = Color(0xFF102630)
private val Panel2 = Color(0xFF183641)
private val Mint = Color(0xFF86E3CF)
private val Soft = Color(0xFFB5C9C9)
private val White = Color(0xFFF1F8F6)
private val db get() = FirebaseFirestore.getInstance()

data class ZoraUser(
    val uid: String = "",
    val username: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val verified: Boolean = false,
    val online: Boolean = false,
    val lastSeen: Timestamp? = null
)

data class ChatPreview(
    val id: String,
    val memberIds: List<String>,
    val lastMessage: String,
    val lastSenderId: String,
    val updatedAt: Timestamp?,
    val other: ZoraUser?
)

data class ChatMessage(
    val id: String,
    val text: String,
    val senderId: String,
    val createdAt: Timestamp?,
    val readBy: List<String>
)

private data class AppUpdateConfig(
    val keterangan: String,
    val updateInfo: String,
    val updateLink: String,
    val minimumVersionName: String,
    val minimumVersionCode: Long,
    val popupEnabled: Boolean,
    val chatLockEnabled: Boolean
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ZoraChatApp(this) }
    }
}

@Composable
private fun ZoraChatApp(activity: ComponentActivity) {
    val auth = remember { FirebaseAuth.getInstance() }
    var signedUser by remember { mutableStateOf(auth.currentUser) }
    var profile by remember { mutableStateOf<ZoraUser?>(null) }
    var profileChecked by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var selectedChat by remember { mutableStateOf<ChatPreview?>(null) }
    var tab by remember { mutableStateOf("chat") }
    var updateConfig by remember { mutableStateOf<AppUpdateConfig?>(null) }
    var updateConfigChecked by remember { mutableStateOf(false) }
    var updatePopupDismissed by remember { mutableStateOf(false) }
    val currentVersionCode = remember {
        try {
            val packageInfo = activity.packageManager.getPackageInfo(activity.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) packageInfo.longVersionCode else packageInfo.versionCode.toLong()
        } catch (_: Exception) { 1L }
    }
    val webClientIdRes = remember { activity.resources.getIdentifier("default_web_client_id", "string", activity.packageName) }

    val signInLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            try {
                val account = GoogleSignIn.getSignedInAccountFromIntent(result.data).getResult(ApiException::class.java)
                val token = account.idToken
                if (token.isNullOrBlank()) {
                    notice = "Token Google belum tersedia. Periksa konfigurasi OAuth Firebase."
                } else {
                    val credential = GoogleAuthProvider.getCredential(token, null)
                    auth.signInWithCredential(credential)
                        .addOnSuccessListener { signedUser = it.user; profileChecked = false; notice = "" }
                        .addOnFailureListener { notice = it.localizedMessage ?: "Login gagal." }
                }
            } catch (e: Exception) {
                notice = e.localizedMessage ?: "Login Google gagal."
            }
        }
    }

    DisposableEffect(signedUser?.uid) {
        val uid = signedUser?.uid
        if (uid == null) {
            profile = null
            profileChecked = true
            onDispose { }
        } else {
            profileChecked = false
            val registration = db.collection("users").document(uid).addSnapshotListener { snap, error ->
                if (error != null) {
                    notice = error.localizedMessage ?: "Gagal memuat profil."
                    profileChecked = true
                } else {
                    profile = if (snap != null && snap.exists()) {
                        ZoraUser(
                            uid = uid,
                            username = snap.getString("username").orEmpty(),
                            displayName = snap.getString("displayName").orEmpty(),
                            photoUrl = snap.getString("photoUrl").orEmpty(),
                            verified = snap.getBoolean("verified") == true,
                            online = snap.getBoolean("online") == true,
                            lastSeen = snap.getTimestamp("lastSeen")
                        )
                    } else null
                    profileChecked = true
                }
            }
            onDispose { registration.remove() }
        }
    }

    DisposableEffect(signedUser?.uid) {
        val uid = signedUser?.uid
        if (uid == null) {
            updateConfig = null
            updateConfigChecked = true
            updatePopupDismissed = false
            onDispose { }
        } else {
            updateConfigChecked = false
            val registration = db.collection("app_config").document("update").addSnapshotListener { snap, error ->
                if (error != null) {
                    notice = error.localizedMessage ?: "Gagal memeriksa informasi update."
                    updateConfig = null
                } else {
                    updateConfig = if (snap != null && snap.exists()) {
                        AppUpdateConfig(
                            keterangan = snap.getString("keterangan").orEmpty(),
                            updateInfo = snap.getString("updateInfo").orEmpty(),
                            updateLink = snap.getString("updateLink").orEmpty(),
                            minimumVersionName = snap.getString("minimumVersionName").orEmpty(),
                            minimumVersionCode = snap.getLong("minimumVersionCode") ?: 1L,
                            popupEnabled = snap.getBoolean("popupEnabled") ?: true,
                            chatLockEnabled = snap.getBoolean("chatLockEnabled") ?: true
                        )
                    } else null
                    updatePopupDismissed = false
                }
                updateConfigChecked = true
            }
            onDispose { registration.remove() }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Mint, onPrimary = Ink, background = Ink, surface = Panel,
        onBackground = White, onSurface = White, secondary = Soft
    )) {
        Surface(Modifier.fillMaxSize(), color = Ink) {
            Box(Modifier.fillMaxSize()) {
            val outdated = updateConfig != null && currentVersionCode < updateConfig!!.minimumVersionCode
            when {
                signedUser == null -> SignInScreen(
                    message = notice,
                    canStart = webClientIdRes != 0,
                    onSignIn = {
                        if (webClientIdRes == 0) notice = "Google OAuth belum aktif. Tambahkan SHA-1 aplikasi di Firebase, aktifkan Google Sign-In, lalu unduh ulang google-services.json."
                        else {
                            val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                                .requestEmail().requestIdToken(activity.getString(webClientIdRes)).build()
                            signInLauncher.launch(GoogleSignIn.getClient(activity, options).signInIntent)
                        }
                    }
                )
                signedUser != null && !updateConfigChecked -> LoadingScreen()
                signedUser != null && outdated && updateConfig?.chatLockEnabled == true -> UpdateRequiredScreen(
                    config = updateConfig!!,
                    currentVersionCode = currentVersionCode,
                    onUpdate = { openUpdateLink(activity, updateConfig?.updateLink.orEmpty()) }
                )
                !profileChecked -> LoadingScreen()
                profile == null || profile?.username.isNullOrBlank() -> UsernameScreen(
                    suggestedName = signedUser?.displayName.orEmpty(),
                    message = notice,
                    onCreate = { username, displayName ->
                        notice = "Menyimpan username..."
                        val uid = signedUser?.uid ?: return@UsernameScreen
                        val clean = username.trim().lowercase()
                        val userRef = db.collection("users").document(uid)
                        val nameRef = db.collection("usernames").document(clean)
                        db.runTransaction { tx ->
                            val existing = tx.get(nameRef)
                            if (existing.exists()) throw IllegalStateException("Username sudah dipakai.")
                            tx.set(nameRef, mapOf("uid" to uid, "username" to clean))
                            tx.set(userRef, mapOf(
                                "uid" to uid, "username" to clean,
                                "displayName" to displayName.trim().ifBlank { signedUser?.displayName ?: clean },
                                "photoUrl" to (signedUser?.photoUrl?.toString() ?: ""),
                                "verified" to false, "online" to true,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "lastSeen" to FieldValue.serverTimestamp()
                            ))
                        }.addOnSuccessListener { notice = "" }
                            .addOnFailureListener { notice = it.message ?: "Tidak bisa membuat username." }
                    }
                )
                selectedChat != null -> ChatScreen(
                    me = profile!!,
                    chat = selectedChat!!,
                    onBack = { selectedChat = null }
                )
                else -> HomeScreen(
                    me = profile!!,
                    selectedTab = tab,
                    onTab = { tab = it },
                    onOpenChat = { selectedChat = it },
                    onSignOut = {
                        db.collection("users").document(profile!!.uid).update(
                            mapOf("online" to false, "lastSeen" to FieldValue.serverTimestamp())
                        )
                        auth.signOut()
                        GoogleSignIn.getClient(activity, GoogleSignInOptions.DEFAULT_SIGN_IN).signOut()
                        signedUser = null
                        profile = null
                        selectedChat = null
                    }
                )
            }
            if (signedUser != null && outdated && updateConfig?.popupEnabled == true && !updatePopupDismissed) {
                AlertDialog(
                    onDismissRequest = { updatePopupDismissed = true },
                    title = { Text(updateConfig?.keterangan?.ifBlank { "Update ZORA CHAT" } ?: "Update ZORA CHAT") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Versi terbaru: ${updateConfig?.minimumVersionName.orEmpty()}")
                            Text(updateConfig?.updateInfo.orEmpty())
                            if (updateConfig?.chatLockEnabled == true) {
                                Text("Chat akan tetap terkunci sampai aplikasi diperbarui.")
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { openUpdateLink(activity, updateConfig?.updateLink.orEmpty()) }) {
                            Text("UPDATE SEKARANG")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { updatePopupDismissed = true }) { Text("NANTI") }
                    }
                )
            }
            }
        }
    }
}

private fun openUpdateLink(activity: ComponentActivity, link: String) {
    if (link.startsWith("https://") || link.startsWith("http://")) {
        try { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) } catch (_: Exception) { }
    }
}

@Composable
private fun UpdateRequiredScreen(
    config: AppUpdateConfig,
    currentVersionCode: Long,
    onUpdate: () -> Unit
) {
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF15333D), Ink)))
            .padding(26.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("ZORA CHAT", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
        Spacer(Modifier.height(22.dp))
        Text("UPDATE DIPERLUKAN", color = White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(10.dp))
        Text(config.keterangan.ifBlank { "Versi aplikasi sudah tidak didukung." }, color = Soft, fontSize = 14.sp)
        Spacer(Modifier.height(18.dp))
        Column(
            Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("CHAT TERKUNCI", color = Color(0xFFFFC18B), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("Versi terpasang: kode $currentVersionCode", color = Soft, fontSize = 12.sp)
            Text("Versi minimum: ${config.minimumVersionName} (kode ${config.minimumVersionCode})", color = White, fontSize = 13.sp)
            Text(config.updateInfo, color = Soft, fontSize = 13.sp)
        }
        Spacer(Modifier.height(22.dp))
        Button(onClick = onUpdate, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
            Text("UPDATE SEKARANG", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Text("Setelah update, buka kembali ZORA CHAT untuk pemeriksaan versi.", color = Soft, fontSize = 11.sp)
    }
}

@Composable
private fun SignInScreen(message: String, canStart: Boolean, onSignIn: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF173A3B), Ink, Color(0xFF081017))))
            .padding(horizontal = 26.dp, vertical = 34.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ZORA", color = Mint, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 6.sp)
            Text("CHAT", color = White, fontSize = 48.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
            Text("Percakapan yang terasa lebih personal.", color = Soft, fontSize = 15.sp)
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Panel.copy(alpha = .94f)).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Mulai dari sini", fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text("Masuk dengan Google, buat username unik, lalu temukan teman untuk memulai percakapan.", color = Soft, fontSize = 14.sp)
            Button(onClick = onSignIn, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp)) {
                Text("Lanjutkan dengan Google", fontWeight = FontWeight.SemiBold)
            }
            if (message.isNotBlank()) Text(message, color = Color(0xFFFFC4A8), fontSize = 12.sp)
            if (!canStart) Text("Konfigurasi Google OAuth perlu diselesaikan di Firebase.", color = Soft, fontSize = 11.sp)
        }
        Text("ZORA CHAT  •  PRIVATE BY DESIGN", color = Color(0xFF789196), fontSize = 10.sp, letterSpacing = 1.4.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun LoadingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            CircularProgressIndicator(color = Mint)
            Text("Menyiapkan ruang ZORA...", color = Soft)
        }
    }
}

@Composable
private fun UsernameScreen(suggestedName: String, message: String, onCreate: (String, String) -> Unit) {
    var username by remember { mutableStateOf(suggestedName.lowercase().replace(Regex("[^a-z0-9_]"), "").take(18)) }
    var displayName by remember { mutableStateOf(suggestedName) }
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF173A3B), Ink))).padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("IDENTITAS ZORA", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Spacer(Modifier.height(12.dp))
        Text("Pilih username kamu", color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Username dipakai orang lain untuk menemukan dan menghubungi kamu.", color = Soft)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(value = displayName, onValueChange = { displayName = it.take(32) }, label = { Text("Nama tampilan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = username, onValueChange = { username = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }.take(20) },
            label = { Text("Username") }, leadingIcon = { Text("@", color = Mint) }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Text("3–20 karakter • huruf, angka, garis bawah", color = Soft, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = { if (username.length >= 3) onCreate(username, displayName) },
            enabled = username.length >= 3,
            modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(17.dp)
        ) { Text("Buat identitas") }
        if (message.isNotBlank()) Text(message, color = Color(0xFFFFC4A8), fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun HomeScreen(
    me: ZoraUser,
    selectedTab: String,
    onTab: (String) -> Unit,
    onOpenChat: (ChatPreview) -> Unit,
    onSignOut: () -> Unit
) {
    var chats by remember { mutableStateOf<List<ChatPreview>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var search by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<ZoraUser>>(emptyList()) }
    var searchMessage by remember { mutableStateOf("") }

    DisposableEffect(me.uid) {
        val reg = db.collection("chats").whereArrayContains("memberIds", me.uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null) { searchMessage = error.localizedMessage ?: "Gagal memuat chat."; loading = false }
                else {
                    val docs = snap?.documents.orEmpty()
                    if (docs.isEmpty()) { chats = emptyList(); loading = false }
                    else {
                        val ids = docs.mapNotNull { d -> (d.get("memberIds") as? List<*>)?.filterIsInstance<String>()?.firstOrNull { it != me.uid } }
                        val userRegs = ids.distinct().map { uid ->
                            db.collection("users").document(uid).get()
                        }
                        com.google.android.gms.tasks.Tasks.whenAllSuccess<com.google.firebase.firestore.DocumentSnapshot>(userRegs)
                            .addOnSuccessListener { userDocs ->
                                val map = userDocs.associateBy { it.id }
                                chats = docs.map { d ->
                                    val members = (d.get("memberIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
                                    val otherId = members.firstOrNull { it != me.uid }.orEmpty()
                                    val u = map[otherId]
                                    ChatPreview(
                                        id = d.id, memberIds = members,
                                        lastMessage = d.getString("lastMessage").orEmpty(),
                                        lastSenderId = d.getString("lastSenderId").orEmpty(),
                                        updatedAt = d.getTimestamp("updatedAt"),
                                        other = if (u != null && u.exists()) ZoraUser(
                                            uid = u.id, username = u.getString("username").orEmpty(),
                                            displayName = u.getString("displayName").orEmpty(),
                                            photoUrl = u.getString("photoUrl").orEmpty(),
                                            verified = u.getBoolean("verified") == true,
                                            online = u.getBoolean("online") == true,
                                            lastSeen = u.getTimestamp("lastSeen")
                                        ) else null
                                    )
                                }
                                loading = false
                            }.addOnFailureListener { loading = false }
                    }
                }
            }
        onDispose { reg.remove() }
    }

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF102B31), Ink)))) {
        Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 18.dp, top = 22.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("ZORA", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Text(if (selectedTab == "chat") "Pesan" else "Temukan teman", color = White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.size(42.dp).clip(CircleShape).background(Panel2), contentAlignment = Alignment.Center) {
                Text(me.displayName.take(1).uppercase().ifBlank { "Z" }, color = Mint, fontWeight = FontWeight.Bold)
            }
        }
        Row(Modifier.padding(horizontal = 18.dp).clip(RoundedCornerShape(18.dp)).background(Panel.copy(alpha = .9f)).padding(4.dp)) {
            listOf("chat" to "Pesan", "search" to "Cari").forEach { (key, label) ->
                Box(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (selectedTab == key) Panel2 else Color.Transparent)
                    .clickable { onTab(key) }.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                    Text(label, color = if (selectedTab == key) Mint else Soft, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }
        if (selectedTab == "search") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                OutlinedTextField(
                    value = search, onValueChange = { search = it.removePrefix("@").take(20); searchMessage = "" },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Cari username") },
                    leadingIcon = { Text("@", color = Mint) },
                    trailingIcon = { Text("Cari", color = Mint, modifier = Modifier.clickable {
                        val q = search.trim().lowercase()
                        if (q.length < 3) searchMessage = "Masukkan minimal 3 karakter."
                        else db.collection("users").whereEqualTo("username", q).limit(10).get()
                            .addOnSuccessListener { snap ->
                                results = snap.documents.filter { it.id != me.uid }.map { d ->
                                    ZoraUser(d.id, d.getString("username").orEmpty(), d.getString("displayName").orEmpty(),
                                        d.getString("photoUrl").orEmpty(), d.getBoolean("verified") == true,
                                        d.getBoolean("online") == true, d.getTimestamp("lastSeen"))
                                }
                                searchMessage = if (results.isEmpty()) "Username tidak ditemukan." else ""
                            }.addOnFailureListener { searchMessage = it.localizedMessage ?: "Pencarian gagal." }
                    }.padding(8.dp)) }
                )
                if (searchMessage.isNotBlank()) Text(searchMessage, color = Soft, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                LazyColumn(contentPadding = PaddingValues(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(results, key = { it.uid }) { user ->
                        UserRow(user) {
                            val members = listOf(me.uid, user.uid).sorted()
                            val chatId = members.joinToString("_")
                            val chat = ChatPreview(chatId, members, "", "", null, user)
                            db.collection("chats").document(chatId).set(
                                mapOf("memberIds" to members, "updatedAt" to FieldValue.serverTimestamp()),
                                com.google.firebase.firestore.SetOptions.merge()
                            ).addOnSuccessListener { onOpenChat(chat) }
                                .addOnFailureListener { searchMessage = it.localizedMessage ?: "Tidak bisa membuka chat." }
                        }
                    }
                }
            }
        } else {
            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Mint) }
            } else if (chats.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("✦", color = Mint, fontSize = 34.sp)
                        Text("Belum ada percakapan", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("Cari username teman untuk memulai obrolan pertama.", color = Soft, fontSize = 13.sp)
                        Text("TEMUKAN TEMAN", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onTab("search") }.padding(10.dp))
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    items(chats, key = { it.id }) { chat ->
                        if (chat.other != null) ChatRow(chat, me.uid) { onOpenChat(chat) }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f, fill = false))
        Row(Modifier.fillMaxWidth().background(Panel.copy(alpha = .95f)).padding(horizontal = 24.dp, vertical = 13.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("@${me.username}", color = Soft, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text("Keluar", color = Mint, fontSize = 12.sp, modifier = Modifier.clickable { onSignOut() }.padding(5.dp))
        }
    }
}


@Composable
private fun VerifiedBadge() {
    Canvas(Modifier.size(17.dp)) {
        val d = size.minDimension
        drawCircle(color = Color(0xFF2589F5), radius = d / 2f)
        val tick = Path().apply {
            moveTo(d * 0.25f, d * 0.52f)
            lineTo(d * 0.43f, d * 0.69f)
            lineTo(d * 0.76f, d * 0.33f)
        }
        drawPath(
            path = tick,
            color = Color.White,
            style = Stroke(width = d * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun UserRow(user: ZoraUser, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Panel).clickable { onClick() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(user.displayName, user.online)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(user.displayName.ifBlank { user.username }, color = White, fontWeight = FontWeight.SemiBold)
                if (user.verified) VerifiedBadge()
            }
            Text("@${user.username}", color = Soft, fontSize = 12.sp)
        }
        Text("CHAT  ↗", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ChatRow(chat: ChatPreview, myUid: String, onClick: () -> Unit) {
    val user = chat.other ?: return
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(Panel).clickable { onClick() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(user.displayName, user.online)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(user.displayName.ifBlank { user.username }, color = White, fontWeight = FontWeight.SemiBold)
                if (user.verified) VerifiedBadge()
            }
            Text(if (chat.lastMessage.isBlank()) "Mulai percakapan" else chat.lastMessage, color = Soft, fontSize = 12.sp, maxLines = 1)
        }
        if (chat.lastSenderId == myUid && chat.lastMessage.isNotBlank()) Text("✓", color = Mint, fontSize = 12.sp)
    }
}

@Composable
private fun Avatar(name: String, online: Boolean) {
    Box {
        Box(Modifier.size(48.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF28534F), Color(0xFF1B3444)))), contentAlignment = Alignment.Center) {
            Text(name.take(1).uppercase().ifBlank { "Z" }, color = Mint, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        if (online) Box(Modifier.align(Alignment.BottomEnd).size(11.dp).clip(CircleShape).background(Mint))
    }
}

@Composable
private fun ChatScreen(me: ZoraUser, chat: ChatPreview, onBack: () -> Unit) {
    var other by remember { mutableStateOf(chat.other) }
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(chat.id) {
        if (other == null) {
            val otherId = chat.memberIds.firstOrNull { it != me.uid }
            if (otherId != null) db.collection("users").document(otherId).get().addOnSuccessListener { d ->
                if (d.exists()) other = ZoraUser(d.id, d.getString("username").orEmpty(), d.getString("displayName").orEmpty(),
                    d.getString("photoUrl").orEmpty(), d.getBoolean("verified") == true, d.getBoolean("online") == true, d.getTimestamp("lastSeen"))
            }
        }
    }
    DisposableEffect(chat.id) {
        val reg = db.collection("chats").document(chat.id).collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, e ->
                if (e != null) error = e.localizedMessage ?: "Gagal memuat pesan."
                else {
                    messages = snap?.documents.orEmpty().map { d ->
                        ChatMessage(d.id, d.getString("text").orEmpty(), d.getString("senderId").orEmpty(),
                            d.getTimestamp("createdAt"), (d.get("readBy") as? List<*>)?.filterIsInstance<String>().orEmpty())
                    }
                    if (messages.isNotEmpty()) db.collection("chats").document(chat.id).collection("messages")
                        .whereNotEqualTo("senderId", me.uid).get().addOnSuccessListener { unseen ->
                            unseen.documents.forEach { d ->
                                val read = (d.get("readBy") as? List<*>)?.filterIsInstance<String>().orEmpty()
                                if (!read.contains(me.uid)) d.reference.update("readBy", FieldValue.arrayUnion(me.uid))
                            }
                        }
                }
            }
        onDispose { reg.remove() }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF102B31), Ink)))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = Mint, fontSize = 34.sp, modifier = Modifier.clickable { onBack() }.padding(horizontal = 8.dp))
            Avatar(other?.displayName.orEmpty(), other?.online == true)
            Column(Modifier.weight(1f).padding(start = 11.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(other?.displayName?.ifBlank { other?.username ?: "Percakapan" } ?: "Percakapan", color = White, fontWeight = FontWeight.Bold)
                    if (other?.verified == true) VerifiedBadge()
                }
                Text(if (other?.online == true) "online" else "@${other?.username.orEmpty()}", color = Soft, fontSize = 11.sp)
            }
        }
        HorizontalDivider(color = Panel2)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(messages, key = { it.id }) { msg ->
                val mine = msg.senderId == me.uid
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Column(Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp)).background(if (mine) Color(0xFF24564F) else Panel).padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(msg.text, color = White, fontSize = 14.sp)
                        if (mine) Text(if (msg.readBy.any { it != me.uid }) "✓✓" else "✓", color = if (msg.readBy.any { it != me.uid }) Mint else Soft, fontSize = 10.sp, modifier = Modifier.align(Alignment.End).padding(top = 4.dp))
                    }
                }
            }
        }
        if (error.isNotBlank()) Text(error, color = Color(0xFFFFC4A8), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
        Row(Modifier.fillMaxWidth().background(Panel.copy(alpha = .96f)).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.Bottom) {
            OutlinedTextField(
                value = draft, onValueChange = { draft = it.take(4000) }, modifier = Modifier.weight(1f),
                placeholder = { Text("Tulis pesan...") }, shape = RoundedCornerShape(22.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                maxLines = 5
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    val text = draft.trim()
                    if (text.isNotEmpty() && !sending) {
                        sending = true
                        val chatRef = db.collection("chats").document(chat.id)
                        val messageRef = chatRef.collection("messages").document()
                        val payload = mapOf("text" to text, "senderId" to me.uid, "createdAt" to FieldValue.serverTimestamp(), "readBy" to listOf(me.uid))
                        db.runBatch { batch ->
                            batch.set(messageRef, payload)
                            batch.set(chatRef, mapOf(
                                "memberIds" to chat.memberIds,
                                "lastMessage" to text,
                                "lastSenderId" to me.uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            ), com.google.firebase.firestore.SetOptions.merge())
                        }.addOnSuccessListener { draft = ""; sending = false }
                            .addOnFailureListener { error = it.localizedMessage ?: "Pesan gagal dikirim."; sending = false }
                    }
                },
                enabled = draft.isNotBlank() && !sending, modifier = Modifier.height(52.dp), shape = RoundedCornerShape(18.dp)
            ) { Text(if (sending) "…" else "Kirim") }
        }
    }
}
