package com.voraplay.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ProviderCatalogExtra(val name: String, val isRequired: Boolean = false, val options: List<String> = emptyList())
data class ProviderCatalog(val type: String, val id: String, val name: String, val supportsSearch: Boolean = false, val extras: List<ProviderCatalogExtra> = emptyList())

data class ProviderManifest(
    val id: String, val name: String, val version: String?, val description: String?,
    val resources: List<String>, val manifestUrl: String,
    val types: List<String> = emptyList(), val idPrefixes: List<String> = emptyList(),
    val catalogs: List<ProviderCatalog> = emptyList()
)

/** Reads a Stremio-compatible HTTPS manifest. Remote code is never executed. */
object ProviderManifestValidator {
    suspend fun validate(manifestUrl: String): Result<ProviderManifest> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = manifestUrl.trim()
            val parsed = URL(cleanUrl)
            require(parsed.protocol == "https") { "Only HTTPS manifest URLs are accepted." }
            require(parsed.userInfo == null && parsed.host.isNotBlank()) { "Invalid manifest URL." }
            require(parsed.path.endsWith("/manifest.json", ignoreCase = true) || parsed.path.equals("manifest.json", true)) {
                "Use the complete add-on manifest URL ending in /manifest.json."
            }
            val connection = (parsed.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 10000; readTimeout = 10000
                instanceFollowRedirects = false; setRequestProperty("Accept", "application/json")
            }
            try {
                val code = connection.responseCode
                require(code in 200..299) { "Manifest request failed ($code)." }
                val contentType = connection.contentType.orEmpty()
                require(contentType.contains("json", true) || contentType.isBlank()) { "The URL did not return JSON." }
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                require(body.length <= 512_000) { "Manifest is larger than the 512 KB limit." }
                val json = JSONObject(body)
                val id = json.optString("id"); val name = json.optString("name")
                require(id.isNotBlank() && name.isNotBlank()) { "Manifest id/name missing." }
                val resources = mutableListOf<String>()
                val resourceArray = json.optJSONArray("resources") ?: JSONArray()
                for (i in 0 until resourceArray.length()) {
                    val entry = resourceArray.opt(i)
                    val resourceName = when (entry) { is JSONObject -> entry.optString("name"); is String -> entry; else -> "" }.trim()
                    if (resourceName.isNotBlank() && resourceName !in resources) resources += resourceName
                }
                fun strings(array: JSONArray?): List<String> = buildList {
                    if (array != null) for (i in 0 until array.length()) array.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                }
                val types = strings(json.optJSONArray("types"))
                val prefixes = strings(json.optJSONArray("idPrefixes"))
                val catalogs = buildList {
                    val array = json.optJSONArray("catalogs") ?: JSONArray()
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        val catalogId = item.optString("id"); val catalogType = item.optString("type")
                        if (catalogId.isBlank() || catalogType.isBlank()) continue
                        val extraArray = item.optJSONArray("extra") ?: JSONArray()
                        val requiredExtras = strings(item.optJSONArray("extraRequired")).toSet()
                        val parsedExtras = buildList {
                            for (j in 0 until extraArray.length()) {
                                val extra = extraArray.optJSONObject(j) ?: continue
                                val extraName = extra.optString("name").trim()
                                if (extraName.isBlank()) continue
                                val optionArray = extra.optJSONArray("options")
                                val optionValues = if (optionArray == null) emptyList() else
                                    (0 until optionArray.length()).mapNotNull { extra.optJSONArray("options")?.optString(it)?.takeIf { value -> value.isNotBlank() } }
                                add(ProviderCatalogExtra(extraName, extra.optBoolean("isRequired") || extraName in requiredExtras, optionValues))
                            }
                        }.toMutableList()
                        val extraSupported = strings(item.optJSONArray("extraSupported"))
                        if (extraSupported.any { it.equals("search", true) } &&
                            parsedExtras.none { it.name.equals("search", true) }) {
                            parsedExtras.add(ProviderCatalogExtra("search", "search" in requiredExtras))
                        }
                        val search = parsedExtras.any { it.name.equals("search", true) } ||
                            extraSupported.any { it.equals("search", true) }
                        add(ProviderCatalog(catalogType, catalogId, item.optString("name").ifBlank { catalogId }, search, parsedExtras))
                    }
                }
                require(resources.isNotEmpty()) { "This add-on manifest does not declare any supported resources." }
                ProviderManifest(id, name, json.optString("version").takeIf { it.isNotBlank() },
                    json.optString("description").takeIf { it.isNotBlank() }, resources, cleanUrl, types, prefixes, catalogs)
            } finally { connection.disconnect() }
        }
    }
}
