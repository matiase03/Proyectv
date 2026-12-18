package com.fortv.player.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

data class ExternalSubtitle(
    val id: String,
    val label: String,
    val langCode: String,
    val url: String
)

object StremioSubtitlesClient {
    private const val BASE_URL = "https://opensubtitles-v3.strem.io"

    private fun mapLang(raw: String): Pair<String, Int> {
        val code = raw.trim().lowercase()
        return when (code) {
            "spa", "es", "es-419", "es-mx", "es-ar" -> "Español" to 0
            "es-es" -> "Español (España)" to 1
            "eng", "en" -> "Inglés" to 2
            "por", "pt", "pob", "pt-br" -> "Portugués" to 3
            "fre", "fra", "fr" -> "Francés" to 4
            "ita", "it" -> "Italiano" to 5
            "ger", "deu", "de" -> "Alemán" to 6
            else -> code.uppercase().ifBlank { "Otro" } to 9
        }
    }

    suspend fun fetchSubtitles(type: String, imdbId: String): List<ExternalSubtitle> = withContext(Dispatchers.IO) {
        val cleanId = imdbId.trim()
        if (cleanId.isBlank() || !cleanId.startsWith("tt")) return@withContext emptyList()
        val mediaType = if (type.equals("series", ignoreCase = true) || type.equals("tv", ignoreCase = true)) "series" else "movie"
        val url = "$BASE_URL/subtitles/$mediaType/$cleanId.json"
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "SabriPlayer/2.0")
                .build()
            XtreamApi.httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use emptyList()
                val arr = JSONObject(body).optJSONArray("subtitles") ?: return@use emptyList()
                val byLangCount = mutableMapOf<String, Int>()
                val scored = mutableListOf<Pair<Int, ExternalSubtitle>>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val subUrl = o.optString("url", "").trim()
                    if (!subUrl.startsWith("http")) continue
                    val rawLang = o.optString("lang", "").trim()
                    val (langName, priority) = mapLang(rawLang)
                    val count = byLangCount.getOrDefault(langName, 0)
                    if (count >= 2) continue
                    byLangCount[langName] = count + 1
                    val suffix = if (count == 0) "" else " #${count + 1}"
                    val sub = ExternalSubtitle(
                        id = o.optString("id", "$rawLang-$i"),
                        label = "$langName$suffix",
                        langCode = rawLang.ifBlank { "und" },
                        url = subUrl
                    )
                    scored.add(priority to sub)
                    if (scored.size >= 14) break
                }
                scored.sortedBy { it.first }.map { it.second }
            }
        }.getOrDefault(emptyList())
    }
}

data class XtreamLookupResult(
    val matches: List<VodMovie>,
    val status: String
)

object XtreamVodLookup {
    private data class IndexedMovie(
        val movie: VodMovie,
        val matchKey: String,
        val norm: String,
        val tokens: Set<String>
    )

    private val mutex = Mutex()
    @Volatile
    private var cachedKey: String = ""
    @Volatile
    private var cachedIndex: List<IndexedMovie> = emptyList()
    @Volatile
    private var lastError: String? = null

    private val stopWords = setOf("el", "la", "los", "las", "un", "una", "the", "del", "de", "and", "of")

    private fun tokenize(norm: String): Set<String> =
        norm.split(" ").filter { it.length >= 2 && it !in stopWords }.toSet()

    private suspend fun loadIndex(servers: List<XtreamCredentials>): Pair<List<IndexedMovie>, String?> {
        val key = servers.joinToString("|") { it.id }
        if (key == cachedKey && cachedIndex.isNotEmpty()) {
            return cachedIndex to null
        }
        return mutex.withLock {
            if (key == cachedKey && cachedIndex.isNotEmpty()) {
                return@withLock cachedIndex to null
            }
            var firstErr: String? = null
            val loaded = ArrayList<VodMovie>()
            for (creds in servers) {
                try {
                    loaded.addAll(XtreamApi.getVodStreams(creds))
                } catch (e: Exception) {
                    if (firstErr == null) firstErr = e.message ?: e.javaClass.simpleName
                }
            }
            val indexed = loaded.map { m ->
                val mk = CategoryNormalizer.tmdbMatchKey(m.name)
                IndexedMovie(m, mk, m.searchNorm, tokenize(mk))
            }
            cachedKey = key
            cachedIndex = indexed
            lastError = firstErr
            indexed to firstErr
        }
    }

    suspend fun findMatches(servers: List<XtreamCredentials>, titles: List<String>): XtreamLookupResult =
        withContext(Dispatchers.IO) {
            if (servers.isEmpty()) {
                return@withContext XtreamLookupResult(emptyList(), "Xtream: sin servidor guardado")
            }
            val cleanTitles = titles.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            if (cleanTitles.isEmpty()) {
                return@withContext XtreamLookupResult(emptyList(), "Xtream: sin título para buscar")
            }
            val (index, err) = loadIndex(servers)
            if (index.isEmpty()) {
                val msg = if (!err.isNullOrBlank()) "Xtream: error ($err)" else "Xtream: catálogo VOD vacío"
                return@withContext XtreamLookupResult(emptyList(), msg)
            }
            val targets = cleanTitles.map { t ->
                val mk = CategoryNormalizer.tmdbMatchKey(t)
                val norm = SearchUtils.normalize(t)
                Triple(mk, norm, tokenize(mk))
            }.filter { it.first.isNotBlank() || it.second.length >= 3 }

            val scored = ArrayList<Pair<Int, VodMovie>>()
            for (item in index) {
                var best = 0
                for ((tKey, tNorm, tTokens) in targets) {
                    val s = when {
                        tKey.isNotBlank() && item.matchKey == tKey -> 100
                        tKey.length >= 4 && item.matchKey.contains(tKey) -> 80
                        item.matchKey.length >= 4 && tKey.contains(item.matchKey) -> 70
                        tNorm.length >= 4 && (item.norm == tNorm || item.norm.contains(tNorm)) -> 65
                        tTokens.size >= 2 -> {
                            val overlap = tTokens.intersect(item.tokens).size
                            when {
                                overlap == tTokens.size -> 75
                                tTokens.size >= 3 && overlap >= tTokens.size - 1 -> 55
                                else -> 0
                            }
                        }
                        else -> 0
                    }
                    if (s > best) best = s
                }
                if (best > 0) scored.add(best to item.movie)
            }

            val top = scored
                .sortedByDescending { it.first }
                .map { it.second }
                .distinctBy { "${it.creds.id}_${it.streamId}" }
                .take(4)

            val status = if (top.isNotEmpty()) {
                "Xtream: ${top.size} encontradas"
            } else {
                "Xtream: 0 coincidencias (${index.size} pelis en catálogo)"
            }
            XtreamLookupResult(top, status)
        }
}
