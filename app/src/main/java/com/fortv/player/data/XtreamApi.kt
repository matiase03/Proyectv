package com.fortv.player.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object XtreamApi {

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private fun buildApiUrl(creds: XtreamCredentials, action: String? = null, extra: String = ""): String {
        val u = URLEncoder.encode(creds.username, "UTF-8")
        val p = URLEncoder.encode(creds.password, "UTF-8")
        val base = "${creds.cleanServer}/player_api.php?username=$u&password=$p"
        return if (action != null) "$base&action=$action$extra" else base
    }

    private suspend fun fetchString(url: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "ForTVPlayer/1.0")
            .build()
        httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw Exception("HTTP ${res.code}")
            res.body?.string() ?: throw Exception("Respuesta vacía del servidor")
        }
    }

    suspend fun authenticate(creds: XtreamCredentials): UserInfo {
        val raw = fetchString(buildApiUrl(creds))
        val obj = JSONObject(raw)
        val userInfo = obj.optJSONObject("user_info")
            ?: throw Exception("Credenciales inválidas o respuesta inesperada")
        val auth = userInfo.optInt("auth", 0)
        if (auth != 1) throw Exception("Usuario o contraseña incorrectos")
        return UserInfo(
            username = userInfo.optString("username", creds.username),
            status = userInfo.optString("status", "Active"),
            expDate = userInfo.optString("exp_date", ""),
            maxConnections = userInfo.optString("max_connections", "1"),
            activeCons = userInfo.optString("active_cons", "0")
        )
    }

    suspend fun getLiveCategories(creds: XtreamCredentials): List<CategoryItem> =
        parseCategories(fetchString(buildApiUrl(creds, "get_live_categories")), creds.id)

    suspend fun getVodCategories(creds: XtreamCredentials): List<CategoryItem> =
        parseCategories(fetchString(buildApiUrl(creds, "get_vod_categories")), creds.id)

    suspend fun getSeriesCategories(creds: XtreamCredentials): List<CategoryItem> =
        parseCategories(fetchString(buildApiUrl(creds, "get_series_categories")), creds.id)

    private fun parseCategories(raw: String, serverId: String): List<CategoryItem> {
        val arr = JSONArray(raw)
        val list = ArrayList<CategoryItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                CategoryItem(
                    id = o.optString("category_id", ""),
                    name = o.optString("category_name", "Sin categoría"),
                    serverId = serverId
                )
            )
        }
        return list
    }

    suspend fun getLiveStreams(creds: XtreamCredentials): List<LiveChannel> {
        val raw = fetchString(buildApiUrl(creds, "get_live_streams"))
        val arr = JSONArray(raw)
        val list = ArrayList<LiveChannel>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                LiveChannel(
                    streamId = o.optInt("stream_id", 0),
                    name = o.optString("name", "Canal"),
                    iconUrl = o.optString("stream_icon", ""),
                    categoryId = o.optString("category_id", ""),
                    creds = creds
                )
            )
        }
        return list
    }

    suspend fun getVodStreams(creds: XtreamCredentials): List<VodMovie> {
        val raw = fetchString(buildApiUrl(creds, "get_vod_streams"))
        val arr = JSONArray(raw)
        val list = ArrayList<VodMovie>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val ext = o.optString("container_extension", "mp4").ifBlank { "mp4" }
            val tmdb = o.optString("tmdb_id", "").ifBlank { o.optString("tmdb", "") }
            list.add(
                VodMovie(
                    streamId = o.optInt("stream_id", 0),
                    name = o.optString("name", "Película"),
                    iconUrl = o.optString("stream_icon", ""),
                    categoryId = o.optString("category_id", ""),
                    rating = o.optString("rating", ""),
                    extension = ext,
                    tmdbId = if (tmdb == "null") "" else tmdb,
                    creds = creds
                )
            )
        }
        return list
    }

    suspend fun getVodInfo(creds: XtreamCredentials, vodId: Int): VodDetails {
        val raw = fetchString(buildApiUrl(creds, "get_vod_info", "&vod_id=$vodId"))
        val obj = JSONObject(raw)
        val info = obj.optJSONObject("info") ?: return VodDetails()
        val backdrops = info.optJSONArray("backdrop_path")
        val backdrop = if (backdrops != null && backdrops.length() > 0) backdrops.optString(0, "") else ""
        return VodDetails(
            plot = info.optString("plot", info.optString("description", "")),
            genre = info.optString("genre", ""),
            releaseDate = info.optString("releasedate", ""),
            duration = info.optString("duration", ""),
            director = info.optString("director", ""),
            cast = info.optString("cast", info.optString("actors", "")),
            backdropUrl = backdrop.ifBlank { info.optString("movie_image", "") }
        )
    }

    suspend fun getSeries(creds: XtreamCredentials): List<SeriesItem> {
        val raw = fetchString(buildApiUrl(creds, "get_series"))
        val arr = JSONArray(raw)
        val list = ArrayList<SeriesItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                SeriesItem(
                    seriesId = o.optInt("series_id", 0),
                    name = o.optString("name", "Serie"),
                    coverUrl = o.optString("cover", ""),
                    categoryId = o.optString("category_id", ""),
                    rating = o.optString("rating", ""),
                    plot = o.optString("plot", ""),
                    genre = o.optString("genre", ""),
                    releaseDate = o.optString("releaseDate", ""),
                    creds = creds
                )
            )
        }
        return list
    }

    suspend fun getSeriesInfo(creds: XtreamCredentials, seriesId: Int): SeriesDetails {
        val raw = fetchString(buildApiUrl(creds, "get_series_info", "&series_id=$seriesId"))
        val obj = JSONObject(raw)
        val info = obj.optJSONObject("info")
        val backdrops = info?.optJSONArray("backdrop_path")
        val backdrop = if (backdrops != null && backdrops.length() > 0) backdrops.optString(0, "") else ""

        val episodesObj = obj.optJSONObject("episodes")
        val result = sortedMapOf<Int, List<EpisodeItem>>()
        if (episodesObj != null) {
            val keys = episodesObj.keys()
            while (keys.hasNext()) {
                val seasonKey = keys.next()
                val seasonNum = seasonKey.toIntOrNull() ?: 1
                val arr = episodesObj.optJSONArray(seasonKey) ?: continue
                val epList = ArrayList<EpisodeItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val ep = arr.getJSONObject(i)
                    val epInfo = ep.optJSONObject("info")
                    val ext = ep.optString("container_extension", "mp4").ifBlank { "mp4" }
                    epList.add(
                        EpisodeItem(
                            id = ep.optString("id", ""),
                            episodeNum = ep.optInt("episode_num", i + 1),
                            title = ep.optString("title", "Episodio ${i + 1}"),
                            season = seasonNum,
                            extension = ext,
                            duration = epInfo?.optString("duration", "") ?: "",
                            imageUrl = epInfo?.optString("movie_image", "") ?: "",
                            plot = epInfo?.optString("plot", "") ?: ""
                        )
                    )
                }
                result[seasonNum] = epList.sortedBy { it.episodeNum }
            }
        }
        return SeriesDetails(
            backdropUrl = backdrop.ifBlank { info?.optString("cover", "") ?: "" },
            plot = info?.optString("plot", "") ?: "",
            genre = info?.optString("genre", "") ?: "",
            cast = info?.optString("cast", "") ?: "",
            episodesBySeason = result
        )
    }

    fun liveHlsUrl(creds: XtreamCredentials, streamId: Int): String =
        "${creds.cleanServer}/live/${creds.username}/${creds.password}/$streamId.m3u8"

    fun liveTsUrl(creds: XtreamCredentials, streamId: Int): String =
        "${creds.cleanServer}/live/${creds.username}/${creds.password}/$streamId.ts"

    fun movieUrl(creds: XtreamCredentials, streamId: Int, ext: String): String =
        "${creds.cleanServer}/movie/${creds.username}/${creds.password}/$streamId.$ext"

    fun seriesUrl(creds: XtreamCredentials, episodeId: String, ext: String): String =
        "${creds.cleanServer}/series/${creds.username}/${creds.password}/$episodeId.$ext"
}
