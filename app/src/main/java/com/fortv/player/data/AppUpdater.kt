package com.fortv.player.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.fortv.player.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val tagName: String,
    val versionCode: Int,
    val notes: String,
    val apkUrl: String
)

object AppUpdater {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun parseBuildNumber(tag: String): Int? {
        val clean = tag.trim().removePrefix("v").removePrefix("V")
        val lastPart = clean.split(".").lastOrNull() ?: return null
        val n = lastPart.toIntOrNull() ?: return null
        return if (n > 0) 100 + n else null
    }

    suspend fun checkForUpdateDetailed(): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val repo = BuildConfig.GITHUB_REPO.trim()
            if (repo.isBlank() || !repo.contains("/")) {
                throw IllegalStateException("Repo no configurado en este build")
            }

            val req = Request.Builder()
                .url("https://api.github.com/repos/$repo/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "SabriPlayer/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    throw IllegalStateException("HTTP 404: verificá que el repo sea público y tenga un Release")
                }
                if (!resp.isSuccessful) {
                    throw IllegalStateException("HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "").trim()
                val remoteCode = parseBuildNumber(tag) ?: return@use null
                if (remoteCode <= BuildConfig.VERSION_CODE) return@use null

                val assets = json.optJSONArray("assets") ?: return@use null
                var apkUrl = ""
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    val name = a.optString("name", "").lowercase()
                    if (name.endsWith(".apk")) {
                        apkUrl = a.optString("browser_download_url", "")
                        break
                    }
                }
                if (apkUrl.isBlank()) return@use null

                AppUpdateInfo(
                    tagName = tag,
                    versionCode = remoteCode,
                    notes = json.optString("body", "Hay una nueva versión disponible."),
                    apkUrl = apkUrl
                )
            }
        }
    }

    suspend fun checkForUpdate(): AppUpdateInfo? = checkForUpdateDetailed().getOrNull()

    suspend fun downloadAndInstall(
        context: Context,
        info: AppUpdateInfo,
        onProgress: (Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(dir, "SabriPlayer-update.apk")
            if (outFile.exists()) outFile.delete()

            val req = Request.Builder()
                .url(info.apkUrl)
                .header("User-Agent", "SabriPlayer/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Error HTTP ${resp.code}")
                val respBody = resp.body ?: throw IllegalStateException("Descarga vacía")
                val total = respBody.contentLength().coerceAtLeast(1L)
                respBody.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var copied = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            copied += read
                            onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                        output.flush()
                    }
                }
            }

            withContext(Dispatchers.Main) {
                launchInstaller(context, outFile)
            }
        }
    }

    private fun launchInstaller(context: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }
}
