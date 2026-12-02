package com.voraplay.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.voraplay.app.data.ProviderStream

@Composable
fun MediaPlayerDialog(stream: ProviderStream, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val exoPlayer = remember(stream.url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(stream.url))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(exoPlayer) { onDispose { exoPlayer.release() } }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF090B10)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(stream.title ?: stream.name, style = MaterialTheme.typography.titleMedium)
                        Text(stream.providerName, color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close player") }
                }
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = exoPlayer
                        }
                    },
                    update = { view ->
                        view.player = exoPlayer
                        view.useController = true
                        view.keepScreenOn = true
                    },
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                )
                Text("Use this player only for media you own or are authorized to access.",
                    color = Color.Gray, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
