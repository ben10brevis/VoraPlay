package com.voraplay.app.addons

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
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
