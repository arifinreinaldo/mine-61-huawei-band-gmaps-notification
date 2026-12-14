package app.bandrelay

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val ALERTS_URL = "https://datamall2.mytransport.sg/ltaodataservice/TrainServiceAlerts"

fun disruptedLines(json: String): Set<String> = runCatching {
    val value = JSONObject(json).getJSONObject("value")
    if (value.optInt("Status") == 1) {
        emptySet<String>()
    } else {
        val segments = value.getJSONArray("AffectedSegments")
        (0 until segments.length()).map { segments.getJSONObject(it).optString("Line") }.filter { it.isNotBlank() }.toSet()
    }
}.getOrDefault(emptySet())

fun fetchTrainAlerts(key: String): String? = runCatching {
    val conn = URL(ALERTS_URL).openConnection() as HttpURLConnection
    try {
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        conn.setRequestProperty("AccountKey", key)
        conn.setRequestProperty("Accept", "application/json")
        // Any status other than 200 counts as an error, so the caller keeps its alerted lines.
        if (conn.responseCode == 200) conn.inputStream.bufferedReader().use { it.readText() } else null
    } finally {
        conn.disconnect()
    }
}.getOrNull()
