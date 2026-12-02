package com.voraplay.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.voraplay.app.data.*
import kotlinx.coroutines.launch

private val Ink = Color(0xFF08090D)
private val Ice = Color(0xFFB7D7FF)
private const val TMDB_BACKEND_URL = "https://voraplay-tmdb.b9676366443.workers.dev"
private val LocalAppearance = staticCompositionLocalOf { AppearancePreferences() }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferences = PreferenceStore(applicationContext)
        val providerStore = ProviderStore(applicationContext)
        val watchlistStore = WatchlistStore(applicationContext)
        setContent {
            val appearance by preferences.appearance.collectAsState(initial = AppearancePreferences())
            VoraPlayApp(
                appearance = appearance,
                onAppearanceChange = { transform ->
                    lifecycleScope.launch { preferences.update(transform) }
                },
                providerStore = providerStore,
                watchlistStore = watchlistStore,
            )
        }
    }
}

@Composable
private fun VoraPlayApp(
    appearance: AppearancePreferences,
    onAppearanceChange: ((AppearancePreferences) -> AppearancePreferences) -> Unit,
    providerStore: ProviderStore,
    watchlistStore: WatchlistStore,
) {
    var page by remember { mutableStateOf("Home") }
    val accent = when (appearance.accent) {
        "Violet" -> Color(0xFFC9B6FF)
        "Emerald" -> Color(0xFF8BE0B2)
        "Rose" -> Color(0xFFFFB6C8)
        "Amber" -> Color(0xFFFFD18A)
        else -> Ice
    }
    val appBackground = when (appearance.theme) {
        "AMOLED" -> Color.Black
        "Material You" -> Color(0xFF111820)
        "Frosted Glass" -> Color(0xFF0D1119)
        else -> Color(0xFF080B12)
    }
    CompositionLocalProvider(LocalAppearance provides appearance) {
    MaterialTheme(colorScheme = darkColorScheme(
        background = appBackground, surface = Color(0xFF15171D),
        primary = accent, onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(
            containerColor = appBackground,
            bottomBar = {
                NavigationBar(containerColor = Color(0xEE101116)) {
                    listOf("Home", "Search", "Library", "Plugins", "Settings").forEach { item ->
                        val icon = when (item) {
                            "Home" -> Icons.Default.Home
                            "Search" -> Icons.Default.Search
                            "Library" -> Icons.Default.Bookmarks
                            "Plugins" -> Icons.Default.Extension
                            else -> Icons.Default.Settings
                        }
                        NavigationBarItem(
                            selected = page == item,
                            onClick = { page = item },
                            icon = { Icon(icon, contentDescription = item) },
                            label = { Text(item, fontSize = 10.sp) }
                        )
                    }
                }
            }
        ) { padding ->
            when (page) {
                "Settings" -> SettingsScreen(
                    Modifier.padding(padding), appearance, onAppearanceChange,
                )
                "Plugins" -> PluginsScreen(Modifier.padding(padding), providerStore)
                "Search" -> SearchScreen(Modifier.padding(padding), TMDB_BACKEND_URL, watchlistStore, appearance, providerStore)
                "Library" -> LibraryScreen(Modifier.padding(padding), watchlistStore)
                else -> HomeScreen(Modifier.padding(padding), accent, TMDB_BACKEND_URL, watchlistStore, appearance, providerStore,
                    onSearch = { page = "Search" })
            }
        }
    }
    }
}

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val appearance = LocalAppearance.current
    val shape = RoundedCornerShape(if (appearance.compactCards) 18.dp else 24.dp)
    val opaque = !appearance.blurEnabled || appearance.theme == "Frosted Glass"
    val gradient = when (appearance.theme) {
        "AMOLED" -> listOf(Color(0xFF101010), Color(0xFF050505))
        "Material You" -> listOf(Color(0xFF202B38), Color(0xFF151D27))
        "Frosted Glass" -> listOf(Color(0xE62A303B), Color(0xE61B222D))
        else -> if (opaque) listOf(Color(0xFF202632), Color(0xFF141A24))
            else listOf(Color(0x42FFFFFF), Color(0x12FFFFFF))
    }
    val borderColor = if (appearance.theme == "AMOLED") Color(0xFF343434)
        else Color(0x48FFFFFF)
    val contentPadding = if (appearance.compactCards) 12.dp else 18.dp
    Column(
        modifier.then(if (appearance.motionEnabled) Modifier.animateContentSize() else Modifier)
            .clip(shape)
            .background(Brush.linearGradient(gradient))
            .border(1.dp, borderColor, shape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
private fun HomeScreen(
    modifier: Modifier, accent: Color, apiKey: String, watchlistStore: WatchlistStore,
    appearance: AppearancePreferences, providerStore: ProviderStore, onSearch: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val catalogueCache = remember(context) { HomeCatalogueCache(context) }
    var data by remember(catalogueCache) { mutableStateOf(catalogueCache.read()) }
    var status by remember { mutableStateOf(if (data != null) "" else "Loading the VoraPlay catalogue…") }
    var loading by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<TmdbTitle?>(null) }
    var selectedGenre by remember { mutableStateOf<TmdbGenre?>(null) }
    var homeFocus by remember { mutableStateOf("For You") }
    var genreResults by remember { mutableStateOf<TmdbGenreResults?>(null) }
    var genreLoading by remember { mutableStateOf(false) }
    var genreError by remember { mutableStateOf<String?>(null) }
    var addonCatalogs by remember { mutableStateOf<List<AddonCatalogResult>>(emptyList()) }

    LaunchedEffect(apiKey, providerStore) {
        launch { addonCatalogs = AddonCatalogClient.fetchHomeCatalogs(providerStore.all()) }
        if (apiKey.isNotBlank()) {
            loading = true
            TmdbClient(apiKey).discover().onSuccess {
                data = it
                catalogueCache.write(it)
                status = ""
            }.onFailure { status = it.message ?: "Unable to load discovery." }
            loading = false
        }
    }
    LaunchedEffect(selectedGenre?.id, apiKey) {
        val genre = selectedGenre ?: return@LaunchedEffect
        if (apiKey.isNotBlank()) {
            genreLoading = true
            genreError = null
            TmdbClient(apiKey).discoverByGenre(genre.id).onSuccess { genreResults = it }
                .onFailure { genreError = it.message ?: "Could not load this genre." }
            genreLoading = false
        }
    }

    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("VORAPLAY", color = accent, fontSize = 17.sp,
                        fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                    Text("TELUGU FIRST  •  SOUTH INDIAN CINEMA", color = Color.Gray,
                        fontSize = 9.sp, letterSpacing = 1.5.sp)
                }
                IconButton(onClick = onSearch) {
                    Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.White)
                }
                Icon(Icons.Default.AccountCircle, contentDescription = "Profile",
                    tint = Color.LightGray, modifier = Modifier.size(27.dp))
            }
        }
        if (loading && data == null) {
            item {
                Box(Modifier.fillMaxWidth().height(420.dp).padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(28.dp)).background(Color(0xFF171B24)),
                    contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = accent)
                        Text("Preparing your catalogue…", color = Color.LightGray, fontSize = 13.sp)
                    }
                }
            }
        }
        addonCatalogs.forEach { addonCatalog ->
            item { PosterSection(addonCatalog.providerName + " · " + addonCatalog.catalogName, addonCatalog.titles, accent, appearance.posterSize) { selected = it } }
        }
        data?.let { d ->
            val featured = d.trending.firstOrNull { it.backdropPath != null }
                ?: d.trending.firstOrNull() ?: d.popularMovies.firstOrNull()
            if (featured != null) item {
                HeroSpotlight(featured, accent, onMore = { selected = featured }, onSearch = onSearch)
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    listOf("For You", "Telugu", "South Indian", "Genres").forEachIndexed { index, label ->
                        Surface(color = if (homeFocus == label) accent.copy(alpha = 0.18f) else Color(0xFF1A1E27),
                            shape = RoundedCornerShape(50),
                            border = androidx.compose.foundation.BorderStroke(1.dp,
                                if (homeFocus == label) accent.copy(alpha = 0.55f) else Color(0x24FFFFFF))) {
                            Text(label, Modifier.clickable {
                                homeFocus = label
                                when (label) {
                                    "Telugu" -> selected = d.teluguMovies.firstOrNull()
                                    "South Indian" -> selected = d.otherSouthIndianMovies.firstOrNull()
                                    "Genres" -> selectedGenre = d.genres.firstOrNull()
                                }
                            }.padding(horizontal = 15.dp, vertical = 9.dp),
                                color = if (homeFocus == label) accent else Color.LightGray,
                                fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            selectedGenre?.let { genre -> item {
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(genre.name + " collection", Modifier.weight(1f),
                            fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { selectedGenre = null; genreResults = null }) { Text("Clear") }
                    }
                    if (genreLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    genreError?.let { Text(it, color = Color.LightGray, fontSize = 12.sp) }
                    genreResults?.let { result ->
                        PosterSection("Movies", result.movies, accent, appearance.posterSize) { selected = it }
                                            }
                }
            } }
            val teluguMovies = when (appearance.defaultCatalogue) {
                "Top rated" -> d.teluguMovies.sortedByDescending { it.voteAverage }
                "Recently added" -> d.teluguMovies.sortedByDescending { it.year ?: "" }
                else -> d.teluguMovies
            }
            val otherMovies = when (appearance.defaultCatalogue) {
                "Top rated" -> d.otherSouthIndianMovies.sortedByDescending { it.voteAverage }
                "Recently added" -> d.otherSouthIndianMovies.sortedByDescending { it.year ?: "" }
                else -> d.otherSouthIndianMovies
            }
            item { PosterSection("Telugu movies", teluguMovies, accent, appearance.posterSize) { selected = it } }
            item { PosterSection("Tamil • Malayalam • Kannada", otherMovies, accent, appearance.posterSize) { selected = it } }
            item { GenreChips(d.genres, accent) { selectedGenre = it } }
                        item { Text("South Indian movie metadata supplied by TMDB. Telugu-first catalogue; dubbed audio availability is not guaranteed.",
                Modifier.padding(horizontal = 20.dp), color = Color.Gray, fontSize = 10.sp) }
        } ?: item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                Text("Your discovery space", fontWeight = FontWeight.Bold)
                Text(status, color = Color.LightGray, fontSize = 13.sp)
                Button(onClick = onSearch, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Search, contentDescription = null)
                    Spacer(Modifier.width(8.dp)); Text("Search titles")
                }
            }
        }
    }
    selected?.let { title ->
        FullScreenDetailsDialog(title, apiKey, watchlistStore) { selected = null }
    }
}

@Composable
private fun HeroSpotlight(
    title: TmdbTitle, accent: Color, onMore: () -> Unit, onSearch: () -> Unit
) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(470.dp)
        .clip(RoundedCornerShape(28.dp)).background(Color(0xFF171B24))) {
        val artwork = title.backdropUrl ?: title.posterUrl ?: (title.backdropPath ?: title.posterPath)?.let { "https://image.tmdb.org/t/p/w1280" + it }
        artwork?.let { path ->
            coil.compose.AsyncImage(
                model = path,
                contentDescription = title.title + " featured artwork",
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
            )
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
            Color(0x18000000), Color(0x33000000), Color(0xF5080B12), Color(0xFF080B12)
        ))))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Surface(color = accent, shape = RoundedCornerShape(4.dp)) {
                    Text("VORA SPOTLIGHT", Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        color = Color(0xFF080B12), fontSize = 9.sp,
                        fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
                Text(title.mediaType.uppercase(), color = Color.LightGray,
                    fontSize = 10.sp, letterSpacing = 1.2.sp)
            }
            Text(title.title, fontSize = 32.sp, lineHeight = 36.sp,
                fontWeight = FontWeight.ExtraBold, maxLines = 2)
            Text(listOfNotNull(title.year,
                if (title.voteAverage > 0) "★ " + "%.1f".format(title.voteAverage) else null)
                .joinToString("  ·  "), color = accent, fontSize = 12.sp)
            title.overview?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = Color(0xFFD8DCE4), fontSize = 12.sp,
                    lineHeight = 18.sp, maxLines = 3)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onMore, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White,
                        contentColor = Color.Black)) {
                    Icon(Icons.Default.Info, contentDescription = null)
                    Spacer(Modifier.width(7.dp)); Text("More info")
                }
                OutlinedButton(onClick = onSearch, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Search, contentDescription = null)
                    Spacer(Modifier.width(7.dp)); Text("Explore")
                }
            }
        }
    }
}
@Composable
private fun TitleDetailsDialog(
    title: TmdbTitle,
    apiKey: String,
    watchlistStore: WatchlistStore,
    onDismiss: () -> Unit
) {
    var details by remember(title, apiKey) { mutableStateOf<TmdbDetails?>(null) }
    var loading by remember(title, apiKey) { mutableStateOf(false) }
    var error by remember(title, apiKey) { mutableStateOf<String?>(null) }
    var saved by remember(title) { mutableStateOf(watchlistStore.contains(title)) }

    LaunchedEffect(title, apiKey) {
        if (apiKey.isNotBlank()) {
            loading = true
            TmdbClient(apiKey).details(title).onSuccess { details = it }
                .onFailure { error = it.message ?: "Could not load title details." }
            loading = false
        } else error = "VoraPlay metadata service is unavailable."
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title.title, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                title.backdropPath?.let { path ->
                    AsyncImage(
                        model = "https://image.tmdb.org/t/p/w780$path",
                        contentDescription = "Backdrop for ${title.title}",
                        modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
                Text(listOfNotNull(title.year, title.mediaType.uppercase(),
                    if (title.voteAverage > 0) "★ ${"%.1f".format(title.voteAverage)} / 10" else null)
                    .joinToString(" · "), color = Ice, fontSize = 12.sp)
                title.overview?.let { Text(it, fontSize = 13.sp) }
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = Color.LightGray, fontSize = 12.sp) }
                details?.let { info ->
                    info.tagline?.let { Text("“$it”", color = Ice, fontSize = 12.sp) }
                    if (info.genres.isNotEmpty()) Text("Genres · ${info.genres.joinToString("  •  ")}", fontSize = 12.sp)
                    info.runtime?.let { Text("Runtime · $it", fontSize = 12.sp) }
                    info.status?.let { Text("Status · $it", fontSize = 12.sp) }
                    Text("Cast & crew", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    info.people.forEach { person ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(person.name, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text(person.role, color = Color.Gray, fontSize = 11.sp)
                        }
                    }
                }
                Text("Metadata provided by TMDB.", color = Color.Gray, fontSize = 10.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (saved) watchlistStore.remove(title) else watchlistStore.add(title)
                saved = !saved
            }) { Text(if (saved) "Remove from watchlist" else "＋ Watchlist") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun LibraryScreen(modifier: Modifier, watchlistStore: WatchlistStore) {
    var titles by remember { mutableStateOf(watchlistStore.all()) }
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("Your Library", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text("${titles.size} saved titles", color = Color.Gray, fontSize = 12.sp)
        if (titles.isEmpty()) {
            GlassCard(Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Bookmarks, contentDescription = null, tint = Ice)
                Text("Your watchlist is empty", fontWeight = FontWeight.SemiBold)
                Text("Open any movie or series and tap ＋ Watchlist to save it here.",
                    color = Color.LightGray, fontSize = 12.sp)
            }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(titles, key = { "${it.mediaType}-${it.id}" }) { title ->
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(
                                model = title.posterUrl ?: title.posterPath?.let { "https://image.tmdb.org/t/p/w185$it" },
                                contentDescription = "${title.title} poster",
                                modifier = Modifier.width(64.dp).height(94.dp).clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(title.title, fontWeight = FontWeight.Bold)
                                Text(listOfNotNull(title.year, title.mediaType.uppercase()).joinToString(" · "),
                                    color = Ice, fontSize = 11.sp)
                                TextButton(onClick = {
                                    watchlistStore.remove(title)
                                    titles = watchlistStore.all()
                                }) { Text("Remove") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterSection(
    heading: String, titles: List<TmdbTitle>, accent: Color, posterSize: String,
    onSelect: (TmdbTitle) -> Unit
) {
    if (titles.isEmpty()) return
    val cardWidth = when (posterSize) { "Compact" -> 112.dp; "Large" -> 154.dp; else -> 132.dp }
    val posterHeight = when (posterSize) { "Compact" -> 164.dp; "Large" -> 226.dp; else -> 194.dp }
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(heading, Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("SEE ALL", color = accent, fontSize = 9.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(titles, key = { it.mediaType + "-" + it.id }) { title ->
                Column(Modifier.width(cardWidth).clickable { onSelect(title) },
                    verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.fillMaxWidth().height(posterHeight)
                        .clip(RoundedCornerShape(13.dp)).background(Color(0xFF202631))) {
                        (title.posterUrl ?: title.posterPath?.let { "https://image.tmdb.org/t/p/w342" + it })?.let { path ->
                            coil.compose.AsyncImage(
                                model = path,
                                contentDescription = title.title + " poster",
                                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                            )
                        } ?: Icon(Icons.Default.Movie, contentDescription = null,
                            tint = Color.Gray, modifier = Modifier.align(Alignment.Center).size(32.dp))
                        if (title.voteAverage >= 7.5) {
                            Surface(Modifier.align(Alignment.TopStart).padding(6.dp),
                                color = Color(0xE6000000), shape = RoundedCornerShape(4.dp)) {
                                Text("TOP RATED", Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text(title.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 2, minLines = 2, lineHeight = 15.sp)
                    Text(listOfNotNull(title.year,
                        if (title.voteAverage > 0) "★ " + "%.1f".format(title.voteAverage) else null)
                        .joinToString(" · "), color = accent, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun GenreChips(genres: List<TmdbGenre>, accent: Color, onSelect: (TmdbGenre) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Browse genres", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(genres, key = { it.id }) { genre ->
                Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.13f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                    modifier = Modifier.clickable { onSelect(genre) }) {
                    Text(genre.name, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        color = accent, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun SearchScreen(
    modifier: Modifier, apiKey: String, watchlistStore: WatchlistStore,
    appearance: AppearancePreferences, providerStore: ProviderStore
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<TmdbTitle>>(emptyList()) }
    var status by remember { mutableStateOf("Search TMDB and installed add-on catalogues.") }
    var loading by remember { mutableStateOf(false) }
    var selectedTitle by remember { mutableStateOf<TmdbTitle?>(null) }
    var mediaFilter by remember { mutableStateOf("All") }
    var yearFilter by remember { mutableStateOf("") }
    val filteredResults = results.filter { item ->
        (mediaFilter == "All" || (mediaFilter == "Movies" && item.mediaType == "movie") ||
            (mediaFilter == "Series" && item.mediaType == "tv")) &&
            (yearFilter.isBlank() || item.year == yearFilter)
    }
    val scope = rememberCoroutineScope()

    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Search", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Movie, series or IMDb ID") },
            placeholder = { Text("e.g. Interstellar") }, singleLine = true,
            shape = RoundedCornerShape(18.dp)
        )
        Button(
            onClick = {
                loading = true
                status = "Searching TMDB and installed add-ons…"
                scope.launch {
                    val searchTerm = query.trim().removePrefix("imdb:")
                    val tmdbResults = if (apiKey.isNotBlank()) TmdbClient(apiKey).search(searchTerm).getOrDefault(emptyList()) else emptyList()
                    val addonResults = AddonCatalogClient.search(providerStore.all(), searchTerm)
                    results = (tmdbResults + addonResults).distinctBy {
                        it.addonManifestUrl?.let { url -> "$url|${it.addonItemId}" } ?: "${it.mediaType}:${it.id}"
                    }
                    status = if (results.isEmpty()) "No matching titles found in TMDB or installed add-ons."
                        else "${results.size} results · TMDB + add-ons"
                    loading = false
                }
            },
            enabled = query.isNotBlank() && !loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Icon(Icons.Default.Search, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (loading) "Searching" else "Search titles")
        }
        Text(status, color = Color.LightGray, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Movies", "Series").forEach { option ->
                FilterChip(selected = mediaFilter == option, onClick = { mediaFilter = option },
                    label = { Text(option) })
            }
        }
        OutlinedTextField(
            value = yearFilter,
            onValueChange = { value -> yearFilter = value.filter(Char::isDigit).take(4) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Filter by release year") },
            placeholder = { Text("e.g. 2026") },
            singleLine = true
        )
        Text("${filteredResults.size} matching titles", color = Color.Gray, fontSize = 11.sp)
        val columns = when (appearance.gridColumns) {
            "2 columns" -> 2
            "3 columns" -> 3
            "4 columns" -> 4
            else -> if (appearance.posterSize == "Large") 2 else 3
        }
        val resultPosterHeight = when (appearance.posterSize) {
            "Compact" -> 126.dp
            "Large" -> 190.dp
            else -> 158.dp
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            gridItems(filteredResults, key = { "${it.mediaType}-${it.id}" }) { item ->
                GlassCard(Modifier.fillMaxWidth().clickable { selectedTitle = item }) {
                    AsyncImage(
                        model = item.posterUrl ?: item.posterPath?.let { "https://image.tmdb.org/t/p/w342$it" },
                        contentDescription = "${item.title} poster",
                        modifier = Modifier.fillMaxWidth().height(resultPosterHeight)
                            .clip(RoundedCornerShape(12.dp)).background(Color(0xFF252832)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.height(7.dp))
                    Text(item.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 2)
                    Text(listOfNotNull(item.year, item.mediaType.uppercase()).joinToString(" · "),
                        color = Ice, fontSize = 10.sp)
                    Text("View details →", color = Ice, fontSize = 11.sp)
                }
            }
        }
        selectedTitle?.let { selected ->
            FullScreenDetailsDialog(selected, apiKey, watchlistStore) { selectedTitle = null }
        }
    }
}

@Composable
private fun PluginsScreen(modifier: Modifier, store: ProviderStore) {
    var tab by remember { mutableStateOf("Add-ons") }
    var manifestUrl by remember { mutableStateOf("") }
    var providers by remember { mutableStateOf(store.all()) }
    var status by remember { mutableStateOf("Add an HTTPS JSON manifest to inspect its metadata.") }
    var busy by remember { mutableStateOf(false) }
    var selectedProvider by remember { mutableStateOf<ProviderManifest?>(null) }
    var selectedCatalog by remember { mutableStateOf<ProviderCatalog?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text("Plugins & add-ons", fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat(providers.size.toString(), "Saved")
            Stat("HTTPS", "Required")
            Stat("JSON", "Manifest")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            listOf("Repositories", "Add-ons", "Browse", "Scrapers").forEach {
                Text(it, color = if (tab == it) Color.White else Color.Gray,
                    modifier = Modifier.clickable { tab = it }.padding(vertical = 8.dp),
                    fontWeight = FontWeight.SemiBold)
            }
        }
        if (tab == "Repositories" || tab == "Add-ons") {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("ADD COMPATIBLE MANIFEST", color = Color.Gray, fontSize = 12.sp,
                    fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = manifestUrl, onValueChange = { manifestUrl = it },
                    modifier = Modifier.fillMaxWidth(), label = { Text("HTTPS manifest URL") },
                    singleLine = true
                )
                Button(
                    onClick = {
                        busy = true
                        status = "Validating manifest…"
                        scope.launch {
                            ProviderManifestValidator.validate(manifestUrl).onSuccess {
                                store.save(it)
                                providers = store.all()
                                status = "Validated and saved: ${it.name}. This stores metadata only."
                            }.onFailure {
                                status = it.message ?: "Manifest validation failed."
                            }
                            busy = false
                        }
                    },
                    enabled = manifestUrl.isNotBlank() && !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("Validate & save")
                }
                Text(status, color = Color.LightGray, fontSize = 12.sp)
            }
            Text("Saved manifests (${providers.size})", fontWeight = FontWeight.Bold)
            if (providers.isEmpty()) {
                Text("No manifests saved yet.", color = Color.Gray)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(providers, key = { it.id }) { provider ->
                        GlassCard(Modifier.fillMaxWidth()) {
                            Text(provider.name, fontWeight = FontWeight.Bold)
                            Text("ID: ${provider.id}", color = Color.Gray, fontSize = 11.sp)
                            provider.version?.let { Text("Version $it", color = Color.LightGray, fontSize = 12.sp) }
                            Text(provider.resources.joinToString().ifBlank { "No resources listed" },
                                color = Color.LightGray, fontSize = 12.sp)
                            Text(provider.catalogs.size.toString() + " catalogues · " +
                                provider.catalogs.count { it.supportsSearch } + " searchable",
                                color = Color(0xFFB7D7FF), fontSize = 11.sp)
                            provider.catalogs.forEach { catalog ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(catalog.name + " (" + catalog.type + ")", color = Color.LightGray, fontSize = 11.sp)
                                        Text(catalog.extras.joinToString { it.name }.ifBlank { "No extra filters declared" },
                                            color = Color.Gray, fontSize = 10.sp)
                                    }
                                    TextButton(onClick = {
                                        selectedProvider = provider
                                        selectedCatalog = catalog
                                        tab = "Browse"
                                    }) { Text("Browse") }
                                }
                            }
                            TextButton(onClick = {
                                store.remove(provider.id)
                                providers = store.all()
                                status = "Removed ${provider.name}."
                            }) { Text("Remove") }
                        }
                    }
                }
            }
        } else if (tab == "Browse" && selectedProvider != null && selectedCatalog != null) {
            AddonCatalogBrowser(selectedProvider!!, selectedCatalog!!) {
                tab = "Add-ons"
                selectedProvider = null
                selectedCatalog = null
            }
        } else {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Scraper integrations are not available in this build.",
                    color = Color.LightGray)
                Text("Only metadata validation is implemented; remote code is never executed.",
                    color = Color.Gray, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column {
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color.Gray, fontSize = 11.sp)
    }
}

@Composable
private fun SettingsScreen(
    modifier: Modifier,
    appearance: AppearancePreferences,
    update: ((AppearancePreferences) -> AppearancePreferences) -> Unit
) {
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Spacer(Modifier.height(12.dp))
            Text("Settings", fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text("Make VoraPlay yours.", color = Color.Gray)
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                SectionLabel("APPEARANCE")
                SettingChoice("Theme", appearance.theme,
                    listOf("Liquid Glass", "Frosted Glass", "AMOLED", "Material You")) {
                    update { old -> old.copy(theme = it) }
                }
                SettingChoice("Accent colour", appearance.accent,
                    listOf("Ice Blue", "Violet", "Emerald", "Rose", "Amber")) {
                    update { old -> old.copy(accent = it) }
                }
                SettingSwitch("Backdrop blur", "Glass surface preference",
                    appearance.blurEnabled) { value -> update { it.copy(blurEnabled = value) } }
                SettingSwitch("Motion effects", "Animation preference",
                    appearance.motionEnabled) { value -> update { it.copy(motionEnabled = value) } }
                SettingSwitch("Compact cards", "Denser catalogue layout",
                    appearance.compactCards) { value -> update { it.copy(compactCards = value) } }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                SectionLabel("BROWSING")
                SettingChoice("Poster size", appearance.posterSize,
                    listOf("Compact", "Balanced", "Large")) {
                    update { old -> old.copy(posterSize = it) }
                }
                SettingChoice("Grid columns", appearance.gridColumns,
                    listOf("Adaptive", "2 columns", "3 columns", "4 columns")) {
                    update { old -> old.copy(gridColumns = it) }
                }
                SettingChoice("Default catalogue", appearance.defaultCatalogue,
                    listOf("Popular", "Trending", "Top rated", "Recently added")) {
                    update { old -> old.copy(defaultCatalogue = it) }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                SectionLabel("PLAYBACK")
                SettingChoice("Preferred quality", appearance.preferredQuality,
                    listOf("Auto", "2160p", "1080p", "720p")) {
                    update { old -> old.copy(preferredQuality = it) }
                }
                SettingChoice("Default player", appearance.defaultPlayer,
                    listOf("Built-in", "External player")) {
                    update { old -> old.copy(defaultPlayer = it) }
                }
                Text("Playback settings are UI preferences only until Media3 integration is added.",
                    color = Color.Gray, fontSize = 11.sp)
            }
        }
        item {
            Text("VoraPlay 0.3.0 · Development build",
                color = Color.Gray, modifier = Modifier.padding(bottom = 20.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun SettingChoice(
    title: String, value: String, options: List<String>, onPick: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable { expanded = true }.padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(value, color = Color.Gray, fontSize = 12.sp)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.Gray)
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = {
                    onPick(option)
                    expanded = false
                })
            }
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color.Gray, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun SimpleScreen(modifier: Modifier, title: String, subtitle: String) {
    Column(modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Color.LightGray)
    }
}
