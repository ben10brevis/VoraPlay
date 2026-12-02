package com.voraplay.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ProviderStream(
    val providerName: String,
    val name: String,
    val title: String?,
    val url: String
)

/** Resolves Stremio stream resources, accepting direct HTTPS media URLs only. */
object ProviderStreamClient {
    suspend fun fetchStreams(
        providers: List<ProviderManifest>,
        title: TmdbTitle,
        imdbId: String
    ): Result<List<ProviderStream>> = withContext(Dispatchers.IO) {
        runCatching {
            require(imdbId.matches(Regex("tt[0-9]{7,10}"))) { "A valid IMDb ID is needed for add-on lookup." }
            val stremioType = if (title.mediaType == "tv") "series" else "movie"
            val compatible = providers.mapNotNull { manifest ->
                if (!StremioAddonProtocol.supports(manifest, "stream", stremioType)) return@mapNotNull null
                val contentId = when {
                    manifest.idPrefixes.isEmpty() -> imdbId
                    manifest.idPrefixes.any { imdbId.startsWith(it) } -> imdbId
                    manifest.idPrefixes.any { "tmdb:${title.id}".startsWith(it) } -> "tmdb:${title.id}"
                    else -> null
                } ?: return@mapNotNull null
                manifest to contentId
            }
            require(compatible.isNotEmpty()) { "No installed add-ons support this title type and ID." }
            coroutineScope {
                compatible.map { (manifest, contentId) ->
                    async(Dispatchers.IO) { runCatching { requestProvider(manifest, stremioType, contentId) }.getOrDefault(emptyList()) }
                }.awaitAll().flatten()
            }.distinctBy { it.url }
        }
    }

    suspend fun fetchStreamsForAddon(
        providers: List<ProviderManifest>,
        title: TmdbTitle
    ): Result<List<ProviderStream>> = withContext(Dispatchers.IO) {
        runCatching {
            val contentId = title.addonItemId ?: error("This title has no add-on content ID.")
            val type = title.addonType ?: if (title.mediaType == "tv") "series" else "movie"
            val compatible = providers.filter { manifest ->
                StremioAddonProtocol.supports(manifest, "stream", type) &&
                    (manifest.manifestUrl == title.addonManifestUrl ||
                        manifest.idPrefixes.isEmpty() ||
                        manifest.idPrefixes.any { contentId.startsWith(it, ignoreCase = true) })
            }
            require(compatible.isNotEmpty()) { "No installed add-ons support this catalogue title ID." }
            coroutineScope {
                compatible.map { manifest ->
                    async(Dispatchers.IO) {
                        runCatching { requestProvider(manifest, type, contentId) }.getOrDefault(emptyList())
                    }
                }.awaitAll().flatten()
            }.distinctBy { it.url }
        }
    }

    private fun requestProvider(manifest: ProviderManifest, type: String, contentId: String): List<ProviderStream> {
        val endpoint = StremioAddonProtocol.resourceUrl(manifest.manifestUrl, "stream", type, contentId)
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 12000
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = connection.responseCode
            require(code in 200..299) { "${manifest.name} returned HTTP $code." }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            require(body.length <= 512_000) { "${manifest.name} returned an oversized response." }
            val streams = JSONObject(body).optJSONArray("streams") ?: return emptyList()
            return buildList {
                for (i in 0 until streams.length()) {
                    val item = streams.optJSONObject(i) ?: continue
                    val mediaUrl = item.optString("url")
                    val parsed = runCatching { URL(mediaUrl) }.getOrNull() ?: continue
                    if (!parsed.protocol.equals("https", true) || parsed.host.isNullOrBlank() || parsed.userInfo != null) continue
                    val name = item.optString("name").takeIf { it.isNotBlank() } ?: manifest.name
                    add(ProviderStream(
                        providerName = manifest.name,
                        name = name,
                        title = item.optString("title").takeIf { it.isNotBlank() },
                        url = mediaUrl
                    ))
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}
