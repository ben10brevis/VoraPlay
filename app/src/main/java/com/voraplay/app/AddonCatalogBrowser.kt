package com.voraplay.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.voraplay.app.data.AddonCatalogClient
import com.voraplay.app.data.ProviderCatalog
import com.voraplay.app.data.ProviderManifest
import com.voraplay.app.data.TmdbTitle
import kotlinx.coroutines.launch

@Composable
fun AddonCatalogBrowser(
    provider: ProviderManifest,
    catalog: ProviderCatalog,
    onBack: () -> Unit
) {
    var titles by remember(provider.id, catalog.id) { mutableStateOf<List<TmdbTitle>>(emptyList()) }
    var filters by remember(provider.id, catalog.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var nextSkip by remember(provider.id, catalog.id) { mutableStateOf(0) }
    var hasMore by remember(provider.id, catalog.id) { mutableStateOf(false) }
    var loading by remember(provider.id, catalog.id) { mutableStateOf(false) }
    var error by remember(provider.id, catalog.id) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun loadPage(reset: Boolean) {
        if (loading) return
        loading = true
        error = null
        val offset = if (reset) 0 else nextSkip
        scope.launch {
            AddonCatalogClient.fetchCatalogPage(provider, catalog, offset, filters).onSuccess { page ->
                titles = if (reset) page.titles else (titles + page.titles).distinctBy { it.addonItemId }
                nextSkip = offset + page.titles.size
                hasMore = page.hasMore
            }.onFailure { error = it.message ?: "Could not load this catalogue." }
            loading = false
        }
    }

    LaunchedEffect(provider.id, catalog.id) { loadPage(true) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← Add-ons") }
            Text(catalog.name, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Text(provider.name + " · " + catalog.type, color = Color.Gray, fontSize = 11.sp)
        catalog.extras.forEach { extra ->
            OutlinedTextField(
                value = filters[extra.name].orEmpty(),
                onValueChange = { value -> filters = filters.toMutableMap().apply { put(extra.name, value) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(extra.name + if (extra.isRequired) " · required" else "") },
                placeholder = { Text(extra.options.take(8).joinToString(", ").ifBlank { "Enter " + extra.name }) },
                singleLine = true
            )
        }
        Button(onClick = { loadPage(true) }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
            Text(if (loading && titles.isEmpty()) "Loading catalogue…" else "Apply filters")
        }
        error?.let { Text(it, color = Color(0xFFFF8A80), fontSize = 12.sp) }
        Text(titles.size.toString() + " titles loaded", color = Color.Gray, fontSize = 11.sp)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(titles, key = { it.addonManifestUrl + "|" + it.addonItemId }) { title ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF202631)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(
                            model = title.posterUrl,
                            contentDescription = title.title + " poster",
                            modifier = Modifier.size(width = 62.dp, height = 88.dp).clip(RoundedCornerShape(9.dp))
                                .background(Color(0xFF303744)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(listOfNotNull(title.year, title.mediaType.uppercase()).joinToString(" · "),
                                color = Color(0xFFB7D7FF), fontSize = 11.sp)
                            title.overview?.let { Text(it, color = Color.LightGray, fontSize = 11.sp, maxLines = 2) }
                        }
                    }
                }
            }
            item {
                if (hasMore) {
                    Button(onClick = { loadPage(false) }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                        if (loading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Text("Load more")
                    }
                } else if (titles.isNotEmpty()) {
                    Text("End of catalogue", color = Color.Gray, modifier = Modifier.padding(12.dp))
                }
            }
        }
    }
}
