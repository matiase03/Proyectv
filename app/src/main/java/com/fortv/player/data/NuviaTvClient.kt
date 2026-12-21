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
                    "$BASE_URL/catalog/tv/guia.json",
                    "$BASE_URL/catalog/tv/guia/date=${encPath(date)}.json"
                )
                var body = ""
                var lastStatus = ""
                var lastErr: Exception? = null
                for (u in urls) {
                    try {
                        val req = Request.Builder().url(u).get().build()
                        client.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) {
                                val txt = resp.body?.string().orEmpty()
                                if (txt.isNotBlank()) body = txt
                                else lastStatus = "HTTP ${resp.code} vacío"
                            } else {
                                lastStatus = "HTTP ${resp.code}"
                            }
                        }
                        if (body.isNotBlank()) break
                    } catch (e: Exception) {
                        lastErr = e
                        lastStatus = e.message.orEmpty()
                    }
                }
                if (body.isBlank()) {
                    throw (lastErr ?: IllegalStateException("Guía vacía ($lastStatus)"))
                }
                val root = JSONObject(body)
                val arr = listOf("metas", "programs", "items", "channels", "data", "guide", "epg")
                    .firstNotNullOfOrNull { root.optJSONArray(it) }
                if (arr == null || arr.length() == 0) {
                    val keys = root.keys().asSequence().toList().joinToString(", ")
                    error("Guía sin items (keys: $keys) · ${body.take(140)}")
                }
                val parsed = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id", obj.optString("channelId", "")).trim()
                        val channelName = obj.optString("name", obj.optString("channelName", obj.optString("channel", ""))).trim()
                        val desc = obj.optString("description", obj.optString("overview", "")).trim()
                        val releaseInfo = obj.optString("releaseInfo", obj.optString("time", "")).trim()
                        val nested = listOf("videos", "programs", "schedule", "epg", "shows", "events")
                            .firstNotNullOfOrNull { obj.optJSONArray(it) }
                        if (nested != null && nested.length() > 0) {
                            val maxItems = minOf(nested.length(), 4)
                            for (v in 0 until maxItems) {
                                val vo = nested.optJSONObject(v) ?: continue
                                val title = vo.optString("title", vo.optString("name", channelName)).trim()
                                val time = vo.optString("start", vo.optString("time", vo.optString("released", releaseInfo))).trim()
                                add(
                                    NuviaProgram(
                                        channelId = id,
                                        channelName = channelName.ifBlank { "Canal" },
                                        title = title.ifBlank { "En emisión" },
                                        timeLabel = time.take(28),
                                        description = vo.optString("overview", vo.optString("description", desc)).trim()
                                    )
                                )
                            }
                        } else {
                            val fallbackTitle = obj.optString("title", "").trim()
                                .ifBlank { desc.lineSequence().firstOrNull()?.take(90).orEmpty() }
                                .ifBlank { "En vivo" }
                            if (channelName.isNotBlank() || fallbackTitle.isNotBlank()) {
                                add(
                                    NuviaProgram(
                                        channelId = id,
                                        channelName = channelName.ifBlank { "Nuvia TV" },
                                        title = fallbackTitle,
                                        timeLabel = releaseInfo.take(28),
                                        description = desc
                                    )
                                )
                            }
                        }
                    }
                }
                if (parsed.isEmpty()) {
                    val sample = arr.optJSONObject(0)?.toString()?.take(160).orEmpty()
                    error("No se pudo leer la guía (ejemplo: $sample)")
                }
                parsed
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
