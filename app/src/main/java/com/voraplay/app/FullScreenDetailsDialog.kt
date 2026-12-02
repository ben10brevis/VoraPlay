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
import kotlinx.coroutines.launch

@Composable
fun FullScreenDetailsDialog(title: TmdbTitle, apiKey: String, watchlistStore: WatchlistStore, onDismiss: () -> Unit) {
    var details by remember(title, apiKey) { mutableStateOf<TmdbDetails?>(null) }
    var addonMeta by remember(title) { mutableStateOf<AddonMeta?>(null) }
    var loading by remember(title, apiKey) { mutableStateOf(false) }
    var error by remember(title, apiKey) { mutableStateOf<String?>(null) }
    var saved by remember(title) { mutableStateOf(watchlistStore.contains(title)) }
    val context = LocalContext.current
    val providerStore = remember(context) { ProviderStore(context) }
    var showSources by remember(title) { mutableStateOf(false) }
    var sourceLoading by remember(title) { mutableStateOf(false) }
    var sourceError by remember(title) { mutableStateOf<String?>(null) }
    var availableStreams by remember(title) { mutableStateOf<List<ProviderStream>>(emptyList()) }
    var activeStream by remember(title) { mutableStateOf<ProviderStream?>(null) }
    var selectedSeason by remember(title) { mutableStateOf<Int?>(null) }
    var episodes by remember(title) { mutableStateOf<List<TmdbEpisode>>(emptyList()) }
    var episodesLoading by remember(title) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(title, apiKey) {
        if (title.addonManifestUrl != null && title.addonItemId != null) {
            loading = true
            AddonCatalogClient.fetchMeta(title.addonManifestUrl, title.addonType ?: if (title.mediaType == "tv") "series" else "movie", title.addonItemId)
                .onSuccess { addonMeta = it }
                .onFailure { error = it.message ?: "Could not load add-on metadata." }
            loading = false
        } else if (apiKey.isNotBlank()) {
            loading = true
            TmdbClient(apiKey).details(title).onSuccess { details = it }
                .onFailure { error = it.message ?: "Could not load title details." }
            loading = false
        } else error = "Metadata is unavailable for this title."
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
                        (addonMeta?.background ?: title.backdropUrl ?: title.backdropPath?.let { "https://image.tmdb.org/t/p/w1280$it" })?.let { path ->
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
                            (addonMeta?.description ?: title.overview)?.let { Text(it, color = Color(0xFFD0D3DA), fontSize = 14.sp, lineHeight = 21.sp) }
                            addonMeta?.let { meta ->
                                if (meta.genres.isNotEmpty()) Text("GENRES  ·  " + meta.genres.joinToString("  /  "), color = Color(0xFFB7D7FF), fontSize = 11.sp)
                                meta.runtime?.let { Text("Runtime  ·  $it", fontSize = 12.sp) }
                                if (meta.directors.isNotEmpty()) Text("Director  ·  " + meta.directors.joinToString(), fontSize = 12.sp)
                                if (meta.cast.isNotEmpty()) Text("Cast  ·  " + meta.cast.take(8).joinToString(), fontSize = 12.sp)
                            }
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
                    item { Text(if (title.addonManifestUrl != null) "Metadata provided by installed add-on." else "Metadata and artwork provided by TMDB.", Modifier.padding(horizontal = 20.dp),
                        color = Color.Gray, fontSize = 10.sp) }
                }
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Button(
                        onClick = {
                            showSources = true
                            sourceLoading = true
                            sourceError = null
                            availableStreams = emptyList()
                            scope.launch {
                                if (title.addonItemId != null) {
                                    ProviderStreamClient.fetchStreamsForAddon(providerStore.all(), title)
                                        .onSuccess { availableStreams = it }
                                        .onFailure { sourceError = it.message ?: "Could not load add-on sources." }
                                } else {
                                    val imdbId = TmdbClient(apiKey).imdbId(title).getOrNull()
                                    if (imdbId == null) {
                                        sourceError = "No IMDb ID was found for this title, so compatible add-ons cannot be queried."
                                    } else {
                                        ProviderStreamClient.fetchStreams(providerStore.all(), title, imdbId)
                                            .onSuccess { availableStreams = it }
                                            .onFailure { sourceError = it.message ?: "Could not load sources." }
                                    }
                                }
                                sourceLoading = false
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("▶ Play") }
                    OutlinedButton(onClick = {
                        if (saved) watchlistStore.remove(title) else watchlistStore.add(title)
                        saved = !saved
                    }, modifier = Modifier.weight(1f)) { Text(if (saved) "✓ Saved" else "＋ Save") }
                }
            }
        }
    }
    if (showSources) {
        AlertDialog(
            onDismissRequest = { showSources = false },
            title = { Text("Choose a source") },
            text = {
                Column(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sources from your installed add-ons", color = Color.LightGray, fontSize = 12.sp)
                    if (sourceLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    sourceError?.let { Text(it, color = Color(0xFFFFB4AB), fontSize = 12.sp) }
                    if (!sourceLoading && sourceError == null && availableStreams.isEmpty()) {
                        Text("No compatible HTTPS streams were returned.", color = Color.LightGray, fontSize = 12.sp)
                    }
                    availableStreams.forEach { stream ->
                        Surface(color = Color(0xFF202630), shape = RoundedCornerShape(12.dp)) {
                            TextButton(onClick = {
                                showSources = false
                                activeStream = stream
                            }, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(stream.title ?: stream.name, color = Color.White)
                                    Text(stream.providerName, color = Color.LightGray, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSources = false }) { Text("Close") } }
        )
    }
    activeStream?.let { stream ->
        MediaPlayerDialog(stream = stream, onDismiss = { activeStream = null })
    }

}