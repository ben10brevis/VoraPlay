package com.voraplay.app.data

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
    val posterPath: String?
)

/**
 * TMDB metadata search. Supply the user's own TMDB API key at runtime.
 * This client retrieves metadata only; it does not locate or resolve media streams.
 */
class TmdbClient(private val apiKey: String) {
    suspend fun search(query: String): Result<List<TmdbTitle>> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                require(apiKey.isNotBlank()) { "Add your TMDB API key in Settings first." }
                require(query.isNotBlank()) { "Enter a movie or series title." }
                val encoded = URLEncoder.encode(query.trim(), "UTF-8")
                val endpoint = URL("https://api.themoviedb.org/3/search/multi?api_key=$apiKey&query=$encoded&include_adult=false")
                val connection = (endpoint.openConnection() as HttpURLConnection).apply {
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
                    val root = JSONObject(body)
                    val results = root.optJSONArray("results")
                    buildList {
                        if (results != null) for (i in 0 until results.length()) {
                            val item = results.optJSONObject(i) ?: continue
                            val mediaType = item.optString("media_type")
                            if (mediaType != "movie" && mediaType != "tv") continue
                            val name = item.optString(if (mediaType == "movie") "title" else "name")
                            val date = item.optString(if (mediaType == "movie") "release_date" else "first_air_date")
                            if (name.isBlank()) continue
                            add(
                                TmdbTitle(
                                    id = item.optInt("id"),
                                    imdbId = null,
                                    title = name,
                                    year = date.takeIf { it.length >= 4 }?.take(4),
                                    overview = item.optString("overview").takeIf { it.isNotBlank() },
                                    posterPath = item.optString("poster_path").takeIf { it.isNotBlank() }
                                )
                            )
                        }
                    }
                } finally {
                    connection.disconnect()
                }
            }
        }
}
