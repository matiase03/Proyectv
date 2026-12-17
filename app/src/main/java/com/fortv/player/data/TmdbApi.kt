package com.fortv.player.data

import com.fortv.player.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class TmdbEnrichment(
    val tmdbId: Int = 0,
    val title: String = "",
    val overview: String = "",
    val backdropUrl: String = "",
    val posterUrl: String = "",
    val logoUrl: String = "",
    val rating: String = "",
    val year: String = "",
    val genres: String = "",
    val cast: String = "",
    val director: String = "",
    val trailerUrl: String = "",
    val runtime: String = "",
    val imdbId: String = ""
)

object TmdbApi {
    private const val BASE_URL = "https://api.themoviedb.org/3"
    private const val IMG_BACKDROP = "https://image.tmdb.org/t/p/w1280"
    private const val IMG_POSTER = "https://image.tmdb.org/t/p/w500"
    private val cache = ConcurrentHashMap<String, TmdbEnrichment>()

    val isEnabled: Boolean
        get() = BuildConfig.TMDB_API_KEY.isNotBlank()

    private fun extractQueryAndYear(rawTitle: String, fallbackYear: String): Pair<String, String> {
        val yearRegex = Regex("""\b(19\d{2}|20\d{2})\b""")
        val foundYear = yearRegex.find(rawTitle)?.value ?: yearRegex.find(fallbackYear)?.value.orEmpty()
        var clean = rawTitle
            .replace(Regex("""\[[^\]]*]"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(Regex("""\b(4K|UHD|FHD|HD|SD|CAM|HDCAM|HDTS|LAT|LATINO|SUB|SUBTITULADA|CAST|CASTELLANO|ESP|ENG|DUAL|WEB-DL|WEBRIP|BLURAY|X264|X265|H264|H265|1080P|720P)\b""", RegexOption.IGNORE_CASE), " ")
            .replace(yearRegex, " ")
            .replace(Regex("""[|•·]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', ':', '_')
        if (clean.isBlank()) clean = rawTitle.trim()
        return clean to foundYear
    }

    private fun fetchTmdbJson(pathWithQuery: String): JSONObject? {
        val key = BuildConfig.TMDB_API_KEY.trim()
        if (key.isBlank()) return null
        val isBearer = key.startsWith("eyJ")
        val sep = if (pathWithQuery.contains("?")) "&" else "?"
        val url = if (isBearer) {
            "$BASE_URL$pathWithQuery"
        } else {
            "$BASE_URL$pathWithQuery${sep}api_key=${URLEncoder.encode(key, "UTF-8")}"
        }
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
        if (isBearer) {
            reqBuilder.header("Authorization", "Bearer $key")
        }
        return runCatching {
            XtreamApi.httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) null else JSONObject(body)
            }
        }.getOrNull()
    }

    suspend fun enrichMovie(rawTitle: String, fallbackYear: String = ""): TmdbEnrichment? = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext null
        val (cleanTitle, year) = extractQueryAndYear(rawTitle, fallbackYear)
        val cacheKey = "movie:${cleanTitle.lowercase(Locale.ROOT)}:$year"
        cache[cacheKey]?.let { return@withContext it.takeIf { e -> e.tmdbId > 0 } }

        val encoded = URLEncoder.encode(cleanTitle, "UTF-8")
        var searchJson = if (year.isNotBlank()) {
            fetchTmdbJson("/search/movie?query=$encoded&language=es-MX&include_adult=false&year=$year")
        } else null
        var results = searchJson?.optJSONArray("results")
        if (results == null || results.length() == 0) {
            searchJson = fetchTmdbJson("/search/movie?query=$encoded&language=es-MX&include_adult=false")
            results = searchJson?.optJSONArray("results")
        }
        if (results == null || results.length() == 0) {
            cache[cacheKey] = TmdbEnrichment()
            return@withContext null
        }

        val first = results.optJSONObject(0) ?: return@withContext null
        val id = first.optInt("id", 0)
        if (id <= 0) return@withContext null

        val detail = fetchTmdbJson("/movie/$id?language=es-MX&append_to_response=credits,videos,images,external_ids&include_image_language=es,en,null")
            ?: first
        val enriched = parseEnrichment(detail, isMovie = true)
        cache[cacheKey] = enriched
        enriched
    }

    suspend fun enrichSeries(rawTitle: String, fallbackYear: String = ""): TmdbEnrichment? = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext null
        val (cleanTitle, year) = extractQueryAndYear(rawTitle, fallbackYear)
        val cacheKey = "tv:${cleanTitle.lowercase(Locale.ROOT)}:$year"
        cache[cacheKey]?.let { return@withContext it.takeIf { e -> e.tmdbId > 0 } }

        val encoded = URLEncoder.encode(cleanTitle, "UTF-8")
        var searchJson = if (year.isNotBlank()) {
            fetchTmdbJson("/search/tv?query=$encoded&language=es-MX&include_adult=false&first_air_date_year=$year")
        } else null
        var results = searchJson?.optJSONArray("results")
        if (results == null || results.length() == 0) {
            searchJson = fetchTmdbJson("/search/tv?query=$encoded&language=es-MX&include_adult=false")
            results = searchJson?.optJSONArray("results")
        }
        if (results == null || results.length() == 0) {
            cache[cacheKey] = TmdbEnrichment()
            return@withContext null
        }

        val first = results.optJSONObject(0) ?: return@withContext null
        val id = first.optInt("id", 0)
        if (id <= 0) return@withContext null

        val detail = fetchTmdbJson("/tv/$id?language=es-MX&append_to_response=credits,videos,images,external_ids&include_image_language=es,en,null")
            ?: first
        val enriched = parseEnrichment(detail, isMovie = false)
        cache[cacheKey] = enriched
        enriched
    }

    private fun parseEnrichment(obj: JSONObject, isMovie: Boolean): TmdbEnrichment {
        val id = obj.optInt("id", 0)
        val title = if (isMovie) obj.optString("title", "") else obj.optString("name", "")
        val overview = obj.optString("overview", "")
        val backdropPath = obj.optString("backdrop_path", "").takeIf { it.isNotBlank() && it != "null" }
        val posterPath = obj.optString("poster_path", "").takeIf { it.isNotBlank() && it != "null" }
        val vote = obj.optDouble("vote_average", 0.0)
        val rating = if (vote > 0.0) String.format(Locale.US, "%.1f", vote) else ""
        val date = if (isMovie) obj.optString("release_date", "") else obj.optString("first_air_date", "")
        val year = date.take(4)
        val runtimeMins = obj.optInt("runtime", 0)
        val runtime = if (runtimeMins > 0) "$runtimeMins min" else ""

        val genresArr = obj.optJSONArray("genres")
        val genres = buildList {
            if (genresArr != null) {
                for (i in 0 until genresArr.length()) {
                    val g = genresArr.optJSONObject(i)?.optString("name", "").orEmpty()
                    if (g.isNotBlank()) add(g)
                }
            }
        }.joinToString(", ")

        val credits = obj.optJSONObject("credits")
        val castArr = credits?.optJSONArray("cast")
        val cast = buildList {
            if (castArr != null) {
                for (i in 0 until minOf(6, castArr.length())) {
                    val c = castArr.optJSONObject(i)?.optString("name", "").orEmpty()
                    if (c.isNotBlank()) add(c)
                }
            }
        }.joinToString(", ")

        var director = ""
        val crewArr = credits?.optJSONArray("crew")
        if (crewArr != null) {
            for (i in 0 until crewArr.length()) {
                val member = crewArr.optJSONObject(i) ?: continue
                if (member.optString("job") == "Director") {
                    director = member.optString("name", "")
                    break
                }
            }
        }

        var trailerUrl = ""
        val videosArr = obj.optJSONObject("videos")?.optJSONArray("results")
        if (videosArr != null) {
            for (i in 0 until videosArr.length()) {
                val v = videosArr.optJSONObject(i) ?: continue
                if (v.optString("site").equals("YouTube", ignoreCase = true)) {
                    val type = v.optString("type")
                    val key = v.optString("key")
                    if (key.isNotBlank() && (type == "Trailer" || trailerUrl.isBlank())) {
                        trailerUrl = "https://www.youtube.com/watch?v=$key"
                        if (type == "Trailer") break
                    }
                }
            }
        }

        val logosArr = obj.optJSONObject("images")?.optJSONArray("logos")
        val logoPath = logosArr?.optJSONObject(0)?.optString("file_path", "")
            ?.takeIf { it.isNotBlank() && it != "null" && !it.endsWith(".svg", ignoreCase = true) }

        return TmdbEnrichment(
            tmdbId = id,
            title = title,
            overview = overview,
            backdropUrl = backdropPath?.let { "$IMG_BACKDROP$it" }.orEmpty(),
            posterUrl = posterPath?.let { "$IMG_POSTER$it" }.orEmpty(),
            logoUrl = logoPath?.let { "$IMG_POSTER$it" }.orEmpty(),
            rating = rating,
            year = year,
            genres = genres,
            cast = cast,
            director = director,
            trailerUrl = trailerUrl,
            runtime = runtime,
            imdbId = obj.optString("imdb_id", "").ifBlank {
                obj.optJSONObject("external_ids")?.optString("imdb_id", "").orEmpty()
            }.takeIf { it.startsWith("tt") }.orEmpty()
        )
    }

    data class TrendingMatch(
        val rank: Int,
        val rating: String,
        val ratingValue: Double,
        val posterUrl: String,
        val overview: String = "",
        val year: String = ""
    )

    data class TmdbActor(
        val id: Int,
        val name: String,
        val profileUrl: String
    )

    suspend fun fetchTrendingMovieMap(): Map<String, TrendingMatch> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext emptyMap()
        val paths = listOf(
            "/trending/movie/week?language=es-MX&page=1",
            "/trending/movie/week?language=es-MX&page=2",
            "/movie/now_playing?language=es-MX&page=1",
            "/movie/popular?language=es-MX&page=1",
            "/movie/popular?language=es-MX&page=2",
            "/movie/top_rated?language=es-MX&page=1"
        )
        buildTrendingMap(paths, isMovie = true)
    }

    suspend fun fetchTrendingSeriesMap(): Map<String, TrendingMatch> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext emptyMap()
        val paths = listOf(
            "/trending/tv/week?language=es-MX&page=1",
            "/tv/popular?language=es-MX&page=1",
            "/tv/popular?language=es-MX&page=2",
            "/tv/top_rated?language=es-MX&page=1"
        )
        buildTrendingMap(paths, isMovie = false)
    }

    private fun buildTrendingMap(paths: List<String>, isMovie: Boolean): Map<String, TrendingMatch> {
        val map = HashMap<String, TrendingMatch>()
        var rank = 0
        for (path in paths) {
            val json = fetchTmdbJson(path) ?: continue
            val arr = json.optJSONArray("results") ?: continue
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = if (isMovie) obj.optString("title", "") else obj.optString("name", "")
                val origTitle = if (isMovie) obj.optString("original_title", "") else obj.optString("original_name", "")
                val vote = obj.optDouble("vote_average", 0.0)
                val ratingStr = if (vote > 0.0) String.format(Locale.US, "%.1f", vote) else ""
                val poster = obj.optString("poster_path", "")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?.let { "$IMG_POSTER$it" }
                    .orEmpty()
                val overview = obj.optString("overview", "")
                val date = if (isMovie) obj.optString("release_date", "") else obj.optString("first_air_date", "")
                val entry = TrendingMatch(
                    rank = rank++,
                    rating = ratingStr,
                    ratingValue = vote,
                    posterUrl = poster,
                    overview = overview,
                    year = date.take(4)
                )
                val k1 = CategoryNormalizer.tmdbMatchKey(title)
                if (k1.isNotBlank() && !map.containsKey(k1)) map[k1] = entry
                val k2 = CategoryNormalizer.tmdbMatchKey(origTitle)
                if (k2.isNotBlank() && !map.containsKey(k2)) map[k2] = entry
            }
        }
        return map
    }

    suspend fun fetchPopularActors(): List<TmdbActor> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext emptyList()
        val json = fetchTmdbJson("/person/popular?language=es-MX&page=1") ?: return@withContext emptyList()
        val arr = json.optJSONArray("results") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until minOf(12, arr.length())) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optInt("id", 0)
                val name = obj.optString("name", "")
                val profile = obj.optString("profile_path", "")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?.let { "https://image.tmdb.org/t/p/w185$it" }
                    .orEmpty()
                if (id > 0 && name.isNotBlank() && profile.isNotBlank()) {
                    add(TmdbActor(id, name, profile))
                }
            }
        }
    }
}
