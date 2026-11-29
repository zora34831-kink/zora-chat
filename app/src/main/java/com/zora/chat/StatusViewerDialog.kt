package com.zora.chat

import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

internal data class ZoraStatus(
    val id: String,
    val ownerUid: String,
    val username: String,
    val displayName: String,
    val mediaUrl: String,
    val mediaType: String,
    val createdAtMillis: Long
)

@Composable
internal fun StatusViewerDialog(
    statuses: List<ZoraStatus>,
    startIndex: Int,
    viewerUid: String,
    onClose: () -> Unit
) {
    var index by remember(statuses, startIndex) { mutableIntStateOf(startIndex.coerceIn(0, (statuses.size - 1).coerceAtLeast(0))) }
    val current = statuses.getOrNull(index)
    fun next() {
        if (index + 1 < statuses.size) index++ else onClose()
    }

    LaunchedEffect(index, current?.id) {
        current?.let { FirebaseFirestore.getInstance().collection("statuses").document(it.id).update("viewedBy", FieldValue.arrayUnion(viewerUid)) }
    }

    LaunchedEffect(index, current?.mediaType) {
        if (current?.mediaType != "video") {
            delay(5_000)
            next()
        }
    }

    if (current != null) Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (current.mediaType == "video") {
                key(current.id) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            VideoView(context).apply {
                                setVideoPath(current.mediaUrl)
                                setOnPreparedListener { it.isLooping = false; start() }
                                setOnCompletionListener { next() }
                            }
                        },
                        update = { }
                    )
                }
            } else {
                AsyncImage(
                    model = current.mediaUrl,
                    contentDescription = "Status ${current.displayName}",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }
            Row(Modifier.fillMaxWidth().align(Alignment.TopCenter).clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(Color(0x99314B58), Color(0xBB12232D))))
                .border(1.dp, Color.White.copy(alpha = .22f), CircleShape)
                .padding(horizontal = 12.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                statuses.forEachIndexed { i, _ ->
                    Box(Modifier.weight(1f).height(3.dp).background(if (i <= index) Color.White else Color.DarkGray, CircleShape))
                }
            }
            Column(Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 58.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(Color(0xB923414B), Color(0xA9142938))))
                .border(1.dp, Color.White.copy(alpha = .20f), RoundedCornerShape(18.dp))
                .padding(horizontal = 13.dp, vertical = 9.dp)) {
                Text(current.displayName.ifBlank { current.username }, color = Color.White, fontSize = 14.sp)
                Text("@${current.username}", color = Color.LightGray, fontSize = 10.sp)
            }
            Box(Modifier.align(Alignment.TopEnd).padding(14.dp).size(42.dp).clip(CircleShape)
                .background(Color(0x99314B58)).border(1.dp, Color.White.copy(alpha = .25f), CircleShape)
                .clickable { onClose() }, contentAlignment = Alignment.Center) {
                Text("×", color = Color.White, fontSize = 26.sp)
            }
            Box(Modifier.fillMaxHeight().padding(top = 70.dp, bottom = 25.dp).align(Alignment.CenterEnd).width(72.dp).clickable { next() })
        }
    }
}
