package com.voraplay.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ProviderManifest(
    val id: String,
    val name: String,
    val version: String?,
    val description: String?,
    val resources: List<String>,
    val manifestUrl: String,
    val types: List<String> = emptyList(),
    val idPrefixes: List<String> = emptyList()
)

/** Reads a Stremio-compatible HTTPS manifest. Remote code is never executed. */
object ProviderManifestValidator {
    suspend fun validate(manifestUrl: String): Result<ProviderManifest> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanUrl = manifestUrl.trim()
                val parsed = URL(cleanUrl)
                require(parsed.protocol == "https") { "Only HTTPS manifest URLs are accepted." }
                require(parsed.userInfo == null) { "URLs containing embedded credentials are not accepted." }
                require(parsed.host.isNotBlank()) { "Manifest URL must include a host." }
                require(parsed.path.endsWith("/manifest.json", ignoreCase = true) ||
                    parsed.path.equals("manifest.json", ignoreCase = true)) {
                    "Use the complete add-on manifest URL ending in /manifest.json."
                }

                val connection = (parsed.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10000
                    readTimeout = 10000
                    instanceFollowRedirects = false
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    val code = connection.responseCode
                    require(code in 200..299) { "Manifest request failed ($code)." }
                    val contentType = connection.contentType.orEmpty()
                    require(contentType.contains("json", ignoreCase = true) || contentType.isBlank()) {
                        "The URL did not return JSON."
                    }
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    require(body.length <= 512_000) { "Manifest is larger than the 512 KB limit." }
                    val json = JSONObject(body)
                    val id = json.optString("id")
                    val name = json.optString("name")
                    require(id.isNotBlank() && name.isNotBlank()) {
                        "This does not look like a compatible add-on manifest (id/name missing)."
                    }

                    val resources = mutableListOf<String>()
                    val resourceArray = json.optJSONArray("resources") ?: JSONArray()
                    for (i in 0 until resourceArray.length()) {
                        val entry = resourceArray.opt(i)
                        val resourceName = when (entry) {
                            is JSONObject -> entry.optString("name")
                            is String -> entry
                            else -> ""
                        }.trim()
                        if (resourceName.isNotBlank() && resourceName !in resources) {
                            resources += resourceName
                        }
                    }
                    val typesArray = json.optJSONArray("types") ?: JSONArray()
                    val types = buildList {
                        for (i in 0 until typesArray.length()) {
                            typesArray.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                    val prefixArray = json.optJSONArray("idPrefixes") ?: JSONArray()
                    val idPrefixes = buildList {
                        for (i in 0 until prefixArray.length()) {
                            prefixArray.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                    require(resources.isNotEmpty()) {
                        "This add-on manifest does not declare any supported resources."
                    }

                    ProviderManifest(
                        id = id,
                        name = name,
                        version = json.optString("version").takeIf { it.isNotBlank() },
                        description = json.optString("description").takeIf { it.isNotBlank() },
                        resources = resources,
                        manifestUrl = cleanUrl,
                        types = types,
                        idPrefixes = idPrefixes
                    )
                } finally {
                    connection.disconnect()
                }
            }
        }
}
