package com.udyneos.pixelsaga.cloud

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class ScoreRow(val name: String, val level: Int, val bosses: Int, val score: Int)

/** Klien HTTP tipis untuk Apps Script. Semua panggilan POST berisi JSON sebagai teks biasa. */
object CloudClient {
    private suspend fun call(body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val conn = URL(CloudConfig.scriptUrl).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.instanceFollowRedirects = true
            conn.connectTimeout = 15_000
            conn.readTimeout = 25_000
            // text/plain menghindari preflight CORS di sisi Apps Script.
            conn.setRequestProperty("Content-Type", "text/plain;charset=utf-8")
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(text)
            if (!json.optBoolean("ok", false)) throw IllegalStateException(json.optString("error", "gagal"))
            json
        } finally {
            conn.disconnect()
        }
    }

    /** Mengembalikan paket save dari cloud, atau null kalau belum ada. */
    suspend fun load(idToken: String): Pair<String, Int>? {
        val r = call(JSONObject().put("action", "load").put("idToken", idToken))
        val data = r.optString("data", "")
        return if (data.isEmpty()) null else Pair(data, r.optInt("score", 0))
    }

    suspend fun save(idToken: String, data: String, name: String) {
        call(JSONObject().put("action", "save").put("idToken", idToken).put("name", name).put("data", data))
    }

    suspend fun top(): List<ScoreRow> {
        val r = call(JSONObject().put("action", "top"))
        val arr: JSONArray = r.optJSONArray("rows") ?: return emptyList()
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            ScoreRow(o.optString("name"), o.optInt("level"), o.optInt("bosses"), o.optInt("score"))
        }
    }
}
