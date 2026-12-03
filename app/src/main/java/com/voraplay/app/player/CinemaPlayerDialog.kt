package com.voraplay.app.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.voraplay.app.MediaPlayerDialog
import com.voraplay.app.addons.AddonSubtitle

/**
 * libmpv-first playback with Media3 fallback if the native engine cannot initialize.
 * The source-selection flow is shared by add-ons and the secondary Telegram library.
 */
@Composable
fun CinemaPlayerDialog(
    streamUrl: String,
    title: String,
    onDismiss: () -> Unit,
    requestHeaders: Map<String, String> = emptyMap(),
    subtitles: List<AddonSubtitle> = emptyList(),
    mimeType: String? = null,
    streamType: String? = null,
    audioUrl: String? = null,
    sourceLabel: String = "VoraPlay · Add-on source"
) {
    var useMedia3Fallback by remember(streamUrl) { mutableStateOf(false) }
    if (useMedia3Fallback) {
        MediaPlayerDialog(
            streamUrl = streamUrl,
            title = title,
            onDismiss = onDismiss,
            requestHeaders = requestHeaders,
            subtitles = subtitles,
            mimeType = mimeType,
            streamType = streamType,
            audioUrl = audioUrl,
            sourceLabel = "$sourceLabel · ExoPlayer fallback"
        )
    } else {
        MpvPlayerDialog(
            streamUrl = streamUrl,
            title = title,
            onDismiss = onDismiss,
            requestHeaders = requestHeaders,
            subtitles = subtitles,
            audioUrl = audioUrl,
            sourceLabel = sourceLabel,
            onEngineError = { useMedia3Fallback = true }
        )
    }
}
