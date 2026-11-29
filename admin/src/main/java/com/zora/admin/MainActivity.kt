package com.zora.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var message by remember { mutableStateOf("Akses admin hanya diberikan untuk akun yang terdaftar di daftar admin Firebase.") }
            var authorized by remember { mutableStateOf(false) }
            val webClientIdRes = resources.getIdentifier("default_web_client_id", "string", packageName)
            val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                if (result.resultCode == RESULT_OK && result.data != null) {
                    try {
                        val account = GoogleSignIn.getSignedInAccountFromIntent(result.data).getResult(ApiException::class.java)
                        val credential = GoogleAuthProvider.getCredential(account.idToken, null)
                        FirebaseAuth.getInstance().signInWithCredential(credential)
                            .addOnSuccessListener { auth ->
                                val uid = auth.user?.uid ?: return@addOnSuccessListener
                                FirebaseFirestore.getInstance().collection("admins").document(uid).get()
                                    .addOnSuccessListener { doc ->
                                        authorized = doc.exists() && doc.getBoolean("active") == true
                                        message = if (authorized) "Akses admin aktif." else "Akun ini belum memiliki izin admin."
                                        if (!authorized) FirebaseAuth.getInstance().signOut()
                                    }
                                    .addOnFailureListener { message = "Gagal memeriksa izin admin: ${it.localizedMessage}" }
                            }
                            .addOnFailureListener { message = it.localizedMessage ?: "Login gagal." }
                    } catch (e: Exception) {
                        message = e.localizedMessage ?: "Login Google gagal."
                    }
                }
            }
            val scheme = darkColorScheme(primary = Color(0xFF7CE6D2), background = Color(0xFF07131B), surface = Color(0xFF10232D))
            MaterialTheme(colorScheme = scheme) {
                Surface(Modifier.fillMaxSize(), color = scheme.background) {
                    Column(
                        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF142C38), Color(0xFF07131B))))
                            .padding(26.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("ZORA", color = Color(0xFF7CE6D2), fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
                            Text("ADMIN", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
                            Text("Moderation console", color = Color(0xFFB3C8CA))
                        }
                        Column(Modifier.fillMaxWidth().background(Color(0xCC132A35), RoundedCornerShape(26.dp)).padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(if (authorized) "Panel siap dibuka" else "Verifikasi administrator", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            Text(message, color = Color(0xFFB3C8CA), fontSize = 14.sp)
                            if (!authorized) Button(
                                onClick = {
                                    if (webClientIdRes == 0) message = "OAuth Google belum disiapkan. Tambahkan SHA-1 dan aktifkan Google Sign-In di Firebase."
                                    else {
                                        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                                            .requestEmail().requestIdToken(getString(webClientIdRes)).build()
                                        launcher.launch(GoogleSignIn.getClient(this@MainActivity, options).signInIntent)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(54.dp),
                                shape = RoundedCornerShape(18.dp)
                            ) { Text("Masuk sebagai admin") }
                        }
                        Text("ZORA ADMIN  •  RESTRICTED ACCESS", color = Color(0xFF789196), fontSize = 10.sp, letterSpacing = 1.2.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                }
            }
        }
    }
}
