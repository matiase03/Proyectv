package com.fortv.player.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AddonSource(
    val name: String,
    val manifestUrl: String,
    val enabled: Boolean = true,
    val locked: Boolean = false
)

data class AddonStream(
    val addonName: String,
    val title: String,
    val url: String,
    val info: String
)

object StremioAddonClient {
    private val client = OkHttpClient.Builder()
        .dns(XtreamApi.httpClient.dns)
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun normalizeBaseUrl(rawManifestUrl: String): String {
        val clean = rawManifestUrl.trim().trimEnd('/')
        return if (clean.endsWith("/manifest.json", ignoreCase = true)) {
            clean.dropLast("/manifest.json".length)
        } else {
            clean
        }
    }

    fun normalizeManifestUrl(rawUrl: String): String {
        val clean = rawUrl.trim().trimEnd('/')
        return if (clean.endsWith("/manifest.json", ignoreCase = true)) clean else "$clean/manifest.json"
    }

    suspend fun fetchStreams(
        addons: List<AddonSource>,
        type: String,
        imdbId: String
    ): List<AddonStream> = withContext(Dispatchers.IO) {
        if (imdbId.isBlank()) return@withContext emptyList()
        val active = addons.filter { it.enabled && it.manifestUrl.isNotBlank() }
        if (active.isEmpty()) return@withContext emptyList()

        coroutineScope {
            active.map { addon ->
                async {
                    fetchFromSingleAddon(addon, type, imdbId)
                }
            }.awaitAll().flatten()
        }.let { rankStreams(it) }
    }

    private val latinoRegex = Regex("\\b(latino|lat|es-419|mx|dual|multi)\\b", RegexOption.IGNORE_CASE)
    private val spanishRegex = Regex("\\b(castellano|español|espanol|spanish|es-es)\\b", RegexOption.IGNORE_CASE)
    private val dvOrAv1Regex = Regex("\\b(dv|dovi|av1|dolby\\s*vision)\\b|hdr10\\+", RegexOption.IGNORE_CASE)
    private val heavy4kRegex = Regex("\\b(hevc|x265|h265|h\\.265|10bit|remux)\\b", RegexOption.IGNORE_CASE)
    private val h264Regex = Regex("\\b(x264|h264|h\\.264|avc)\\b", RegexOption.IGNORE_CASE)
    private val camRegex = Regex("\\b(cam|camrip|hdts|ts|tc|telesync)\\b", RegexOption.IGNORE_CASE)

    fun scoreStream(st: AddonStream): Int {
        val blob = "${st.addonName} ${st.title} ${st.info} ${st.url}"
        val low = blob.lowercase()
        var score = 0

        val hasLatino = latinoRegex.containsMatchIn(low) || "🇲🇽" in blob || "🇦🇷" in blob || "latin" in low
        val hasSpanish = spanishRegex.containsMatchIn(low) || "🇪🇸" in blob
        when {
            hasLatino -> score += 500
            hasSpanish -> score += 260
            "english" in low || "inglés" in low || "ingles" in low -> score -= 80
        }

        val addonLow = st.addonName.lowercase()
        if ("⚡" in blob || "instant" in low || "cached" in low || "tb+" in low || "[tb]" in low || "torbox" in low) {
            score += 220
        }
        if ("latinobrid" in addonLow || "torrentio" in addonLow) score += 140
        else if ("addon latam" in addonLow || "deepflix" in addonLow) score += 70

        val is4k = "4k" in low || "2160p" in low
        when {
            "1080p" in low -> score += 180
            "720p" in low -> score += 130
            is4k -> score += 20
        }
        if (dvOrAv1Regex.containsMatchIn(low)) score -= 280
        if (is4k && heavy4kRegex.containsMatchIn(low)) score -= 140
        if (h264Regex.containsMatchIn(low) || ".mp4" in low) score += 60
        if (camRegex.containsMatchIn(low)) score -= 300

        return score
    }

    fun rankStreams(streams: List<AddonStream>): List<AddonStream> =
        streams.sortedByDescending { scoreStream(it) }

    private fun fetchFromSingleAddon(addon: AddonSource, type: String, imdbId: String): List<AddonStream> {
        val base = normalizeBaseUrl(addon.manifestUrl)
        val url = "$base/stream/$type/$imdbId.json"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "SabriPlayer/2.0")
            .header("Accept", "application/json")
            .build()

        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use emptyList()
                val streams = JSONObject(body).optJSONArray("streams") ?: return@use emptyList()
                buildList {
                    for (i in 0 until minOf(streams.length(), 12)) {
                        val s = streams.optJSONObject(i) ?: continue
                        val streamUrl = s.optString("url", "").trim()
                        if (!streamUrl.startsWith("http://", ignoreCase = true) &&
                            !streamUrl.startsWith("https://", ignoreCase = true)
                        ) continue

                        val namePart = s.optString("name", "").replace("\n", " ").trim()
                        val titlePart = s.optString("title", s.optString("description", "")).replace("\n", " · ").trim()
                        val displayTitle = namePart.ifBlank { addon.name }.take(40)
                        val infoText = titlePart.ifBlank { "Directo" }.take(90)
                        add(
                            AddonStream(
                                addonName = addon.name,
                                title = displayTitle,
                                url = streamUrl,
                                info = infoText
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}
