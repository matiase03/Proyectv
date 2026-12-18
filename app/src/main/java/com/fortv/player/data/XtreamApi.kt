package com.fortv.player.data

import android.util.JsonReader
import android.util.JsonToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.Inet4Address
import java.net.InetAddress
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStreamReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object XtreamApi {

    private val dohClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val smartDns = object : Dns {
        private val dohCache = java.util.concurrent.ConcurrentHashMap<String, List<InetAddress>>()

        override fun lookup(hostname: String): List<InetAddress> {
            val sys = runCatching { Dns.SYSTEM.lookup(hostname) }.getOrNull().orEmpty()
            if (sys.isNotEmpty()) {
                return sys.sortedBy { it !is Inet4Address }
            }
            dohCache[hostname]?.let { return it }
            val dohResolved = resolveViaCloudflare(hostname)
            if (dohResolved.isNotEmpty()) {
                dohCache[hostname] = dohResolved
                return dohResolved
            }
            return Dns.SYSTEM.lookup(hostname)
        }

        private fun resolveViaCloudflare(hostname: String): List<InetAddress> {
            return runCatching {
                val url = "https://1.1.1.1/dns-query?name=${URLEncoder.encode(hostname, "UTF-8")}&type=A"
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/dns-json")
                    .build()
                dohClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return emptyList()
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val ans = json.optJSONArray("Answer") ?: return emptyList()
                    buildList {
                        for (i in 0 until ans.length()) {
                            val o = ans.optJSONObject(i) ?: continue
                            if (o.optInt("type") == 1) {
                                val ip = o.optString("data")
                                if (ip.isNotBlank()) add(InetAddress.getByName(ip))
                            }
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .dns(smartDns)
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .connectTimeout(18, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private fun buildApiUrl(creds: XtreamCredentials, action: String? = null, extra: String = ""): String {
        val u = URLEncoder.encode(creds.username, "UTF-8")
        val p = URLEncoder.encode(creds.password, "UTF-8")
        val base = "${creds.cleanServer}/player_api.php?username=$u&password=$p"
        return if (action != null) "$base&action=$action$extra" else base
    }

    private fun fetchStringSync(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "IPTVSmartersPlayer")
            .build()
        httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw Exception("HTTP ${res.code}")
            return res.body?.string() ?: throw Exception("Respuesta vacía del servidor")
        }
    }

    private inline fun <T> streamJsonArray(url: String, crossinline block: (JsonReader) -> T): T {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "IPTVSmartersPlayer")
            .build()
        httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw Exception("HTTP ${res.code}")
            val body = res.body ?: throw Exception("Respuesta vacía del servidor")
            JsonReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
                reader.isLenient = true
                return block(reader)
            }
        }
    }

    private fun JsonReader.nextStringSafe(): String = when (peek()) {
        JsonToken.STRING, JsonToken.NUMBER -> nextString()
        JsonToken.BOOLEAN -> nextBoolean().toString()
        else -> {
            skipValue()
            ""
        }
    }

    private fun JsonReader.nextIntSafe(): Int = when (peek()) {
        JsonToken.NUMBER -> nextInt()
        JsonToken.STRING -> nextString().toIntOrNull() ?: 0
        else -> {
            skipValue()
            0
        }
    }

    suspend fun authenticate(creds: XtreamCredentials): UserInfo = withContext(Dispatchers.IO) {
        val raw = fetchStringSync(buildApiUrl(creds))
        val obj = JSONObject(raw)
        val userInfo = obj.optJSONObject("user_info")
            ?: throw Exception("Credenciales inválidas o respuesta inesperada")
        val auth = userInfo.optInt("auth", 0)
        if (auth != 1) throw Exception("Usuario o contraseña incorrectos")
        UserInfo(
            username = userInfo.optString("username", creds.username),
            status = userInfo.optString("status", "Active"),
            expDate = userInfo.optString("exp_date", ""),
            maxConnections = userInfo.optString("max_connections", "1"),
            activeCons = userInfo.optString("active_cons", "0")
        )
    }

    suspend fun getLiveCategories(creds: XtreamCredentials): List<CategoryItem> = withContext(Dispatchers.IO) {
        parseCategories(fetchStringSync(buildApiUrl(creds, "get_live_categories")), creds.id)
    }

    suspend fun getVodCategories(creds: XtreamCredentials): List<CategoryItem> = withContext(Dispatchers.IO) {
        parseCategories(fetchStringSync(buildApiUrl(creds, "get_vod_categories")), creds.id)
    }

    suspend fun getSeriesCategories(creds: XtreamCredentials): List<CategoryItem> = withContext(Dispatchers.IO) {
        parseCategories(fetchStringSync(buildApiUrl(creds, "get_series_categories")), creds.id)
    }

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

    suspend fun getLiveStreams(creds: XtreamCredentials): List<LiveChannel> = withContext(Dispatchers.IO) {
        streamJsonArray(buildApiUrl(creds, "get_live_streams")) { reader ->
            val list = ArrayList<LiveChannel>(1024)
            if (reader.peek() != JsonToken.BEGIN_ARRAY) return@streamJsonArray list
            reader.beginArray()
            while (reader.hasNext()) {
                if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                    reader.skipValue()
                    continue
                }
                var streamId = 0
                var name = "Canal"
                var iconUrl = ""
                var categoryId = ""
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "stream_id" -> streamId = reader.nextIntSafe()
                        "name" -> name = reader.nextStringSafe().ifBlank { "Canal" }
                        "stream_icon" -> iconUrl = reader.nextStringSafe()
                        "category_id" -> categoryId = reader.nextStringSafe()
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                val norm = SearchUtils.normalize(name)
                list.add(
                    LiveChannel(
                        streamId = streamId,
                        name = name,
                        iconUrl = iconUrl,
                        categoryId = categoryId,
                        creds = creds,
                        searchNorm = norm,
                        searchCompact = norm.replace(" ", "")
                    )
                )
            }
            reader.endArray()
            list
        }
    }

    suspend fun getVodStreams(creds: XtreamCredentials): List<VodMovie> = withContext(Dispatchers.IO) {
        streamJsonArray(buildApiUrl(creds, "get_vod_streams")) { reader ->
            val list = ArrayList<VodMovie>(2048)
            if (reader.peek() != JsonToken.BEGIN_ARRAY) return@streamJsonArray list
            reader.beginArray()
            while (reader.hasNext()) {
                if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                    reader.skipValue()
                    continue
                }
                var streamId = 0
                var name = "Película"
                var iconUrl = ""
                var categoryId = ""
                var rating = ""
                var rating5 = ""
                var added = 0L
                var extension = "mp4"
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "stream_id" -> streamId = reader.nextIntSafe()
                        "name" -> name = reader.nextStringSafe().ifBlank { "Película" }
                        "stream_icon" -> iconUrl = reader.nextStringSafe()
                        "category_id" -> categoryId = reader.nextStringSafe()
                        "rating" -> rating = reader.nextStringSafe()
                        "rating_5based" -> rating5 = reader.nextStringSafe()
                        "added" -> added = reader.nextStringSafe().toLongOrNull() ?: 0L
                        "container_extension" -> extension = reader.nextStringSafe().ifBlank { "mp4" }
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                val norm = SearchUtils.normalize(name)
                val rVal = rating.toDoubleOrNull() ?: rating5.toDoubleOrNull()?.times(2.0) ?: 0.0
                list.add(
                    VodMovie(
                        streamId = streamId,
                        name = name,
                        iconUrl = iconUrl,
                        categoryId = categoryId,
                        rating = rating,
                        extension = extension,
                        creds = creds,
                        added = added,
                        ratingValue = rVal,
                        searchNorm = norm,
                        searchCompact = norm.replace(" ", "")
                    )
                )
            }
            reader.endArray()
            list
        }
    }

    suspend fun getVodInfo(creds: XtreamCredentials, vodId: Int): VodDetails = withContext(Dispatchers.IO) {
        val raw = fetchStringSync(buildApiUrl(creds, "get_vod_info", "&vod_id=$vodId"))
        val obj = JSONObject(raw)
        val info = obj.optJSONObject("info") ?: return@withContext VodDetails()
        val backdrops = info.optJSONArray("backdrop_path")
        val backdrop = if (backdrops != null && backdrops.length() > 0) backdrops.optString(0, "") else ""
        VodDetails(
            plot = info.optString("plot", info.optString("description", "")),
            genre = info.optString("genre", ""),
            releaseDate = info.optString("releasedate", ""),
            duration = info.optString("duration", ""),
            director = info.optString("director", ""),
            cast = info.optString("cast", info.optString("actors", "")),
            backdropUrl = backdrop.ifBlank { info.optString("movie_image", "") }
        )
    }

    suspend fun getSeries(creds: XtreamCredentials): List<SeriesItem> = withContext(Dispatchers.IO) {
        streamJsonArray(buildApiUrl(creds, "get_series")) { reader ->
            val list = ArrayList<SeriesItem>(1024)
            if (reader.peek() != JsonToken.BEGIN_ARRAY) return@streamJsonArray list
            reader.beginArray()
            while (reader.hasNext()) {
                if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                    reader.skipValue()
                    continue
                }
                var seriesId = 0
                var name = "Serie"
                var coverUrl = ""
                var categoryId = ""
                var rating = ""
                var plot = ""
                var rating5 = ""
                var lastMod = 0L
                var genre = ""
                var releaseDate = ""
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "series_id" -> seriesId = reader.nextIntSafe()
                        "name" -> name = reader.nextStringSafe().ifBlank { "Serie" }
                        "cover" -> coverUrl = reader.nextStringSafe()
                        "category_id" -> categoryId = reader.nextStringSafe()
                        "rating" -> rating = reader.nextStringSafe()
                        "rating_5based" -> rating5 = reader.nextStringSafe()
                        "last_modified" -> lastMod = reader.nextStringSafe().toLongOrNull() ?: 0L
                        "plot" -> plot = reader.nextStringSafe()
                        "genre" -> genre = reader.nextStringSafe()
                        "releaseDate" -> releaseDate = reader.nextStringSafe()
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                val norm = SearchUtils.normalize(name)
                val rVal = rating.toDoubleOrNull() ?: rating5.toDoubleOrNull()?.times(2.0) ?: 0.0
                list.add(
                    SeriesItem(
                        seriesId = seriesId,
                        name = name,
                        coverUrl = coverUrl,
                        categoryId = categoryId,
                        rating = rating,
                        plot = plot,
                        genre = genre,
                        releaseDate = releaseDate,
                        creds = creds,
                        lastModified = lastMod,
                        ratingValue = rVal,
                        searchNorm = norm,
                        searchCompact = norm.replace(" ", "")
                    )
                )
            }
            reader.endArray()
            list
        }
    }

    suspend fun getSeriesInfo(creds: XtreamCredentials, seriesId: Int): SeriesDetails = withContext(Dispatchers.IO) {
        val raw = fetchStringSync(buildApiUrl(creds, "get_series_info", "&series_id=$seriesId"))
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
        SeriesDetails(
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
