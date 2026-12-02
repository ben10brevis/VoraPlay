package com.voraplay.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ProviderManifest(
    val id: String,
    val name: String,
    val version: String?,
    val description: String?,
    val resources: List<String>,
    val manifestUrl: String
)

/**
 * Reads and validates public HTTPS manifest metadata only.
 * It deliberately does not execute add-on code or resolve/play stream URLs.
 */
object ProviderManifestValidator {
    suspend fun validate(manifestUrl: String): Result<ProviderManifest> =
        withContext(Dispatchers.IO) {
            runCatching {
                val parsed = URL(manifestUrl.trim())
                require(parsed.protocol == "https") { "Only HTTPS manifest URLs are accepted." }
                require(parsed.userInfo == null) { "URLs containing embedded credentials are not accepted." }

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
                    val array = json.optJSONArray("resources")
                    if (array != null) for (i in 0 until array.length()) {
                        val value = array.optString(i)
                        if (value.isNotBlank()) resources += value
                    }
                    ProviderManifest(
                        id = id,
                        name = name,
                        version = json.optString("version").takeIf { it.isNotBlank() },
                        description = json.optString("description").takeIf { it.isNotBlank() },
                        resources = resources,
                        manifestUrl = manifestUrl.trim()
                    )
                } finally {
                    connection.disconnect()
                }
            }
        }
}
