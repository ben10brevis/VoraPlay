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
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

@Composable
fun MediaPlayerDialog(streamUrl: String, title: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var playbackError by remember(streamUrl) { mutableStateOf<String?>(null) }
    var playbackState by remember(streamUrl) { mutableIntStateOf(Player.STATE_IDLE) }
    var bufferedPercent by remember(streamUrl) { mutableIntStateOf(0) }

    val exoPlayer = remember(streamUrl) {
        // Use the normal Android HTTP stack with generous timeouts and a larger
        // forward buffer. This lets the player consume a high-bitrate stream
        // without imposing an artificial low-bandwidth cap.
        val httpFactory = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(30_000)
            .setReadTimeoutMs(60_000)
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent("VoraPlay-Android")
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                30_000,  // minimum buffer
                120_000, // maximum buffer
                2_500,   // start playback once enough data is ready
                5_000    // rebuffer threshold
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(streamUrl))
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        playbackState = state
                        if (state == Player.STATE_READY) bufferedPercent = 100
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        playbackError = buildString {
                            append(error.errorCodeName)
                            error.message?.takeIf { it.isNotBlank() }?.let {
                                append(": ")
                                append(it)
                            }
                            error.cause?.message?.takeIf { it.isNotBlank() }?.let {
                                append(" — ")
                                append(it)
                            }
                        }
                    }
                })
                prepare()
                playWhenReady = true
            }
    }

    // ExoPlayer's buffered percentage is a playback-buffer estimate, not a
    // whole-file download percentage (the app streams instead of downloading
    // multi-gigabyte files before playback).
    LaunchedEffect(exoPlayer) {
        while (true) {
            bufferedPercent = exoPlayer.bufferedPercentage.coerceIn(0, 100)
            playbackState = exoPlayer.playbackState
            delay(300)
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(0.dp),
            color = Color(0xFF090B10)
        ) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                        Text(
                            "VoraPlay · Private Telegram Library",
                            color = Color.LightGray,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close player")
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = true
                                keepScreenOn = true
                                resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                                setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                                setKeepContentOnPlayerReset(true)
                                setShutterBackgroundColor(android.graphics.Color.BLACK)
                            }
                        },
                        update = { view ->
                            if (view.player !== exoPlayer) view.player = exoPlayer
                            view.useController = true
                            view.keepScreenOn = true
                            view.resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                        },
                        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    )

                    if (playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_IDLE) {
                        Column(
                            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = Color(0xFF9D91FF))
                            Text(
                                if (bufferedPercent > 0) "Loading video · $bufferedPercent% buffered"
                                else "Connecting to Telegram · buffering video…",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium
                            )
                            LinearProgressIndicator(
                                progress = { bufferedPercent / 100f },
                                modifier = Modifier.fillMaxWidth(0.72f),
                                color = Color(0xFF9D91FF),
                                trackColor = Color(0xFF34313F)
                            )
                        }
                    }
                }

                playbackError?.let {
                    Text(
                        "Playback failed: $it",
                        color = Color(0xFFFFB4AB),
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Text(
                    "Streaming · up to 120 seconds of forward buffering",
                    color = Color(0xFF9D91FF),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
