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

    suspend fun enrichMovieById(tmdbId: Int): TmdbEnrichment? = withContext(Dispatchers.IO) {
        if (!isEnabled || tmdbId <= 0) return@withContext null
        val cacheKey = "movie_id:$tmdbId"
        cache[cacheKey]?.let { return@withContext it.takeIf { e -> e.tmdbId > 0 } }
        val detail = fetchTmdbJson("/movie/$tmdbId?language=es-MX&append_to_response=credits,videos,images,external_ids&include_image_language=es,en,null")
            ?: return@withContext null
        val enriched = parseEnrichment(detail, isMovie = true)
        cache[cacheKey] = enriched
        enriched
    }

    suspend fun enrichSeriesById(tmdbId: Int): TmdbEnrichment? = withContext(Dispatchers.IO) {
        if (!isEnabled || tmdbId <= 0) return@withContext null
        val cacheKey = "tv_id:$tmdbId"
        cache[cacheKey]?.let { return@withContext it.takeIf { e -> e.tmdbId > 0 } }
        val detail = fetchTmdbJson("/tv/$tmdbId?language=es-MX&append_to_response=credits,videos,images,external_ids&include_image_language=es,en,null")
            ?: return@withContext null
        val enriched = parseEnrichment(detail, isMovie = false)
        cache[cacheKey] = enriched
        enriched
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

    val addonsCreds = XtreamCredentials("addons://local", "addons", "local")

    private val movieCatalogDefs = listOf(
        Triple("tmdb_trend", "Tendencias", "/trending/movie/week?language=es-MX"),
        Triple("tmdb_pop", "Populares", "/movie/popular?language=es-MX"),
        Triple("tmdb_now", "En cines y estrenos", "/movie/now_playing?language=es-MX"),
        Triple("tmdb_action", "Acción", "/discover/movie?language=es-MX&with_genres=28&sort_by=popularity.desc"),
        Triple("tmdb_comedy", "Comedia", "/discover/movie?language=es-MX&with_genres=35&sort_by=popularity.desc"),
        Triple("tmdb_horror", "Terror", "/discover/movie?language=es-MX&with_genres=27&sort_by=popularity.desc"),
        Triple("tmdb_xmas", "Año Nuevo 2027", "/discover/movie?language=es-MX&with_keywords=207317&sort_by=popularity.desc"),
        Triple("tmdb_anim", "Animación", "/discover/movie?language=es-MX&with_genres=16&sort_by=popularity.desc")
    )

    private val seriesCatalogDefs = listOf(
        Triple("tmdb_tv_trend", "Tendencias Series", "/trending/tv/week?language=es-MX"),
        Triple("tmdb_tv_pop", "Series Populares", "/tv/popular?language=es-MX"),
        Triple("tmdb_tv_top", "Mejor puntuadas", "/tv/top_rated?language=es-MX"),
        Triple("tmdb_anime_pop", "Anime Popular", "/discover/tv?language=es-MX&with_genres=16&with_origin_country=JP&sort_by=popularity.desc"),
        Triple("tmdb_anime_air", "Anime en emisión", "/discover/tv?language=es-MX&with_genres=16&with_origin_country=JP&sort_by=first_air_date.desc"),
        Triple("tmdb_anime_top", "Anime Mejor puntuados", "/discover/tv?language=es-MX&with_genres=16&with_origin_country=JP&sort_by=vote_average.desc&vote_count.gte=150")
    )

    suspend fun fetchMovieCategoryPage(catId: String, page: Int): List<VodMovie> = withContext(Dispatchers.IO) {
        if (!isEnabled || page < 1) return@withContext emptyList()
        val defIdx = movieCatalogDefs.indexOfFirst { it.first == catId }
        if (defIdx < 0) return@withContext emptyList()
        val basePath = movieCatalogDefs[defIdx].third
        val json = fetchTmdbJson("$basePath&page=$page") ?: return@withContext emptyList()
        val arr = json.optJSONArray("results") ?: return@withContext emptyList()
        val catKey = "${addonsCreds.id}_$catId"
        val out = ArrayList<VodMovie>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optInt("id", 0)
            if (id <= 0) continue
            val title = o.optString("title", "").ifBlank { o.optString("original_title", "") }
            if (title.isBlank()) continue
            val poster = o.optString("poster_path", "")
                .takeIf { it.isNotBlank() && it != "null" }
                ?.let { "$IMG_POSTER$it" }
                .orEmpty()
            val vote = o.optDouble("vote_average", 0.0)
            val ratingStr = if (vote > 0.0) String.format(Locale.US, "%.1f", vote) else ""
            val norm = SearchUtils.normalize(title)
            out.add(
                VodMovie(
                    streamId = id,
                    name = title,
                    iconUrl = poster,
                    categoryId = catId,
                    rating = ratingStr,
                    extension = "mp4",
                    creds = addonsCreds,
                    added = 10000L - (defIdx * 500 + (page - 1) * 25 + i),
                    ratingValue = vote,
                    searchNorm = norm,
                    searchCompact = norm.replace(" ", ""),
                    mergedCategoryKey = catKey,
                    allCategoryKeys = setOf(catKey),
                    tmdbRank = if (defIdx == 0 && page == 1) i else Int.MAX_VALUE,
                    tmdbRating = ratingStr,
                    tmdbRatingValue = vote
                )
            )
        }
        out
    }

    suspend fun fetchSeriesCategoryPage(catId: String, page: Int): List<SeriesItem> = withContext(Dispatchers.IO) {
        if (!isEnabled || page < 1) return@withContext emptyList()
        val defIdx = seriesCatalogDefs.indexOfFirst { it.first == catId }
        if (defIdx < 0) return@withContext emptyList()
        val basePath = seriesCatalogDefs[defIdx].third
        val json = fetchTmdbJson("$basePath&page=$page") ?: return@withContext emptyList()
        val arr = json.optJSONArray("results") ?: return@withContext emptyList()
        val catKey = "${addonsCreds.id}_$catId"
        val out = ArrayList<SeriesItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optInt("id", 0)
            if (id <= 0) continue
            val name = o.optString("name", "").ifBlank { o.optString("original_name", "") }
            if (name.isBlank()) continue
            val poster = o.optString("poster_path", "")
                .takeIf { it.isNotBlank() && it != "null" }
                ?.let { "$IMG_POSTER$it" }
                .orEmpty()
            val vote = o.optDouble("vote_average", 0.0)
            val ratingStr = if (vote > 0.0) String.format(Locale.US, "%.1f", vote) else ""
            val date = o.optString("first_air_date", "")
            val norm = SearchUtils.normalize(name)
            out.add(
                SeriesItem(
                    seriesId = id,
                    name = name,
                    coverUrl = poster,
                    categoryId = catId,
                    rating = ratingStr,
                    plot = o.optString("overview", ""),
                    releaseDate = date,
                    creds = addonsCreds,
                    lastModified = 10000L - (defIdx * 500 + (page - 1) * 25 + i),
                    ratingValue = vote,
                    searchNorm = norm,
                    searchCompact = norm.replace(" ", ""),
                    mergedCategoryKey = catKey,
                    allCategoryKeys = setOf(catKey),
                    tmdbRank = if (defIdx == 0 && page == 1) i else Int.MAX_VALUE,
                    tmdbRating = ratingStr,
                    tmdbRatingValue = vote
                )
            )
        }
        out
    }

    suspend fun fetchTmdbCatalogMovies(): Pair<List<CategoryItem>, List<VodMovie>> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext emptyList<CategoryItem>() to emptyList()
        val cats = movieCatalogDefs.map { CategoryItem(it.first, it.second, addonsCreds.id) }
        val byId = LinkedHashMap<Int, VodMovie>()
        for ((catId, _, _) in movieCatalogDefs) {
            val page1 = fetchMovieCategoryPage(catId, 1)
            for (m in page1) {
                val existing = byId[m.streamId]
                if (existing != null) {
                    byId[m.streamId] = existing.copy(allCategoryKeys = existing.allCategoryKeys + m.allCategoryKeys)
                } else {
                    byId[m.streamId] = m
                }
            }
        }
        cats to byId.values.toList()
    }

    suspend fun fetchTmdbCatalogSeries(): Pair<List<CategoryItem>, List<SeriesItem>> = withContext(Dispatchers.IO) {
        if (!isEnabled) return@withContext emptyList<CategoryItem>() to emptyList()
        val cats = seriesCatalogDefs.map { CategoryItem(it.first, it.second, addonsCreds.id) }
        val byId = LinkedHashMap<Int, SeriesItem>()
        for ((catId, _, _) in seriesCatalogDefs) {
            val page1 = fetchSeriesCategoryPage(catId, 1)
            for (s in page1) {
                val existing = byId[s.seriesId]
                if (existing != null) {
                    byId[s.seriesId] = existing.copy(allCategoryKeys = existing.allCategoryKeys + s.allCategoryKeys)
                } else {
                    byId[s.seriesId] = s
                }
            }
        }
        cats to byId.values.toList()
    }

    suspend fun fetchTmdbSeriesDetails(tmdbId: Int): SeriesDetails = withContext(Dispatchers.IO) {
        if (!isEnabled || tmdbId <= 0) return@withContext SeriesDetails()
        val detail = fetchTmdbJson("/tv/$tmdbId?language=es-MX&append_to_response=credits,videos,images,external_ids&include_image_language=es,en,null")
            ?: return@withContext SeriesDetails()
        val enriched = parseEnrichment(detail, isMovie = false)
        val seasonsArr = detail.optJSONArray("seasons")
        val epMap = LinkedHashMap<Int, List<EpisodeItem>>()
        if (seasonsArr != null) {
            for (s in 0 until seasonsArr.length()) {
                val so = seasonsArr.optJSONObject(s) ?: continue
                val sNum = so.optInt("season_number", 0)
                if (sNum <= 0 || sNum > 10) continue
                val sJson = fetchTmdbJson("/tv/$tmdbId/season/$sNum?language=es-MX") ?: continue
                val epsArr = sJson.optJSONArray("episodes") ?: continue
                val epList = buildList {
                    for (e in 0 until epsArr.length()) {
                        val eo = epsArr.optJSONObject(e) ?: continue
                        val eNum = eo.optInt("episode_number", e + 1)
                        val still = eo.optString("still_path", "")
                            .takeIf { it.isNotBlank() && it != "null" }
                            ?.let { "https://image.tmdb.org/t/p/w300$it" }
                            .orEmpty()
                        add(
                            EpisodeItem(
                                id = "${tmdbId}_${sNum}_$eNum",
                                title = eo.optString("name", "Episodio $eNum"),
                                season = sNum,
                                episodeNum = eNum,
                                extension = "mp4",
                                duration = eo.optInt("runtime", 0).takeIf { it > 0 }?.let { "$it min" }.orEmpty(),
                                plot = eo.optString("overview", ""),
                                imageUrl = still
                            )
                        )
                    }
                }
                if (epList.isNotEmpty()) epMap[sNum] = epList
            }
        }
        SeriesDetails(
            backdropUrl = enriched.backdropUrl,
            plot = enriched.overview,
            genre = enriched.genres,
            cast = enriched.cast,
            logoUrl = enriched.logoUrl,
            trailerUrl = enriched.trailerUrl,
            tmdbRating = enriched.rating,
            imdbId = enriched.imdbId,
            episodesBySeason = epMap
        )
    }

    suspend fun searchMulti(query: String): Pair<List<VodMovie>, List<SeriesItem>> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (!isEnabled || clean.length < 2) return@withContext emptyList<VodMovie>() to emptyList()
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val json = fetchTmdbJson("/search/multi?language=es-MX&include_adult=false&page=1&query=$encoded")
            ?: return@withContext emptyList<VodMovie>() to emptyList()
        val arr = json.optJSONArray("results") ?: return@withContext emptyList<VodMovie>() to emptyList()
        val movies = mutableListOf<VodMovie>()
        val series = mutableListOf<SeriesItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val mediaType = o.optString("media_type", "")
            val id = o.optInt("id", 0)
            if (id <= 0) continue
            val poster = o.optString("poster_path", "")
                .takeIf { it.isNotBlank() && it != "null" }
                ?.let { "$IMG_POSTER$it" }
                .orEmpty()
            val vote = o.optDouble("vote_average", 0.0)
            val ratingStr = if (vote > 0.0) String.format(Locale.US, "%.1f", vote) else ""
            if (mediaType == "movie") {
                val title = o.optString("title", "").ifBlank { o.optString("original_title", "") }
                if (title.isBlank()) continue
                val norm = SearchUtils.normalize(title)
                movies.add(
                    VodMovie(
                        streamId = id,
                        name = title,
                        iconUrl = poster,
                        categoryId = "tmdb_search",
                        rating = ratingStr,
                        extension = "mp4",
                        creds = addonsCreds,
                        added = 10000L - i,
                        ratingValue = vote,
                        searchNorm = norm,
                        searchCompact = norm.replace(" ", ""),
                        mergedCategoryKey = "${addonsCreds.id}_tmdb_search",
                        allCategoryKeys = setOf("${addonsCreds.id}_tmdb_search"),
                        tmdbRank = i,
                        tmdbRating = ratingStr,
                        tmdbRatingValue = vote
                    )
                )
            } else if (mediaType == "tv") {
                val name = o.optString("name", "").ifBlank { o.optString("original_name", "") }
                if (name.isBlank()) continue
                val norm = SearchUtils.normalize(name)
                series.add(
                    SeriesItem(
                        seriesId = id,
                        name = name,
                        coverUrl = poster,
                        categoryId = "tmdb_tv_search",
                        rating = ratingStr,
                        plot = o.optString("overview", ""),
                        releaseDate = o.optString("first_air_date", ""),
                        creds = addonsCreds,
                        lastModified = 10000L - i,
                        ratingValue = vote,
                        searchNorm = norm,
                        searchCompact = norm.replace(" ", ""),
                        mergedCategoryKey = "${addonsCreds.id}_tmdb_tv_search",
                        allCategoryKeys = setOf("${addonsCreds.id}_tmdb_tv_search"),
                        tmdbRank = i,
                        tmdbRating = ratingStr,
                        tmdbRatingValue = vote
                    )
                )
            }
        }
        movies to series
    }
}
