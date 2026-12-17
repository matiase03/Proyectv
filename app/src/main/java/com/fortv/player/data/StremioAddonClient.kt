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
        }
    }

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
