package com.fortv.player.data

import android.content.Context
import com.fortv.player.BuildConfig
import org.json.JSONArray
import org.json.JSONObject

class PrefsManager(context: Context) {
    private val prefs = context.getSharedPreferences("fortv_prefs", Context.MODE_PRIVATE)

    fun saveServers(servers: List<XtreamCredentials>) {
        val arr = JSONArray()
        servers.forEach { s ->
            val obj = JSONObject()
            obj.put("server", s.cleanServer)
            obj.put("user", s.username.trim())
            obj.put("pass", s.password)
            arr.put(obj)
        }
        prefs.edit().putString("servers_json", arr.toString()).apply()
    }

    fun getServers(): List<XtreamCredentials> {
        if (isAddonsOnlyMode() || prefs.getBoolean("logged_out_explicit", false)) {
            return emptyList()
        }
        val raw = prefs.getString("servers_json", null)
        if (raw != null) {
            return runCatching {
                val arr = JSONArray(raw)
                val list = ArrayList<XtreamCredentials>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val server = o.optString("server", "")
                    val user = o.optString("user", "")
                    val pass = o.optString("pass", "")
                    if (server.isNotBlank() && user.isNotBlank() && pass.isNotBlank()) {
                        list.add(XtreamCredentials(server, user, pass))
                    }
                }
                list
            }.getOrDefault(emptyList())
        }

        val legacyServer = prefs.getString("server_url", BuildConfig.DEFAULT_SERVER) ?: BuildConfig.DEFAULT_SERVER
        val legacyUser = prefs.getString("username", BuildConfig.DEFAULT_USER) ?: BuildConfig.DEFAULT_USER
        val legacyPass = prefs.getString("password", BuildConfig.DEFAULT_PASS) ?: BuildConfig.DEFAULT_PASS
        return if (legacyServer.isNotBlank() && legacyUser.isNotBlank() && legacyPass.isNotBlank()) {
            listOf(XtreamCredentials(legacyServer, legacyUser, legacyPass))
        } else {
            emptyList()
        }
    }

    fun isAddonsOnlyMode(): Boolean = prefs.getBoolean("addons_only_mode", false)

    fun setAddonsOnlyMode(enabled: Boolean) {
        prefs.edit().putBoolean("addons_only_mode", enabled).apply()
    }

    fun setLoggedOutExplicit(loggedOut: Boolean) {
        prefs.edit().putBoolean("logged_out_explicit", loggedOut).apply()
    }

    fun getSavedServersForLookup(): List<XtreamCredentials> {
        val raw = prefs.getString("servers_json", null)
        if (!raw.isNullOrBlank()) {
            val list = runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val server = o.optString("server", "")
                        val user = o.optString("user", "")
                        val pass = o.optString("pass", "")
                        if (server.isNotBlank() && user.isNotBlank() && pass.isNotBlank()) {
                            add(XtreamCredentials(server, user, pass))
                        }
                    }
                }
            }.getOrDefault(emptyList())
            if (list.isNotEmpty()) return list
        }
        val ds = BuildConfig.DEFAULT_SERVER.trim()
        val du = BuildConfig.DEFAULT_USER.trim()
        val dp = BuildConfig.DEFAULT_PASS
        return if (ds.isNotBlank() && du.isNotBlank() && dp.isNotBlank()) {
            listOf(XtreamCredentials(ds, du, dp))
        } else {
            emptyList()
        }
    }

    fun clearServersOnly() {
        prefs.edit()
            .putString("servers_json", "[]")
            .remove("server_url")
            .remove("username")
            .remove("password")
            .apply()
    }

    fun getDefaultServer(): String =
        prefs.getString("server_url", BuildConfig.DEFAULT_SERVER) ?: BuildConfig.DEFAULT_SERVER

    fun getFavorites(): Set<String> =
        prefs.getStringSet("favorite_keys", emptySet())?.toSet() ?: emptySet()

    fun toggleFavorite(key: String): Set<String> {
        val current = getFavorites().toMutableSet()
        if (!current.add(key)) current.remove(key)
        prefs.edit().putStringSet("favorite_keys", current).apply()
        return current
    }

    fun saveWatchProgress(item: WatchHistoryItem) {
        if (item.key.isBlank() || item.url.isBlank()) return
        val list = getWatchHistory().filter { it.key != item.key }.toMutableList()
        val finished = item.durationMs > 0 && item.positionMs.toFloat() / item.durationMs > 0.94f
        if (!finished && item.positionMs >= 3000L) {
            list.add(0, item)
        }
        val arr = JSONArray()
        list.take(15).forEach { w ->
            val o = JSONObject()
            o.put("key", w.key)
            o.put("title", w.title)
            o.put("url", w.url)
            o.put("imageUrl", w.imageUrl)
            o.put("positionMs", w.positionMs)
            o.put("durationMs", w.durationMs)
            o.put("updatedAt", w.updatedAt)
            arr.put(o)
        }
        prefs.edit().putString("watch_history_json", arr.toString()).apply()
    }

    fun getWatchHistory(): List<WatchHistoryItem> {
        val raw = prefs.getString("watch_history_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val url = o.optString("url", "")
                    if (url.isNotBlank()) {
                        add(
                            WatchHistoryItem(
                                key = o.optString("key", ""),
                                title = o.optString("title", ""),
                                url = url,
                                imageUrl = o.optString("imageUrl", ""),
                                positionMs = o.optLong("positionMs", 0L),
                                durationMs = o.optLong("durationMs", 0L),
                                updatedAt = o.optLong("updatedAt", 0L)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun secretAddons(): List<AddonSource> = buildList {
        val lbrid = BuildConfig.API_LBRID.trim()
        if (lbrid.startsWith("http://") || lbrid.startsWith("https://")) {
            add(AddonSource("Latinobrid (Integrado)", lbrid, enabled = true, locked = true))
        }
        val torrentio = BuildConfig.API_TORRENTIO.trim()
        if (torrentio.startsWith("http://") || torrentio.startsWith("https://")) {
            add(AddonSource("Torrentio (Integrado)", torrentio, enabled = true, locked = true))
        }
    }

    data class UserProfile(
        val id: String,
        val name: String,
        val avatarKey: String
    )

    fun getProfiles(): List<UserProfile> {
        val raw = prefs.getString("user_profiles_json", null)
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val id = o.optString("id", "").trim()
                        val name = o.optString("name", "").trim()
                        val avatar = o.optString("avatar", "cat").trim().ifBlank { "cat" }
                        if (id.isNotBlank() && name.isNotBlank()) {
                            add(UserProfile(id, name, avatar))
                        }
                    }
                }
            }.getOrDefault(emptyList())
            if (parsed.isNotEmpty()) return parsed
        }
        return listOf(
            UserProfile("sabri", "Sabri", "cat"),
            UserProfile("casa", "Casa", "dog")
        )
    }

    fun saveProfiles(profiles: List<UserProfile>) {
        val arr = JSONArray()
        profiles.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("avatar", p.avatarKey)
                }
            )
        }
        prefs.edit().putString("user_profiles_json", arr.toString()).apply()
    }

    fun getActiveProfileId(): String =
        prefs.getString("active_profile_id", "sabri") ?: "sabri"

    fun setActiveProfileId(id: String) {
        prefs.edit().putString("active_profile_id", id).apply()
    }

    fun markSessionActive() {
        prefs.edit().putLong("last_session_ts", System.currentTimeMillis()).apply()
    }

    fun isRecentSession(maxAgeMs: Long = 4L * 3600L * 1000L): Boolean {
        val ts = prefs.getLong("last_session_ts", 0L)
        return ts > 0L && (System.currentTimeMillis() - ts) in 0..maxAgeMs
    }

    fun markReturningFromPlayer(value: Boolean) {
        if (value) {
            prefs.edit().putLong("returning_from_player_ts", System.currentTimeMillis()).apply()
        } else {
            prefs.edit().remove("returning_from_player_ts").apply()
        }
    }

    fun consumeReturningFromPlayer(maxAgeMs: Long = 6L * 3600L * 1000L): Boolean {
        val ts = prefs.getLong("returning_from_player_ts", 0L)
        if (ts > 0L) {
            prefs.edit().remove("returning_from_player_ts").apply()
        }
        return ts > 0L && (System.currentTimeMillis() - ts) in 0..maxAgeMs
    }

    fun getSearchHistory(): List<String> {
        val raw = prefs.getString("search_history_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "").trim()
                    if (s.isNotBlank()) add(s)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addSearchHistory(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        val updated = (listOf(clean) + getSearchHistory().filterNot { it.equals(clean, ignoreCase = true) }).take(8)
        val arr = JSONArray()
        updated.forEach { arr.put(it) }
        prefs.edit().putString("search_history_json", arr.toString()).apply()
    }

    fun clearSearchHistory() {
        prefs.edit().remove("search_history_json").apply()
    }

    private fun torboxSecretKey(): javax.crypto.SecretKey? = runCatching {
        val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "sabri_torbox_key_v1"
        val existing = ks.getEntry(alias, null) as? java.security.KeyStore.SecretKeyEntry
        if (existing != null) return@runCatching existing.secretKey
        val gen = javax.crypto.KeyGenerator.getInstance(
            android.security.keystore.KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )
        gen.init(
            android.security.keystore.KeyGenParameterSpec.Builder(
                alias,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                    android.security.keystore.KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        gen.generateKey()
    }.getOrNull()

    fun saveTorBoxApiKey(apiKey: String): Boolean {
        val clean = apiKey.trim()
        if (clean.isBlank()) {
            clearTorBoxApiKey()
            return true
        }
        val key = torboxSecretKey() ?: return false
        return runCatching {
            val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key)
            val iv = android.util.Base64.encodeToString(cipher.iv, android.util.Base64.NO_WRAP)
            val enc = android.util.Base64.encodeToString(
                cipher.doFinal(clean.toByteArray(Charsets.UTF_8)),
                android.util.Base64.NO_WRAP
            )
            prefs.edit().putString("torbox_api_key_enc", "$iv:$enc").apply()
            true
        }.getOrDefault(false)
    }

    fun getTorBoxApiKey(): String {
        val raw = prefs.getString("torbox_api_key_enc", null) ?: return ""
        val parts = raw.split(":", limit = 2)
        if (parts.size != 2) return ""
        val key = torboxSecretKey() ?: return ""
        return runCatching {
            val iv = android.util.Base64.decode(parts[0], android.util.Base64.NO_WRAP)
            val enc = android.util.Base64.decode(parts[1], android.util.Base64.NO_WRAP)
            val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                javax.crypto.Cipher.DECRYPT_MODE,
                key,
                javax.crypto.spec.GCMParameterSpec(128, iv)
            )
            String(cipher.doFinal(enc), Charsets.UTF_8).trim()
        }.getOrDefault("")
    }

    fun clearTorBoxApiKey() {
        prefs.edit().remove("torbox_api_key_enc").apply()
    }

    private fun sourceHealthKey(sourceTag: String, url: String): String {
        val tag = sourceTag.trim().lowercase().take(40).ifBlank { "src" }
        val host = StremioAddonClient.hostOf(url).take(60)
        // On TorBox CDN all addons share the same host, so addon name stays primary
        return if (host.contains("torbox")) "$tag|torbox" else "$tag|$host"
    }

    fun recordSourceSuccess(sourceTag: String, url: String, startupMs: Long = 0L) {
        if (url.isBlank()) return
        val key = sourceHealthKey(sourceTag, url)
        val now = System.currentTimeMillis()
        runCatching {
            val root = JSONObject(prefs.getString("source_health_json", "{}") ?: "{}")
            val rec = root.optJSONObject(key) ?: JSONObject()
            val ok = rec.optInt("ok", 0) + 1
            val prevAvg = rec.optLong("avgMs", 0L)
            val newAvg = if (startupMs in 100L..60_000L) {
                if (prevAvg <= 0L) startupMs else ((prevAvg * 2L) + startupMs) / 3L
            } else prevAvg
            rec.put("ok", ok)
                .put("failStreak", 0)
                .put("cooldownUntil", 0L)
                .put("lastOkAt", now)
                .put("avgMs", newAvg)
            root.put(key, rec)
            prefs.edit().putString("source_health_json", root.toString()).apply()
        }
    }

    fun recordSourceHardFailure(sourceTag: String, url: String) {
        if (url.isBlank()) return
        val key = sourceHealthKey(sourceTag, url)
        val now = System.currentTimeMillis()
        runCatching {
            val root = JSONObject(prefs.getString("source_health_json", "{}") ?: "{}")
            val rec = root.optJSONObject(key) ?: JSONObject()
            val fail = rec.optInt("fail", 0) + 1
            val streak = rec.optInt("failStreak", 0) + 1
            rec.put("fail", fail)
                .put("failStreak", streak)
                .put("lastFailAt", now)
            if (streak >= 2) {
                rec.put("cooldownUntil", now + 45L * 60L * 1000L)
            }
            root.put(key, rec)
            prefs.edit().putString("source_health_json", root.toString()).apply()
        }
    }

    fun getSourceHealthJson(): JSONObject = runCatching {
        JSONObject(prefs.getString("source_health_json", "{}") ?: "{}")
    }.getOrDefault(JSONObject())

    fun getSourceHealthBonusFrom(root: JSONObject, sourceTag: String, url: String): Int {
        if (url.isBlank()) return 0
        val key = sourceHealthKey(sourceTag, url)
        val now = System.currentTimeMillis()
        val halfLifeMs = 3.0 * 24.0 * 60.0 * 60.0 * 1000.0
        return runCatching {
            val rec = root.optJSONObject(key) ?: return@runCatching 0
            val cooldown = rec.optLong("cooldownUntil", 0L)
            if (cooldown > now) return@runCatching -150
            val ok = rec.optInt("ok", 0).toDouble()
            val fail = rec.optInt("fail", 0).toDouble()
            val lastOk = rec.optLong("lastOkAt", 0L)
            val lastFail = rec.optLong("lastFailAt", 0L)
            val okWeight = if (lastOk > 0L) ok * Math.pow(0.5, ((now - lastOk).coerceAtLeast(0L)) / halfLifeMs) else 0.0
            val failWeight = if (lastFail > 0L) fail * Math.pow(0.5, ((now - lastFail).coerceAtLeast(0L)) / halfLifeMs) else 0.0
            val raw = ((okWeight * 25.0) - (failWeight * 40.0)).toInt()
            raw.coerceIn(-150, 150)
        }.getOrDefault(0)
    }

    fun getSourceHealthBonus(sourceTag: String, url: String): Int =
        getSourceHealthBonusFrom(getSourceHealthJson(), sourceTag, url)

    fun getAddons(): List<AddonSource> {
        val locked = secretAddons()
        val lockedUrls = locked.map { it.manifestUrl.trimEnd('/') }.toSet()
        val raw = prefs.getString("stremio_addons_json", null)
        val userAddons = if (!raw.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val name = o.optString("name", "")
                        val url = o.optString("url", "").trim()
                        val enabled = o.optBoolean("enabled", true)
                        if (url.isNotBlank() && url.trimEnd('/') !in lockedUrls) {
                            add(AddonSource(name.ifBlank { "Addon" }, url, enabled, locked = false))
                        }
                    }
                }
            }.getOrDefault(defaultAddons())
        } else {
            defaultAddons()
        }
        return locked + userAddons
    }

    fun saveAddons(addons: List<AddonSource>) {
        val arr = JSONArray()
        addons.filterNot { it.locked }.forEach { a ->
            val o = JSONObject()
            o.put("name", a.name)
            o.put("url", a.manifestUrl)
            o.put("enabled", a.enabled)
            arr.put(o)
        }
        prefs.edit().putString("stremio_addons_json", arr.toString()).apply()
    }

    private fun defaultAddons(): List<AddonSource> = listOf(
        AddonSource("Addon Latam", "https://addonlatam.duckdns.org/manifest.json", true),
        AddonSource("DeepFlix", "https://mg.homelabx.qzz.io/manifest.json", true)
    )

    fun clear() {
        prefs.edit()
            .putString("servers_json", "[]")
            .remove("server_url")
            .remove("username")
            .remove("password")
            .putBoolean("addons_only_mode", false)
            .putBoolean("logged_out_explicit", true)
            .apply()
    }
}
