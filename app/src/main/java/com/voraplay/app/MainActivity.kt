package com.voraplay.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF08090D)
private val Accent = Color(0xFFB7D7FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { VoraPlayApp() }
    }
}

@Composable
fun VoraPlayApp() {
    var page by remember { mutableStateOf("Home") }
    var theme by remember { mutableStateOf("Liquid Glass") }
    var blur by remember { mutableStateOf(true) }
    var animations by remember { mutableStateOf(true) }
    var compact by remember { mutableStateOf(false) }
    var accentName by remember { mutableStateOf("Ice Blue") }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink,
        surface = Color(0xFF15171D),
        primary = Accent,
        onBackground = Color.White,
        onSurface = Color.White
    )) {
        Scaffold(
            containerColor = Ink,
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
                    Modifier.padding(padding), theme, { theme = it },
                    blur, { blur = it }, animations, { animations = it },
                    compact, { compact = it }, accentName, { accentName = it }
                )
                "Plugins" -> PluginsScreen(Modifier.padding(padding))
                "Search" -> SearchScreen(Modifier.padding(padding))
                "Library" -> SimpleScreen(
                    Modifier.padding(padding),
                    "Your library",
                    "Your watchlist and viewing history will appear here."
                )
                else -> HomeScreen(Modifier.padding(padding))
            }
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0x2CFFFFFF), Color(0x0DFFFFFF))
                )
            )
            .border(1.dp, Color(0x35FFFFFF), RoundedCornerShape(24.dp))
            .padding(18.dp),
        content = content
    )
}

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            Text(
                "VORAPLAY",
                color = Accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp
            )
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(
                    "YOUR NEXT\\nFAVOURITE STORY",
                    fontSize = 30.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Discover movies and series across your connected, authorized catalogues.",
                    color = Color.LightGray
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = {}, shape = RoundedCornerShape(18.dp)) {
                    Icon(Icons.Default.Explore, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Explore titles")
                }
            }
        }
        item { Text("Discover", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Trending movies", fontWeight = FontWeight.SemiBold)
                Text(
                    "Connect a catalogue to populate recommendations.",
                    color = Color.LightGray
                )
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Continue watching", fontWeight = FontWeight.SemiBold)
                Text(
                    "Your playback progress will show here.",
                    color = Color.LightGray
                )
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
fun SearchScreen(modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    Column(
        modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Search", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Movie, series or IMDb ID") },
            placeholder = { Text("e.g. tt0816692") },
            singleLine = true,
            shape = RoundedCornerShape(18.dp)
        )
        Text(
            "Search results will match titles by IMDb ID first, then verify title and release year.",
            color = Color.LightGray
        )
    }
}

@Composable
fun PluginsScreen(modifier: Modifier = Modifier) {
    var tab by remember { mutableStateOf("Repositories") }
    var manifest by remember { mutableStateOf("") }
    Column(
        modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            "Plugins\\n& add-ons",
            fontSize = 34.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Stat("0", "Active")
            Stat("0", "Repositories")
            Stat("0", "Installed")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            listOf("Repositories", "Add-ons", "Scrapers").forEach { item ->
                Column(
                    Modifier.clickable { tab = item }.padding(vertical = 8.dp)
                ) {
                    Text(
                        item,
                        color = if (tab == item) Color.White else Color.Gray,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (tab == item) {
                        Spacer(
                            Modifier.fillMaxWidth().height(2.dp).background(Accent)
                        )
                    }
                }
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Text(
                "ADD REPOSITORY",
                color = Color.Gray,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Add repositories for compatible, trusted providers. Review permissions and source terms before enabling.",
                color = Color.LightGray
            )
            OutlinedTextField(
                value = manifest,
                onValueChange = { manifest = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Repository manifest URL") },
                singleLine = true
            )
            Button(
                onClick = {},
                enabled = manifest.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Validate repository")
            }
            OutlinedButton(onClick = {}, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Sync, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sync repositories")
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Installed (0)", fontWeight = FontWeight.Bold)
            Text(
                "Connected providers will appear here with individual enable, disable and configuration controls.",
                color = Color.LightGray
            )
        }
    }
}

@Composable
fun Stat(value: String, label: String) {
    Column {
        Text(value, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color.Gray, fontSize = 11.sp)
    }
}

@Composable
fun SettingsScreen(
    modifier: Modifier,
    theme: String,
    onTheme: (String) -> Unit,
    blur: Boolean,
    onBlur: (Boolean) -> Unit,
    animations: Boolean,
    onAnimations: (Boolean) -> Unit,
    compact: Boolean,
    onCompact: (Boolean) -> Unit,
    accent: String,
    onAccent: (String) -> Unit
) {
    LazyColumn(
        modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.height(12.dp))
            Text("Settings", fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text("Make VoraPlay yours.", color = Color.Gray)
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(
                    "APPEARANCE",
                    color = Color.Gray,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                SettingChoice(
                    "Theme", theme,
                    listOf("Liquid Glass", "Frosted Glass", "AMOLED", "Material You"),
                    onTheme
                )
                SettingChoice(
                    "Accent colour", accent,
                    listOf("Ice Blue", "Violet", "Emerald", "Rose", "Amber"),
                    onAccent
                )
                SettingSwitch(
                    "Backdrop blur",
                    "Glass surfaces and translucent panels",
                    blur, onBlur
                )
                SettingSwitch(
                    "Motion effects",
                    "Animated transitions and subtle depth",
                    animations, onAnimations
                )
                SettingSwitch(
                    "Compact cards",
                    "Fit more posters on screen",
                    compact, onCompact
                )
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(
                    "BROWSING", color = Color.Gray,
                    fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
                SettingChoice(
                    "Poster size", "Balanced",
                    listOf("Compact", "Balanced", "Large"), {}
                )
                SettingChoice(
                    "Grid columns", "Adaptive",
                    listOf("Adaptive", "2 columns", "3 columns", "4 columns"), {}
                )
                SettingChoice(
                    "Default catalogue", "Popular",
                    listOf("Popular", "Trending", "Top rated", "Recently added"), {}
                )
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(
                    "PLAYBACK", color = Color.Gray,
                    fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
                SettingChoice(
                    "Preferred quality", "Auto",
                    listOf("Auto", "2160p", "1080p", "720p"), {}
                )
                SettingChoice(
                    "Default player", "Built-in",
                    listOf("Built-in", "External player"), {}
                )
                SettingSwitch(
                    "Remember playback position",
                    "Resume where you left off",
                    true, {}
                )
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(
                    "PERSONALISATION", color = Color.Gray,
                    fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
                SettingChoice(
                    "App language", "System default",
                    listOf("System default", "English", "తెలుగు", "हिन्दी"), {}
                )
                SettingChoice(
                    "Navigation style", "Bottom bar",
                    listOf("Bottom bar", "Compact bar", "Navigation rail"), {}
                )
                SettingSwitch(
                    "Haptic feedback",
                    "Subtle touch feedback",
                    true, {}
                )
            }
        }
        item {
            Text(
                "VoraPlay 0.1.0 · Prototype",
                color = Color.Gray,
                modifier = Modifier.padding(bottom = 20.dp)
            )
        }
    }
}

@Composable
fun SettingChoice(
    title: String,
    value: String,
    options: List<String>,
    onPick: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth()
            .clickable { expanded = true }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(value, color = Color.Gray, fontSize = 12.sp)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.Gray)
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onPick(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color.Gray, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
fun SimpleScreen(modifier: Modifier, title: String, subtitle: String) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Color.LightGray)
    }
}
