package com.leafvibe.youtuberecovery

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Reads the public YouTube oEmbed metadata endpoint. This does not require an API key.
 * Returns null when YouTube blocks the request or the URL is not a public video.
 */
suspend fun resolveYouTubeVideoTitle(videoUrl:String):String? = withContext(Dispatchers.IO) {
    val encoded=URLEncoder.encode(videoUrl,"UTF-8")
    val connection=(URL("https://www.youtube.com/oembed?url=$encoded&format=json").openConnection() as HttpURLConnection)
    try {
        connection.connectTimeout=7000
        connection.readTimeout=9000
        connection.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
        if(connection.responseCode !in 200..299) return@withContext null
        val body=connection.inputStream.bufferedReader().use{it.readText()}
        JSONObject(body).optString("title").trim().takeIf{it.isNotBlank()}
    } catch (_:Exception) {
        null
    } finally {
        connection.disconnect()
    }
}
