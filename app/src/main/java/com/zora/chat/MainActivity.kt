package com.zora.chat

import android.os.Bundle
import android.content.Intent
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var message by remember { mutableStateOf("") }
            var signedInName by remember { mutableStateOf(FirebaseAuth.getInstance().currentUser?.displayName.orEmpty()) }
            val webClientIdRes = resources.getIdentifier("default_web_client_id", "string", packageName)
            val signInLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                if (result.resultCode == RESULT_OK && result.data != null) {
                    try {
                        val account = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                            .getResult(ApiException::class.java)
                        val credential = GoogleAuthProvider.getCredential(account.idToken, null)
                        FirebaseAuth.getInstance().signInWithCredential(credential)
                            .addOnSuccessListener { signedInName = it.user?.displayName ?: "Pengguna ZORA" }
                            .addOnFailureListener { message = it.localizedMessage ?: "Login gagal." }
                    } catch (e: Exception) {
                        message = e.localizedMessage ?: "Login Google gagal."
                    }
                }
            }
            val colors = darkColorScheme(
                primary = Color(0xFF7CE6D2),
                background = Color(0xFF07131B),
                surface = Color(0xFF10232D),
                onBackground = Color(0xFFEAF5F4),
                onSurface = Color(0xFFEAF5F4)
            )
            MaterialTheme(colorScheme = colors) {
                Surface(Modifier.fillMaxSize(), color = colors.background) {
                    Column(
                        Modifier.fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color(0xFF102B35), Color(0xFF07131B), Color(0xFF080F18))))
                            .padding(horizontal = 26.dp, vertical = 34.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("ZORA", color = Color(0xFF7CE6D2), fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
                            Text("CHAT", color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                            Text("Ruang ngobrol yang terasa lebih dekat.", color = Color(0xFFB3C8CA), fontSize = 15.sp)
                        }
                        Column(
                            Modifier.fillMaxWidth()
                                .background(Color(0xCC132A35), RoundedCornerShape(28.dp))
                                .padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(if (signedInName.isBlank()) "Selamat datang" else "Halo, $signedInName", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (signedInName.isBlank()) "Masuk dengan akun Google untuk mulai membuat identitas ZORA kamu."
                                else "Akun Google sudah terhubung. Pembuatan username dan ruang chat akan dilanjutkan di tahap berikutnya.",
                                color = Color(0xFFB3C8CA), fontSize = 14.sp
                            )
                            Button(
                                onClick = {
                                    if (webClientIdRes == 0) {
                                        message = "OAuth Google belum disiapkan di Firebase. Tambahkan SHA-1 aplikasi dan aktifkan Google Sign-In."
                                    } else {
                                        val clientId = getString(webClientIdRes)
                                        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                                            .requestEmail().requestIdToken(clientId).build()
                                        signInLauncher.launch(GoogleSignIn.getClient(this@MainActivity, options).signInIntent)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(54.dp),
                                shape = RoundedCornerShape(18.dp)
                            ) { Text("Lanjutkan dengan Google", fontWeight = FontWeight.SemiBold) }
                            if (message.isNotBlank()) Text(message, color = Color(0xFFFFC6A8), fontSize = 12.sp)
                        }
                        Text("ZORA CHAT  •  PRIVATE BY DESIGN", color = Color(0xFF789196), fontSize = 10.sp, letterSpacing = 1.5.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                }
            }
        }
    }
}
