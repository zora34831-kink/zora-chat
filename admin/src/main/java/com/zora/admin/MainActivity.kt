package com.zora.adminchat

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore

private val Bg = Color(0xFF07131B)
private val Panel = Color(0xFF132A35)
private val Mint = Color(0xFF7CE6D2)
private val Soft = Color(0xFFB3C8CA)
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
    var message by remember { mutableStateOf("Masuk menggunakan akun yang sudah dimasukkan ke koleksi admins di Firestore.") }
    var authorized by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var usernameQuery by remember { mutableStateOf("") }
    var managedUser by remember { mutableStateOf<ManagedUser?>(null) }
    var working by remember { mutableStateOf(false) }
    val webClientIdRes = remember { activity.resources.getIdentifier("default_web_client_id", "string", activity.packageName) }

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
                                    message = "Gagal memeriksa izin: ${it.localizedMessage}"
                                    FirebaseAuth.getInstance().signOut()
                                }
                        }
                        .addOnFailureListener {
                            checking = false
                            message = it.localizedMessage ?: "Login gagal."
                        }
                }
            } catch (e: Exception) {
                checking = false
                message = e.localizedMessage ?: "Login Google gagal."
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Mint, onPrimary = Bg, background = Bg, surface = Panel,
        onBackground = Color.White, onSurface = Color.White, secondary = Soft
    )) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
            if (!authorized) {
                Column(
                    Modifier.fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0xFF142C38), Bg)))
                        .padding(24.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("ZORA", color = Mint, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
                        Text("ADMIN", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Moderation console", color = Soft)
                    }
                    Column(
                        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(24.dp)).padding(20.dp),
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
                    Text("ZORA ADMIN • RESTRICTED ACCESS", color = Color(0xFF789196), fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                }
            } else {
                Column(
                    Modifier.fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0xFF102A34), Bg)))
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("ZORA ADMIN", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text("Kelola akun", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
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

                    Column(
                        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(17.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Pencarian pengguna", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                        OutlinedTextField(
                            value = usernameQuery,
                            onValueChange = { usernameQuery = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }.take(20) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Username") },
                            leadingIcon = { Text("@", color = Mint) },
                            shape = RoundedCornerShape(14.dp)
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
                                    message = "Mencari akun..."
                                    db.collection("usernames").document(name).get()
                                        .addOnSuccessListener { usernameDoc ->
                                            val uid = usernameDoc.getString("uid")
                                            if (uid.isNullOrBlank()) {
                                                working = false
                                                message = "Username @$name tidak ditemukan."
                                            } else {
                                                db.collection("users").document(uid).get()
                                                    .addOnSuccessListener { userDoc ->
                                                        working = false
                                                        if (!userDoc.exists()) {
                                                            message = "Data profil tidak ditemukan."
                                                        } else {
                                                            managedUser = ManagedUser(
                                                                uid = uid,
                                                                username = userDoc.getString("username").orEmpty(),
                                                                displayName = userDoc.getString("displayName").orEmpty(),
                                                                verified = userDoc.getBoolean("verified") == true
                                                            )
                                                            message = "Akun ditemukan."
                                                        }
                                                    }
                                                    .addOnFailureListener {
                                                        working = false
                                                        message = it.localizedMessage ?: "Gagal memuat akun."
                                                    }
                                            }
                                        }
                                        .addOnFailureListener {
                                            working = false
                                            message = it.localizedMessage ?: "Pencarian gagal."
                                        }
                                }
                            },
                            enabled = !working,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text(if (working) "Memproses..." else "Cari pengguna") }
                    }

                    managedUser?.let { user ->
                        Column(
                            Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            Text("HASIL PENCARIAN", color = Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                            Text(user.displayName.ifBlank { user.username }, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text("@${user.username}", color = Soft, fontSize = 13.sp)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Verified badge", color = Color.White, modifier = Modifier.weight(1f))
                                Text(if (user.verified) "Aktif" else "Nonaktif", color = if (user.verified) Mint else Soft, fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    working = true
                                    val next = !user.verified
                                    db.collection("users").document(user.uid)
                                        .update("verified", next)
                                        .addOnSuccessListener {
                                            managedUser = user.copy(verified = next)
                                            working = false
                                            message = if (next) "Verified badge berhasil diaktifkan." else "Verified badge berhasil dicabut."
                                        }
                                        .addOnFailureListener {
                                            working = false
                                            message = it.localizedMessage ?: "Gagal mengubah verified badge."
                                        }
                                },
                                enabled = !working,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text(if (user.verified) "Cabut verified badge" else "Berikan verified badge") }
                        }
                    }

                    Text(message, color = Soft, fontSize = 12.sp)
                    Text("ZORA CHAT • ADMIN TOOLS", color = Color(0xFF789196), fontSize = 10.sp, letterSpacing = 1.2.sp)
                }
            }
        }
    }
}
