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
        val raw = prefs.getString("servers_json", null)
        if (!raw.isNullOrBlank()) {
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
            if (list.isNotEmpty()) return list
        }

        // Migración o valores por defecto de BuildConfig
        val legacyServer = prefs.getString("server_url", BuildConfig.DEFAULT_SERVER) ?: BuildConfig.DEFAULT_SERVER
        val legacyUser = prefs.getString("username", BuildConfig.DEFAULT_USER) ?: BuildConfig.DEFAULT_USER
        val legacyPass = prefs.getString("password", BuildConfig.DEFAULT_PASS) ?: BuildConfig.DEFAULT_PASS
        return if (legacyServer.isNotBlank() && legacyUser.isNotBlank() && legacyPass.isNotBlank()) {
            listOf(XtreamCredentials(legacyServer, legacyUser, legacyPass))
        } else {
            emptyList()
        }
    }

    fun getDefaultServer(): String =
        prefs.getString("server_url", BuildConfig.DEFAULT_SERVER) ?: BuildConfig.DEFAULT_SERVER

    fun clear() {
        prefs.edit().clear().apply()
    }
}
