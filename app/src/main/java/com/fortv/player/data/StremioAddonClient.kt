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

    private val latinoRegex = Regex("\\b(latino|latinoamericano|lat|es-419|mx|ar|arg)\\b", RegexOption.IGNORE_CASE)
    private val spanishRegex = Regex("\\b(castellano|español|espanol|spanish|es-es|spa|esp|cast)\\b", RegexOption.IGNORE_CASE)
    private val uncachedRegex = Regex("(\\[tb\\s*download\\]|uncached|not\\s*cached|⏳|\\bdownload\\b)", RegexOption.IGNORE_CASE)
    private val dvOrAv1Regex = Regex("\\b(dv|dovi|av1|dolby\\s*vision)\\b|hdr10\\+", RegexOption.IGNORE_CASE)
    private val heavy4kRegex = Regex("\\b(hevc|x265|h265|h\\.265|10bit|remux)\\b", RegexOption.IGNORE_CASE)
    private val h264Regex = Regex("\\b(x264|h264|h\\.264|avc)\\b", RegexOption.IGNORE_CASE)
    private val camRegex = Regex("\\b(cam|camrip|hdts|ts|tc|telesync)\\b", RegexOption.IGNORE_CASE)

    private val latinoAddonKeywords = listOf("latinobrid", "addon latam", "latinobox")
    private val latinoFlags = listOf("🇲🇽", "🇦🇷", "🇨🇴", "🇨🇱", "🇵🇪", "🇻🇪", "🇺🇾")

    fun isLatinoAddonName(addonName: String): Boolean {
        val low = addonName.lowercase()
        return latinoAddonKeywords.any { it in low }
    }

    fun hostOf(url: String): String = runCatching {
        java.net.URI(url).host?.lowercase()?.removePrefix("www.").orEmpty()
    }.getOrDefault("")

    /** Metadata-based check (not audio-track inspection). Recognizes Latino addons too. */
    fun isExplicitLatino(st: AddonStream): Boolean {
        val streamMetadata = "${st.addonName} ${st.title} ${st.info}"
        val low = streamMetadata.lowercase()
        val hasLatinoFlag = latinoFlags.any { it in streamMetadata }
        return latinoRegex.containsMatchIn(low) ||
            hasLatinoFlag ||
            "latin" in low ||
            isLatinoAddonName(st.addonName)
    }

    fun isCamOrLowQualityRip(st: AddonStream): Boolean {
        val blob = "${st.title} ${st.info}"
        return camRegex.containsMatchIn(blob.lowercase())
    }

    fun scoreStream(st: AddonStream, healthBonus: Int = 0): Int {
        val blob = "${st.addonName} ${st.title} ${st.info}"
        val low = blob.lowercase()
        var score = 0

        val addonLow = st.addonName.lowercase()
        val isLatAddon = isLatinoAddonName(st.addonName)
        val isUncached = uncachedRegex.containsMatchIn(low)
        val isCached = !isUncached && ("⚡" in blob || "instant" in low || "cached" in low || "tb+" in low || "[tb]" in low || isLatAddon || "deepflix" in addonLow)
        if (isUncached) score -= 700
        else if (isCached) score += 320

        val hasLatinoFlag = latinoFlags.any { it in blob }
        val hasSpainFlag = "🇪🇸" in blob
        val hasLatino = latinoRegex.containsMatchIn(low) || hasLatinoFlag || "latin" in low || isLatAddon
        val hasSpanish = spanishRegex.containsMatchIn(low) || hasSpainFlag
        when {
            hasLatino -> score += 600
            hasSpanish -> score += 380
            "english" in low || "inglés" in low || "ingles" in low || "🇬🇧" in blob || "🇺🇸" in blob -> score -= 120
        }

        if ("latinobrid" in addonLow || "latinobox" in addonLow) score += 160
        else if ("torrentio" in addonLow && !isUncached) score += 120
        else if ("addon latam" in addonLow || "deepflix" in addonLow) score += 80

        val is4k = "4k" in low || "2160p" in low
        when {
            "1080p" in low -> score += 180
            "720p" in low -> score += 130
            is4k -> score += 20
        }
        if (dvOrAv1Regex.containsMatchIn(low)) score -= 280
        if (is4k && heavy4kRegex.containsMatchIn(low)) score -= 140
        if (h264Regex.containsMatchIn(low) || ".mp4" in low) score += 60
        if (camRegex.containsMatchIn(low)) score -= 350

        // Bounded health adjustment so idioma (+600) and cacheada (+320) always dominate
        score += healthBonus.coerceIn(-150, 150)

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
                    for (i in 0 until streams.length()) {
                        val s = streams.optJSONObject(i) ?: continue
                        val streamUrl = s.optString("url", "").trim()
                        if (!streamUrl.startsWith("http://", ignoreCase = true) &&
                            !streamUrl.startsWith("https://", ignoreCase = true)
                        ) continue

                        val namePart = s.optString("name", "").replace("\n", " ").trim()
                        val titlePart = s.optString("title", s.optString("description", "")).replace("\n", " · ").trim()
                        val displayTitle = namePart.ifBlank { addon.name }.take(40)
                        val infoText = titlePart.ifBlank { "Directo" }.take(240)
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
