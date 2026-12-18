package com.fortv.player.data

import kotlinx.coroutines.Dispatchers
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

object XtreamVodLookup {
    @Volatile
    private var cachedKey: String = ""
    @Volatile
    private var cachedMovies: List<VodMovie> = emptyList()

    suspend fun findMatches(servers: List<XtreamCredentials>, title: String): List<VodMovie> =
        withContext(Dispatchers.IO) {
            if (servers.isEmpty() || title.isBlank()) return@withContext emptyList()
            val key = servers.joinToString("|") { it.id }
            val index = if (key == cachedKey && cachedMovies.isNotEmpty()) {
                cachedMovies
            } else {
                val loaded = servers.flatMap { creds ->
                    runCatching { XtreamApi.getVodStreams(creds) }.getOrDefault(emptyList())
                }
                cachedKey = key
                cachedMovies = loaded
                loaded
            }
            val targetKey = CategoryNormalizer.titleGroupKey(title)
            val targetNorm = SearchUtils.normalize(title)
            if (targetKey.isBlank() && targetNorm.length < 3) return@withContext emptyList()
            val tokens = targetNorm.split(" ").filter { it.length >= 3 }.toSet()
            val matches = index.filter { m ->
                val mk = CategoryNormalizer.titleGroupKey(m.name)
                val exact = (targetKey.isNotBlank() && mk == targetKey) ||
                    (targetNorm.length >= 4 && (m.searchNorm == targetNorm || m.searchNorm.contains(targetNorm) || targetNorm.contains(m.searchNorm)))
                val fuzzy = if (!exact && tokens.size >= 2) {
                    val mTokens = m.searchNorm.split(" ").filter { it.length >= 3 }.toSet()
                    val overlap = tokens.intersect(mTokens).size
                    overlap == tokens.size || (tokens.size >= 3 && overlap >= tokens.size - 1)
                } else false
                exact || fuzzy
            }
            matches.distinctBy { "${it.creds.id}_${it.extension}" }.take(4)
        }
}
