package com.voraplay.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Small local catalogue cache so the home screen can paint saved posters immediately,
 * then refresh the South Indian movie catalogue in the background when the metadata service is available.
 */
class HomeCatalogueCache(context: Context) {
    private val preferences = context.getSharedPreferences("voraplay_south_indian_catalogue_v2", Context.MODE_PRIVATE)

    fun read(): TmdbHomeData? = runCatching {
        val raw = preferences.getString("catalogue", null) ?: return null
        val root = JSONObject(raw)
        TmdbHomeData(
            trending = readTitles(root.optJSONArray("trending")),
            popularMovies = readTitles(root.optJSONArray("movies")),
            popularSeries = readTitles(root.optJSONArray("series")),
            genres = buildList {
                val array = root.optJSONArray("genres") ?: JSONArray()
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val name = item.optString("name")
                    if (name.isNotBlank()) add(TmdbGenre(item.optInt("id"), name))
                }
            },
            teluguMovies = readTitles(root.optJSONArray("teluguMovies")),
            otherSouthIndianMovies = readTitles(root.optJSONArray("otherSouthIndianMovies"))
        )
    }.getOrNull()

    fun write(data: TmdbHomeData) {
        val root = JSONObject()
            .put("trending", writeTitles(data.trending))
            .put("movies", writeTitles(data.popularMovies))
            .put("series", writeTitles(data.popularSeries))
            .put("teluguMovies", writeTitles(data.teluguMovies))
            .put("otherSouthIndianMovies", writeTitles(data.otherSouthIndianMovies))
        val genres = JSONArray()
        data.genres.forEach { genres.put(JSONObject().put("id", it.id).put("name", it.name)) }
        root.put("genres", genres)
        preferences.edit().putString("catalogue", root.toString()).apply()
    }

    private fun writeTitles(titles: List<TmdbTitle>): JSONArray {
        val array = JSONArray()
        titles.forEach { title ->
            array.put(JSONObject()
                .put("id", title.id)
                .put("imdbId", title.imdbId ?: JSONObject.NULL)
                .put("title", title.title)
                .put("year", title.year ?: JSONObject.NULL)
                .put("overview", title.overview ?: JSONObject.NULL)
                .put("posterPath", title.posterPath ?: JSONObject.NULL)
                .put("mediaType", title.mediaType)
                .put("voteAverage", title.voteAverage)
                .put("backdropPath", title.backdropPath ?: JSONObject.NULL))
        }
        return array
    }

    private fun readTitles(array: JSONArray?): List<TmdbTitle> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                fun nullable(key: String): String? =
                    item.optString(key).takeIf { it.isNotBlank() && it != "null" }
                val media = item.optString("mediaType")
                if (media != "movie" && media != "tv") continue
                val name = item.optString("title")
                if (name.isBlank()) continue
                add(TmdbTitle(
                    id = item.optInt("id"),
                    imdbId = nullable("imdbId"),
                    title = name,
                    year = nullable("year"),
                    overview = nullable("overview"),
                    posterPath = nullable("posterPath"),
                    mediaType = media,
                    voteAverage = item.optDouble("voteAverage", 0.0),
                    backdropPath = nullable("backdropPath")
                ))
            }
        }
    }
}
