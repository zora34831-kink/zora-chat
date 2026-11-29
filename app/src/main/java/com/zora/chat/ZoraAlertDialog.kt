package com.zora.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun ZoraAlertDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface
) {
    val accent = MaterialTheme.colorScheme.primary
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.linearGradient(listOf(
                    containerColor.copy(alpha = .97f),
                    containerColor.copy(alpha = .88f),
                    accent.copy(alpha = .10f)
                )))
                .border(1.dp, Brush.linearGradient(listOf(
                    Color.White.copy(alpha = .34f),
                    accent.copy(alpha = .28f),
                    Color.White.copy(alpha = .08f)
                )), RoundedCornerShape(26.dp))
                .padding(20.dp)
                .heightIn(max = 620.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Box(Modifier.fillMaxWidth()) { title() }
            Box(Modifier.fillMaxWidth().weight(1f, fill = false)) { text() }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (dismissButton != null) dismissButton()
                confirmButton()
            }
        }
    }
}
