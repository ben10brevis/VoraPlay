package com.voraplay.app.addons

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

private val AddonAccent = Color(0xFFB7D7FF)
private val AddonSurface = Color(0xFF171C26)

@Composable
fun AddonsScreen(modifier: Modifier = Modifier, store: AddonStore) {
    val scope = rememberCoroutineScope()
    val repository = remember(store) { AddonRepository(store) }
    var installed by remember { mutableStateOf(store.all()) }
    var repositoryUrl by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Install add-ons from a repository URL or a direct manifest URL.") }
    var busy by remember { mutableStateOf(false) }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }
    val context = LocalContext.current
    var titleQuery by remember { mutableStateOf("") }
    var tmdbId by remember { mutableStateOf("") }
    var releaseYear by remember { mutableStateOf("") }
    var mediaType by remember { mutableStateOf("movie") }
    var streams by remember { mutableStateOf<List<AddonStream>>(emptyList()) }
    var streamStatus by remember { mutableStateOf("Search installed add-ons for a title.") }

    fun sync() { installed = store.all() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Add-ons", fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Your streaming sources, powered by compatible plugins.",
                color = Color.LightGray, fontSize = 12.sp)
        }
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(AddonSurface).border(1.dp, Color(0x30FFFFFF), RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AddLink, contentDescription = null, tint = AddonAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("Add repository", fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = repositoryUrl, onValueChange = { repositoryUrl = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("HTTPS repository or manifest URL") },
                    placeholder = { Text("https://example.org/manifest.json") }
                )
                Button(
                    onClick = {
                        busy = true
                        status = "Checking repository and installing compatible add-ons…"
                        errors = emptyList()
                        scope.launch {
                            val result = runCatching { repository.installRepository(repositoryUrl.trim()) }
                            result.onSuccess {
                                sync()
                                errors = it.errors
                                status = if (it.installed.isNotEmpty())
                                    "Installed or updated ${it.installed.size} add-on(s)."
                                else "No add-ons were installed."
                                repositoryUrl = ""
                            }.onFailure { status = it.message ?: "Could not read this repository." }
                            busy = false
                        }
                    },
                    enabled = repositoryUrl.startsWith("https://") && !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (busy) "Installing…" else "Install add-ons")
                }
                Text(status, color = Color.LightGray, fontSize = 11.sp)
                errors.forEach { Text(it, color = Color(0xFFFFB4AB), fontSize = 10.sp) }
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(AddonSurface).border(1.dp, Color(0x30FFFFFF), RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text("Find streams", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Search enabled add-ons for a title. Use its TMDB ID so the source request is unambiguous.",
                    color = Color.Gray, fontSize = 11.sp)
                OutlinedTextField(titleQuery, { titleQuery = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Movie or series title") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(tmdbId, { tmdbId = it.filter(Char::isDigit) },
                        modifier = Modifier.weight(1f), label = { Text("TMDB ID") }, singleLine = true)
                    OutlinedTextField(releaseYear, { releaseYear = it.filter(Char::isDigit).take(4) },
                        modifier = Modifier.width(104.dp), label = { Text("Year") }, singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = mediaType == "movie", onClick = { mediaType = "movie" },
                        label = { Text("Movie") })
                    FilterChip(selected = mediaType == "tv", onClick = { mediaType = "tv" },
                        label = { Text("Series") })
                }
                Button(
                    enabled = !busy && titleQuery.isNotBlank() && tmdbId.isNotBlank() && installed.any { it.enabled },
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        busy = true
                        streams = emptyList()
                        streamStatus = "Checking enabled add-ons…"
                        scope.launch {
                            val result = repository.discoverStreams(titleQuery.trim(),
                                releaseYear.ifBlank { null }, mediaType, tmdbId)
                            streams = result.first
                            errors = result.second
                            streamStatus = if (streams.isEmpty()) "No compatible streams were returned."
                                else "${streams.size} source(s) found."
                            busy = false
                        }
                    }
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (busy) "Searching sources…" else "Find available sources")
                }
                Text(streamStatus, color = Color.LightGray, fontSize = 11.sp)
                streams.forEach { stream ->
                    Surface(
                        color = Color(0xFF222A36), shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(stream.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(listOfNotNull(stream.addonName, stream.quality, stream.language)
                                    .joinToString(" · "), color = Color.Gray, fontSize = 10.sp)
                                stream.description?.let { Text(it, color = Color.LightGray, fontSize = 10.sp) }
                            }
                            IconButton(onClick = {
                                context.startActivity(Intent(context, AddonPlayerActivity::class.java)
                                    .putExtra(AddonPlayerActivity.EXTRA_URL, stream.url))
                            }) { Icon(Icons.Default.PlayCircle, contentDescription = "Play source", tint = AddonAccent) }
                        }
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Installed add-ons", Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                TextButton(
                    enabled = !busy && installed.isNotEmpty(),
                    onClick = {
                        busy = true
                        scope.launch {
                            val result = repository.refresh()
                            sync()
                            errors = result.errors
                            status = "Repository refresh complete."
                            busy = false
                        }
                    }
                ) { Icon(Icons.Default.Refresh, contentDescription = null); Text("Refresh") }
            }
        }
        if (installed.isEmpty()) {
            item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(AddonSurface).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Extension, contentDescription = null, tint = AddonAccent,
                        modifier = Modifier.size(34.dp))
                    Text("No add-ons installed", fontWeight = FontWeight.Bold)
                    Text("Add a compatible repository to discover available streams for your titles.",
                        color = Color.Gray, fontSize = 12.sp)
                }
            }
        } else {
            items(installed.size) { index ->
                val addon = installed[index]
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(AddonSurface).border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(20.dp))
                        .padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Extension, tint = AddonAccent, contentDescription = null)
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text(addon.name, fontWeight = FontWeight.Bold)
                            Text("v${addon.version}  ·  ${addon.id}", color = Color.Gray, fontSize = 10.sp)
                        }
                        Switch(checked = addon.enabled, onCheckedChange = {
                            store.setEnabled(addon.id, it); sync()
                        })
                    }
                    if (addon.description.isNotBlank()) {
                        Text(addon.description, color = Color.LightGray, fontSize = 12.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (addon.enabled) "ENABLED" else "DISABLED",
                            color = if (addon.enabled) Color(0xFF8BE0B2) else Color.Gray,
                            fontSize = 9.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f))
                        TextButton(onClick = { store.remove(addon.id); sync() }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null)
                            Text("Uninstall")
                        }
                    }
                }
            }
        }
        item {
            Text(
                "VoraPlay accepts HTTPS JSON add-on manifests and stream responses. Add-ons are network providers only; executable plugin code is not run.",
                color = Color.Gray, fontSize = 10.sp, lineHeight = 15.sp
            )
        }
    }
}
