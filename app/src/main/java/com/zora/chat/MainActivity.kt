package com.zora.chat

import android.app.Activity
import android.media.MediaRecorder
import java.io.File
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.composed
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.messaging.FirebaseMessaging
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import java.util.Date
import java.text.SimpleDateFormat
import java.util.Locale

private val Ink = Color(0xFF080D1D)
private val Panel = Color(0xFF111A2D)
private val Panel2 = Color(0xFF202B43)
private val Mint = Color(0xFF7DD3FC)
private val Soft = Color(0xFFB7C8D8)
private val White = Color(0xFFF4F6FF)
private val LocalZoraBackdrop = staticCompositionLocalOf<Backdrop?> { null }

private fun Modifier.zoraGlassSurface(isDark: Boolean): Modifier = composed {
    val backdrop = LocalZoraBackdrop.current
    val shape = RoundedCornerShape(20.dp)
    val fill = Brush.linearGradient(
        if (isDark) listOf(Color(0xB9232E49), Color(0x99141D33), Color(0xB925304A))
        else listOf(Color(0xCFFFFFFF), Color(0xBCEAF5F8), Color(0xCFFFFFFF))
    )
    val edge = Brush.linearGradient(
        if (isDark) listOf(Color.White.copy(alpha = .26f), Mint.copy(alpha = .20f), Color.White.copy(alpha = .10f))
        else listOf(Color.White, Color(0xFF91C5CE).copy(alpha = .7f), Color.White.copy(alpha = .85f))
    )
    val glass = if (backdrop != null) {
        drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur(7.dp.toPx())
                lens(12.dp.toPx(), 15.dp.toPx())
            },
            onDrawSurface = { drawRect(fill) }
        )
    } else this.background(fill)
    glass.clip(shape).border(1.dp, edge, shape)
}

@Composable
private fun ZoraTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val backdrop = LocalZoraBackdrop.current
    val glassModifier = if (backdrop != null) Modifier.drawBackdrop(
        backdrop = backdrop,
        shape = { RoundedCornerShape(15.dp) },
        effects = {
            vibrancy()
            blur(5.dp.toPx())
            lens(8.dp.toPx(), 12.dp.toPx())
        },
        onDrawSurface = { drawRect(Color.White.copy(alpha = 0.08f)) }
    ).border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(15.dp)) else Modifier
    TextButton(
        onClick = onClick,
        modifier = modifier.then(glassModifier),
        enabled = enabled,
        content = content
    )
}
private val db get() = FirebaseFirestore.getInstance()

data class ZoraUser(
    val uid: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val photoUrl: String = "",
    val verified: Boolean = false,
    val online: Boolean = false,
    val lastSeen: Timestamp? = null,
    val accountStatus: String = "active",
    val suspensionReason: String = "",
    val suspendedUntil: Timestamp? = null,
    val restoredNotice: Boolean = false,
    val showOnline: Boolean = true,
    val showLastSeen: Boolean = true,
    val notificationEnabled: Boolean = true,
    val blockedUsers: List<String> = emptyList()
)

data class ChatPreview(
    val id: String,
    val memberIds: List<String>,
    val lastMessage: String,
    val lastSenderId: String,
    val updatedAt: Timestamp?,
    val other: ZoraUser?,
    val title: String = "",
    val isGroup: Boolean = false,
    val admins: List<String> = emptyList(),
    val unreadCount: Long = 0L,
    val archivedBy: List<String> = emptyList(),
    val mutedBy: List<String> = emptyList()
)

data class ChatMessage(
    val id: String,
    val text: String,
    val senderId: String,
    val createdAt: Timestamp?,
    val readBy: List<String>,
    val deletedFor: List<String> = emptyList(),
    val deliveredTo: List<String> = emptyList(),
    val deletedForAll: Boolean = false,
    val mediaUrl: String = "",
    val mediaType: String = "",
    val viewOnce: Boolean = false,
    val viewedBy: List<String> = emptyList(),
    val favoriteBy: List<String> = emptyList(),
    val replyToText: String = "",
    val replyToSender: String = "",
    val reactionBy: Map<String, String> = emptyMap(),
    val pinnedBy: List<String> = emptyList(),
    val edited: Boolean = false,
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, String> = emptyMap()
)

private fun parseZoraUser(doc: DocumentSnapshot): ZoraUser {
    // Read raw Firestore values defensively: typed getters can throw when an
    // old or malformed document stores a field with a different type.
    val privacy = doc.get("privacySettings") as? Map<*, *>
    val showOnline = privacy?.get("showOnline") as? Boolean ?: true
    val showLastSeen = privacy?.get("showLastSeen") as? Boolean ?: true
    val accountStatus = doc.get("accountStatus") as? String ?: "active"
    val suspendedUntil = doc.get("suspendedUntil") as? Timestamp
    val suspensionExpired = suspendedUntil?.toDate()?.time?.let { it <= System.currentTimeMillis() } == true
    return ZoraUser(
        uid = doc.id,
        username = doc.get("username") as? String ?: "",
        displayName = doc.get("displayName") as? String ?: "",
        bio = doc.get("bio") as? String ?: "",
        photoUrl = doc.get("photoUrl") as? String ?: "",
        verified = doc.get("verified") as? Boolean ?: false,
        online = (doc.get("online") as? Boolean ?: false) && showOnline,
        lastSeen = if (showLastSeen) doc.get("lastSeen") as? Timestamp else null,
        accountStatus = if (accountStatus == "suspended" && suspensionExpired) "active" else accountStatus,
        suspensionReason = doc.get("suspensionReason") as? String ?: "",
        suspendedUntil = suspendedUntil,
        restoredNotice = (doc.get("restoredNotice") as? Boolean)
            ?: (accountStatus == "suspended" && suspensionExpired),
        showOnline = showOnline,
        showLastSeen = showLastSeen,
        notificationEnabled = doc.get("notificationEnabled") as? Boolean ?: true,
        blockedUsers = (doc.get("blockedUsers") as? List<*>)?.filterIsInstance<String>().orEmpty()
    )
}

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
    private val presenceObserver = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) { updatePresence(true) }
        override fun onStop(owner: LifecycleOwner) { updatePresence(false) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Jangan tampilkan popup laporan proses berhenti kepada pengguna.
        // Diagnostik tetap dapat diperiksa melalui laporan sistem Android bila diperlukan.
        setContent { ZoraChatApp(this) }
    }

    override fun onDestroy() {
        // Startup presence observer is disabled during crash isolation.
        super.onDestroy()
    }    private fun updatePresence(online: Boolean) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val ref = FirebaseFirestore.getInstance().collection("users").document(uid)
        ref.get().addOnSuccessListener { doc ->
            if (!doc.exists()) return@addOnSuccessListener
            val privacy = doc.get("privacySettings") as? Map<*, *>
            val showOnline = privacy?.get("showOnline") as? Boolean ?: true
            val showLastSeen = privacy?.get("showLastSeen") as? Boolean ?: true
            val values = mutableMapOf<String, Any>("online" to (online && showOnline))
            if (showLastSeen) values["lastSeen"] = FieldValue.serverTimestamp()
            ref.update(values)
        }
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
    var startupTimedOut by remember { mutableStateOf(false) }
    var updatePopupDismissed by remember { mutableStateOf(false) }
    var updateSuccessShown by remember { mutableStateOf(false) }
    var incomingCallId by remember { mutableStateOf<String?>(null) }
    var incomingCallType by remember { mutableStateOf("audio") }
    var incomingCallerName by remember { mutableStateOf("") }
    var incomingCallerUid by remember { mutableStateOf("") }
    val currentVersionCode = remember {
        try {
            val packageInfo = activity.packageManager.getPackageInfo(activity.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) packageInfo.longVersionCode else packageInfo.versionCode.toLong()
        } catch (_: Exception) { 1L }
    }
    val webClientIdRes = remember { activity.resources.getIdentifier("default_web_client_id", "string", activity.packageName) }
    val currentVersionName = remember { try { activity.packageManager.getPackageInfo(activity.packageName, 0).versionName ?: "Tidak diketahui" } catch (_: Exception) { "Tidak diketahui" } }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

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
                        .addOnFailureListener { notice = zoraErrorMessage(it, "Login gagal.") }
                }
            } catch (e: Exception) {
                notice = zoraErrorMessage(e, "Login Google gagal.")
            }
        }
    }

    LaunchedEffect(signedUser?.uid) {
        if (signedUser != null && Build.VERSION.SDK_INT >= 33
            && ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(signedUser?.uid, profile?.uid) {
        val uid = signedUser?.uid
        if (uid != null && profile?.uid == uid) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                val userRef = db.collection("users").document(uid)
                userRef.collection("private").document("device").set(
                    mapOf("fcmToken" to token, "updatedAt" to FieldValue.serverTimestamp()),
                    com.google.firebase.firestore.SetOptions.merge()
                )
                userRef.update("fcmToken", FieldValue.delete())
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
                    notice = zoraErrorMessage(error, "Gagal memuat profil.")
                    profileChecked = true
                } else {
                    if (snap != null && snap.exists()) {
                        val privacy = snap.get("privacySettings") as? Map<*, *>
                        val showOnline = privacy?.get("showOnline") as? Boolean ?: true
                        val foreground = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                        if (foreground && showOnline && (snap.get("online") as? Boolean) != true) {
                            db.collection("users").document(uid).update("online", true)
                        }
                    }
                    profile = if (snap != null && snap.exists()) {
                        try { parseZoraUser(snap) } catch (e: Exception) {
                            notice = "Data profil tidak valid: ${e.message ?: "periksa data akun"}"
                            null
                        }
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
            updateSuccessShown = false
            onDispose { }
        } else {
            updateConfigChecked = false
            val registration = db.collection("app_config").document("update").addSnapshotListener { snap, error ->
                if (error != null) {
                    notice = zoraErrorMessage(error, "Gagal memeriksa informasi update.")
                    updateConfig = null
                } else {
                    updateConfig = if (snap != null && snap.exists()) {
                        AppUpdateConfig(
                            keterangan = snap.get("keterangan") as? String ?: "",
                            updateInfo = snap.get("updateInfo") as? String ?: "",
                            updateLink = snap.get("updateLink") as? String ?: "",
                            minimumVersionName = snap.get("minimumVersionName") as? String ?: "",
                            minimumVersionCode = (snap.get("minimumVersionCode") as? Number)?.toLong() ?: 1L,
                            popupEnabled = snap.get("popupEnabled") as? Boolean ?: true,
                            chatLockEnabled = snap.get("chatLockEnabled") as? Boolean ?: true
                        )
                    } else null
                    updatePopupDismissed = false
                    updateSuccessShown = false
                }
                updateConfigChecked = true
            }
            onDispose { registration.remove() }
        }
    }

    DisposableEffect(signedUser?.uid) {
        val uid = signedUser?.uid
        if (uid == null) {
            incomingCallId = null
            onDispose { }
        } else {
            val reg = db.collection("calls").whereEqualTo("receiverId", uid).limit(10)
                .addSnapshotListener { snap, error ->
                    if (error == null) {
                        val invite = snap?.documents?.firstOrNull { it.get("status") == "ringing" }
                        if (invite != null && incomingCallId != invite.id) {
                            incomingCallId = invite.id
                            incomingCallType = invite.get("type") as? String ?: "audio"
                            incomingCallerUid = invite.get("callerId") as? String ?: ""
                            if (incomingCallerUid.isNotBlank()) {
                                db.collection("users").document(incomingCallerUid).get().addOnSuccessListener { caller ->
                                    incomingCallerName = (caller.get("displayName") as? String).orEmpty().ifBlank { (caller.get("username") as? String).orEmpty() }
                                }
                            }
                        } else if (invite == null) incomingCallId = null
                    }
                }
            onDispose { reg.remove() }
        }
    }

    DisposableEffect(signedUser?.uid) {
        startupTimedOut = false
        val timeoutHandler = Handler(Looper.getMainLooper())
        val timeoutTask = Runnable {
            if (signedUser != null && (!profileChecked || !updateConfigChecked)) {
                startupTimedOut = true
            }
        }
        if (signedUser != null) timeoutHandler.postDelayed(timeoutTask, 12000L)
        onDispose {
            timeoutHandler.removeCallbacks(timeoutTask)
        }
    }

    var themeMode by remember { mutableStateOf(activity.getSharedPreferences("zora_preferences", 0).getString("theme", "system") ?: "system") }
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val isDark = when (themeMode) { "dark" -> true; "light" -> false; else -> systemDark }
    val pageBg = if (isDark) Ink else Color(0xFFF3F7FA)
    val panelBg = if (isDark) Panel else Color.White
    val textMain = if (isDark) White else Color(0xFF14283B)
    val textMuted = if (isDark) Soft else Color(0xFF627789)
    MaterialTheme(colorScheme = if (isDark) darkColorScheme(
        primary = Mint, onPrimary = Ink, background = Ink, surface = Panel,
        onBackground = White, onSurface = White, secondary = Soft
    ) else lightColorScheme(
        primary = Color(0xFF477FB5), onPrimary = Color.White, background = pageBg,
        surface = panelBg, onBackground = textMain, onSurface = textMain,
        secondary = Color(0xFF527080)
    )) {
        Surface(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding(), color = pageBg) {
            Box(Modifier.fillMaxSize()) {
            val outdated = updateConfig != null && currentVersionCode < updateConfig!!.minimumVersionCode
            when {
                signedUser != null && startupTimedOut -> Column(
                    modifier = Modifier.fillMaxSize().padding(28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("ZORA CHAT BELUM SIAP", style = MaterialTheme.typography.titleLarge, color = textMain)
                    Spacer(Modifier.height(10.dp))
                    Text("Koneksi ke layanan ZORA belum memberikan respons. Periksa koneksi internet, lalu coba lagi.", color = textMuted)
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = { activity.recreate() }) { Text("COBA LAGI") }
                }
                signedUser == null -> SignInScreen(
                    isDark = isDark,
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
                signedUser != null && !updateConfigChecked -> LoadingScreen(isDark)
                signedUser != null && outdated && updateConfig?.chatLockEnabled == true -> UpdateRequiredScreen(
                    config = updateConfig!!,
                    currentVersionCode = currentVersionCode,
                    isDark = isDark,
                    onUpdate = { openUpdateLink(activity, updateConfig?.updateLink.orEmpty()) }
                )
                !profileChecked -> LoadingScreen(isDark)
                profile != null && (profile!!.accountStatus == "blocked" || profile!!.accountStatus == "suspended") -> AccountStatusScreen(
                    me = profile!!,
                    isDark = isDark,
                    onAppeal = { appealText ->
                        val uid = profile!!.uid
                        val appealRef = db.collection("appeals").document(uid)
                        db.runTransaction { tx ->
                            val existing = tx.get(appealRef)
                            if (existing.exists()) throw IllegalStateException("Banding untuk akun ini sudah pernah dikirim.")
                            tx.set(appealRef, mapOf(
                                "uid" to uid, "username" to profile!!.username, "message" to appealText.trim(),
                                "status" to "pending", "createdAt" to FieldValue.serverTimestamp()
                            ))
                        }.addOnSuccessListener { notice = "Banding berhasil dikirim. Pengiriman ulang dikunci." }
                            .addOnFailureListener {
                                notice = if (it.message.orEmpty().contains("sudah pernah dikirim", true))
                                    "Banding akun ini sudah pernah dikirim. Tunggu keputusan administrator."
                                else zoraErrorMessage(it, "Banding gagal dikirim.")
                            }
                    },
                    notice = notice,
                    onRegisterNewAccount = {
                        db.collection("users").document(profile!!.uid).update(
                            mapOf("online" to false, "lastSeen" to FieldValue.serverTimestamp())
                        )
                        auth.signOut()
                        GoogleSignIn.getClient(activity, GoogleSignInOptions.DEFAULT_SIGN_IN).signOut()
                        signedUser = null
                        profile = null
                        selectedChat = null
                        tab = "chat"
                        notice = "Pilih akun Google lain untuk mendaftarkan akun ZORA CHAT baru."
                    }
                )
                profile?.restoredNotice == true -> AccountRestoredScreen(
                    isDark = isDark,
                    onContinue = {
                        val restoredUid = profile!!.uid
                        db.collection("users").document(restoredUid).update(
                            mapOf("accountStatus" to "active", "restoredNotice" to false)
                        ).addOnSuccessListener {
                            auth.signOut()
                            GoogleSignIn.getClient(activity, GoogleSignInOptions.DEFAULT_SIGN_IN).signOut()
                            signedUser = null
                            profile = null
                            selectedChat = null
                            tab = "chat"
                            notice = ""
                        }.addOnFailureListener {
                            notice = zoraErrorMessage(it, "Gagal menyelesaikan pemulihan akun. Coba lagi.")
                        }
                    }
                )
                profile == null || profile?.username.isNullOrBlank() -> UsernameScreen(
                    isDark = isDark,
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
                    isDark = isDark,
                    onBack = { selectedChat = null },
                    onOpenChat = { selectedChat = it }
                )
                else -> HomeScreen(
                    me = profile!!,
                    selectedTab = tab,
                    themeMode = themeMode,
                    isDark = isDark,
                    onTheme = { themeMode = it; activity.getSharedPreferences("zora_preferences", 0).edit().putString("theme", it).apply() },
                    onTab = { tab = it },
                    onOpenChat = { selectedChat = it },
                    onSignOut = {
                        db.collection("users").document(profile!!.uid).update(
                            mapOf(
                                "online" to false,
                                "lastSeen" to FieldValue.serverTimestamp(),
                                "fcmToken" to FieldValue.delete()
                            )
                        )
                        db.collection("users").document(profile!!.uid).collection("private").document("device").delete()
                        auth.signOut()
                        GoogleSignIn.getClient(activity, GoogleSignInOptions.DEFAULT_SIGN_IN).signOut()
                        signedUser = null
                        profile = null
                        selectedChat = null
                    }
                )
            }
            if (incomingCallId != null) {
                ZoraAlertDialog(
                    onDismissRequest = {
                        incomingCallId?.let { db.collection("calls").document(it).update("status", "rejected") }
                        incomingCallId = null
                    },
                    title = { Text(if (incomingCallType == "video") "Video call masuk" else "Panggilan suara masuk") },
                    text = { Text("Panggilan dari ${incomingCallerName.ifBlank { "pengguna ZORA" }}") },
                    confirmButton = {
                        ZoraTextButton(onClick = {
                            val id = incomingCallId
                            val type = incomingCallType
                            if (id != null) db.collection("calls").document(id).update(mapOf(
                                "status" to "accepted", "acceptedBy" to signedUser?.uid, "acceptedAt" to FieldValue.serverTimestamp()
                            )).addOnSuccessListener {
                                activity.startActivity(Intent(activity, WebRtcCallActivity::class.java).apply {
                                    putExtra("callId", id); putExtra("caller", false); putExtra("type", type); putExtra("remoteUid", incomingCallerUid); putExtra("remoteName", incomingCallerName); putExtra("isDark", isDark)
                                })
                            }.addOnFailureListener { notice = zoraErrorMessage(it, "Gagal menerima panggilan.") }
                            incomingCallId = null
                        }) { Text("TERIMA") }
                    },
                    dismissButton = {
                        ZoraTextButton(onClick = {
                            incomingCallId?.let { db.collection("calls").document(it).update("status", "rejected") }
                            incomingCallId = null
                        }) { Text("TOLAK") }
                    }
                )
            }
            if (signedUser != null && updateConfigChecked && updateConfig != null && !outdated && !updateSuccessShown) {
                Dialog(onDismissRequest = { updateSuccessShown = true }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                    Column(Modifier.fillMaxWidth().widthIn(max = 340.dp).padding(horizontal = 22.dp).zoraGlassSurface(isDark).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("ZORA CHAT SUDAH VERSI TERBARU !", color = textMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("VERSI $currentVersionName", color = textMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Terimakasih telah menggunakan ZORA CHAT.", color = textMuted, fontSize = 13.sp)
                        Button(onClick = { updateSuccessShown = true }, modifier = Modifier.fillMaxWidth()) { Text("LANJUTKAN") }
                    }
                }
            }
            if (signedUser != null && outdated && updateConfig?.popupEnabled == true && !updatePopupDismissed) {
                Dialog(
                    onDismissRequest = { updatePopupDismissed = true },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Column(
                        Modifier.fillMaxWidth().widthIn(max = 340.dp).padding(horizontal = 22.dp)
                            .zoraGlassSurface(isDark)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("ⓘ", color = MaterialTheme.colorScheme.primary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("INFORMASI ZORA CHAT", color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        }
                        Text("ZORA CHAT MASIH VERSI LAMA !", color = textMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("SEGERA UPDATE VERSI (SEKARANG)", color = textMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        if (updateConfig?.keterangan?.isNotBlank() == true) Text(updateConfig!!.keterangan, color = textMuted, fontSize = 12.sp)
                        Text("Untuk kembali menggunakan apk dengan normal.", color = textMuted, fontSize = 12.sp)
                        Text(updateConfig?.updateInfo.orEmpty(), color = textMuted, fontSize = 12.sp, lineHeight = 17.sp)
                        if (updateConfig?.chatLockEnabled == true) {
                            Text("Chat terkunci sampai aplikasi diperbarui.", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
                        }
                        Button(
                            onClick = { openUpdateLink(activity, updateConfig?.updateLink.orEmpty()) },
                            enabled = updateConfig?.updateLink?.let { it.startsWith("https://") || it.startsWith("http://") } == true,
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(15.dp)
                        ) { Text("UPDATE SEKARANG", fontSize = 12.sp) }
                        ZoraTextButton(onClick = { updatePopupDismissed = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                            Text("NANTI", color = textMuted, fontSize = 11.sp)
                        }
                    }
                }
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
    isDark: Boolean,
    onUpdate: () -> Unit
) {
    val screenBackground = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF1C2947), Ink))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFE9F5F6), Color(0xFFF4F7FA)))
    }
    val mainText = if (isDark) White else Color(0xFF14283B)
    val mutedText = if (isDark) Soft else Color(0xFF627789)
    Column(
        Modifier.fillMaxSize()
            .background(screenBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("ZORA CHAT", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
        Spacer(Modifier.height(22.dp))
        Text("UPDATE DIPERLUKAN", color = mainText, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(10.dp))
        Text(config.keterangan.ifBlank { "Versi aplikasi sudah tidak didukung." }, color = mutedText, fontSize = 14.sp)
        Spacer(Modifier.height(18.dp))
        Column(
            Modifier.fillMaxWidth().zoraGlassSurface(isDark).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("CHAT TERKUNCI", color = Color(0xFFFFA76F), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("Versi terpasang: kode $currentVersionCode", color = mutedText, fontSize = 12.sp)
            Text("Versi minimum: ${config.minimumVersionName} (kode ${config.minimumVersionCode})", color = mainText, fontSize = 13.sp)
            Text(config.updateInfo, color = mutedText, fontSize = 13.sp, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(22.dp))
        Button(onClick = onUpdate, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
            Text("UPDATE SEKARANG", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Text("Setelah update, buka kembali ZORA CHAT untuk pemeriksaan versi.", color = mutedText, fontSize = 11.sp)
    }}

@Composable
private fun SignInScreen(isDark: Boolean, message: String, canStart: Boolean, onSignIn: () -> Unit) {
    val background = if (isDark) Color(0xFF0C1118) else Color(0xFFF2F3F1)
    val surface = if (isDark) Color(0xFF171F29) else Color(0xFFFFFFFF)
    val ink = if (isDark) Color(0xFFF4F5F7) else Color(0xFF18212B)
    val muted = if (isDark) Color(0xFFAAB4C0) else Color(0xFF697581)
    val accent = if (isDark) Color(0xFFB7C9E8) else Color(0xFF344F78)
    val line = if (isDark) Color(0xFF303B48) else Color(0xFFE3E8ED)
    Box(
        Modifier.fillMaxSize().background(background)
    ) {
        Box(
            Modifier.align(Alignment.TopEnd).padding(top = 58.dp, end = 24.dp)
                .width(116.dp).height(116.dp).clip(RoundedCornerShape(34.dp))
                .background(if (isDark) Color(0xFF26364A) else Color(0xFFE1E8F0))
        )
        Box(
            Modifier.align(Alignment.TopEnd).padding(top = 84.dp, end = 50.dp)
                .width(64.dp).height(64.dp).clip(RoundedCornerShape(22.dp))
                .background(if (isDark) Color(0xFF344B66) else Color(0xFFD0DBE8))
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.width(48.dp).height(48.dp).clip(RoundedCornerShape(16.dp))
                            .background(accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Z", color = if (isDark) Color(0xFF152235) else Color.White,
                            fontSize = 27.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("ZORA CHAT", color = ink, fontSize = 17.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                        Text("RUANG CERITAMU", color = muted, fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
                    }
                }
                Spacer(Modifier.height(64.dp))
                Text("Tetap dekat.\nTetap terhubung.", color = ink,
                    fontSize = 36.sp, lineHeight = 43.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.1).sp)
                Spacer(Modifier.height(14.dp))
                Text(
                    "Tempat berbagi kabar, menyimpan cerita, dan terhubung dengan orang-orang penting.",
                    color = muted, fontSize = 14.sp, lineHeight = 22.sp
                )
                Spacer(Modifier.height(34.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(26.dp).height(3.dp).clip(RoundedCornerShape(3.dp)).background(accent))
                    Spacer(Modifier.width(9.dp))
                    Text("SATU RUANG, BANYAK CERITA", color = muted, fontSize = 9.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(top = 44.dp, bottom = 28.dp)
                    .clip(RoundedCornerShape(26.dp)).background(surface)
                    .border(1.dp, line, RoundedCornerShape(26.dp)).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Text("SELAMAT DATANG", color = accent, fontSize = 10.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                Text("Masuk ke akunmu", color = ink, fontSize = 22.sp,
                    fontWeight = FontWeight.Bold)
                Text("Gunakan akun Google untuk masuk atau membuat akun ZORA CHAT.",
                    color = muted, fontSize = 13.sp, lineHeight = 19.sp)
                Button(
                    onClick = onSignIn,
                    enabled = canStart,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = if (isDark) Color(0xFF142033) else Color.White,
                        disabledContainerColor = line,
                        disabledContentColor = muted
                    )
                ) {
                    Text("Lanjutkan dengan Google", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                if (message.isNotBlank()) {
                    Text(message, color = if (isDark) Color(0xFFFFB9AE) else Color(0xFFAD4035),
                        fontSize = 12.sp, lineHeight = 18.sp)
                }
                if (!canStart) {
                    Text("Masuk dengan Google belum tersedia. Hubungi pengelola aplikasi.",
                        color = muted, fontSize = 11.sp, lineHeight = 16.sp)
                }
                HorizontalDivider(color = line)
                Text("Akun dan percakapanmu tetap milikmu.", color = muted,
                    fontSize = 11.sp, lineHeight = 16.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Text("ZORA CHAT  •  TERHUBUNG DENGAN CARA YANG LEBIH DEKAT",
                    color = muted, fontSize = 8.sp, letterSpacing = .6.sp)
            }
        }
    }
}

@Composable
private fun LoadingScreen(isDark: Boolean) {
    val background = if (isDark) Color(0xFF10182D) else Color(0xFFF3F4F1)
    val foreground = if (isDark) Color(0xFFE9ECF8) else Color(0xFF222D49)
    val muted = if (isDark) Color(0xFFB9C4DC) else Color(0xFF66718D)
    Box(Modifier.fillMaxSize().background(background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(color = if (isDark) Color(0xFFA5B4FC) else Color(0xFF5369B1), strokeWidth = 2.5.dp)
            Text("Menyiapkan ZORA CHAT", color = foreground, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("Mohon tunggu sebentar", color = muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun UsernameScreen(isDark: Boolean, suggestedName: String, message: String, onCreate: (String, String) -> Unit) {
    var username by remember { mutableStateOf(suggestedName.lowercase().replace(Regex("[^a-z0-9_]"), "").take(18)) }
    var displayName by remember { mutableStateOf(suggestedName) }
    val background = if (isDark) Color(0xFF10182D) else Color(0xFFF3F4F1)
    val surface = if (isDark) Color(0xFF1A2440) else Color.White
    val main = if (isDark) Color(0xFFE9ECF8) else Color(0xFF222D49)
    val muted = if (isDark) Color(0xFFB9C4DC) else Color(0xFF66718D)
    val accent = if (isDark) Color(0xFFA5B4FC) else Color(0xFF5369B1)
    Column(
        Modifier.fillMaxSize().background(background).verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 30.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("PENGATURAN AKUN", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
        Spacer(Modifier.height(14.dp))
        Text("Buat identitas\nZORA kamu.", color = main, fontSize = 30.sp, lineHeight = 37.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(9.dp))
        Text("Nama dan username ini akan digunakan saat orang lain menghubungi kamu.", color = muted, fontSize = 13.sp, lineHeight = 19.sp)
        Spacer(Modifier.height(27.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(21.dp)).background(surface)
                .border(1.dp, if (isDark) Color.White.copy(alpha = .08f) else Color(0xFFE3E8F4), RoundedCornerShape(21.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Informasi profil", color = main, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(value = displayName, onValueChange = { displayName = it.take(32) }, label = { Text("Nama tampilan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = username, onValueChange = { username = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }.take(20) },
                label = { Text("Username") }, leadingIcon = { Text("@", color = accent) }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Text("3–20 karakter • huruf, angka, garis bawah", color = muted, fontSize = 11.sp)
            Button(
                onClick = { if (username.length >= 3) onCreate(username, displayName) },
                enabled = username.length >= 3,
                modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)
            ) { Text("Simpan identitas", fontWeight = FontWeight.SemiBold) }
            if (message.isNotBlank()) Text(message, color = if (isDark) Color(0xFFE0B7A8) else Color(0xFF9A5141), fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun HomeScreen(
    me: ZoraUser,
    selectedTab: String,
    themeMode: String,
    isDark: Boolean,
    onTheme: (String) -> Unit,
    onTab: (String) -> Unit,
    onOpenChat: (ChatPreview) -> Unit,
    onSignOut: () -> Unit
) {
    var chats by remember { mutableStateOf<List<ChatPreview>>(emptyList()) }
    var showArchivedChats by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var search by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<ZoraUser>>(emptyList()) }
    var searchMessage by remember { mutableStateOf("") }
    var editName by remember(me.uid, me.displayName) { mutableStateOf(me.displayName) }
    var editUsername by remember(me.uid, me.username) { mutableStateOf(me.username) }
    var editBio by remember(me.uid, me.bio) { mutableStateOf(me.bio) }
    var profileSaving by remember { mutableStateOf(false) }
    var showLogout by remember { mutableStateOf(false) }
    var showFriendStatus by remember { mutableStateOf(false) }
    var profileMessage by remember { mutableStateOf("") }
    var showProfileInfo by remember { mutableStateOf(false) }
    var profileInfoTitle by remember { mutableStateOf("") }
    var profileInfoBody by remember { mutableStateOf("") }
    var profileUpdateLink by remember { mutableStateOf("") }
    var showCreateGroup by remember { mutableStateOf(false) }
    var groupName by remember { mutableStateOf("") }
    var groupMembers by remember { mutableStateOf("") }
    var groupCreating by remember { mutableStateOf(false) }
    var statusItems by remember { mutableStateOf<List<ZoraStatus>>(emptyList()) }
    var showStatusPicker by remember { mutableStateOf(false) }
    var statusViewerStart by remember { mutableStateOf<Int?>(null) }
    var statusUploading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }
    var photoUploading by remember { mutableStateOf(false) }
    var photoMessage by remember { mutableStateOf("") }
    var showPrivacySettings by remember { mutableStateOf(false) }
    var showNotificationSettings by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var feedbackText by remember { mutableStateOf("") }
    var feedbackSending by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var notificationsEnabled by remember(me.uid, me.notificationEnabled) { mutableStateOf(me.notificationEnabled) }
    var showLastSeen by remember(me.uid, me.showLastSeen) { mutableStateOf(me.showLastSeen) }
    var showOnline by remember(me.uid, me.showOnline) { mutableStateOf(me.showOnline) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsEnabled = granted
        db.collection("users").document(me.uid).update("notificationEnabled", granted)
            .addOnSuccessListener {
                profileMessage = if (granted) "Notifikasi ZORA CHAT berhasil diaktifkan." else "Izin notifikasi Android belum diberikan. Aktifkan melalui Pengaturan aplikasi."
            }
            .addOnFailureListener {
                notificationsEnabled = me.notificationEnabled
                profileMessage = zoraErrorMessage(it, "Gagal menyimpan pengaturan notifikasi.")
            }
    }
    val profilePhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            photoUploading = true
            val ref = FirebaseStorage.getInstance().reference.child("profiles/${me.uid}/avatar")
            ref.putFile(uri).continueWithTask { task ->
                if (!task.isSuccessful) throw task.exception ?: IllegalStateException("Upload foto gagal.")
                ref.downloadUrl
            }.addOnSuccessListener { download ->
                db.collection("users").document(me.uid).update("photoUrl", download.toString())
                    .addOnSuccessListener { photoUploading = false; photoMessage = "Foto profil diperbarui." }
                    .addOnFailureListener { photoUploading = false; photoMessage = zoraErrorMessage(it, "Gagal menyimpan foto profil.") }
            }.addOnFailureListener { photoUploading = false; photoMessage = zoraErrorMessage(it, "Upload foto gagal.") }
        }
    }
    val statusPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            statusUploading = true
            statusMessage = "Mengunggah status..."
            val mediaType = if (context.contentResolver.getType(uri)?.startsWith("video/") == true) "video" else "image"
            val fileName = "${System.currentTimeMillis()}_${java.util.UUID.randomUUID()}"
            val ref = FirebaseStorage.getInstance().reference.child("statuses/${me.uid}/$fileName")
            ref.putFile(uri)
                .continueWithTask { task ->
                    if (!task.isSuccessful) throw task.exception ?: IllegalStateException("Upload gagal.")
                    ref.downloadUrl
                }                .addOnSuccessListener { download ->
                    val now = System.currentTimeMillis()
                    db.collection("statuses").add(mapOf(
                        "ownerUid" to me.uid, "username" to me.username, "displayName" to me.displayName,
                        "mediaUrl" to download.toString(), "mediaType" to mediaType,                        "createdAt" to FieldValue.serverTimestamp(),
                        "expiresAt" to com.google.firebase.Timestamp(Date(now + 24L * 60L * 60L * 1000L)),
                        "viewedBy" to listOf(me.uid)
                    )).addOnSuccessListener {
                        statusUploading = false; statusMessage = "Status berhasil dibagikan."
                    }.addOnFailureListener {
                        statusUploading = false; statusMessage = zoraErrorMessage(it, "Gagal menyimpan status.")
                    }
                }
                .addOnFailureListener {
                    statusUploading = false; statusMessage = zoraErrorMessage(it, "Upload status gagal.")
                }
        }
    }
    val bg = if (isDark) Ink else Color(0xFFF3F7FA)
    val card = if (isDark) Panel else Color.White
    val main = if (isDark) White else Color(0xFF14283B)
    val muted = if (isDark) Soft else Color(0xFF627789)
    val accent = if (isDark) Mint else Color(0xFF5369B1)

    DisposableEffect(me.uid) {
        val reg = db.collection("users").document(me.uid).addSnapshotListener { doc, _ ->
            if (doc != null && doc.exists()) {
                notificationsEnabled = doc.getBoolean("notificationEnabled") != false
                val privacy = doc.get("privacySettings") as? Map<*, *>
                showLastSeen = privacy?.get("showLastSeen") as? Boolean ?: true
                showOnline = privacy?.get("showOnline") as? Boolean ?: true
            }
        }
        onDispose { reg.remove() }
    }

    DisposableEffect(me.uid) {
        val reg = db.collection("statuses").orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
            .addSnapshotListener { snap, error ->
                if (error != null) statusMessage = "Status: " + zoraErrorMessage(error, "Gagal memuat status.")
                else {
                    val now = System.currentTimeMillis()
                    statusItems = snap?.documents.orEmpty().mapNotNull { d ->
                        val expiry = d.getTimestamp("expiresAt")?.toDate()?.time ?: 0L
                        if (expiry <= now) null else ZoraStatus(
                            d.id, d.getString("ownerUid").orEmpty(), d.getString("username").orEmpty(),
                            d.getString("displayName").orEmpty(), d.getString("mediaUrl").orEmpty(),
                            d.getString("mediaType").orEmpty(), d.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                        )
                    }
                }
            }
        onDispose { reg.remove() }
    }

    DisposableEffect(me.uid) {
        val reg = db.collection("chats").whereArrayContains("memberIds", me.uid)
            .addSnapshotListener { snap, error ->
                if (error != null) { searchMessage = zoraErrorMessage(error, "Gagal memuat chat."); loading = false }
                else {
                    val docs = snap?.documents.orEmpty().sortedByDescending { it.getTimestamp("updatedAt")?.toDate()?.time ?: 0L }
                    if (docs.isEmpty()) { chats = emptyList(); loading = false }
                    else {
                        val ids = docs.mapNotNull { d -> (d.get("memberIds") as? List<*>)?.filterIsInstance<String>()?.firstOrNull { it != me.uid } }
                        val userRegs = ids.distinct().map { uid -> db.collection("users").document(uid).get() }
                        com.google.android.gms.tasks.Tasks.whenAllSuccess<com.google.firebase.firestore.DocumentSnapshot>(userRegs)
                            .addOnSuccessListener { userDocs ->
                                val map = userDocs.associateBy { it.id }
                                chats = docs.map { d ->
                                    val members = (d.get("memberIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
                                    val otherId = members.firstOrNull { it != me.uid }.orEmpty()
                                    val u = map[otherId]
                                    ChatPreview(d.id, members, d.getString("lastMessage").orEmpty(), d.getString("lastSenderId").orEmpty(),
                                        d.getTimestamp("updatedAt"), if (u != null && u.exists()) parseZoraUser(u) else null,
                                        d.getString("title").orEmpty(), d.getBoolean("isGroup") == true, (d.get("admins") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                                        (d.get("unreadCounts") as? Map<*, *>)?.get(me.uid)?.let { (it as? Number)?.toLong() } ?: 0L,
                                        (d.get("archivedBy") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                                        (d.get("mutedBy") as? List<*>)?.filterIsInstance<String>().orEmpty())
                                }
                                loading = false
                            }.addOnFailureListener { loading = false }
                    }
                }
            }
        onDispose { reg.remove() }
    }

    CompositionLocalProvider(LocalZoraBackdrop provides null) {
    Column(Modifier.fillMaxSize()
        .background(Brush.verticalGradient(if (isDark) listOf(Color(0xFF111A30), bg) else listOf(Color(0xFFE7F0F5), bg)))
        .animateContentSize()
        .pointerInput(selectedTab) {
            var dragAmount = 0f
            detectHorizontalDragGestures(
                onHorizontalDrag = { change, amount -> dragAmount += amount },
                onDragEnd = {
                    val pages = listOf("chat", "calls", "status", "profile")
                    val current = if (selectedTab == "search") 0 else pages.indexOf(selectedTab).coerceAtLeast(0)
                    if (dragAmount < -75f && current < pages.lastIndex) onTab(pages[current + 1])
                    if (dragAmount > 75f && current > 0) onTab(pages[current - 1])
                    dragAmount = 0f
                }
            )
        }) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 16.dp, top = 14.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("ZORA CHAT", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.5.sp)
                Text(when(selectedTab) { "calls" -> "Panggilan"; "status" -> "Status"; "profile" -> "Profil"; else -> "Pesan" }, color = main, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.size(43.dp).clip(CircleShape).background(Brush.linearGradient(if (isDark) listOf(Color(0xD9232E49), Color(0xB8141D33)) else listOf(Color(0xF7FFFFFF), Color(0xDDEAF5F7)))).border(1.dp, Color.White.copy(alpha = .24f), CircleShape), contentAlignment = Alignment.Center) {
                Text(me.displayName.take(1).uppercase().ifBlank { "Z" }, color = accent, fontWeight = FontWeight.Bold)
            }
        }

        Column(Modifier.weight(1f).fillMaxWidth()) {
        when (selectedTab) {
            "profile" -> {
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Column(Modifier.fillMaxWidth().zoraGlassSurface(isDark).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(82.dp).clip(CircleShape).background(Brush.linearGradient(if (isDark) listOf(Color(0xD9232E49), Color(0xB8141D33)) else listOf(Color(0xF7FFFFFF), Color(0xDDEAF5F7)))).border(1.dp, Color.White.copy(alpha = .25f), CircleShape), contentAlignment = Alignment.Center) {
                                if (me.photoUrl.isNotBlank()) coil.compose.AsyncImage(model = me.photoUrl, contentDescription = "Foto profil", modifier = Modifier.fillMaxSize().clip(CircleShape))
                                else Text(me.displayName.take(1).uppercase().ifBlank { "Z" }, color = accent, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { profilePhotoPicker.launch("image/*") }, enabled = !photoUploading, shape = RoundedCornerShape(13.dp)) {
                                Text(if (photoUploading) "MENGUNGGAH FOTO..." else "GANTI FOTO PROFIL")
                            }
                            if (photoMessage.isNotBlank()) Text(photoMessage, color = accent, fontSize = 11.sp)
                            Spacer(Modifier.height(10.dp))
                            Text(me.displayName, color = main, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text("@${me.username}", color = muted, fontSize = 13.sp)
                            if (me.bio.isNotBlank()) Text(me.bio, color = muted, fontSize = 12.sp)
                            if (me.verified) VerifiedBadge()
                        }
                    }
                    item {
                        Column(Modifier.fillMaxWidth().zoraGlassSurface(isDark).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("EDIT PROFIL", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                            OutlinedTextField(editName, { editName = it.take(32) }, modifier = Modifier.fillMaxWidth(), label = { Text("Nama tampilan") }, singleLine = true)
                            OutlinedTextField(editUsername, { editUsername = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }.take(20) }, modifier = Modifier.fillMaxWidth(), label = { Text("Username") }, leadingIcon = { Text("@") }, singleLine = true)
                            OutlinedTextField(editBio, { editBio = it.take(120) }, modifier = Modifier.fillMaxWidth(), label = { Text("Bio (opsional)") }, maxLines = 2)
                            Button(
                                onClick = {
                                    val clean = editUsername.trim()
                                    val cleanName = editName.trim()
                                    if (cleanName.isBlank()) profileMessage = "Nama tampilan wajib diisi."
                                    else if (!clean.matches(Regex("[a-z0-9_]{3,20}"))) profileMessage = "Username harus 3–20 karakter: huruf kecil, angka, atau garis bawah."
                                    else {
                                        profileSaving = true
                                        val userRef = db.collection("users").document(me.uid)
                                        val oldRef = db.collection("usernames").document(me.username)
                                        val newRef = db.collection("usernames").document(clean)
                                        val saveTask = if (clean == me.username) {
                                            userRef.update(mapOf("displayName" to cleanName, "bio" to editBio.trim()))
                                        } else {
                                            db.runTransaction { tx ->
                                                val exists = tx.get(newRef)
                                                if (exists.exists()) throw IllegalStateException("USERNAME_TAKEN")
                                                tx.set(newRef, mapOf("uid" to me.uid, "username" to clean))
                                                tx.delete(oldRef)
                                                tx.update(userRef, mapOf("username" to clean, "displayName" to cleanName, "bio" to editBio.trim()))
                                            }
                                        }
                                        saveTask.addOnSuccessListener {
                                            profileSaving = false
                                            profileMessage = "Profil berhasil diperbarui."
                                        }.addOnFailureListener { error ->
                                            profileSaving = false
                                            profileMessage = if (error.message?.contains("USERNAME_TAKEN") == true) "Username sudah digunakan orang lain." else zoraErrorMessage(error, "Gagal menyimpan profil.")
                                        }
                                    }
                                },
                                enabled = !profileSaving,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(15.dp)
                            ) { Text(if (profileSaving) "MENYIMPAN..." else "SIMPAN PROFIL") }
                            if (profileMessage.isNotBlank()) Text(profileMessage, color = accent, fontSize = 12.sp)
                        }
                    }
                    item {
                        Column(Modifier.fillMaxWidth().zoraGlassSurface(isDark).padding(16.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                            Text("PENGATURAN", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                            Text("Tampilan & Tema", color = main, fontWeight = FontWeight.SemiBold)
                            listOf("system" to "Ikuti perangkat", "light" to "Terang", "dark" to "Gelap").forEach { (key, label) ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(if (themeMode == key) Brush.linearGradient(if (isDark) listOf(Color(0xAA5266A3), Color(0x88405283)) else listOf(Color(0xFFDCEFFA), Color(0xFFEAF4FB))) else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))).border(1.dp, if (themeMode == key) Mint.copy(alpha = .32f) else Color.Transparent, RoundedCornerShape(15.dp)).clickable { onTheme(key) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, color = main, modifier = Modifier.weight(1f), fontSize = 14.sp)
                                    if (themeMode == key) Icon(Icons.Filled.Check, contentDescription = "Tema dipilih", tint = accent)
                                }
                            }
                            HorizontalDivider()
                            listOf("Periksa Update", "Privasi & keamanan", "Notifikasi", "Penyimpanan", "Info APK ZORA CHAT", "Info Developer", "Bantuan & masukan").forEach { label ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                                    when (label) {
                                        "Periksa Update" -> {
                                            profileMessage = "Memeriksa versi terbaru..."
                                            profileUpdateLink = ""
                                            db.collection("app_config").document("update")
                                                .get(com.google.firebase.firestore.Source.SERVER)
                                                .addOnSuccessListener { doc ->
                                                    val minimumCode = (doc.get("minimumVersionCode") as? Number)?.toLong() ?: 1L
                                                    val minimumName = doc.getString("minimumVersionName").orEmpty()
                                                    val updateInfo = doc.getString("updateInfo").orEmpty()
                                                    val description = doc.getString("keterangan").orEmpty()
                                                    val link = doc.getString("updateLink").orEmpty()
                                                    val installedInfo = try { context.packageManager.getPackageInfo(context.packageName, 0) } catch (_: Exception) { null }
                                                    val installedCode = if (installedInfo == null) 1L else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) installedInfo.longVersionCode else installedInfo.versionCode.toLong()
                                                    profileMessage = ""
                                                    if (minimumCode > installedCode) {
                                                        profileInfoTitle = description.ifBlank { "Update tersedia" }
                                                        profileInfoBody = "Versi terbaru: ${minimumName.ifBlank { "Belum ditentukan" }}\nVersi terpasang: ${installedInfo?.versionName ?: "Tidak diketahui"}\n\n$updateInfo"
                                                        profileUpdateLink = link.takeIf { it.startsWith("https://") || it.startsWith("http://") }.orEmpty()
                                                    } else {
                                                        profileInfoTitle = "ZORA CHAT SUDAH VERSI TERBARU"
                                                        profileInfoBody = "Aplikasi kamu sudah menggunakan versi terbaru yang ditetapkan administrator."
                                                        profileUpdateLink = ""
                                                    }
                                                    showProfileInfo = true
                                                }
                                                .addOnFailureListener { error ->
                                                    profileMessage = ""
                                                    profileInfoTitle = "Pemeriksaan update gagal"
                                                    profileInfoBody = zoraErrorMessage(error, "Tidak dapat mengambil informasi versi dari server. Periksa koneksi internet.")
                                                    profileUpdateLink = ""
                                                    showProfileInfo = true
                                                }
                                        }
                                        "Privasi & keamanan" -> showPrivacySettings = true
                                        "Notifikasi" -> showNotificationSettings = true
                                        "Penyimpanan" -> {
                                            try {
                                                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                                            } catch (_: Exception) {
                                                profileInfoTitle = "Penyimpanan"
                                                profileInfoBody = "Buka Pengaturan Android > Aplikasi > ZORA CHAT > Penyimpanan untuk melihat dan mengelola ruang aplikasi."
                                                showProfileInfo = true
                                            }                                        }
                                        "Bantuan & masukan" -> {
                                            feedbackText = ""
                                            showFeedbackDialog = true
                                        }
                                        else -> {                                            profileInfoTitle = label
                                            profileInfoBody = when (label) {
                                                "Info APK ZORA CHAT" -> {
                                                    val info = try { context.packageManager.getPackageInfo(context.packageName, 0) } catch (_: Exception) { null }
                                                    val versionCode = if (info == null) "Tidak tersedia" else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode.toString() else info.versionCode.toString()
                                                    "Nama aplikasi: ZORA CHAT\nVersi: ${info?.versionName ?: "Tidak tersedia"}\nKode versi: $versionCode\nPackage: ${context.packageName}\n\nPastikan aplikasi diperbarui dari tautan resmi yang diberikan administrator ZORA."
                                                }
                                                "Info Developer" -> "ZORA CHAT merupakan proyek komunikasi dari ZORA. Halaman ini memuat informasi pengembang aplikasi; jangan membagikan kata sandi, kode verifikasi, atau data pribadi melalui pesan bantuan."
                                                else -> "Pusat bantuan ZORA CHAT. Jelaskan kendala, halaman yang bermasalah, dan langkah yang kamu lakukan melalui formulir Bantuan & masukan. Jangan sertakan kata sandi atau kode verifikasi."
                                            }
                                            showProfileInfo = true
                                        }
                                    }
                                }.padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, color = main, modifier = Modifier.weight(1f), fontSize = 14.sp)
                                    Text("›", color = muted, fontSize = 22.sp)
                                }
                            }
                        }
                    }
                    item {
                        OutlinedButton(onClick = { showLogout = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)) {
                            Text("KELUAR AKUN", color = Color(0xFFD85B61), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            "calls" -> CallHistoryScreen(me = me, isDark = isDark, accent = accent, muted = muted, modifier = Modifier.weight(1f).fillMaxWidth())
            "status" -> {
                Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Status", color = main, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (statusUploading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = accent)
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.width(76.dp).clickable {
                            val ownStart = statusItems.indexOfFirst { it.ownerUid == me.uid }
                            if (ownStart >= 0) statusViewerStart = ownStart else showStatusPicker = true
                        }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Box(Modifier.size(66.dp).clip(CircleShape).background(Brush.linearGradient(if (isDark) listOf(Color(0xD9232E49), Color(0xB8141D33)) else listOf(Color(0xF7FFFFFF), Color(0xDDEAF5F7)))).border(1.dp, Color.White.copy(alpha = .25f), CircleShape), contentAlignment = Alignment.Center) {
                                Text("+", color = accent, fontSize = 30.sp, fontWeight = FontWeight.Light)
                            }
                            Text("Status saya", color = main, fontSize = 11.sp, maxLines = 1)
                            Text("＋ Tambah", color = accent, fontSize = 10.sp, modifier = Modifier.clickable { showStatusPicker = true })
                        }
                        statusItems.distinctBy { it.ownerUid }.filter { it.ownerUid != me.uid }.forEach { owner ->
                            Column(Modifier.width(76.dp).clickable {
                                val start = statusItems.indexOfFirst { it.ownerUid == owner.ownerUid }
                                statusViewerStart = start.coerceAtLeast(0)
                            }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Box(Modifier.size(66.dp).padding(3.dp).clip(CircleShape).background(Brush.linearGradient(listOf(accent, Color(0xFF657BC0)))), contentAlignment = Alignment.Center) {
                                    Box(Modifier.fillMaxSize().padding(3.dp).clip(CircleShape).background(Brush.linearGradient(if (isDark) listOf(Color(0xD9232E49), Color(0xB8141D33)) else listOf(Color(0xF7FFFFFF), Color(0xDDEAF5F7)))), contentAlignment = Alignment.Center) {
                                        Text(owner.displayName.take(1).uppercase().ifBlank { "Z" }, color = accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(owner.displayName.ifBlank { owner.username }, color = main, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                    if (statusMessage.isNotBlank()) Text(statusMessage, color = muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 18.dp))
                    ChannelsSection(me = me, isDark = isDark, main = main, muted = muted, card = card)
                }
            }
            else -> {
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).zoraGlassSurface(isDark).padding(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        listOf("chat" to "Pesan", "search" to "Cari").forEach { (key, label) ->
                            Box(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (selectedTab == key) Brush.linearGradient(if (isDark) listOf(Color(0xAA5266A3), Color(0x88405283)) else listOf(Color(0xFFDCEFFA), Color(0xFFEAF4FB))) else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)))
                                .clickable { onTab(key) }.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                                Text(label, color = if (selectedTab == key) accent else muted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                        }
                    }
                }
                if (selectedTab == "chat") {
                    OutlinedButton(onClick = { showCreateGroup = true }, modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)) {
                        Text("＋  BUAT GRUP")
                    }
                }
                if (selectedTab == "search") {
                    Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                        OutlinedTextField(value = search, onValueChange = { search = it.removePrefix("@").take(20); searchMessage = "" },
                            modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Cari username") },
                            leadingIcon = { Text("@", color = accent) },
                            trailingIcon = { Text("Cari", color = accent, modifier = Modifier.clickable {
                                val q = search.trim().lowercase()
                                if (q.length < 3) searchMessage = "Masukkan minimal 3 karakter."
                                else db.collection("users").whereEqualTo("username", q).limit(10).get()
                                    .addOnSuccessListener { snap ->
                                        results = snap.documents.filter { it.id != me.uid }.map { d ->
                                            parseZoraUser(d)
                                        }
                                        searchMessage = if (results.isEmpty()) "Username tidak ditemukan." else ""
                                    }.addOnFailureListener { searchMessage = zoraErrorMessage(it, "Pencarian gagal.") }
                            }.padding(8.dp)) })
                        if (searchMessage.isNotBlank()) Text(searchMessage, color = muted, fontSize = 12.sp)
                        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(results, key = { it.uid }) { user ->
                                UserRow(user, isDark, Modifier.animateItem()) {
                                    val members = listOf(me.uid, user.uid).sorted()
                                    val chatId = members.joinToString("_")
                                    val chat = ChatPreview(chatId, members, "", "", null, user)
                                    db.collection("chats").document(chatId).set(mapOf("memberIds" to members, "updatedAt" to FieldValue.serverTimestamp()),
                                        com.google.firebase.firestore.SetOptions.merge()).addOnSuccessListener { onOpenChat(chat) }
                                        .addOnFailureListener { searchMessage = zoraErrorMessage(it, "Tidak bisa membuka chat.") }
                                }
                            }
                        }
                    }
                } else {
                    if (loading) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = accent) }
                    else if (chats.none { (me.uid in it.archivedBy) == showArchivedChats }) Box(Modifier.weight(1f).fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
                            Text(if (showArchivedChats) "Arsip masih kosong" else "Belum ada percakapan", color = main, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Text(if (showArchivedChats) "Percakapan yang diarsipkan akan muncul di sini." else "Cari username teman untuk memulai obrolan pertama.", color = muted, fontSize = 13.sp)
                            if (showArchivedChats) TextButton(onClick = { showArchivedChats = false }) { Text("Kembali ke percakapan") }
                            else if (chats.any { me.uid in it.archivedBy }) TextButton(onClick = { showArchivedChats = true }) { Text("Lihat arsip (${chats.count { me.uid in it.archivedBy }})") }
                            Text("TEMUKAN TEMAN", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onTab("search") }.padding(10.dp))
                        }
                    } else {
                        TextButton(onClick = { showArchivedChats = !showArchivedChats }, modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                            Text(if (showArchivedChats) "← Kembali ke percakapan" else "Arsip percakapan (${chats.count { me.uid in it.archivedBy }})", color = accent)
                        }
                        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            items(chats.filter { (me.uid in it.archivedBy) == showArchivedChats }, key = { it.id }) { chat ->
                                if (chat.other != null || chat.isGroup) ChatRow(chat, me.uid, isDark, Modifier.animateItem()) { onOpenChat(chat) }
                            }
                        }
                    }
                }
            }
        }
        }

        val navItems = listOf(
            Triple("chat", "CHAT", "chat"),
            Triple("calls", "PANGGILAN", "call"),
            Triple("status", "STATUS", "status"),
            Triple("profile", "PROFIL", "profile")
        )
        BoxWithConstraints(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                .background(
                    Brush.linearGradient(
                        if (isDark) listOf(Color(0xB9233048), Color(0x99141D33), Color(0xB925304A))
                        else listOf(Color(0xBFFFFFFF), Color(0xBCE7F8), Color(0xBFFFFFFF))
                    ),
                    RoundedCornerShape(28.dp)
                )
                .clip(RoundedCornerShape(28.dp))
                .border(
                    1.dp,
                    Brush.linearGradient(
                        if (isDark) listOf(Color.White.copy(alpha = .34f), Mint.copy(alpha = .22f), Color.White.copy(alpha = .08f))
                        else listOf(Color.White, Color(0xFF83CBE8).copy(alpha = .65f), Color.White.copy(alpha = .8f))
                    ),
                    RoundedCornerShape(28.dp)
                )
                .padding(horizontal = 5.dp, vertical = 8.dp)
        ) {
            val activeIndex = navItems.indexOfFirst { it.first == selectedTab }.coerceAtLeast(0)
            val itemWidth = maxWidth / navItems.size
            val indicatorOffset by animateDpAsState(
                targetValue = itemWidth * activeIndex,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 380f),
                label = "zora-navigation-indicator"
            )
            Box(
                Modifier.offset(x = indicatorOffset).width(itemWidth).height(60.dp)
                    .padding(horizontal = 3.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            if (isDark) listOf(Color(0xAA5266A3), Color(0x88405283))
                            else listOf(Color(0xFFD8F1F3), Color(0xFFEAF7F8))
                        )
                    )
            )
            Row(Modifier.fillMaxWidth().height(60.dp), verticalAlignment = Alignment.CenterVertically) {
                val unreadTotal = chats.sumOf { it.unreadCount }.coerceAtLeast(0L)
            navItems.forEach { (key, label, icon) ->
                    val active = selectedTab == key
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(22.dp))
                            .clickable { onTab(key) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box {
                            ZoraNavigationGlyph(icon, active, if (active) accent else muted)
                            if (key == "chat" && unreadTotal > 0L) {
                                Box(
                                    Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-5).dp)
                                        .defaultMinSize(minWidth = 17.dp, minHeight = 17.dp)
                                        .clip(CircleShape).background(Color(0xFFE45B70))
                                        .border(1.dp, Color.White.copy(alpha = .75f), CircleShape)
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(if (unreadTotal > 99) "99+" else unreadTotal.toString(), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Text(
                            label,
                            color = if (active) (if (isDark) Color.White else Color(0xFF244B72)) else (if (isDark) Color(0xFFD2DCEB) else Color(0xFF53677A)),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = .15.sp,
                            maxLines = 1
                        )
                        Box(
                            Modifier.width(if (active) 18.dp else 4.dp).height(2.dp)
                                .clip(CircleShape)
                                .background(if (active) accent else Color.Transparent)
                        )
                    }
                }
            }
        }
    }
    }
    if (showProfileInfo) Dialog(
        onDismissRequest = { showProfileInfo = false },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(if (isDark) listOf(Color(0xF0233048), Color(0xE0142035), Color(0xE91D2E48)) else listOf(Color(0xF7FFFFFF), Color(0xDDEAF5F7), Color(0xF7FFFFFF))))
                .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .34f), accent.copy(alpha = .28f), Color.White.copy(alpha = .08f))), RoundedCornerShape(28.dp))
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("ZORA CHAT", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text(profileInfoTitle, color = main, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text(profileInfoBody, color = muted, fontSize = 14.sp, lineHeight = 20.sp)
            if (profileUpdateLink.isNotBlank()) {
                Button(
                    onClick = {
                        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(profileUpdateLink))) }
                        catch (_: Exception) { profileInfoBody = profileInfoBody + "\n\nLink update tidak dapat dibuka di perangkat ini." }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(15.dp)
                ) { Text("UPDATE SEKARANG") }
            }
            OutlinedButton(onClick = { showProfileInfo = false }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)) {
                Text("MENGERTI", color = main)
            }
        }
    }
    if (showFeedbackDialog) ZoraAlertDialog(
        onDismissRequest = { if (!feedbackSending) showFeedbackDialog = false },
        title = { Text("Bantuan & masukan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Ceritakan kendala atau saran untuk ZORA CHAT. Jangan masukkan kata sandi atau kode verifikasi.", color = muted, fontSize = 12.sp)
                OutlinedTextField(
                    value = feedbackText,
                    onValueChange = { feedbackText = it.take(1500) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Pesan bantuan") },
                    placeholder = { Text("Contoh: tombol ... tidak merespons ketika ...") },
                    minLines = 4,
                    maxLines = 6
                )
                Text("${feedbackText.length}/1500", color = muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.End))
            }
        },
        confirmButton = {
            ZoraTextButton(
                enabled = feedbackText.trim().length >= 10 && !feedbackSending,
                onClick = {
                    feedbackSending = true
                    db.collection("support_messages").add(
                        mapOf(
                            "uid" to me.uid,
                            "username" to me.username,
                            "displayName" to me.displayName,
                            "message" to feedbackText.trim(),
                            "status" to "open",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).addOnSuccessListener {
                        feedbackSending = false
                        showFeedbackDialog = false
                        profileMessage = "Masukan berhasil dikirim ke ZORA."
                    }.addOnFailureListener {
                        feedbackSending = false
                        profileMessage = zoraErrorMessage(it, "Masukan belum dapat dikirim. Periksa koneksi atau izin Firebase.")
                    }
                }
            ) { Text(if (feedbackSending) "MENGIRIM..." else "KIRIM MASUKAN") }
        },
        dismissButton = {
            ZoraTextButton(enabled = !feedbackSending, onClick = { showFeedbackDialog = false }) { Text("BATAL") }
        }
    )
    if (showPrivacySettings) ZoraAlertDialog(
        onDismissRequest = { showPrivacySettings = false },
        title = { Text("Privasi & keamanan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Tampilkan status online", modifier = Modifier.weight(1f))
                    Switch(checked = showOnline, onCheckedChange = { value ->
                        val previous = showOnline
                        showOnline = value
                        db.collection("users").document(me.uid).update("privacySettings", mapOf("showOnline" to value, "showLastSeen" to showLastSeen))
                            .addOnFailureListener { showOnline = previous; profileMessage = zoraErrorMessage(it, "Gagal menyimpan pengaturan privasi.") }
                    })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Tampilkan terakhir dilihat", modifier = Modifier.weight(1f))
                    Switch(checked = showLastSeen, onCheckedChange = { value ->
                        val previous = showLastSeen
                        showLastSeen = value
                        db.collection("users").document(me.uid).update("privacySettings", mapOf("showOnline" to showOnline, "showLastSeen" to value))
                            .addOnFailureListener { showLastSeen = previous; profileMessage = zoraErrorMessage(it, "Gagal menyimpan pengaturan privasi.") }
                    })
                }
            }
        },
        confirmButton = { ZoraTextButton(onClick = { showPrivacySettings = false }) { Text("SELESAI") } }
    )
    if (showNotificationSettings) ZoraAlertDialog(
        onDismissRequest = { showNotificationSettings = false },
        title = { Text("Notifikasi") },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Pesan dan panggilan")
                    Text("Izinkan notifikasi dari ZORA CHAT.", color = muted, fontSize = 11.sp)
                }
                Switch(checked = notificationsEnabled, onCheckedChange = { value ->
                    if (value && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        val previous = notificationsEnabled
                        notificationsEnabled = value
                        db.collection("users").document(me.uid).update("notificationEnabled", value)
                            .addOnFailureListener { notificationsEnabled = previous; profileMessage = zoraErrorMessage(it, "Gagal menyimpan pengaturan notifikasi.") }
                    }
                })
            }
        },
        confirmButton = { ZoraTextButton(onClick = { showNotificationSettings = false }) { Text("SELESAI") } }
    )
    if (showStatusPicker) ZoraAlertDialog(
        onDismissRequest = { showStatusPicker = false },
        title = { Text("Buat status") },
        text = { Text("Pilih media yang ingin dibagikan. Status akan hilang otomatis setelah 24 jam.") },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                ZoraTextButton(onClick = { showStatusPicker = false; statusPicker.launch("image/*") }) { Text("FOTO") }
                ZoraTextButton(onClick = { showStatusPicker = false; statusPicker.launch("video/*") }) { Text("VIDEO") }
                ZoraTextButton(onClick = { showStatusPicker = false }) { Text("BATAL") }
            }
        }
    )
    statusViewerStart?.let { start ->
        StatusViewerDialog(statuses = statusItems, startIndex = start, viewerUid = me.uid, onClose = { statusViewerStart = null })
    }
    if (showCreateGroup) ZoraAlertDialog(
        onDismissRequest = { if (!groupCreating) showCreateGroup = false },
        title = { Text("Buat grup baru") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(groupName, { groupName = it.take(60) }, modifier = Modifier.fillMaxWidth(), label = { Text("Nama grup") }, singleLine = true)
                OutlinedTextField(groupMembers, { groupMembers = it.lowercase().take(500) }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Username anggota (pisahkan dengan koma)") }, minLines = 2)
                Text("Masukkan minimal satu username teman selain akun lu.", color = muted, fontSize = 11.sp)
            }
        },
        confirmButton = {
            ZoraTextButton(enabled = !groupCreating, onClick = {
                val names = groupMembers.split(",").map { it.trim().removePrefix("@") }.filter { it.length >= 3 }.distinct()
                if (groupName.isBlank() || names.isEmpty()) profileMessage = "Isi nama grup dan minimal satu username."
                else {
                    groupCreating = true
                    val lookups = names.map { db.collection("usernames").document(it).get() }
                    com.google.android.gms.tasks.Tasks.whenAllSuccess<com.google.firebase.firestore.DocumentSnapshot>(lookups)
                        .addOnSuccessListener { docs ->
                            val ids = (listOf(me.uid) + docs.mapNotNull { it.getString("uid") }).distinct()
                            if (ids.size < 2 || docs.any { !it.exists() }) {
                                groupCreating = false; profileMessage = "Ada username yang tidak ditemukan."
                            } else {
                                val ref = db.collection("chats").document()
                                val preview = ChatPreview(ref.id, ids, "", "", null, null, groupName.trim(), true, listOf(me.uid))
                                ref.set(mapOf("memberIds" to ids, "isGroup" to true, "title" to groupName.trim(),
                                    "admins" to listOf(me.uid), "createdBy" to me.uid, "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()))
                                    .addOnSuccessListener { groupCreating = false; showCreateGroup = false; groupName = ""; groupMembers = ""; onOpenChat(preview) }
                                    .addOnFailureListener { groupCreating = false; profileMessage = zoraErrorMessage(it, "Gagal membuat grup.") }
                            }
                        }.addOnFailureListener { groupCreating = false; profileMessage = zoraErrorMessage(it, "Gagal mencari anggota.") }
                }
            }) { Text(if (groupCreating) "MEMBUAT..." else "BUAT GRUP") }
        },
        dismissButton = { ZoraTextButton(onClick = { showCreateGroup = false }) { Text("BATAL") } }
    )
    if (showLogout) ZoraAlertDialog(
        onDismissRequest = { showLogout = false },
        title = { Text("Keluar dari ZORA CHAT?") },
        text = { Text("Kamu perlu masuk kembali dengan Google untuk menggunakan akun ini.") },
        confirmButton = { ZoraTextButton(onClick = { showLogout = false; onSignOut() }) { Text("KELUAR") } },
        dismissButton = { ZoraTextButton(onClick = { showLogout = false }) { Text("BATAL") } }
    )
}


@Composable
private fun CallHistoryScreen(me: ZoraUser, isDark: Boolean, accent: Color, muted: Color, modifier: Modifier = Modifier) {
    var calls by remember { mutableStateOf<List<com.google.firebase.firestore.DocumentSnapshot>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("") }
    DisposableEffect(me.uid) {
        val reg = db.collection("calls").whereArrayContains("participants", me.uid).limit(100)
            .addSnapshotListener { snap, error ->
                if (error != null) { message = zoraErrorMessage(error, "Riwayat belum bisa dimuat."); loading = false }
                else { calls = snap?.documents.orEmpty().sortedByDescending { it.getTimestamp("createdAt")?.toDate()?.time ?: 0L }.take(50); loading = false }
            }
        onDispose { reg.remove() }
    }
    Column(modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
        Text("RIWAYAT PANGGILAN", color = accent, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(12.dp))
        when {
            loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = accent) }
            message.isNotBlank() -> Text(message, color = muted)
            calls.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Text("Belum ada riwayat panggilan.", color = muted) }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(calls, key = { it.id }) { item ->
                    val outgoing = item.getString("callerId") == me.uid
                    val type = if (item.getString("type") == "video") "Panggilan video" else "Panggilan suara"
                    val statusLabel = when (item.getString("status")) {
                        "ringing" -> "Memanggil"
                        "accepted" -> "Terhubung"
                        "ended" -> "Selesai"
                        "missed" -> "Tidak dijawab"
                        "rejected" -> "Ditolak"
                        "failed", "permission_denied" -> "Gagal tersambung"
                        else -> "—"
                    }
                    val duration = item.getLong("durationSeconds") ?: 0L
                    Row(Modifier.fillMaxWidth().animateItem().animateContentSize().zoraGlassSurface(isDark).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (item.getString("type") == "video") Icons.Filled.VideoCall else Icons.Filled.Call, contentDescription = type, tint = accent, modifier = Modifier.size(24.dp))
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(type, color = if (isDark) White else Color(0xFF14283B), fontWeight = FontWeight.SemiBold)
                            Text(if (outgoing) "Keluar" else "Masuk", color = muted, fontSize = 11.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(statusLabel, color = muted, fontSize = 11.sp)
                            if (duration > 0L) Text(String.format(java.util.Locale.US, "%02d:%02d", duration / 60L, duration % 60L), color = muted, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerifiedBadge() {
    Canvas(Modifier.size(17.dp)) {
        val d = size.minDimension
        drawCircle(color = Color(0xFF7AA7FF), radius = d / 2f)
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
private fun UserRow(user: ZoraUser, isDark: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(modifier.fillMaxWidth().animateContentSize().zoraGlassSurface(isDark).clickable { onClick() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(user.displayName, user.online, user.photoUrl)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(user.displayName.ifBlank { user.username }, color = White, fontWeight = FontWeight.SemiBold)
                if (user.verified) VerifiedBadge()
            }
            Text("@${user.username}", color = Soft, fontSize = 12.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) { Text("CHAT", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold); Icon(Icons.Filled.ArrowForward, contentDescription = null, tint = Mint, modifier = Modifier.size(13.dp)) }
    }
}

@Composable
private fun ChatRow(chat: ChatPreview, myUid: String, isDark: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val user = chat.other
    if (!chat.isGroup && user == null) return
    val label = if (chat.isGroup) chat.title.ifBlank { "Grup ZORA" } else user?.let { it.displayName.ifBlank { it.username } } ?: "Pengguna"
    Row(modifier.fillMaxWidth().animateContentSize().zoraGlassSurface(isDark).clickable { onClick() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(label, user?.online == true)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = White, fontWeight = FontWeight.SemiBold)
                if (user?.verified == true) VerifiedBadge()
            }
            Text(if (chat.lastMessage.isBlank()) if (chat.isGroup) "${chat.memberIds.size} anggota" else "Mulai percakapan" else chat.lastMessage, color = Soft, fontSize = 12.sp, maxLines = 1)
        }
        if (chat.unreadCount > 0) Box(Modifier.padding(start = 8.dp).sizeIn(minWidth = 22.dp, minHeight = 22.dp).clip(CircleShape).background(Color(0xFF2589F5)), contentAlignment = Alignment.Center) { Text(if (chat.unreadCount > 99) "99+" else chat.unreadCount.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp)) }
        else if (chat.lastSenderId == myUid && chat.lastMessage.isNotBlank()) Icon(Icons.Filled.Check, contentDescription = "Pesan terkirim", tint = Mint, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun Avatar(name: String, online: Boolean, photoUrl: String = "") {
    Box {
        Box(Modifier.size(48.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF354779), Color(0xFF1B3444)))), contentAlignment = Alignment.Center) {
            if (photoUrl.isNotBlank()) coil.compose.AsyncImage(model = photoUrl, contentDescription = "Foto profil", modifier = Modifier.fillMaxSize().clip(CircleShape))
            else Text(name.take(1).uppercase().ifBlank { "Z" }, color = Mint, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        if (online) Box(Modifier.align(Alignment.BottomEnd).size(11.dp).clip(CircleShape).background(Mint))
    }
}

@Composable
private fun ChatScreen(me: ZoraUser, chat: ChatPreview, isDark: Boolean, onBack: () -> Unit, onOpenChat: (ChatPreview) -> Unit) {
    val callContext = LocalContext.current
    val chatText = if (isDark) White else Color(0xFF14283B)
    val chatMuted = if (isDark) Soft else Color(0xFF627789)
    val chatAccent = if (isDark) Mint else Color(0xFF5369B1)
    val chatPanel = if (isDark) Panel else Color(0xFFFFFFFF)
    val chatBg = if (isDark) Ink else Color(0xFFF3F7FA)
    var other by remember { mutableStateOf(chat.other) }
    val isPeerBlocked = other?.uid?.let { it in me.blockedUsers } == true
    var currentMemberIds by remember(chat.id) { mutableStateOf(chat.memberIds) }
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    // Simpan draf secara lokal untuk setiap percakapan.
    val draftPreferences = remember { callContext.getSharedPreferences("zora_chat_drafts", android.content.Context.MODE_PRIVATE) }
    var draft by remember(chat.id) { mutableStateOf(draftPreferences.getString(chat.id, "").orEmpty()) }
    var replyingTo by remember(chat.id) { mutableStateOf<ChatMessage?>(null) }
    var error by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) } 
    var oneViewNext by remember { mutableStateOf(false) }
    var openedOnceMessageIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isRecording by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordFile by remember { mutableStateOf<File?>(null) }
    var mediaBusy by remember { mutableStateOf(false) }
    fun sendUploadedMedia(uri: Uri, type: String, oneView: Boolean = false) {
        mediaBusy = true
        val fileName = "${System.currentTimeMillis()}_${java.util.UUID.randomUUID()}"
        val storageRef = FirebaseStorage.getInstance().reference.child("chats/${chat.id}/$fileName")
        storageRef.putFile(uri).continueWithTask { task ->
            if (!task.isSuccessful) throw task.exception ?: IllegalStateException("Upload media gagal.")
            storageRef.downloadUrl
        }.addOnSuccessListener { download ->
            val chatRef = db.collection("chats").document(chat.id)
            val messageRef = chatRef.collection("messages").document()
            val label = when (type) { "sticker" -> "Stiker"; "audio" -> "Pesan suara"; "image" -> if (oneView) "Foto sekali lihat" else "Foto"; else -> "Media" }
            db.runBatch { batch ->
                batch.set(messageRef, mapOf(
                    "text" to label, "senderId" to me.uid, "createdAt" to FieldValue.serverTimestamp(),
                    "readBy" to listOf(me.uid), "deliveredTo" to listOf(me.uid),
                    "mediaUrl" to download.toString(), "mediaType" to type,
                    "viewOnce" to oneView, "viewedBy" to listOf(me.uid)
                ))
                batch.update(chatRef, mapOf("lastMessage" to label, "lastSenderId" to me.uid, "updatedAt" to FieldValue.serverTimestamp()))
                currentMemberIds.filter { it != me.uid }.forEach { uid ->
                    batch.update(chatRef, FieldPath.of("unreadCounts", uid), FieldValue.increment(1))
                }
            }.addOnSuccessListener { mediaBusy = false; oneViewNext = false }
                .addOnFailureListener { mediaBusy = false; error = zoraErrorMessage(it, "Media gagal dikirim.") }
        }.addOnFailureListener { mediaBusy = false; error = zoraErrorMessage(it, "Upload media gagal.") }
    }
    val stickerPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) sendUploadedMedia(uri, "sticker")
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) sendUploadedMedia(uri, "image", oneViewNext)
    }
    fun beginVoiceRecording() {
        try {
            val file = File(callContext.cacheDir, "zora_vn_${System.currentTimeMillis()}.m4a")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(callContext) else MediaRecorder()
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mediaRecorder.setOutputFile(file.absolutePath)
            mediaRecorder.prepare()
            mediaRecorder.start()
            recorder = mediaRecorder
            recordFile = file
            isRecording = true
        } catch (e: Exception) {
            recorder?.release()
            recorder = null
            isRecording = false
            error = "Tidak bisa mulai merekam suara: ${e.message.orEmpty()}"
        }
    }
    val audioPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) beginVoiceRecording() else error = "Izin mikrofon diperlukan untuk merekam VN."
    }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var showPollDialog by remember { mutableStateOf(false) }
    var pollQuestion by remember { mutableStateOf("") }
    var pollOptionsDraft by remember { mutableStateOf(listOf("", "")) }
    var forwardingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showMessageSearch by remember { mutableStateOf(false) }
    var showFavoritesOnly by remember(chat.id) { mutableStateOf(false) }
    var messageSearch by remember { mutableStateOf("") }
    var deleteError by remember { mutableStateOf("") }
    var showContacts by remember { mutableStateOf(false) }
    var showChatMenu by remember { mutableStateOf(false) }
    var showGroupMembers by remember { mutableStateOf(false) }
    var contactSearch by remember { mutableStateOf("") }
    var contacts by remember { mutableStateOf<List<ZoraUser>>(emptyList()) }
    var contactsLoading by remember { mutableStateOf(false) }
    var contactError by remember { mutableStateOf("") }
    var callNotice by remember { mutableStateOf("") }
    var notificationsMuted by remember(chat.id, me.uid) { mutableStateOf(me.uid in chat.mutedBy) }
    var showReportDialog by remember { mutableStateOf(false) }
    var reportDetails by remember { mutableStateOf("") }
    var typingNames by remember(chat.id) { mutableStateOf<List<String>>(emptyList()) }
    val typingRef = remember(chat.id, me.uid) { db.collection("chats").document(chat.id).collection("typing").document(me.uid) }
    val typingHandler = remember(chat.id) { Handler(Looper.getMainLooper()) }
    val stopTypingRunnable = remember(chat.id, me.uid) { Runnable { typingRef.set(mapOf("isTyping" to false, "updatedAt" to FieldValue.serverTimestamp()), com.google.firebase.firestore.SetOptions.merge()) } }
    val listState = rememberLazyListState() 
    val audioPermissionGranted = ContextCompat.checkSelfPermission(callContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    DisposableEffect(chat.id) {
        onDispose {
            try { recorder?.stop() } catch (_: Exception) { }
            recorder?.release()
            recorder = null
            recordFile?.delete()
        }
    }

    DisposableEffect(chat.id) {
        val reg = db.collection("chats").document(chat.id).addSnapshotListener { doc, _ ->
            if (doc != null && doc.exists()) currentMemberIds = (doc.get("memberIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
        }
        onDispose { reg.remove() }
    }
    LaunchedEffect(chat.id) {
        if (other == null) {
            val otherId = currentMemberIds.firstOrNull { it != me.uid }
            if (otherId != null) db.collection("users").document(otherId).get().addOnSuccessListener { d ->
                if (d.exists()) other = parseZoraUser(d)
            }
        }
    }
    DisposableEffect(other?.uid) {
        val uid = other?.uid
        if (uid == null) { onDispose { } } else {
            val userReg = db.collection("users").document(uid).addSnapshotListener { doc, _ ->
                if (doc != null && doc.exists()) other = parseZoraUser(doc)
            }
            onDispose { userReg.remove() }
        }
    }
    DisposableEffect(chat.id) {
        val reg = db.collection("chats").document(chat.id).collection("typing")
            .whereEqualTo("isTyping", true)
            .addSnapshotListener { snap, _ ->
                typingNames = snap?.documents.orEmpty().mapNotNull { doc ->
                    val updated = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                    val fresh = System.currentTimeMillis() - updated < 8_000L
                    if (fresh && doc.getBoolean("isTyping") == true && doc.id != me.uid && currentMemberIds.contains(doc.id)) doc.id else null
                }
            }
        onDispose { reg.remove() }
    }
    DisposableEffect(chat.id, me.uid) {
        onDispose {
            typingHandler.removeCallbacks(stopTypingRunnable)
            typingRef.set(mapOf("isTyping" to false, "updatedAt" to FieldValue.serverTimestamp()), com.google.firebase.firestore.SetOptions.merge())
        }
    }
    DisposableEffect(chat.id) {
        val reg = db.collection("chats").document(chat.id).collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, e ->
                if (e != null) error = zoraErrorMessage(e, "Gagal memuat pesan.")
                else {
                    val incoming = snap?.documents.orEmpty().filter { it.getString("senderId") != me.uid }
                    incoming.forEach { doc ->
                        val delivered = (doc.get("deliveredTo") as? List<*>)?.filterIsInstance<String>().orEmpty()
                        if (me.uid !in delivered) {
                            doc.reference.update("deliveredTo", FieldValue.arrayUnion(me.uid))
                        }
                    }
                    messages = snap?.documents.orEmpty().map { d ->
                        ChatMessage(d.id, d.getString("text").orEmpty(), d.getString("senderId").orEmpty(),
                            d.getTimestamp("createdAt"), (d.get("readBy") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                            (d.get("deletedFor") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                            (d.get("deliveredTo") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                            d.getBoolean("deletedForAll") == true,
                            d.getString("mediaUrl").orEmpty(), d.getString("mediaType").orEmpty(),
                            d.getBoolean("viewOnce") == true,
                            (d.get("viewedBy") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                            (d.get("favoriteBy") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                            d.getString("replyToText").orEmpty(), d.getString("replyToSender").orEmpty(),
                            (d.get("reactionBy") as? Map<*, *>)?.mapNotNull { (key, value) ->
                                val uid = key as? String
                                val reaction = value as? String
                                if (uid != null && reaction != null) uid to reaction else null
                            }?.toMap() ?: emptyMap<String, String>(),
                            (d.get("pinnedBy") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                            d.getTimestamp("editedAt") != null,
                            (d.get("pollOptions") as? List<*>)?.filterIsInstance<String>().orEmpty(),
                            (d.get("pollVotes") as? Map<*, *>)?.mapNotNull { (key, value) ->
                                val uid = key as? String
                                val option = value as? String
                                if (uid != null && option != null) uid to option else null
                            }?.toMap() ?: emptyMap<String, String>())
                    }.filterNot { me.uid in it.deletedFor || it.senderId in me.blockedUsers }
                    if (messages.isNotEmpty()) db.collection("chats").document(chat.id).collection("messages")
                        .whereNotEqualTo("senderId", me.uid).get().addOnSuccessListener { unseen ->
                            db.runBatch { batch ->
                                unseen.documents.forEach { d ->
                                    val read = (d.get("readBy") as? List<*>)?.filterIsInstance<String>().orEmpty()
                                    if (me.uid !in read) batch.update(d.reference, "readBy", FieldValue.arrayUnion(me.uid))
                                }
                                batch.update(db.collection("chats").document(chat.id), FieldPath.of("unreadCounts", me.uid), 0L)
                            }
                        }
                }
            }
        onDispose { reg.remove() }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(if (isDark) Color(0xFF111A30) else Color(0xFFEAF2F6), chatBg)))) {
        Row(Modifier.fillMaxWidth().zoraGlassSurface(isDark).padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.ArrowBack, contentDescription = "Kembali", tint = chatAccent, modifier = Modifier.clickable { onBack() }.padding(horizontal = 7.dp).size(24.dp))
            Avatar(if (chat.isGroup) chat.title else other?.displayName.orEmpty(), other?.online == true, other?.photoUrl.orEmpty())
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (chat.isGroup) chat.title.ifBlank { "Grup ZORA" } else other?.displayName?.ifBlank { other?.username ?: "Percakapan" } ?: "Percakapan", color = chatText, fontWeight = FontWeight.Bold, maxLines = 1)
                    if (other?.verified == true) VerifiedBadge()
                }
                Text(
                    when {
                        typingNames.isNotEmpty() -> if (chat.isGroup) "Sedang mengetik..." else "Mengetik..."
                        chat.isGroup -> "${currentMemberIds.size} anggota"
                        other?.online == true -> "online"
                        else -> other?.lastSeen?.toDate()?.let { "Terakhir dilihat ${SimpleDateFormat("dd MMM, HH:mm", Locale("id", "ID")).format(it)}" } ?: "@${other?.username.orEmpty()}"
                    },
                    color = if (typingNames.isNotEmpty()) chatAccent else chatMuted,
                    fontSize = 11.sp,
                    fontWeight = if (typingNames.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal
                )
            }
            if (!chat.isGroup) Icon(Icons.Filled.Call, contentDescription = "Panggilan suara", tint = chatAccent, modifier = Modifier.clickable {
                val peer = other
                if (peer != null) db.collection("calls").add(mapOf("chatId" to chat.id, "callerId" to me.uid, "receiverId" to peer.uid, "participants" to listOf(me.uid, peer.uid), "type" to "audio", "status" to "ringing", "createdAt" to FieldValue.serverTimestamp()))
                    .addOnSuccessListener { call ->
                        callContext.startActivity(Intent(callContext, WebRtcCallActivity::class.java).apply {
                            putExtra("callId", call.id); putExtra("caller", true); putExtra("type", "audio"); putExtra("remoteUid", peer.uid); putExtra("remoteName", peer.displayName.ifBlank { peer.username }); putExtra("isDark", isDark)
                        })
                        callNotice = "Memanggil ${peer.displayName.ifBlank { peer.username }}..."
                    }
                    .addOnFailureListener { callNotice = zoraErrorMessage(it, "Panggilan gagal dibuat.") }
                else callNotice = "Data kontak belum tersedia."
            }.padding(horizontal = 7.dp).size(24.dp))
            if (!chat.isGroup) Icon(Icons.Filled.VideoCall, contentDescription = "Panggilan video", tint = chatAccent, modifier = Modifier.clickable {
                val peer = other
                if (peer != null) db.collection("calls").add(mapOf("chatId" to chat.id, "callerId" to me.uid, "receiverId" to peer.uid, "participants" to listOf(me.uid, peer.uid), "type" to "video", "status" to "ringing", "createdAt" to FieldValue.serverTimestamp()))
                    .addOnSuccessListener { call ->
                        callContext.startActivity(Intent(callContext, WebRtcCallActivity::class.java).apply {
                            putExtra("callId", call.id); putExtra("caller", true); putExtra("type", "video"); putExtra("remoteUid", peer.uid); putExtra("remoteName", peer.displayName.ifBlank { peer.username }); putExtra("isDark", isDark)
                        })
                        callNotice = "Memulai panggilan video dengan ${peer.displayName.ifBlank { peer.username }}..."
                    }
                    .addOnFailureListener { callNotice = zoraErrorMessage(it, "Video call gagal dibuat.") }
                else callNotice = "Data kontak belum tersedia."
            }.padding(horizontal = 7.dp).size(26.dp))
            Box {
                Icon(Icons.Filled.MoreVert, contentDescription = "Menu chat", tint = chatText, modifier = Modifier.clickable { showChatMenu = true }.padding(horizontal = 7.dp).size(24.dp))
                DropdownMenu(expanded = showChatMenu, onDismissRequest = { showChatMenu = false }) {
                    DropdownMenuItem(text = { Text("Cari pesan") }, onClick = { showChatMenu = false; showMessageSearch = !showMessageSearch; messageSearch = "" })
                    DropdownMenuItem(text = { Text("Buat jajak pendapat") }, onClick = { showChatMenu = false; showPollDialog = true; pollQuestion = ""; pollOptionsDraft = listOf("", "") })
                    DropdownMenuItem(text = { Text(if (showFavoritesOnly) "Tampilkan semua pesan" else "Pesan favorit chat ini") }, onClick = { showChatMenu = false; showFavoritesOnly = !showFavoritesOnly })
                    DropdownMenuItem(text = { Text(if (me.uid in chat.archivedBy) "Keluarkan dari arsip" else "Arsipkan percakapan") }, onClick = {
                        val update = if (me.uid in chat.archivedBy) FieldValue.arrayRemove(me.uid) else FieldValue.arrayUnion(me.uid)
                        db.collection("chats").document(chat.id).update("archivedBy", update)
                            .addOnSuccessListener { showChatMenu = false; onBack() }
                            .addOnFailureListener { callNotice = zoraErrorMessage(it, "Gagal mengubah arsip."); showChatMenu = false }
                    })
                    DropdownMenuItem(text = { Text(if (notificationsMuted) "Aktifkan notifikasi chat" else "Bisukan notifikasi chat") }, onClick = {
                        val update = if (notificationsMuted) FieldValue.arrayRemove(me.uid) else FieldValue.arrayUnion(me.uid)
                        db.collection("chats").document(chat.id).update("mutedBy", update)
                            .addOnSuccessListener {
                                notificationsMuted = !notificationsMuted
                                showChatMenu = false
                                callNotice = if (notificationsMuted) "Notifikasi chat dibisukan." else "Notifikasi chat diaktifkan."
                            }
                            .addOnFailureListener { callNotice = zoraErrorMessage(it, "Gagal mengubah notifikasi."); showChatMenu = false }
                    })
                    if (chat.isGroup) DropdownMenuItem(text = { Text("Anggota grup") }, onClick = {
                        showChatMenu = false
                        showGroupMembers = true
                    })
                    if (!chat.isGroup && other != null) DropdownMenuItem(
                        text = { Text(if (isPeerBlocked) "Buka blokir pengguna" else "Blokir pengguna") },
                        onClick = {
                            val targetUid = other?.uid.orEmpty()
                            if (targetUid.isNotBlank()) {
                                val update = if (isPeerBlocked) FieldValue.arrayRemove(targetUid) else FieldValue.arrayUnion(targetUid)
                                db.collection("users").document(me.uid).update("blockedUsers", update)
                                    .addOnSuccessListener { showChatMenu = false; onBack() }
                                    .addOnFailureListener { callNotice = zoraErrorMessage(it, "Gagal mengubah blokir."); showChatMenu = false }
                            }
                        }
                    )
                    if (!chat.isGroup && other != null) DropdownMenuItem(
                        text = { Text("Laporkan pengguna") },
                        onClick = { showChatMenu = false; showReportDialog = true; reportDetails = "" }
                    )
                    DropdownMenuItem(text = { Text("Kontak") }, onClick = {
                        showChatMenu = false; showContacts = true; contactsLoading = true; contactError = ""
                        db.collection("users").limit(100).get().addOnSuccessListener { snap ->
                            contacts = snap.documents.filter { it.id != me.uid }.map { d ->
                                parseZoraUser(d)
                            }.sortedBy { it.username.lowercase() }
                            contactsLoading = false
                        }.addOnFailureListener { contactError = zoraErrorMessage(it, "Kontak gagal dimuat."); contactsLoading = false }
                    })
                }
            }
        }
        if (showMessageSearch) {
            OutlinedTextField(
                value = messageSearch,
                onValueChange = { messageSearch = it.take(120) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                singleLine = true,
                label = { Text("Cari isi percakapan") },
                trailingIcon = { TextButton(onClick = { showMessageSearch = false; messageSearch = "" }) { Text("Tutup") } }
            )
        }
        if (showFavoritesOnly) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("PESAN FAVORIT CHAT INI", color = chatAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { showFavoritesOnly = false }) { Text("Tampilkan semua") }
        }
        HorizontalDivider(color = if (isDark) Panel2 else Color(0xFFDCE6EC))
        val visibleMessages = messages.filter { (!showFavoritesOnly || me.uid in it.favoriteBy) && (messageSearch.isBlank() || it.text.contains(messageSearch, ignoreCase = true)) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            items(visibleMessages, key = { it.id }) { msg ->
                val mine = msg.senderId == me.uid
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Column(Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(if (mine) listOf(Color(0xE64B5F9C), Color(0xD934477D)) else if (isDark) listOf(Color(0xD9232E49), Color(0xB8141D33)) else listOf(Color(0xF7FFFFFF), Color(0xDDEAF5F7)))).border(1.dp, Color.White.copy(alpha = if (isDark) .14f else .65f), RoundedCornerShape(18.dp)).pointerInput(msg.id) { detectTapGestures(onLongPress = { selectedMessage = msg; showDeleteDialog = true }) }.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        if (me.uid in msg.pinnedBy && !msg.deletedForAll) {
                            Text("Disematkan untuk Anda", color = if (mine || isDark) Soft else chatMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (me.uid in msg.favoriteBy && !msg.deletedForAll) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.Star, contentDescription = "Pesan favorit", tint = Color(0xFFFFD166), modifier = Modifier.size(13.dp))
                                Text("Pesan favorit", color = if (mine || isDark) Soft else chatMuted, fontSize = 10.sp)
                            }
                        }
                        if (msg.replyToText.isNotBlank()) {
                            Text("Membalas ${msg.replyToSender.ifBlank { "pesan" }}", color = if (mine || isDark) Soft else chatMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            Text(msg.replyToText, color = if (mine || isDark) Soft else chatMuted, fontSize = 12.sp, maxLines = 2)
                        }
                        if (msg.deletedForAll) {
                            Text("Pesan ini dihapus untuk semua", color = chatMuted, fontSize = 12.sp, fontStyle = FontStyle.Italic)
                        } else if (msg.mediaType == "poll") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("JAJAK PENDAPAT", color = if (mine || isDark) Soft else chatMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(msg.text, color = if (mine || isDark) White else chatText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                msg.pollOptions.forEach { option ->
                                    val count = msg.pollVotes.values.count { it == option }
                                    val selected = msg.pollVotes[me.uid] == option
                                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) Color(0x553E83B8) else if (isDark) Color(0x332D3D58) else Color(0xFFE5EEF4))
                                        .clickable {
                                            val ref = db.collection("chats").document(chat.id).collection("messages").document(msg.id)
                                            if (selected) ref.update("pollVotes.${me.uid}", FieldValue.delete())
                                            else ref.update("pollVotes.${me.uid}", option)
                                        }.padding(horizontal = 9.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(option, color = if (mine || isDark) White else chatText, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                        Text(count.toString(), color = if (mine || isDark) Soft else chatMuted, fontSize = 11.sp)
                                        if (selected) Icon(Icons.Filled.Check, contentDescription = "Pilihan Anda", tint = chatAccent, modifier = Modifier.padding(start = 4.dp).size(14.dp))
                                    }
                                }
                                Text("${msg.pollVotes.size} suara", color = if (mine || isDark) Soft else chatMuted, fontSize = 10.sp)
                            }
                        } else if (msg.mediaType == "sticker") {
                            AsyncImage(model = msg.mediaUrl, contentDescription = "Stiker", modifier = Modifier.size(150.dp), contentScale = ContentScale.Fit)
                        } else if (msg.mediaType == "audio") {
                            ZoraTextButton(onClick = { try { callContext.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(msg.mediaUrl), "audio/*")) } catch (_: Exception) { error = "Tidak ada pemutar audio yang tersedia." } }) {
                                Text("▶  Putar pesan suara", color = if (mine || isDark) White else chatText)
                            }
                        } else if (msg.mediaUrl.isNotBlank() && msg.viewOnce) {
                            if (mine) Text("Foto sekali lihat terkirim", color = White, fontSize = 13.sp)
                            else if (msg.id in openedOnceMessageIds) AsyncImage(model = msg.mediaUrl, contentDescription = "Foto sekali lihat", modifier = Modifier.widthIn(max = 240.dp).heightIn(max = 260.dp), contentScale = ContentScale.Crop)
                            else if (me.uid in msg.viewedBy) Text("Foto sekali lihat sudah dibuka", color = chatMuted, fontSize = 12.sp, fontStyle = FontStyle.Italic)
                            else ZoraTextButton(onClick = {
                                openedOnceMessageIds = openedOnceMessageIds + msg.id
                                db.collection("chats").document(chat.id).collection("messages").document(msg.id).update("viewedBy", FieldValue.arrayUnion(me.uid))
                            }) { Text("Buka sekali lihat", color = if (isDark) White else chatText) }
                        } else if (msg.mediaUrl.isNotBlank()) {
                            AsyncImage(model = msg.mediaUrl, contentDescription = "Foto", modifier = Modifier.widthIn(max = 240.dp).heightIn(max = 260.dp), contentScale = ContentScale.Crop)
                        } else Text(msg.text, color = if (mine || isDark) White else chatText, fontSize = 14.sp)
                        if (msg.edited && !msg.deletedForAll) {
                            Text("Diedit", color = if (mine || isDark) Soft else chatMuted, fontSize = 9.sp, modifier = Modifier.align(Alignment.End))
                        }
                        if (msg.reactionBy.isNotEmpty() && !msg.deletedForAll) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                                msg.reactionBy.values.groupingBy { it }.eachCount().forEach { (emoji, count) ->
                                    Text("$emoji $count", color = if (isDark || mine) White else chatText, fontSize = 10.sp,
                                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (isDark) Color(0x553C5274) else Color(0xFFE3EDF5))
                                            .clickable {
                                                val ref = db.collection("chats").document(chat.id).collection("messages").document(msg.id)
                                                if (msg.reactionBy[me.uid] == emoji) ref.update("reactionBy.${me.uid}", FieldValue.delete())
                                                else ref.update("reactionBy.${me.uid}", emoji)
                                            }.padding(horizontal = 7.dp, vertical = 3.dp))
                                }
                            }
                        }
                        if (mine) {
                            val peerIds = currentMemberIds.filter { it != me.uid }
                            val isRead = peerIds.isNotEmpty() && peerIds.all { it in msg.readBy }
                            val isDelivered = peerIds.isNotEmpty() && peerIds.all { it in msg.deliveredTo || it in msg.readBy }
                            val receipt = when {
                                isRead -> "read"
                                isDelivered -> "delivered"
                                else -> "sent"
                            }
                            Icon(
                                if (receipt == "sent") Icons.Filled.Check else Icons.Filled.DoneAll,
                                contentDescription = when (receipt) { "read" -> "Dibaca"; "delivered" -> "Terkirim"; else -> "Terkirim" },
                                tint = if (isRead) Color(0xFF2589F5) else Soft,
                                modifier = Modifier.align(Alignment.End).padding(top = 4.dp).size(14.dp)
                            )
                        }
                    }
                }
            }
        }
        if (callNotice.isNotBlank()) Text(callNotice, color = Mint, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp).clickable { callNotice = "" })
        if (error.isNotBlank()) Text(error, color = Color(0xFFFFC4A8), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
        if (deleteError.isNotBlank()) Text(deleteError, color = Color(0xFFFFC4A8), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
        if (isPeerBlocked) Text("Pengguna ini diblokir. Buka blokir untuk melanjutkan percakapan.", color = chatMuted, fontSize = 11.sp, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp))
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                ZoraTextButton(onClick = { stickerPicker.launch("image/*") }, enabled = !mediaBusy && !isPeerBlocked) { Text("Stiker") }
                ZoraTextButton(onClick = { photoPicker.launch("image/*") }, enabled = !mediaBusy && !isPeerBlocked) { Text("Foto") }
                ZoraTextButton(onClick = {
                    if (isRecording) {
                        try {
                            recorder?.stop()
                            recorder?.release()
                            recorder = null
                            isRecording = false
                            recordFile?.let { file -> sendUploadedMedia(Uri.fromFile(file), "audio") }
                        } catch (_: Exception) { recorder?.release(); recorder = null; isRecording = false; error = "Rekaman VN gagal disimpan." }
                    } else if (audioPermissionGranted) beginVoiceRecording()
                    else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }, enabled = !mediaBusy && !isPeerBlocked) { Text(if (isRecording) "Kirim VN" else "VN", color = if (isRecording) Color(0xFFE15B64) else chatAccent) }
                ZoraTextButton(onClick = { oneViewNext = !oneViewNext }, enabled = !mediaBusy && !isPeerBlocked) { Text(if (oneViewNext) "1x lihat: aktif" else "1x lihat", color = if (oneViewNext) chatAccent else chatMuted) }
                if (mediaBusy) CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp)
            }
            if (replyingTo != null) Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Membalas ${if (replyingTo?.senderId == me.uid) "pesan sendiri" else other?.displayName?.ifBlank { other?.username ?: "kontak" } ?: "anggota"}", color = chatAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text(replyingTo?.text.orEmpty().ifBlank { "Media" }, color = chatMuted, fontSize = 11.sp, maxLines = 1)
                }
                TextButton(onClick = { replyingTo = null }) { Text("Batal") }
            }
            if (draft.isNotBlank()) Text("Draf tersimpan di perangkat ini", color = chatMuted, fontSize = 10.sp, modifier = Modifier.padding(start = 18.dp, bottom = 3.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(if (isDark) listOf(Color(0xE6233048), Color(0xD9142035)) else listOf(Color(0xF7FFFFFF), Color(0xDDEAF5F7)))).border(1.dp, Color.White.copy(alpha = if (isDark) .20f else .72f), RoundedCornerShape(24.dp)).padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.Bottom) {
            OutlinedTextField(
                value = draft, onValueChange = { value ->
                    draft = value.take(4000)
                    if (draft.isBlank()) draftPreferences.edit().remove(chat.id).apply()
                    else draftPreferences.edit().putString(chat.id, draft).apply()
                    typingHandler.removeCallbacks(stopTypingRunnable)
                    if (value.isNotBlank()) {
                        typingRef.set(mapOf("isTyping" to true, "updatedAt" to FieldValue.serverTimestamp()), com.google.firebase.firestore.SetOptions.merge())
                        typingHandler.postDelayed(stopTypingRunnable, 1800L)
                    } else {
                        typingRef.set(mapOf("isTyping" to false, "updatedAt" to FieldValue.serverTimestamp()), com.google.firebase.firestore.SetOptions.merge())
                    }
                }, modifier = Modifier.weight(1f),
                readOnly = isPeerBlocked,
                placeholder = { Text(if (isPeerBlocked) "Buka blokir untuk mengirim pesan" else "Tulis pesan...") }, shape = RoundedCornerShape(22.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                maxLines = 5
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    val text = draft.trim()
                    if (text.isNotEmpty() && !sending) {
                        sending = true
                        typingHandler.removeCallbacks(stopTypingRunnable)
                        typingRef.set(mapOf("isTyping" to false, "updatedAt" to FieldValue.serverTimestamp()), com.google.firebase.firestore.SetOptions.merge())
                        val chatRef = db.collection("chats").document(chat.id)
                        val messageRef = chatRef.collection("messages").document()
                        val reply = replyingTo
                        val payload = mutableMapOf<String, Any>("text" to text, "senderId" to me.uid, "createdAt" to FieldValue.serverTimestamp(), "readBy" to listOf(me.uid), "deliveredTo" to listOf(me.uid))
                        if (reply != null) {
                            payload["replyToId"] = reply.id
                            payload["replyToText"] = reply.text.take(180)
                            payload["replyToSender"] = if (reply.senderId == me.uid) "Anda" else (other?.displayName?.ifBlank { other?.username ?: "Kontak" } ?: "Anggota")
                        }
                        db.runBatch { batch ->
                            batch.set(messageRef, payload)
                            val chatUpdates = mutableMapOf<String, Any>(
                                "memberIds" to currentMemberIds,
                                "lastMessage" to text,
                                "lastSenderId" to me.uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            batch.update(chatRef, chatUpdates)
                            currentMemberIds.filter { it != me.uid }.forEach { memberId ->
                                batch.update(chatRef, FieldPath.of("unreadCounts", memberId), FieldValue.increment(1))
                            }
                        }.addOnSuccessListener { draft = ""; replyingTo = null; draftPreferences.edit().remove(chat.id).apply(); sending = false }
                            .addOnFailureListener { error = zoraErrorMessage(it, "Pesan gagal dikirim."); sending = false }
                    }
                },
                enabled = draft.isNotBlank() && !sending && !isPeerBlocked, modifier = Modifier.height(52.dp), shape = RoundedCornerShape(18.dp)
            ) { Text(if (sending) "…" else "Kirim") }
            }
        }

    }
    if (showGroupMembers) GroupMembersDialog(
        isDark = isDark,
        chatId = chat.id,
        memberIds = currentMemberIds,
        admins = chat.admins,
        currentUid = me.uid,
        onClose = { showGroupMembers = false }
    )
    if (showContacts) ZoraAlertDialog(
        onDismissRequest = { showContacts = false },
        title = { Text("Kontak", color = White) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = contactSearch, onValueChange = { contactSearch = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Cari nama atau username") })
                when {
                    contactsLoading -> Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Mint) }
                    contactError.isNotBlank() -> Text(contactError, color = Color(0xFFFFC4A8))
                    else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(contacts.filter { it.username.contains(contactSearch.removePrefix("@"), true) || it.displayName.contains(contactSearch, true) }, key = { it.uid }) { user ->
                            Row(Modifier.fillMaxWidth().zoraGlassSurface(isDark).clickable {
                                val members = listOf(me.uid, user.uid).sorted()
                                val id = members.joinToString("_")
                                val target = ChatPreview(id, members, "", "", null, user)
                                db.collection("chats").document(id).set(mapOf("memberIds" to members, "updatedAt" to FieldValue.serverTimestamp()), com.google.firebase.firestore.SetOptions.merge())
                                    .addOnSuccessListener {
                                        val forward = forwardingMessage
                                        if (forward == null) {
                                            showContacts = false
                                            onOpenChat(target)
                                        } else {
                                            val forwardedText = if (forward.text.isNotBlank()) "Diteruskan:\n${forward.text}" else "Diteruskan: ${if (forward.mediaType.isNotBlank()) "Media" else "Pesan"}"
                                            val targetRef = db.collection("chats").document(id)
                                            val newMessage = targetRef.collection("messages").document()
                                            db.runBatch { batch ->
                                                batch.set(newMessage, mapOf("text" to forwardedText, "senderId" to me.uid, "createdAt" to FieldValue.serverTimestamp(), "readBy" to listOf(me.uid), "deliveredTo" to listOf(me.uid), "forwarded" to true, "forwardedFromChat" to chat.id))
                                                batch.set(targetRef, mapOf("memberIds" to members, "lastMessage" to forwardedText, "lastSenderId" to me.uid, "updatedAt" to FieldValue.serverTimestamp(), "unreadCounts" to mapOf(user.uid to 1L)), com.google.firebase.firestore.SetOptions.merge())
                                            }.addOnSuccessListener { forwardingMessage = null; showContacts = false; contactError = "" }
                                                .addOnFailureListener { contactError = zoraErrorMessage(it, "Pesan gagal diteruskan.") }
                                        }
                                    }
                                    .addOnFailureListener { contactError = zoraErrorMessage(it, "Tidak bisa membuka chat.") }
                            }.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                                Avatar(user.displayName, user.online)
                                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    Text(user.displayName.ifBlank { user.username }, color = White, fontWeight = FontWeight.SemiBold)
                                    Text("@${user.username}", color = chatMuted, fontSize = 11.sp)
                                }
                                if (user.verified) VerifiedBadge()
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { ZoraTextButton(onClick = { showContacts = false }) { Text("Tutup") } },
        containerColor = chatBg
    )
    if (showDeleteDialog && selectedMessage != null) {
        val target = selectedMessage!!
        val isMine = target.senderId == me.uid
        ZoraAlertDialog(
            onDismissRequest = { showDeleteDialog = false; selectedMessage = null },
            title = { Text("Hapus pesan?", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (target.deletedForAll) "Pesan ini sudah dihapus untuk semua." else target.text, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
                    Text("Kelola pesan atau hapus dari percakapan.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    if (!target.deletedForAll) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf("👍", "❤️", "😂", "😮", "😢", "🙏").forEach { emoji ->
                                Text(emoji, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                                    val ref = db.collection("chats").document(chat.id).collection("messages").document(target.id)
                                    if (target.reactionBy[me.uid] == emoji) ref.update("reactionBy.${me.uid}", FieldValue.delete())
                                    else ref.update("reactionBy.${me.uid}", emoji)
                                    showDeleteDialog = false
                                    selectedMessage = null
                                }.padding(5.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    ZoraTextButton(onClick = { replyingTo = target; showDeleteDialog = false; selectedMessage = null }) { Text("Balas pesan") }
                    ZoraTextButton(onClick = {
                        forwardingMessage = target
                        showDeleteDialog = false
                        selectedMessage = null
                        showContacts = true
                        contactsLoading = true
                        contactError = ""
                        db.collection("users").limit(100).get().addOnSuccessListener { snap ->
                            contacts = snap.documents.filter { it.id != me.uid }.map { parseZoraUser(it) }.sortedBy { it.username.lowercase() }
                            contactsLoading = false
                        }.addOnFailureListener { contactError = zoraErrorMessage(it, "Kontak gagal dimuat."); contactsLoading = false }
                    }) { Text("Teruskan pesan") }
                    if (!target.deletedForAll) ZoraTextButton(onClick = {
                        val pinRef = db.collection("chats").document(chat.id).collection("messages").document(target.id)
                        val change = if (me.uid in target.pinnedBy) FieldValue.arrayRemove(me.uid) else FieldValue.arrayUnion(me.uid)
                        pinRef.update("pinnedBy", change)
                            .addOnSuccessListener { showDeleteDialog = false; selectedMessage = null; deleteError = "" }
                            .addOnFailureListener { deleteError = zoraErrorMessage(it, "Gagal mengubah sematan."); showDeleteDialog = false; selectedMessage = null }
                    }) { Text(if (me.uid in target.pinnedBy) "Lepas sematan saya" else "Sematkan untuk saya") }
                    if (isMine && !target.deletedForAll && target.mediaUrl.isBlank()) ZoraTextButton(onClick = {
                        editingMessage = target
                        editDraft = target.text
                        showDeleteDialog = false
                        selectedMessage = null
                    }) { Text("Edit pesan") }
                    ZoraTextButton(onClick = {
                        val favoriteRef = db.collection("chats").document(chat.id).collection("messages").document(target.id)
                        val operation = if (me.uid in target.favoriteBy) FieldValue.arrayRemove(me.uid) else FieldValue.arrayUnion(me.uid)
                        favoriteRef.update("favoriteBy", operation)
                            .addOnSuccessListener { showDeleteDialog = false; selectedMessage = null; deleteError = "" }
                            .addOnFailureListener { deleteError = zoraErrorMessage(it, "Gagal mengubah pesan favorit."); showDeleteDialog = false; selectedMessage = null }
                    }) { Text(if (me.uid in target.favoriteBy) "Hapus dari favorit" else "Simpan ke favorit") }
                    ZoraTextButton(onClick = {
                        db.collection("chats").document(chat.id).collection("messages").document(target.id)
                            .update("deletedFor", FieldValue.arrayUnion(me.uid))
                            .addOnSuccessListener { showDeleteDialog = false; selectedMessage = null; deleteError = "" }
                            .addOnFailureListener { deleteError = zoraErrorMessage(it, "Gagal menghapus pesan."); showDeleteDialog = false; selectedMessage = null }
                    }) { Text("Hapus untuk saya") }
                    if (isMine && !target.deletedForAll) ZoraTextButton(onClick = {
                        val messageRef = db.collection("chats").document(chat.id).collection("messages").document(target.id)
                        val chatRef = db.collection("chats").document(chat.id)
                        db.runBatch { batch ->
                            batch.update(messageRef, mapOf(
                                "text" to "",
                                "deletedForAll" to true,
                                "deletedBy" to me.uid,
                                "deletedAt" to FieldValue.serverTimestamp()
                            ))
                            batch.update(chatRef, mapOf(                                "lastMessage" to "Pesan dihapus",
                                "lastSenderId" to me.uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            ))
                        }.addOnSuccessListener { showDeleteDialog = false; selectedMessage = null; deleteError = "" }
                            .addOnFailureListener { deleteError = zoraErrorMessage(it, "Gagal menghapus untuk semua."); showDeleteDialog = false; selectedMessage = null }
                    }) { Text("Hapus untuk semua", color = MaterialTheme.colorScheme.error) }
                    ZoraTextButton(onClick = { showDeleteDialog = false; selectedMessage = null }) { Text("Batal") }
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
    if (editingMessage != null) {
        val target = editingMessage!!
        ZoraAlertDialog(
            onDismissRequest = { editingMessage = null; editDraft = "" },
            title = { Text("Edit pesan") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it.take(4000) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Isi pesan") },
                    maxLines = 5
                )
            },
            confirmButton = {
                ZoraTextButton(onClick = {
                    val value = editDraft.trim()
                    if (value.isNotBlank()) {
                        val messageRef = db.collection("chats").document(chat.id).collection("messages").document(target.id)
                        val chatRef = db.collection("chats").document(chat.id)
                        val batch = db.batch()
                        batch.update(messageRef, mapOf("text" to value, "editedAt" to FieldValue.serverTimestamp()))
                        if (chat.lastSenderId == me.uid && chat.lastMessage == target.text) {
                            batch.update(chatRef, mapOf("lastMessage" to value, "updatedAt" to FieldValue.serverTimestamp()))
                        }
                        batch.commit().addOnSuccessListener { editingMessage = null; editDraft = ""; deleteError = "" }
                            .addOnFailureListener { deleteError = zoraErrorMessage(it, "Pesan gagal diedit."); editingMessage = null; editDraft = "" }
                    }
                }) { Text("Simpan") }
            },
            dismissButton = { ZoraTextButton(onClick = { editingMessage = null; editDraft = "" }) { Text("Batal") } },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
    if (showReportDialog && other != null) {
        ZoraAlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Laporkan pengguna") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Jelaskan alasan laporan. Laporan akan ditinjau oleh pengelola ZORA.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    OutlinedTextField(
                        value = reportDetails,
                        onValueChange = { reportDetails = it.take(1200) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Alasan laporan") },
                        minLines = 3,
                        maxLines = 5
                    )
                }
            },
            confirmButton = {
                ZoraTextButton(onClick = {
                    val details = reportDetails.trim()
                    val target = other
                    if (target != null && details.length >= 10) {
                        db.collection("reports").add(mapOf(
                            "reporterUid" to me.uid,
                            "targetUid" to target.uid,
                            "targetUsername" to target.username,
                            "chatId" to chat.id,
                            "reason" to details,
                            "status" to "open",
                            "createdAt" to FieldValue.serverTimestamp()
                        )).addOnSuccessListener {
                            showReportDialog = false
                            callNotice = "Laporan berhasil dikirim."
                            reportDetails = ""
                        }.addOnFailureListener { callNotice = zoraErrorMessage(it, "Laporan gagal dikirim.") }
                    } else callNotice = "Alasan laporan minimal 10 karakter."
                }) { Text("Kirim laporan") }
            },
            dismissButton = { ZoraTextButton(onClick = { showReportDialog = false }) { Text("Batal") } },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
    if (showPollDialog) {
        ZoraAlertDialog(
            onDismissRequest = { showPollDialog = false },
            title = { Text("Buat jajak pendapat") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = pollQuestion, onValueChange = { pollQuestion = it.take(180) }, modifier = Modifier.fillMaxWidth(), label = { Text("Pertanyaan") }, maxLines = 2)
                    pollOptionsDraft.forEachIndexed { index, option ->
                        OutlinedTextField(
                            value = option,
                            onValueChange = { value -> pollOptionsDraft = pollOptionsDraft.toMutableList().also { it[index] = value.take(80) } },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Pilihan " + (index + 1)) },
                            singleLine = true
                        )
                    }
                    if (pollOptionsDraft.size < 5) TextButton(onClick = { pollOptionsDraft = pollOptionsDraft + "" }) { Text("Tambah pilihan") }
                }
            },
            confirmButton = {
                ZoraTextButton(onClick = {
                    val question = pollQuestion.trim()
                    val options = pollOptionsDraft.map { it.trim() }.filter { it.isNotBlank() }.distinct()
                    if (question.isNotBlank() && options.size >= 2 && !sending) {
                        sending = true
                        val chatRef = db.collection("chats").document(chat.id)
                        val messageRef = chatRef.collection("messages").document()
                        val payload = mapOf<String, Any>(
                            "text" to question,
                            "senderId" to me.uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "readBy" to listOf(me.uid),
                            "deliveredTo" to listOf(me.uid),
                            "mediaType" to "poll",
                            "pollOptions" to options,
                            "pollVotes" to emptyMap<String, String>()
                        )
                        db.runBatch { batch ->
                            batch.set(messageRef, payload)
                            batch.update(chatRef, mapOf("memberIds" to currentMemberIds, "lastMessage" to "Jajak pendapat: $question", "lastSenderId" to me.uid, "updatedAt" to FieldValue.serverTimestamp()))
                            currentMemberIds.filter { it != me.uid }.forEach { memberId ->
                                batch.update(chatRef, FieldPath.of("unreadCounts", memberId), FieldValue.increment(1))
                            }
                        }.addOnSuccessListener {
                            showPollDialog = false
                            pollQuestion = ""
                            pollOptionsDraft = listOf("", "")
                            sending = false
                        }.addOnFailureListener {
                            error = zoraErrorMessage(it, "Jajak pendapat gagal dikirim.")
                            sending = false
                        }
                    }
                }) { Text("Kirim jajak pendapat") }
            },
            dismissButton = { ZoraTextButton(onClick = { showPollDialog = false }) { Text("Batal") } },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}


@Composable
private fun ZoraNavigationGlyph(name: String, active: Boolean, tint: Color) {
    val stroke = if (active) 2.15.dp else 1.8.dp
    Canvas(Modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val sw = stroke.toPx()
        when (name) {
            "chat" -> {
                val bubble = Path().apply {
                    moveTo(w * .18f, h * .20f)
                    cubicTo(w * .18f, h * .12f, w * .27f, h * .08f, w * .36f, h * .08f)
                    lineTo(w * .68f, h * .08f)
                    cubicTo(w * .78f, h * .08f, w * .86f, h * .16f, w * .86f, h * .26f)
                    lineTo(w * .86f, h * .61f)
                    cubicTo(w * .86f, h * .71f, w * .78f, h * .79f, w * .68f, h * .79f)
                    lineTo(w * .43f, h * .79f)
                    lineTo(w * .23f, h * .94f)
                    lineTo(w * .27f, h * .77f)
                    cubicTo(w * .21f, h * .73f, w * .18f, h * .67f, w * .18f, h * .59f)
                    close()
                }
                drawPath(bubble, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                for (i in 0..2) drawCircle(tint, radius = sw * .75f, center = androidx.compose.ui.geometry.Offset(w * (.39f + i * .12f), h * .43f))
            }
            "call" -> {
                val handset = Path().apply {
                    moveTo(w * .29f, h * .12f)
                    cubicTo(w * .22f, h * .13f, w * .16f, h * .20f, w * .18f, h * .29f)
                    cubicTo(w * .25f, h * .56f, w * .45f, h * .76f, w * .71f, h * .83f)
                    cubicTo(w * .80f, h * .85f, w * .87f, h * .78f, w * .88f, h * .70f)
                    lineTo(w * .73f, h * .58f)
                    lineTo(w * .61f, h * .68f)
                    cubicTo(w * .47f, h * .61f, w * .38f, h * .51f, w * .32f, h * .37f)
                    lineTo(w * .42f, h * .25f)
                    close()
                }
                drawPath(handset, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            "status" -> {
                drawCircle(tint, radius = w * .37f, style = Stroke(sw))
                drawCircle(tint, radius = w * .12f)
                drawArc(tint, 205f, 130f, false,
                    topLeft = androidx.compose.ui.geometry.Offset(w * .12f, h * .12f),
                    size = androidx.compose.ui.geometry.Size(w * .76f, h * .76f),
                    style = Stroke(sw, cap = StrokeCap.Round))
            }
            else -> {
                drawCircle(tint, radius = w * .16f, center = androidx.compose.ui.geometry.Offset(w * .5f, h * .29f), style = Stroke(sw))
                val shoulders = Path().apply {
                    moveTo(w * .18f, h * .88f)
                    cubicTo(w * .20f, h * .65f, w * .35f, h * .56f, w * .5f, h * .56f)
                    cubicTo(w * .65f, h * .56f, w * .80f, h * .65f, w * .82f, h * .88f)
                }
                drawPath(shoulders, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}