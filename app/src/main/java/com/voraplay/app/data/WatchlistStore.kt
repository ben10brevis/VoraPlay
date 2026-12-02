package com.voraplay.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Local watchlist for titles the user chooses to save. */
class WatchlistStore(context: Context) {
    private val prefs = context.getSharedPreferences("voraplay_watchlist", Context.MODE_PRIVATE)

    fun all(): List<TmdbTitle> {
        val array = JSONArray(prefs.getString("titles", "[]") ?: "[]")
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(TmdbTitle(
                    id = item.optInt("id"),
                    imdbId = item.optString("imdbId").takeIf { it.isNotBlank() },
                    title = item.optString("title"),
                    year = item.optString("year").takeIf { it.isNotBlank() },
                    overview = item.optString("overview").takeIf { it.isNotBlank() },
                    posterPath = item.optString("posterPath").takeIf { it.isNotBlank() },
                    mediaType = item.optString("mediaType", "movie"),
                    voteAverage = item.optDouble("voteAverage", 0.0),
                    backdropPath = item.optString("backdropPath").takeIf { it.isNotBlank() }
                ))
            }
        }
    }

    fun contains(title: TmdbTitle): Boolean = all().any { it.id == title.id && it.mediaType == title.mediaType }

    fun add(title: TmdbTitle) {
        val updated = all().filterNot { it.id == title.id && it.mediaType == title.mediaType } + title
        save(updated)
    }

    fun remove(title: TmdbTitle) {
        save(all().filterNot { it.id == title.id && it.mediaType == title.mediaType })
    }

    private fun save(titles: List<TmdbTitle>) {
        val array = JSONArray()
        titles.forEach { title ->
            array.put(JSONObject()
                .put("id", title.id)
                .put("imdbId", title.imdbId)
                .put("title", title.title)
                .put("year", title.year)
                .put("overview", title.overview)
                .put("posterPath", title.posterPath)
                .put("mediaType", title.mediaType)
                .put("voteAverage", title.voteAverage)
                .put("backdropPath", title.backdropPath))
        }
        prefs.edit().putString("titles", array.toString()).apply()
    }
}
