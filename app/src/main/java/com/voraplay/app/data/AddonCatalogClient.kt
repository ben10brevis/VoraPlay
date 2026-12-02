package com.voraplay.app.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AddonCatalogResult(val providerName: String, val catalogName: String, val titles: List<TmdbTitle>)
data class AddonCatalogPage(val titles: List<TmdbTitle>, val skip: Int, val pageSize: Int, val hasMore: Boolean)

/** Stremio catalogue and metadata resources. Remote JavaScript is never executed. */
object AddonCatalogClient {
    private const val PAGE_SIZE = 20

    suspend fun fetchHomeCatalogs(providers: List<ProviderManifest>): List<AddonCatalogResult> = withContext(Dispatchers.IO) {
        coroutineScope {
            providers.flatMap { manifest ->
                manifest.catalogs.map { catalog ->
                    async(Dispatchers.IO) {
                        runCatching {
                            AddonCatalogResult(manifest.name, catalog.name,
                                fetchCatalogPage(manifest, catalog, 0).getOrThrow().titles)
                        }.getOrNull()
                    }
                }
            }.awaitAll().filterNotNull()
        }
    }

    suspend fun fetchCatalogPage(
        manifest: ProviderManifest,
        catalog: ProviderCatalog,
        skip: Int = 0,
        extras: Map<String, String> = emptyMap()
    ): Result<AddonCatalogPage> = withContext(Dispatchers.IO) {
        runCatching {
            require(skip >= 0) { "Page offset cannot be negative." }
            val allowedExtras = catalog.extras.map { it.name }.toSet() + if (catalog.supportsSearch) setOf("search") else emptySet()
            val cleanExtras = extras.filter { (key, value) ->
                key in allowedExtras && value.isNotBlank() && key != "skip"
            }
            val endpoint = resourceUrl(manifest.manifestUrl, "catalog", catalog.type, catalog.id)
            val builder = Uri.parse(endpoint).buildUpon().appendQueryParameter("skip", skip.toString())
            cleanExtras.forEach { (key, value) -> builder.appendQueryParameter(key, value) }
            val root = JSONObject(request(builder.build().toString()))
            val metas = root.optJSONArray("metas")
            val titles = parseMetas(manifest, catalog, metas)
            AddonCatalogPage(titles, skip, PAGE_SIZE, titles.size >= PAGE_SIZE)
        }
    }

    suspend fun search(providers: List<ProviderManifest>, query: String): List<TmdbTitle> = withContext(Dispatchers.IO) {
        require(query.isNotBlank())
        coroutineScope {
            providers.flatMap { manifest ->
                manifest.catalogs.filter { it.supportsSearch }.map { catalog ->
                    async(Dispatchers.IO) {
                        fetchCatalogPage(manifest, catalog, 0, mapOf("search" to query))
                            .getOrNull()?.titles.orEmpty()
                    }
                }
            }.awaitAll().flatten().distinctBy { it.addonManifestUrl + "|" + it.addonItemId }
        }
    }

    suspend fun fetchMeta(manifestUrl: String, type: String, itemId: String): Result<AddonMeta> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(request(resourceUrl(manifestUrl, "meta", type, itemId)))
            val meta = root.optJSONObject("meta") ?: error("Add-on returned no metadata object.")
            AddonMeta(
                name = meta.optString("name").ifBlank { meta.optString("title").ifBlank { itemId } },
                description = meta.optString("description").takeIf { it.isNotBlank() },
                poster = meta.optString("poster").takeIf { it.startsWith("https://") },
                background = (meta.optString("background").ifBlank { meta.optString("banner") }).takeIf { it.startsWith("https://") },
                year = meta.optString("year").take(4).toIntOrNull() ?: meta.optString("releaseInfo").take(4).toIntOrNull(),
                genres = strings(meta.optJSONArray("genres")),
                imdbRating = meta.optString("imdbRating").toDoubleOrNull(),
                runtime = meta.optString("runtime").takeIf { it.isNotBlank() },
                directors = strings(meta.optJSONArray("director")),
                cast = strings(meta.optJSONArray("cast"))
            )
        }
    }

    private fun parseMetas(manifest: ProviderManifest, catalog: ProviderCatalog, metas: org.json.JSONArray?): List<TmdbTitle> {
        if (metas == null) return emptyList()
        return buildList {
            for (i in 0 until metas.length()) {
                val meta = metas.optJSONObject(i) ?: continue
                val id = meta.optString("id").takeIf { it.isNotBlank() } ?: continue
                val type = meta.optString("type").ifBlank { catalog.type }
                val mediaType = if (type.equals("series", true) || type.equals("tv", true)) "tv" else "movie"
                val name = meta.optString("name").ifBlank { meta.optString("title") }
                if (name.isBlank()) continue
                val year = meta.optString("year").take(4).toIntOrNull() ?: meta.optString("releaseInfo").take(4).toIntOrNull()
                val imdb = id.takeIf { it.matches(Regex("tt[0-9]{7,10}")) }
                val stable = (manifest.id + "|" + id).hashCode().let { if (it == Int.MIN_VALUE) 0 else kotlin.math.abs(it) }
                add(TmdbTitle(
                    id = stable, imdbId = imdb, title = name, year = year?.toString(),
                    overview = meta.optString("description").takeIf { it.isNotBlank() },
                    posterPath = null, mediaType = mediaType,
                    voteAverage = meta.optString("imdbRating").toDoubleOrNull() ?: 0.0,
                    backdropPath = null,
                    posterUrl = meta.optString("poster").takeIf { it.startsWith("https://") },
                    backdropUrl = meta.optString("background").takeIf { it.startsWith("https://") },
                    addonItemId = id, addonManifestUrl = manifest.manifestUrl,
                    addonType = if (mediaType == "tv") "series" else "movie"
                ))
            }
        }
    }

    private fun resourceUrl(manifestUrl: String, resource: String, type: String, id: String): String {
        require(resource in setOf("catalog", "meta"))
        require(type.matches(Regex("[A-Za-z0-9_-]+")))
        val uri = java.net.URI(manifestUrl)
        require(uri.scheme.equals("https", true) && uri.rawUserInfo == null && !uri.host.isNullOrBlank())
        require(uri.rawPath.endsWith("/manifest.json", true))
        val base = uri.rawPath.removeSuffix("manifest.json").trimEnd('/')
        return "${uri.scheme}://${uri.rawAuthority}$base/$resource/$type/${Uri.encode(id)}.json"
    }

    private fun request(endpoint: String): String {
        val parsed = URL(endpoint)
        require(parsed.protocol == "https" && parsed.userInfo == null && parsed.host.isNotBlank())
        val connection = (parsed.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 9000; readTimeout = 11000
            instanceFollowRedirects = false; setRequestProperty("Accept", "application/json")
        }
        try {
            require(connection.responseCode in 200..299) { "Add-on returned HTTP ${connection.responseCode}." }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            require(body.length <= 512_000) { "Add-on response is too large." }
            return body
        } finally { connection.disconnect() }
    }

    private fun strings(array: org.json.JSONArray?): List<String> = buildList {
        if (array != null) for (i in 0 until array.length()) array.optString(i).takeIf { it.isNotBlank() }?.let(::add)
    }
}

data class AddonMeta(
    val name: String, val description: String?, val poster: String?, val background: String?,
    val year: Int?, val genres: List<String>, val imdbRating: Double?, val runtime: String?,
    val directors: List<String>, val cast: List<String>
)
