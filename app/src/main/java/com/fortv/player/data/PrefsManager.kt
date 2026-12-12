package com.fortv.player.data

import android.content.Context
import com.fortv.player.BuildConfig

class PrefsManager(context: Context) {
    private val prefs = context.getSharedPreferences("fortv_prefs", Context.MODE_PRIVATE)

    fun saveCredentials(creds: XtreamCredentials) {
        prefs.edit()
            .putString("server_url", creds.cleanServer)
            .putString("username", creds.username.trim())
            .putString("password", creds.password)
            .apply()
    }

    fun getCredentials(): XtreamCredentials? {
        val server = prefs.getString("server_url", BuildConfig.DEFAULT_SERVER) ?: BuildConfig.DEFAULT_SERVER
        val user = prefs.getString("username", BuildConfig.DEFAULT_USER) ?: BuildConfig.DEFAULT_USER
        val pass = prefs.getString("password", BuildConfig.DEFAULT_PASS) ?: BuildConfig.DEFAULT_PASS
        return if (server.isNotBlank() && user.isNotBlank() && pass.isNotBlank()) {
            XtreamCredentials(server, user, pass)
        } else {
            null
        }
    }

    fun getLastServer(): String =
        prefs.getString("server_url", BuildConfig.DEFAULT_SERVER) ?: BuildConfig.DEFAULT_SERVER

    fun clear() {
        prefs.edit().clear().apply()
    }
}
