package com.voraplay.app.player

import androidx.compose.runtime.Composable
import com.voraplay.app.MediaPlayerDialog
import com.voraplay.app.addons.AddonSubtitle

/**
 * Stable Media3 playback entry point.
 *
 * libmpv is kept in the project for later opt-in testing, but is not started
 * automatically: a native decoder/surface crash can terminate the whole app
 * before Compose can switch to a fallback player.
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
    MediaPlayerDialog(
        streamUrl = streamUrl,
        title = title,
        onDismiss = onDismiss,
        requestHeaders = requestHeaders,
        subtitles = subtitles,
        mimeType = mimeType,
        streamType = streamType,
        audioUrl = audioUrl,
        sourceLabel = sourceLabel
    )
}
