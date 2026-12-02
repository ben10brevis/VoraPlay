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
    val mediaType: String,
    val voteAverage: Double = 0.0,
    val backdropPath: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val addonItemId: String? = null,
    val addonManifestUrl: String? = null,
    val addonType: String? = null
)


data class TmdbPerson(val name: String, val role: String)
data class TmdbSeason(val seasonNumber: Int, val name: String, val episodeCount: Int)
data class TmdbEpisode(val episodeNumber: Int, val name: String, val overview: String?, val airDate: String?, val runtime: Int?)
data class TmdbDetails(
    val genres: List<String>,
    val runtime: String?,
    val people: List<TmdbPerson>,
    val status: String?,
    val tagline: String?,
    val seasons: List<TmdbSeason> = emptyList()
)

data class TmdbGenre(val id: Int, val name: String)
data class TmdbGenreResults(val movies: List<TmdbTitle>, val series: List<TmdbTitle>)

data class TmdbHomeData(
    val trending: List<TmdbTitle>,
    val popularMovies: List<TmdbTitle>,
    val popularSeries: List<TmdbTitle>,
    val genres: List<TmdbGenre>,
    val teluguMovies: List<TmdbTitle> = emptyList(),
    val otherSouthIndianMovies: List<TmdbTitle> = emptyList()
)

/**
 * TMDB metadata lookup. Accepts normal title searches or IMDb IDs (tt...).
 * Uses the VoraPlay Cloudflare metadata proxy; the TMDB key stays server-side. Metadata only; no stream resolution.
 */
class TmdbClient(private val baseUrl: String = "https://voraplay-tmdb.b9676366443.workers.dev") {
    /**
     * Home catalogue: South Indian theatrical industries only.
     * Telugu is ranked first; Tamil, Malayalam and Kannada expand the catalogue.
     * TMDB does not reliably confirm Telugu dub audio availability.
     */
    suspend fun discover(): Result<TmdbHomeData> = withContext(Dispatchers.IO) {
        runCatching {
            require(baseUrl.isNotBlank()) { "TMDB backend is not configured yet." }
            val telugu = parseTitles(
                request("$baseUrl/3/discover/movie?with_original_language=te&sort_by=popularity.desc&language=en-US&page=1"),
                "movie"
            )
            val otherSouthIndian = parseTitles(
                request("$baseUrl/3/discover/movie?with_original_language=ta%7Cml%7Ckn&sort_by=popularity.desc&language=en-US&page=1"),
                "movie"
            )
            val teluguIds = telugu.map { it.id }.toSet()
            val allSouthIndian = (telugu + otherSouthIndian)
                .distinctBy { it.id }
                .sortedWith(compareByDescending<TmdbTitle> { it.id in teluguIds }
                    .thenByDescending { it.voteAverage })
            val genreJson = request("$baseUrl/3/genre/movie/list?language=en-US")
            val arr = genreJson.optJSONArray("genres")
            val genres = buildList {
                if (arr != null) for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val name = item.optString("name")
                    if (name.isNotBlank()) add(TmdbGenre(item.optInt("id"), name))
                }
            }
            TmdbHomeData(
                trending = allSouthIndian,
                popularMovies = allSouthIndian,
                popularSeries = emptyList(),
                genres = genres,
                teluguMovies = telugu,
                otherSouthIndianMovies = otherSouthIndian
            )
        }
    }

    suspend fun discoverByGenre(genreId: Int): Result<TmdbGenreResults> = withContext(Dispatchers.IO) {
        runCatching {
            require(baseUrl.isNotBlank()) { "TMDB backend is not configured yet." }
            val movies = request(
                "$baseUrl/3/discover/movie?with_genres=$genreId&with_original_language=te%7Cta%7Cml%7Ckn&sort_by=popularity.desc&language=en-US"
            )
            TmdbGenreResults(parseTitles(movies, "movie"), emptyList())
        }
    }

    private fun parseTitles(json: JSONObject, fixedMedia: String?): List<TmdbTitle> {
        val arr = json.optJSONArray("results") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val media = fixedMedia ?: item.optString("media_type")
                if (media != "movie" && media != "tv") continue
                val title = item.optString(if (media == "movie") "title" else "name")
                val date = item.optString(if (media == "movie") "release_date" else "first_air_date")
                if (title.isBlank()) continue
                add(TmdbTitle(item.optInt("id"), null, title,
                    date.takeIf { it.length >= 4 }?.take(4),
                    item.optString("overview").takeIf { it.isNotBlank() },
                    item.optString("poster_path").takeIf { it.isNotBlank() }, media,
                    item.optDouble("vote_average", 0.0),
                    item.optString("backdrop_path").takeIf { it.isNotBlank() }))
            }
        }
    }


    suspend fun details(title: TmdbTitle): Result<TmdbDetails> = withContext(Dispatchers.IO) {
        runCatching {
            require(baseUrl.isNotBlank()) { "TMDB backend is not configured yet." }
            val endpoint = if (title.mediaType == "tv") "tv" else "movie"
            val json = request("$baseUrl/3/$endpoint/${title.id}?append_to_response=credits")
            val genresArray = json.optJSONArray("genres")
            val genres = buildList {
                if (genresArray != null) for (i in 0 until genresArray.length()) {
                    genresArray.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let(::add)
                }
            }
            val runtime = if (title.mediaType == "tv") {
                val episodes = json.optJSONArray("episode_run_time")
                if (episodes != null && episodes.length() > 0) episodes.optInt(0).takeIf { it > 0 }?.let { "$it min / episode" } else null
            } else json.optInt("runtime").takeIf { it > 0 }?.let { "$it min" }
            val people = mutableListOf<TmdbPerson>()
            val credits = json.optJSONObject("credits")
            val cast = credits?.optJSONArray("cast")
            if (cast != null) for (i in 0 until minOf(cast.length(), 8)) {
                val person = cast.optJSONObject(i) ?: continue
                val name = person.optString("name")
                val role = person.optString("character")
                if (name.isNotBlank()) people += TmdbPerson(name, role.takeIf { it.isNotBlank() } ?: "Cast")
            }
            val crew = credits?.optJSONArray("crew")
            if (crew != null) {
                val wanted = if (title.mediaType == "tv") setOf("Executive Producer", "Creator") else setOf("Director", "Writer")
                for (i in 0 until crew.length()) {
                    val person = crew.optJSONObject(i) ?: continue
                    val job = person.optString("job")
                    val name = person.optString("name")
                    if (job in wanted && name.isNotBlank() && people.none { it.name == name }) {
                        people.add(0, TmdbPerson(name, job))
                        if (people.size >= 12) break
                    }
                }
            }
            val seasonsArray = json.optJSONArray("seasons")
            val seasons = buildList {
                if (seasonsArray != null) for (i in 0 until seasonsArray.length()) {
                    val season = seasonsArray.optJSONObject(i) ?: continue
                    val number = season.optInt("season_number", -1)
                    if (number >= 0) add(TmdbSeason(number, season.optString("name", "Season $number"),
                        season.optInt("episode_count", 0)))
                }
            }
            TmdbDetails(
                genres = genres,
                runtime = runtime,
                people = people,
                status = json.optString("status").takeIf { it.isNotBlank() },
                tagline = json.optString("tagline").takeIf { it.isNotBlank() },
                seasons = seasons
            )
        }
    }

    suspend fun imdbId(title: TmdbTitle): Result<String?> = withContext(Dispatchers.IO) {
        runCatching {
            title.imdbId?.takeIf { it.matches(Regex("tt[0-9]{7,10}")) } ?: run {
                val endpoint = if (title.mediaType == "tv") "tv" else "movie"
                val json = request("$baseUrl/3/$endpoint/${title.id}/external_ids")
                json.optString("imdb_id").takeIf { it.matches(Regex("tt[0-9]{7,10}")) }
            }
        }
    }

    suspend fun seasonEpisodes(title: TmdbTitle, seasonNumber: Int): Result<List<TmdbEpisode>> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(baseUrl.isNotBlank()) { "TMDB backend is not configured yet." }
                val json = request("$baseUrl/3/tv/${title.id}/season/$seasonNumber")
                val array = json.optJSONArray("episodes")
                buildList {
                    if (array != null) for (i in 0 until array.length()) {
                        val episode = array.optJSONObject(i) ?: continue
                        val number = episode.optInt("episode_number")
                        add(TmdbEpisode(number, episode.optString("name", "Episode $number"),
                            episode.optString("overview").takeIf { it.isNotBlank() },
                            episode.optString("air_date").takeIf { it.isNotBlank() },
                            episode.optInt("runtime").takeIf { it > 0 }))
                    }
                }
            }
        }

    suspend fun search(query: String): Result<List<TmdbTitle>> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(baseUrl.isNotBlank()) { "TMDB backend is not configured yet." }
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
        val json = request("$baseUrl/3/search/multi?query=$encoded&include_adult=false")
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
        val json = request("$baseUrl/3/find/$encoded?external_source=imdb_id")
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
            check(code in 200..299) { "TMDB request failed ($code). Check the VoraPlay backend and network." }
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }
}
