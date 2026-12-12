package com.chesspuzzles.trainer.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class AppStatusState(
    val restricted: Boolean = false,
    val message: String = "",
    val storeUrl: String = ""
)

object AppStatusService {
    private const val CONFIG_URL =
        "https://raw.githubusercontent.com/Hotaro-145/chess-tactics-config/main/status.json"
    private const val PREFS_NAME = "app_status_cache"
    private const val KEY_RESTRICTED = "restricted"
    private const val KEY_MESSAGE = "message"
    private const val KEY_STORE_URL = "store_url"

    fun cached(context: Context): AppStatusState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AppStatusState(
            restricted = prefs.getBoolean(KEY_RESTRICTED, false),
            message = prefs.getString(KEY_MESSAGE, "") ?: "",
            storeUrl = prefs.getString(KEY_STORE_URL, "") ?: ""
        )
    }

    suspend fun refresh(context: Context): AppStatusState = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = cached(context)
        runCatching {
            val conn = (URL(CONFIG_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
            }
            try {
                if (conn.responseCode != 200) return@runCatching current
                val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                val json = JSONObject(body)
                val restricted = json.optBoolean("blocked", false)
                val message = json.optString("message", "")
                val storeUrl = json.optString("storeUrl", "")
                prefs.edit()
                    .putBoolean(KEY_RESTRICTED, restricted)
                    .putString(KEY_MESSAGE, message)
                    .putString(KEY_STORE_URL, storeUrl)
                    .apply()
                AppStatusState(restricted = restricted, message = message, storeUrl = storeUrl)
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(current)
    }
}
