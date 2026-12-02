package com.voraplay.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

data class TmdbTitle(
    val id: Int,
    val imdbId: String?,
    val title: String,
    val year: String?,
    val overview: String?,
    val posterPath: String?,
    val mediaType: String
)

/**
 * TMDB metadata lookup. Accepts normal title searches or IMDb IDs (tt...).
 * Supply the user's own TMDB API key at runtime. Metadata only; no stream resolution.
 */
class TmdbClient(private val apiKey: String) {
    suspend fun search(query: String): Result<List<TmdbTitle>> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(apiKey.isNotBlank()) { "Add your TMDB API key in Settings first." }
                require(query.isNotBlank()) { "Enter a movie, series title or IMDb ID." }
                val clean = query.trim().removePrefix("imdb:").trim()
                if (clean.matches(Regex("tt[0-9]{7,10}"))) {
                    findByImdbId(clean)
                } else {
                    searchByTitle(clean)
                }
            }
        }

    private fun searchByTitle(query: String): List<TmdbTitle> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val json = request("https://api.themoviedb.org/3/search/multi?api_key=$apiKey&query=$encoded&include_adult=false")
        val results = json.optJSONArray("results") ?: return emptyList()
        return buildList {
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val media = item.optString("media_type")
                if (media != "movie" && media != "tv") continue
                val name = item.optString(if (media == "movie") "title" else "name")
                val date = item.optString(if (media == "movie") "release_date" else "first_air_date")
                if (name.isBlank()) continue
                add(
                    TmdbTitle(
                        id = item.optInt("id"),
                        imdbId = null,
                        title = name,
                        year = date.takeIf { it.length >= 4 }?.take(4),
                        overview = item.optString("overview").takeIf { it.isNotBlank() },
                        posterPath = item.optString("poster_path").takeIf { it.isNotBlank() },
                        mediaType = media
                    )
                )
            }
        }
    }

    private fun findByImdbId(imdbId: String): List<TmdbTitle> {
        val encoded = URLEncoder.encode(imdbId, "UTF-8")
        val json = request("https://api.themoviedb.org/3/find/$encoded?api_key=$apiKey&external_source=imdb_id")
        val found = mutableListOf<TmdbTitle>()
        appendFindResults(json.optJSONArray("movie_results"), "movie", imdbId, found)
        appendFindResults(json.optJSONArray("tv_results"), "tv", imdbId, found)
        return found
    }

    private fun appendFindResults(
        results: org.json.JSONArray?,
        media: String,
        imdbId: String,
        output: MutableList<TmdbTitle>
    ) {
        if (results == null) return
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val title = item.optString(if (media == "movie") "title" else "name")
            val date = item.optString(if (media == "movie") "release_date" else "first_air_date")
            if (title.isBlank()) continue
            output += TmdbTitle(
                id = item.optInt("id"),
                imdbId = imdbId,
                title = title,
                year = date.takeIf { it.length >= 4 }?.take(4),
                overview = item.optString("overview").takeIf { it.isNotBlank() },
                posterPath = item.optString("poster_path").takeIf { it.isNotBlank() },
                mediaType = media
            )
        }
    }

    private fun request(url: String): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12000
            readTimeout = 12000
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = connection.responseCode
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                .bufferedReader().use { it.readText() }
            check(code in 200..299) { "TMDB request failed ($code). Check the API key and network." }
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }
}
