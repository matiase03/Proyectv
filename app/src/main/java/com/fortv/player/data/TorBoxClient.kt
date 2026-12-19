package com.fortv.player.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class TorBoxAccountInfo(
    val email: String,
    val planName: String
)

data class TorBoxFile(
    val id: Int,
    val name: String,
    val sizeBytes: Long
)

data class TorBoxTorrent(
    val id: Int,
    val name: String,
    val state: String,
    val progress: Double,
    val sizeBytes: Long,
    val ready: Boolean,
    val files: List<TorBoxFile>
)

object TorBoxClient {
    private const val BASE_URL = "https://api.torbox.app/v1/api"
    private val videoExts = setOf("mp4", "mkv", "avi", "mov", "webm", "m4v", "ts", "m2ts")

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun planLabel(code: Int): String = when (code) {
        0 -> "Free"
        1 -> "Essential"
        2 -> "Pro"
        3 -> "Standard"
        else -> "Plan $code"
    }

    suspend fun checkAccount(apiKey: String): Result<TorBoxAccountInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = apiKey.trim()
            require(clean.isNotBlank()) { "Pegá tu API key de TorBox primero." }
            val req = Request.Builder()
                .url("$BASE_URL/user/me")
                .header("Authorization", "Bearer $clean")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("Error HTTP ${resp.code}: verificá tu API key")
                }
                val root = JSONObject(body)
                if (!root.optBoolean("success", false)) {
                    error(root.optString("detail", "No se pudo validar la cuenta"))
                }
                val data = root.optJSONObject("data") ?: JSONObject()
                TorBoxAccountInfo(
                    email = data.optString("email", "Cuenta TorBox"),
                    planName = planLabel(data.optInt("plan", -1))
                )
            }
        }
    }

    suspend fun listMyTorrents(apiKey: String): Result<List<TorBoxTorrent>> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = apiKey.trim()
            require(clean.isNotBlank()) { "Falta API key de TorBox" }
            val req = Request.Builder()
                .url("$BASE_URL/torrents/mylist?bypass_cache=true")
                .header("Authorization", "Bearer $clean")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Error HTTP ${resp.code} al leer tu nube")
                val root = JSONObject(body)
                if (!root.optBoolean("success", false)) {
                    error(root.optString("detail", "No se pudo obtener tu lista"))
                }
                val arr = root.optJSONArray("data") ?: return@runCatching emptyList()
                val out = mutableListOf<TorBoxTorrent>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val state = obj.optString("download_state", "")
                    val downloadPresent = obj.optBoolean("download_present", false)
                    val progress = obj.optDouble("progress", 0.0)
                    val ready = downloadPresent ||
                        state.equals("cached", ignoreCase = true) ||
                        state.equals("completed", ignoreCase = true) ||
                        state.equals("uploading", ignoreCase = true) ||
                        progress >= 0.999
                    val filesArr = obj.optJSONArray("files")
                    val videoFiles = mutableListOf<TorBoxFile>()
                    if (filesArr != null) {
                        for (j in 0 until filesArr.length()) {
                            val f = filesArr.optJSONObject(j) ?: continue
                            val shortName = f.optString("short_name", f.optString("name", "")).trim()
                            val ext = shortName.substringAfterLast('.', "").lowercase()
                            if (ext in videoExts) {
                                videoFiles += TorBoxFile(
                                    id = f.optInt("id", j),
                                    name = shortName.ifBlank { "Archivo ${j + 1}" },
                                    sizeBytes = f.optLong("size", 0L)
                                )
                            }
                        }
                    }
                    out += TorBoxTorrent(
                        id = obj.optInt("id", 0),
                        name = obj.optString("name", "Torrent").trim(),
                        state = state.ifBlank { if (ready) "listo" else "descargando" },
                        progress = progress,
                        sizeBytes = obj.optLong("size", 0L),
                        ready = ready,
                        files = videoFiles.sortedByDescending { it.sizeBytes }
                    )
                }
                out.sortedWith(compareByDescending<TorBoxTorrent> { it.ready }.thenByDescending { it.id })
            }
        }
    }

    suspend fun addMagnet(apiKey: String, magnet: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            val cleanMag = magnet.trim()
            require(cleanKey.isNotBlank()) { "Falta API key de TorBox" }
            require(cleanMag.startsWith("magnet:", ignoreCase = true)) { "Pegá un enlace magnet válido (magnet:?xt=...)" }
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("magnet", cleanMag)
                .build()
            val req = Request.Builder()
                .url("$BASE_URL/torrents/createtorrent")
                .header("Authorization", "Bearer $cleanKey")
                .post(body)
                .build()
            client.newCall(req).execute().use { resp ->
                val txt = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = runCatching { JSONObject(txt).optString("detail", "") }.getOrDefault("")
                    error(msg.ifBlank { "Error HTTP ${resp.code} al agregar el magnet" })
                }
                val root = JSONObject(txt)
                if (!root.optBoolean("success", false)) {
                    error(root.optString("detail", "TorBox rechazó el magnet"))
                }
                root.optString("detail", "Magnet agregado a tu nube TorBox")
            }
        }
    }

    suspend fun deleteTorrent(apiKey: String, torrentId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotBlank()) { "Falta API key de TorBox" }
            val payload = JSONObject()
                .put("torrent_id", torrentId)
                .put("operation", "delete")
                .toString()
                .toRequestBody("application/json".toMediaType())
            val req = Request.Builder()
                .url("$BASE_URL/torrents/controltorrent")
                .header("Authorization", "Bearer $cleanKey")
                .post(payload)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("No se pudo borrar (HTTP ${resp.code})")
            }
        }
    }

    suspend fun requestDownloadUrl(apiKey: String, torrentId: Int, fileId: Int): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotBlank()) { "Falta API key de TorBox" }
            val encToken = URLEncoder.encode(cleanKey, "UTF-8")
            val url = "$BASE_URL/torrents/requestdl?token=$encToken&torrent_id=$torrentId&file_id=$fileId&redirect=false"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                val txt = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("No se pudo obtener el link reproducible (HTTP ${resp.code})")
                val root = JSONObject(txt)
                val cdn = root.optString("data", "").trim()
                if (cdn.startsWith("http", ignoreCase = true)) {
                    cdn
                } else {
                    error(root.optString("detail", "TorBox no devolvió una URL directa"))
                }
            }
        }
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return if (gb >= 1.0) String.format("%.2f GB", gb)
        else String.format("%.0f MB", bytes / (1024.0 * 1024.0))
    }
}
