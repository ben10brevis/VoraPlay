package com.voraplay.app.addons

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AddonManifest(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val manifestUrl: String,
    val baseUrl: String,
    val streamPath: String,
    val enabled: Boolean = true
)

data class AddonSubtitle(
    val url: String,
    val language: String?,
    val label: String?,
    val mimeType: String?
)

data class AddonStream(
    val addonName: String,
    val name: String,
    val title: String,
    val url: String,
    val quality: String?,
    val language: String?,
    val description: String?,
    val requestHeaders: Map<String, String> = emptyMap(),
    val responseHeaders: Map<String, String> = emptyMap(),
    val subtitles: List<AddonSubtitle> = emptyList(),
    val mimeType: String? = null,
    val streamType: String? = null,
    val audioUrl: String? = null
)

data class AddonInstallResult(val installed: List<AddonManifest>, val errors: List<String>)

class AddonStore(context: Context) {
    private val prefs = context.getSharedPreferences("voraplay_addons", Context.MODE_PRIVATE)

    fun all(): List<AddonManifest> = runCatching {
        val raw = prefs.getString("installed", "[]") ?: "[]"
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            AddonManifest(
                id = o.optString("id"), name = o.optString("name"),
                version = o.optString("version"), description = o.optString("description"),
                manifestUrl = o.optString("manifestUrl"), baseUrl = o.optString("baseUrl"),
                streamPath = o.optString("streamPath", "/stream/{type}/{id}.json"),
                enabled = o.optBoolean("enabled", true)
            )
        }
    }.getOrDefault(emptyList())

    fun save(items: List<AddonManifest>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id); put("name", item.name); put("version", item.version)
                put("description", item.description); put("manifestUrl", item.manifestUrl)
                put("baseUrl", item.baseUrl); put("streamPath", item.streamPath)
                put("enabled", item.enabled)
            })
        }
        prefs.edit().putString("installed", array.toString()).apply()
    }

    fun setEnabled(id: String, enabled: Boolean) =
        save(all().map { if (it.id == id) it.copy(enabled = enabled) else it })

    fun remove(id: String) = save(all().filterNot { it.id == id })
}

class AddonRepository(private val store: AddonStore) {
    suspend fun installRepository(url: String): AddonInstallResult = withContext(Dispatchers.IO) {
        val clean = validateHttpsUrl(url)
        val root = fetchJson(clean)
        val manifestUrls = if (root.has("addons")) {
            val entries = root.optJSONArray("addons") ?: JSONArray()
            (0 until entries.length()).mapNotNull { index ->
                val item = entries.opt(index)
                when (item) {
                    is String -> URL(URL(clean), item).toString()
                    is JSONObject -> item.optString("manifest").takeIf(String::isNotBlank)?.let { URL(URL(clean), it).toString() }
                    else -> null
                }
            }
        } else listOf(clean)

        val installed = mutableListOf<AddonManifest>()
        val errors = mutableListOf<String>()
        manifestUrls.forEach { manifestUrl ->
            runCatching { parseManifest(manifestUrl) }
                .onSuccess { manifest ->
                    val current = store.all().filterNot { it.id == manifest.id }
                    store.save(current + manifest)
                    installed += manifest
                }
                .onFailure { errors += "${manifestUrl}: ${it.message ?: "Invalid add-on"}" }
        }
        AddonInstallResult(installed, errors)
    }

    suspend fun refresh(): AddonInstallResult = withContext(Dispatchers.IO) {
        val updated = mutableListOf<AddonManifest>()
        val errors = mutableListOf<String>()
        store.all().forEach { old ->
            runCatching { parseManifest(old.manifestUrl).copy(enabled = old.enabled) }
                .onSuccess { updated += it }
                .onFailure { errors += "${old.name}: ${it.message ?: "Refresh failed"}"; updated += old }
        }
        store.save(updated)
        AddonInstallResult(updated, errors)
    }

    suspend fun discoverStreams(
        title: String, year: String?, mediaType: String, tmdbId: String
    ): Pair<List<AddonStream>, List<String>> = withContext(Dispatchers.IO) {
        val streams = mutableListOf<AddonStream>()
        val errors = mutableListOf<String>()
        store.all().filter { it.enabled }.forEach { addon ->
            runCatching {
                val type = if (mediaType == "tv") "series" else "movie"
                val id = "tmdb:$tmdbId"
                val path = addon.streamPath
                    .replace("{type}", type)
                    .replace("{id}", encode(id))
                    .replace("{title}", encode(title))
                    .replace("{year}", encode(year.orEmpty()))
                    .replace("{tmdbId}", encode(tmdbId))
                val endpoint = if (path.startsWith("https://")) path else addon.baseUrl.trimEnd('/') + "/" + path.trimStart('/')
                val json = fetchJson(endpoint)
                val list = json.optJSONArray("streams") ?: JSONArray()
                (0 until list.length()).forEach { index ->
                    val item = list.optJSONObject(index) ?: return@forEach
                    val url = item.optString("url").ifBlank { item.optString("externalUrl") }
                    if (url.startsWith("https://")) {
                        streams += AddonStream(
                            addonName = addon.name,
                            name = item.optString("name", addon.name),
                            title = item.optString("title", title),
                            url = url,
                            quality = item.optString("quality").takeIf(String::isNotBlank),
                            language = item.optString("language").takeIf(String::isNotBlank),
                            description = item.optString("description").takeIf(String::isNotBlank),
                            requestHeaders = jsonObjectToStringMap(item.optJSONObject("headers")),
                            responseHeaders = jsonObjectToStringMap(item.optJSONObject("responseHeaders")),
                            subtitles = parseAddonSubtitles(item.optJSONArray("subtitles")),
                            mimeType = item.optString("mimeType").takeIf(String::isNotBlank),
                            streamType = item.optString("type").takeIf(String::isNotBlank),
                            audioUrl = item.optString("audioUrl").takeIf { it.startsWith("https://") }
                        )
                    }
                }
            }.onFailure { errors += "${addon.name}: ${it.message ?: "Stream lookup failed"}" }
        }
        streams to errors
    }

    private fun parseManifest(manifestUrl: String): AddonManifest {
        val url = validateHttpsUrl(manifestUrl)
        val json = fetchJson(url)
        val id = json.optString("id").trim()
        val name = json.optString("name").trim()
        require(id.isNotBlank() && name.isNotBlank()) { "Manifest must include id and name" }
        val resources = json.optJSONArray("resources")
        require(resources == null || (0 until resources.length()).any {
            val r = resources.opt(it)
            if (r is String) r == "stream" else (r as? JSONObject)?.optString("name") == "stream"
        }) { "This add-on does not expose the stream resource" }
        val base = URL(url)
        val baseUrl = URL(base, ".").toString().trimEnd('/')
        val customPath = json.optString("streamPath").takeIf(String::isNotBlank)
        val template = json.optString("streamUrlTemplate").takeIf(String::isNotBlank)
        val streamPath = customPath ?: template ?: "/stream/{type}/{id}.json"
        return AddonManifest(
            id = id, name = name,
            version = json.optString("version", "1.0.0"),
            description = json.optString("description"),
            manifestUrl = url, baseUrl = baseUrl, streamPath = streamPath
        )
    }

    private fun fetchJson(address: String): JSONObject {
        val safe = validateHttpsUrl(address)
        val connection = URL(safe).openConnection() as HttpURLConnection
        connection.connectTimeout = 12_000
        connection.readTimeout = 18_000
        connection.requestMethod = "GET"
        connection.setRequestProperty("Accept", "application/json")
        return try {
            val code = connection.responseCode
            require(code in 200..299) { "Server returned HTTP $code" }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            require(body.length <= 2_000_000) { "Manifest or stream response is too large" }
            JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun validateHttpsUrl(value: String): String {
        val parsed = URL(value.trim())
        require(parsed.protocol.equals("https", true)) { "Only HTTPS add-on URLs are accepted" }
        require(parsed.host.isNotBlank() && parsed.userInfo == null) { "Invalid add-on URL" }
        return parsed.toString()
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}


private fun jsonObjectToStringMap(value: JSONObject?): Map<String, String> {
    if (value == null) return emptyMap()
    return buildMap {
        val keys = value.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val headerValue = value.optString(key).trim()
            if (key.isNotBlank() && headerValue.isNotBlank() &&
                !key.equals("Range", ignoreCase = true)
            ) put(key.trim(), headerValue)
        }
    }
}

private fun parseAddonSubtitles(value: JSONArray?): List<AddonSubtitle> {
    if (value == null) return emptyList()
    return (0 until value.length()).mapNotNull { index ->
        val item = value.optJSONObject(index) ?: return@mapNotNull null
        val url = item.optString("url")
        if (!url.startsWith("https://")) return@mapNotNull null
        AddonSubtitle(
            url = url,
            language = item.optString("lang").takeIf(String::isNotBlank)
                ?: item.optString("language").takeIf(String::isNotBlank),
            label = item.optString("label").takeIf(String::isNotBlank),
            mimeType = item.optString("mimeType").takeIf(String::isNotBlank)
        )
    }
}
