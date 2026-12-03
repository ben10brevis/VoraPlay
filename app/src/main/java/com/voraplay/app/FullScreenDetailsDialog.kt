package com.voraplay.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import com.voraplay.app.data.*
import com.voraplay.app.addons.AddonStore
import com.voraplay.app.addons.AddonRepository
import com.voraplay.app.addons.AddonStream
import com.voraplay.app.player.CinemaPlayerDialog
import kotlinx.coroutines.launch

@Composable
fun FullScreenDetailsDialog(title: TmdbTitle, apiKey: String, watchlistStore: WatchlistStore, addonStore: AddonStore, onDismiss: () -> Unit) {
    var details by remember(title, apiKey) { mutableStateOf<TmdbDetails?>(null) }
    var loading by remember(title, apiKey) { mutableStateOf(false) }
    var error by remember(title, apiKey) { mutableStateOf<String?>(null) }
    var saved by remember(title) { mutableStateOf(watchlistStore.contains(title)) }
    var showSources by remember(title) { mutableStateOf(false) }
    var sourceLoading by remember(title) { mutableStateOf(false) }
    var sourceError by remember(title) { mutableStateOf<String?>(null) }
    var availableFiles by remember(title) { mutableStateOf<List<Pair<TelegramDocumentMatch, TelegramDocument>>>(emptyList()) }
    var activePlayback by remember(title) { mutableStateOf<TelegramPlayback?>(null) }
    var showAddonSources by remember(title) { mutableStateOf(false) }
    var addonLoading by remember(title) { mutableStateOf(false) }
    var addonError by remember(title) { mutableStateOf<String?>(null) }
    var availableAddonStreams by remember(title) { mutableStateOf<List<AddonStream>>(emptyList()) }
    var activeAddonPlayback by remember(title) { mutableStateOf<AddonStream?>(null) }
    var selectedSeason by remember(title) { mutableStateOf<Int?>(null) }
    var episodes by remember(title) { mutableStateOf<List<TmdbEpisode>>(emptyList()) }
    var episodesLoading by remember(title) { mutableStateOf(false) }
    val context = LocalContext.current
    val secrets = remember(context) { SecretStore(context) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(title, apiKey) {
        if (apiKey.isNotBlank()) {
            loading = true
            TmdbClient(apiKey).details(title).onSuccess { details = it }
                .onFailure { error = it.message ?: "Could not load title details." }
            loading = false
        } else error = "Metadata service is unavailable."
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth().fillMaxHeight(0.94f).padding(horizontal = 8.dp),
            shape = RoundedCornerShape(28.dp), color = Color(0xFF11141B)) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("VORAPLAY  /  DETAILS", color = Color(0xFFB7D7FF), fontSize = 11.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        (title.backdropUrl ?: title.backdropPath?.let { "https://image.tmdb.org/t/p/w1280$it" })?.let { path ->
                            AsyncImage(model = path,
                                contentDescription = "Backdrop for ${title.title}",
                                modifier = Modifier.fillMaxWidth().height(220.dp).padding(horizontal = 14.dp)
                                    .clip(RoundedCornerShape(20.dp)), contentScale = ContentScale.Crop)
                        }
                    }
                    item {
                        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(title.title, fontSize = 27.sp, lineHeight = 31.sp, fontWeight = FontWeight.ExtraBold)
                            Text(listOfNotNull(title.year, title.mediaType.uppercase(),
                                if (title.voteAverage > 0) "★ ${"%.1f".format(title.voteAverage)} / 10" else null)
                                .joinToString("  ·  "), color = Color(0xFFB7D7FF), fontSize = 12.sp)
                            details?.tagline?.let { Text("“$it”", color = Color.LightGray, fontSize = 13.sp) }
                            title.overview?.let { Text(it, color = Color(0xFFD0D3DA), fontSize = 14.sp, lineHeight = 21.sp) }
                            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                            error?.let { Text(it, color = Color(0xFFFFB4AB), fontSize = 12.sp) }
                            details?.let { info ->
                                if (info.genres.isNotEmpty()) Text("GENRES  ·  ${info.genres.joinToString("  /  ")}",
                                    color = Color(0xFFB7D7FF), fontSize = 11.sp)
                                info.runtime?.let { Text("Runtime  ·  $it", fontSize = 12.sp) }
                                info.status?.let { Text("Status  ·  $it", fontSize = 12.sp) }
                            }
                        }
                    }
                    details?.let { info ->
                        if (info.people.isNotEmpty()) item {
                            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("CAST & CREW", color = Color(0xFFB7D7FF), fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                                info.people.forEach { person ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(person.name, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                        Text(person.role, color = Color.Gray, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                        if (title.mediaType == "tv" && info.seasons.isNotEmpty()) item {
                            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Text("SEASONS & EPISODES", color = Color(0xFFB7D7FF), fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                                info.seasons.forEach { season ->
                                    Surface(color = Color(0xFF202630), shape = RoundedCornerShape(16.dp)) {
                                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(season.name, fontWeight = FontWeight.SemiBold)
                                                    Text("${season.episodeCount} episodes", color = Color.LightGray, fontSize = 11.sp)
                                                }
                                                TextButton(onClick = {
                                                    selectedSeason = season.seasonNumber
                                                    episodes = emptyList()
                                                    episodesLoading = true
                                                    scope.launch {
                                                        TmdbClient(apiKey).seasonEpisodes(title, season.seasonNumber)
                                                            .onSuccess { episodes = it }
                                                            .onFailure { error = it.message ?: "Could not load episodes." }
                                                        episodesLoading = false
                                                    }
                                                }) { Text(if (selectedSeason == season.seasonNumber) "Selected" else "Episodes") }
                                            }
                                            if (selectedSeason == season.seasonNumber) {
                                                if (episodesLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                                                episodes.forEach { episode ->
                                                    HorizontalDivider(color = Color(0x30FFFFFF))
                                                    Column(Modifier.padding(vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text("E${episode.episodeNumber}. ${episode.name}", fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold)
                                                        Text(listOfNotNull(episode.airDate, episode.runtime?.let { "$it min" }).joinToString(" · "),
                                                            color = Color.Gray, fontSize = 10.sp)
                                                        episode.overview?.takeIf { it.isNotBlank() }?.let {
                                                            Text(it, color = Color.LightGray, fontSize = 11.sp, maxLines = 3)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Text("Metadata and artwork provided by TMDB.", Modifier.padding(horizontal = 20.dp),
                        color = Color.Gray, fontSize = 10.sp) }
                }
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Button(
                        onClick = {
                            showAddonSources = true
                            addonLoading = true
                            addonError = null
                            availableAddonStreams = emptyList()
                            scope.launch {
                                val result = AddonRepository(addonStore).discoverStreams(
                                    title = title.title,
                                    year = title.year,
                                    mediaType = title.mediaType,
                                    tmdbId = title.id.toString()
                                )
                                availableAddonStreams = result.first
                                addonError = result.second.takeIf { it.isNotEmpty() }?.joinToString("\n")
                                if (availableAddonStreams.isEmpty() && addonError == null) {
                                    addonError = "No streams were returned by your enabled add-ons."
                                }
                                addonLoading = false
                            }
                        },
                        modifier = Modifier.weight(1.15f)
                    ) { Text("▶ Play via Add-ons") }
                    OutlinedButton(
                        onClick = {
                            showSources = true
                            sourceLoading = true
                            sourceError = null
                            availableFiles = emptyList()
                            scope.launch {
                                TelegramLibraryClient(
                                    secrets.getFileBotBaseUrl(),
                                    secrets.getFileBotApiKey()
                                ).search(title.title).onSuccess { matches ->
                                    availableFiles = matches.flatMap { match ->
                                        match.files.map { file -> match to file }
                                    }
                                    if (availableFiles.isEmpty()) sourceError = "No matching documents found in your private Telegram library."
                                }.onFailure { sourceError = it.message ?: "Could not search your Telegram library." }
                                sourceLoading = false
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Telegram") }
                    OutlinedButton(onClick = {
                        if (saved) watchlistStore.remove(title) else watchlistStore.add(title)
                        saved = !saved
                    }, modifier = Modifier.weight(1f)) { Text(if (saved) "✓ Saved" else "＋ Save") }
                }
            }
        }
    }
    if (showAddonSources) {
        AlertDialog(
            onDismissRequest = { showAddonSources = false },
            title = { Text("Available add-on streams") },
            text = {
                Column(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sources for ${title.title}", color = Color.LightGray, fontSize = 12.sp)
                    if (addonLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    addonError?.let { Text(it, color = Color(0xFFFFB4AB), fontSize = 11.sp) }
                    availableAddonStreams.forEach { stream ->
                        Surface(color = Color(0xFF202630), shape = RoundedCornerShape(12.dp)) {
                            TextButton(onClick = {
                                activeAddonPlayback = stream
                                showAddonSources = false
                            }, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(stream.name, color = Color.White, fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp)
                                    Text(listOfNotNull(stream.addonName, stream.quality, stream.language)
                                        .joinToString(" · "), color = Color(0xFFB7C7E8), fontSize = 10.sp)
                                    stream.description?.let { Text(it, color = Color.LightGray, fontSize = 10.sp) }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddonSources = false }) { Text("Close") } }
        )
    }
    if (showSources) {
        AlertDialog(
            onDismissRequest = { showSources = false },
            title = { Text("Your Telegram documents") },
            text = {
                Column(Modifier.heightIn(max = 400.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Matching files from your connected private channel", color = Color.LightGray, fontSize = 12.sp)
                    if (sourceLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    sourceError?.let { Text(it, color = Color(0xFFFFB4AB), fontSize = 12.sp) }
                    availableFiles.forEach { (match, file) ->
                        Surface(color = Color(0xFF202630), shape = RoundedCornerShape(12.dp)) {
                            TextButton(onClick = {
                                sourceLoading = true
                                sourceError = null
                                scope.launch {
                                    TelegramLibraryClient(
                                        secrets.getFileBotBaseUrl(),
                                        secrets.getFileBotApiKey()
                                    ).resolve(title.title, file).onSuccess {
                                        showSources = false
                                        activePlayback = it
                                    }.onFailure { sourceError = it.message ?: "Could not prepare playback." }
                                    sourceLoading = false
                                }
                            }, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(displayTelegramFilename(file.caption, match.title), color = Color.White,
                                        fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 2,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    Text("${telegramFileTags(file.caption).joinToString(" · ")}  ·  ${formatFileSize(file.sizeBytes)}",
                                        color = Color(0xFFB7C7E8), fontSize = 11.sp, maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSources = false }) { Text("Close") } }
        )
    }
    activeAddonPlayback?.let { stream ->
        CinemaPlayerDialog(
            streamUrl = stream.url,
            title = stream.title.ifBlank { title.title },
            onDismiss = { activeAddonPlayback = null },
            requestHeaders = stream.requestHeaders,
            subtitles = stream.subtitles,
            mimeType = stream.mimeType,
            streamType = stream.streamType,
            audioUrl = stream.audioUrl,
            sourceLabel = "VoraPlay · ${stream.addonName}"
        )
    }
    activePlayback?.let { playback ->
        CinemaPlayerDialog(
            streamUrl = playback.streamUrl,
            title = playback.filename.ifBlank { title.title },
            onDismiss = { activePlayback = null },
            sourceLabel = "VoraPlay · Telegram FileBot"
        )
    }
}

private fun formatFileSize(bytes: Long): String {
    if (bytes >= 1024L * 1024 * 1024) return "${"%.2f".format(bytes / (1024.0 * 1024 * 1024))} GB"
    if (bytes >= 1024L * 1024) return "${"%.1f".format(bytes / (1024.0 * 1024))} MB"
    return "${(bytes / 1024).coerceAtLeast(1)} KB"
}

private fun displayTelegramFilename(caption: String, fallback: String): String {
    val lines = caption.lines().map { it.trim() }.filter { it.isNotBlank() }
    val filename = lines.lastOrNull {
        listOf(".mkv", ".mp4", ".avi", ".mov", ".webm").any { ext -> it.endsWith(ext, ignoreCase = true) }
    }
    return (filename ?: lines.firstOrNull() ?: fallback).replace('\n', ' ').take(120)
}

private fun telegramFileTags(caption: String): List<String> {
    val name = displayTelegramFilename(caption, "").lowercase()
    val tags = mutableListOf<String>()
    listOf("2160p", "1080p", "720p", "480p", "4k").firstOrNull { name.contains(it) }?.let { tags.add(it.uppercase()) }
    listOf("hevc", "h265", "x265", "h264", "x264", "av1").firstOrNull { name.contains(it) }?.let { tags.add(it.uppercase()) }
    listOf("telugu", "hindi", "tamil", "malayalam", "kannada", "english").firstOrNull { name.contains(it) }?.let {
        tags.add(it.replaceFirstChar(Char::uppercase))
    }
    return tags.distinct().take(2).ifEmpty { listOf("VIDEO") }
}
