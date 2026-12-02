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
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.MediaSourceEventListener.LoadEventInfo
import androidx.media3.exoplayer.source.MediaSourceEventListener.MediaLoadData
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

private const val DISPLAY_BUFFER_TARGET_MS = 30_000L

@Composable
fun MediaPlayerDialog(streamUrl: String, title: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var playbackError by remember(streamUrl) { mutableStateOf<String?>(null) }
    var playbackState by remember(streamUrl) { mutableIntStateOf(Player.STATE_IDLE) }
    var bufferedPercent by remember(streamUrl) { mutableIntStateOf(0) }
    var bufferedSeconds by remember(streamUrl) { mutableIntStateOf(0) }
    var networkSpeedMbps by remember(streamUrl) { mutableStateOf("—") }
    var isPlaying by remember(streamUrl) { mutableStateOf(false) }

    val exoPlayer = remember(streamUrl) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(30_000)
            .setReadTimeoutMs(60_000)
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent("VoraPlay-Android")
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(30_000, 120_000, 2_500, 5_000)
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
                    }
                    override fun onIsPlayingChanged(playing: Boolean) {
                        isPlaying = playing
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
                addAnalyticsListener(object : AnalyticsListener {
                    override fun onLoadCompleted(
                        eventTime: AnalyticsListener.EventTime,
                        loadEventInfo: LoadEventInfo,
                        mediaLoadData: MediaLoadData
                    ) {
                        val elapsed = loadEventInfo.loadDurationMs.coerceAtLeast(1)
                        val mbps = loadEventInfo.bytesLoaded.toDouble() * 8.0 / elapsed / 1000.0
                        networkSpeedMbps = String.format(java.util.Locale.US, "%.1f Mbps", mbps)
                    }
                })
                prepare()
                playWhenReady = true
            }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            val aheadMs = (exoPlayer.bufferedPosition - exoPlayer.currentPosition).coerceAtLeast(0L)
            bufferedSeconds = (aheadMs / 1000L).toInt()
            bufferedPercent = ((aheadMs * 100L) / DISPLAY_BUFFER_TARGET_MS)
                .toInt().coerceIn(0, 100)
            playbackState = exoPlayer.playbackState
            isPlaying = exoPlayer.isPlaying
            delay(350)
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                        Text("VoraPlay · Private Telegram Library", color = Color.LightGray,
                            style = MaterialTheme.typography.labelSmall)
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
                        },
                        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    )
                    if (!isPlaying && playbackError == null) {
                        CircularProgressIndicator(color = Color(0xFF9D91FF))
                    }
                }

                // Always visible: unlike ExoPlayer.bufferedPercentage (which can
                // remain zero for unknown-duration media), this measures seconds
                // buffered ahead of the current playback position.
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            when {
                                playbackError != null -> "Playback error"
                                isPlaying -> "Playing"
                                playbackState == Player.STATE_BUFFERING -> "Loading video"
                                playbackState == Player.STATE_READY -> "Ready · waiting for video"
                                else -> "Connecting to Telegram"
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text("$bufferedPercent% · ${bufferedSeconds}s buffered",
                            color = Color(0xFFBDB4FF),
                            style = MaterialTheme.typography.labelMedium)
                    }
                    LinearProgressIndicator(
                        progress = { bufferedPercent / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFF9D91FF),
                        trackColor = Color(0xFF34313F)
                    )
                    Text("Incoming stream: $networkSpeedMbps",
                        color = Color.LightGray,
                        style = MaterialTheme.typography.labelSmall)
                }

                playbackError?.let {
                    Text("Playback failed: $it", color = Color(0xFFFFB4AB),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
