/*
 * VoraPlay libmpv playback surface.
 * Surface lifecycle is adapted from NuvioMedia/NuvioMobile under GPL-3.0.
 * See THIRD_PARTY_NOTICES.md and LICENSE for attribution and terms.
 */
package com.voraplay.app.player

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.shape.RoundedCornerShape
import com.voraplay.app.addons.AddonSubtitle
import `is`.xyz.mpv.Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun MpvPlayerDialog(
    streamUrl: String,
    title: String,
    onDismiss: () -> Unit,
    onEngineError: (String) -> Unit,
    requestHeaders: Map<String, String> = emptyMap(),
    subtitles: List<AddonSubtitle> = emptyList(),
    audioUrl: String? = null,
    sourceLabel: String = "VoraPlay · Add-on source"
) {
    val context = LocalContext.current
    var playerView by remember(streamUrl) { mutableStateOf<VoraMpvView?>(null) }
    var playbackError by remember(streamUrl) { mutableStateOf<String?>(null) }
    var isPlaying by remember(streamUrl) { mutableStateOf(false) }
    var durationMs by remember(streamUrl) { mutableLongStateOf(0L) }
    var positionMs by remember(streamUrl) { mutableLongStateOf(0L) }
    var bufferedMs by remember(streamUrl) { mutableLongStateOf(0L) }
    var speed by remember(streamUrl) { mutableFloatStateOf(1f) }
    var scrubbing by remember(streamUrl) { mutableStateOf(false) }

    LaunchedEffect(playerView, streamUrl, requestHeaders, subtitles, audioUrl) {
        val view = playerView ?: return@LaunchedEffect
        runCatching {
            view.loadSource(streamUrl, requestHeaders, subtitles, audioUrl)
        }.onFailure {
            val message = it.message ?: "libmpv could not open this source."
            playbackError = message
            onEngineError(message)
        }
    }

    LaunchedEffect(playerView) {
        val view = playerView ?: return@LaunchedEffect
        while (true) {
            runCatching {
                val snapshot = view.snapshot()
                if (!scrubbing) positionMs = snapshot.positionMs
                durationMs = snapshot.durationMs
                bufferedMs = snapshot.bufferedPositionMs
                isPlaying = snapshot.isPlaying
            }.onFailure {
                playbackError = it.message ?: "Could not read playback state."
            }
            delay(300)
        }
    }

    DisposableEffect(playerView) {
        onDispose {
            playerView?.releaseMpv()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = Color.Black, shape = RoundedCornerShape(0.dp)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        VoraMpvView(ctx).apply {
                            layoutParams = android.view.ViewGroup.LayoutParams(
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            runCatching {
                                Utils.copyAssets(ctx)
                                initialize(ctx.filesDir.path, ctx.cacheDir.path)
                            }.onFailure {
                                playbackError = it.message ?: "libmpv initialization failed."
                                onEngineError(playbackError!!)
                            }
                            playerView = this
                        }
                    },
                    update = { view -> playerView = view },
                    onRelease = { view ->
                        if (playerView === view) playerView = null
                        view.releaseMpv()
                    }
                )

                Column(
                    Modifier.fillMaxSize().background(Color(0x66000000)).padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium)
                            Text(sourceLabel, color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close player", tint = Color.White)
                        }
                    }

                    if (!isPlaying && playbackError == null) {
                        CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally), color = Color.White)
                    }

                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Slider(
                            value = if (durationMs > 0L) positionMs.toFloat().coerceIn(0f, durationMs.toFloat()) else 0f,
                            onValueChange = {
                                scrubbing = true
                                positionMs = it.toLong()
                            },
                            onValueChangeFinished = {
                                playerView?.seekTo(positionMs)
                                scrubbing = false
                            },
                            valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                            enabled = durationMs > 0L
                        )
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(formatTime(positionMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.weight(1f))
                            Text("Buffered to ${formatTime(bufferedMs)}", color = Color.LightGray,
                                style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.weight(1f))
                            Text(formatTime(durationMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center) {
                            IconButton(onClick = { playerView?.seekBy(-10_000L) }) {
                                Icon(Icons.Default.Replay10, contentDescription = "Back 10 seconds", tint = Color.White)
                            }
                            IconButton(onClick = { playerView?.setPaused(isPlaying) }) {
                                Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White, modifier = Modifier.size(38.dp))
                            }
                            IconButton(onClick = { playerView?.seekBy(10_000L) }) {
                                Icon(Icons.Default.Forward10, contentDescription = "Forward 10 seconds", tint = Color.White)
                            }
                            Spacer(Modifier.size(20.dp))
                            IconButton(onClick = {
                                speed = when (speed) { 1f -> 1.25f; 1.25f -> 1.5f; 1.5f -> 2f; else -> 1f }
                                playerView?.setSpeed(speed)
                            }) {
                                Text("${speed}x", color = Color.White, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        playbackError?.let {
                            Text("Player error: $it", color = Color(0xFFFFB4AB),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

private class VoraMpvView(context: Context) : MpvSurfaceView(context, "gpu-next") {
    override fun initOptions() {
        mpv.command("apply-profile", "fast")
        mpv.setOptionString("hwdec", "auto")
        mpv.setOptionString("ytdl", "no")
        mpv.setOptionString("tls-verify", "yes")
        mpv.setOptionString("msg-level", "all=warn")
        mpv.setOptionString("demuxer-max-bytes", "64MiB")
        mpv.setOptionString("demuxer-max-back-bytes", "32MiB")
        mpv.setPropertyBoolean("keep-open", true)
        mpv.setPropertyBoolean("audio-fallback-to-null", true)
    }

    override fun observeProperties() = Unit

    suspend fun loadSource(
        url: String,
        headers: Map<String, String>,
        subtitles: List<AddonSubtitle>,
        audioUrl: String?
    ) {
        surfaceReady.await()
        withContext(mpvDispatcher) {
            check(!released.get()) { "Player was closed before the source opened." }
            val userAgent = headers.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
            mpv.setPropertyString("user-agent", userAgent ?: "VoraPlay-Android")
            val serializedHeaders = headers
                .filterKeys { !it.equals("User-Agent", ignoreCase = true) }
                .map { (key, value) -> "${key}: ${value.replace(",", "\\,")}" }
                .joinToString(",")
            mpv.setPropertyString("http-header-fields", serializedHeaders)
            mpv.setPropertyString("aid", "auto")
            mpv.command("loadfile", url, "replace")
            audioUrl?.takeIf { it.startsWith("https://") }?.let {
                mpv.command("audio-add", it, "auto")
            }
            subtitles.forEachIndexed { index, subtitle ->
                val flag = if (index == 0) "auto" else "cached"
                mpv.command("sub-add", subtitle.url, flag,
                    subtitle.label ?: subtitle.language ?: "Subtitle", subtitle.language ?: "")
            }
        }
    }

    fun setPaused(paused: Boolean) = executeMpv { mpv.setPropertyBoolean("pause", paused) }
    fun seekTo(positionMs: Long) = executeMpv {
        mpv.command("seek", (positionMs.coerceAtLeast(0L) / 1000.0).toString(), "absolute")
    }
    fun seekBy(offsetMs: Long) = executeMpv {
        mpv.command("seek", (offsetMs / 1000.0).toString(), "relative")
    }
    fun setSpeed(value: Float) = executeMpv {
        mpv.setPropertyDouble("speed", value.coerceIn(0.25f, 4f).toDouble())
    }

    suspend fun snapshot(): MpvSnapshot = withContext(mpvDispatcher) {
        val duration = (mpv.getPropertyDouble("duration") ?: 0.0).toLong().coerceAtLeast(0L) * 1000L
        val position = ((mpv.getPropertyDouble("time-pos") ?: 0.0) * 1000.0).toLong().coerceAtLeast(0L)
        val cache = ((mpv.getPropertyDouble("demuxer-cache-time") ?: 0.0) * 1000.0).toLong().coerceAtLeast(position)
        val paused = mpv.getPropertyBoolean("pause") ?: true
        val loading = mpv.getPropertyBoolean("paused-for-cache") ?: false
        MpvSnapshot(
            isPlaying = !paused && !loading,
            durationMs = duration,
            positionMs = position,
            bufferedPositionMs = cache
        )
    }
}

private data class MpvSnapshot(
    val isPlaying: Boolean,
    val durationMs: Long,
    val positionMs: Long,
    val bufferedPositionMs: Long
)

private fun formatTime(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        else String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
