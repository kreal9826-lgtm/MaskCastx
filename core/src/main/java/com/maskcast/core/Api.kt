package com.maskcast.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class ApiException(val status: Int, message: String) : Exception(message)

class Api(private val server: String) {
    suspend fun call(path: String, body: JSONObject? = null, token: String? = null,
                     method: String? = null): String =
        withContext(Dispatchers.IO) {
            val con = URL(server.trim().trimEnd('/') + path).openConnection() as HttpURLConnection
            try {
                con.connectTimeout = 5000
                con.readTimeout = 5000
                if (token != null) con.setRequestProperty("Authorization", "Bearer $token")
                if (method != null) con.requestMethod = method
                if (body != null) {
                    con.requestMethod = "POST"
                    con.doOutput = true
                    con.setRequestProperty("Content-Type", "application/json")
                    con.outputStream.use { it.write(body.toString().toByteArray()) }
                }
                val status = con.responseCode
                if (status >= 400) throw ApiException(status,
                    con.errorStream?.bufferedReader()?.use { it.readText() } ?: "erro $status")
                con.inputStream.bufferedReader().use { it.readText() }
            } finally {
                con.disconnect()
            }
        }

    /** Usa o token salvo ou cadastra o aparelho. */
    suspend fun token(store: android.content.SharedPreferences, name: String, role: String): String {
        store.getString("token", null)?.let { saved ->
            try {
                call("/devices", token = saved)
                return saved
            } catch (e: ApiException) {
                if (e.status != 401) throw e
            }
        }
        val created = JSONObject(call("/devices", JSONObject().put("name", name).put("role", role)))
        return created.getString("token").also { store.edit().putString("token", it).apply() }
    }
}
