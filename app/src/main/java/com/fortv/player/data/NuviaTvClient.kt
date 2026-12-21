package com.fortv.player.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class NuviaChannel(
    val id: String,
    val name: String,
    val logoUrl: String,
    val genres: List<String>,
    val description: String
)

data class NuviaProgram(
    val channelId: String,
    val channelName: String,
    val title: String,
    val timeLabel: String,
    val description: String
)

object NuviaTvClient {
    const val BASE_URL = "https://nuvia.jns.lol/stremio"

    val curatedGenres = listOf(
        "Todos",
        "Destacados",
        "Nacionales",
        "Deportes",
        "Noticias",
        "Cine 24/7",
        "24/7",
        "Películas",
        "Series",
        "Infantil",
        "Animación",
        "Anime & Gaming",
        "Documentales",
        "Entretenimiento",
        "Novelas",
        "Música",
        "Retro",
        "España",
        "Zona Paranormal"
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private fun encPath(v: String): String =
        URLEncoder.encode(v, "UTF-8").replace("+", "%20")

    private fun parseMetas(body: String): List<NuviaChannel> {
        val arr = JSONObject(body).optJSONArray("metas") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val name = obj.optString("name", "").trim()
                if (id.isBlank() || name.isBlank()) continue
                val logo = obj.optString("logo", "")
                    .ifBlank { obj.optString("poster", "") }
                    .ifBlank { obj.optString("background", "") }
                    .trim()
                val genresArr = obj.optJSONArray("genres") ?: obj.optJSONArray("genre")
                val genres = buildList {
                    if (genresArr != null) {
                        for (g in 0 until genresArr.length()) {
                            val s = genresArr.optString(g, "").trim()
                            if (s.isNotBlank()) add(s)
                        }
                    }
                }
                add(
                    NuviaChannel(
                        id = id,
                        name = name,
                        logoUrl = logo,
                        genres = genres,
                        description = obj.optString("description", "").trim()
                    )
                )
            }
        }
    }

    suspend fun fetchChannels(genre: String = "Todos"): Result<List<NuviaChannel>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = when {
                    genre.equals("Destacados", ignoreCase = true) ->
                        "$BASE_URL/catalog/tv/destacados.json"
                    genre.isBlank() || genre.equals("Todos", ignoreCase = true) ->
                        "$BASE_URL/catalog/tv/canales.json"
                    else ->
                        "$BASE_URL/catalog/tv/canales/genre=${encPath(genre)}.json"
                }
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Error HTTP ${resp.code} cargando Nuvia")
                    parseMetas(resp.body?.string().orEmpty())
                }
            }
        }

    suspend fun fetchGuide(dateIso: String = ""): Result<List<NuviaProgram>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val date = dateIso.ifBlank {
                    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                }
                val urls = listOf(
                    "$BASE_URL/catalog/tv/guia/date=${encPath(date)}.json",
                    "$BASE_URL/catalog/tv/guia.json"
                )
                var body = ""
                var lastErr: Exception? = null
                for (u in urls) {
                    try {
                        val req = Request.Builder().url(u).get().build()
                        client.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) {
                                val txt = resp.body?.string().orEmpty()
                                if (txt.isNotBlank()) body = txt
                            }
                        }
                        if (body.isNotBlank()) break
                    } catch (e: Exception) {
                        lastErr = e
                    }
                }
                if (body.isBlank()) throw (lastErr ?: IllegalStateException("Sin guía disponible"))
                val arr = JSONObject(body).optJSONArray("metas") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id", "").trim()
                        val channelName = obj.optString("name", "").trim()
                        val desc = obj.optString("description", "").trim()
                        val releaseInfo = obj.optString("releaseInfo", "").trim()
                        val videos = obj.optJSONArray("videos")
                        if (videos != null && videos.length() > 0) {
                            val maxItems = minOf(videos.length(), 4)
                            for (v in 0 until maxItems) {
                                val vo = videos.optJSONObject(v) ?: continue
                                val title = vo.optString("title", vo.optString("name", channelName)).trim()
                                val time = vo.optString("released", vo.optString("overview", releaseInfo)).trim()
                                add(
                                    NuviaProgram(
                                        channelId = id,
                                        channelName = channelName.ifBlank { "Canal" },
                                        title = title.ifBlank { "En emisión" },
                                        timeLabel = time.take(28),
                                        description = vo.optString("overview", desc).trim()
                                    )
                                )
                            }
                        } else if (channelName.isNotBlank()) {
                            add(
                                NuviaProgram(
                                    channelId = id,
                                    channelName = channelName,
                                    title = desc.lineSequence().firstOrNull()?.take(90).orEmpty().ifBlank { "En vivo" },
                                    timeLabel = releaseInfo.take(28),
                                    description = desc
                                )
                            )
                        }
                    }
                }
            }
        }

    suspend fun fetchStreams(channelId: String): Result<List<Pair<String, String>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "$BASE_URL/stream/tv/${encPath(channelId)}.json"
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Error HTTP ${resp.code} al abrir canal")
                    val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("streams")
                        ?: return@runCatching emptyList()
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val streamUrl = obj.optString("url", "").trim()
                            if (!streamUrl.startsWith("http://", true) && !streamUrl.startsWith("https://", true)) continue
                            val title = obj.optString("title", obj.optString("name", "Nuvia Stream ${i + 1}"))
                                .replace("\n", " · ").trim().take(80)
                            add((title.ifBlank { "Nuvia Stream ${i + 1}" }) to streamUrl)
                        }
                    }
                }
            }
        }
}
