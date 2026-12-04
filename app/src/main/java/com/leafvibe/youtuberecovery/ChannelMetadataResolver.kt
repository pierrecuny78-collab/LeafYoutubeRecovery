package com.leafvibe.youtuberecovery

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class ResolvedYouTubeChannel(val name:String,val url:String,val avatarUrl:String,val description:String)

/**
 * Resolves a channel from a full URL, @handle, channel ID or a free-text name.
 * Search parsing is deliberately tolerant: YouTube changes its HTML frequently.
 */
fun resolveYouTubeChannel(query:String):ResolvedYouTubeChannel? {
    fun fetch(address:String):String? = runCatching {
        val connection=URL(address).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects=true
        connection.connectTimeout=10000
        connection.readTimeout=15000
        connection.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
        connection.setRequestProperty("Accept-Language","fr-FR,fr;q=0.9,en;q=0.8")
        try {
            val stream=if(connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            stream?.bufferedReader()?.use{it.readText()}
        } finally { connection.disconnect() }
    }.getOrNull()

    fun decode(value:String)=value
        .replace("\\u0026","&").replace("\\\\/","/")
        .replace("&amp;","&").replace("&quot;","\"")
        .replace("&#39;","'").replace("&lt;","<").replace("&gt;",">")

    fun meta(html:String,key:String):String {
        for(match in Regex("<meta[^>]+>",RegexOption.IGNORE_CASE).findAll(html)) {
            val tag=match.value
            val property=Regex("""(?:property|name)=["']([^"']+)["']""",RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1)
            if(property.equals(key,true)) return decode(Regex("""content=["']([^"']*)["']""",RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1).orEmpty())
        }
        return ""
    }

    val input=query.trim()
    if(input.isBlank()) return null
    var candidateUrl:String?=null
    var html:String?=null

    val isUrl=input.startsWith("http://",true)||input.startsWith("https://",true)
    val isHandle=input.startsWith("@")
    val isChannelId=input.matches(Regex("UC[A-Za-z0-9_-]{22}"))
    if(isUrl) {
        val uri=runCatching{java.net.URI(input)}.getOrNull() ?: return null
        if(uri.host?.lowercase()?.let{it=="youtube.com"||it.endsWith(".youtube.com")||it=="youtu.be"}!=true) return null
        candidateUrl=input
        html=fetch(input)
    } else if(isHandle||isChannelId) {
        candidateUrl=if(isChannelId) "https://www.youtube.com/channel/$input" else "https://www.youtube.com/$input"
        html=fetch(candidateUrl!!)
    } else {
        val address="https://www.youtube.com/results?search_query="+URLEncoder.encode(input,"UTF-8")+"&sp=EgIQAg%253D%253D"
        val searchHtml=fetch(address) ?: return null
        // Search results are channelRenderer blocks; isolate each block before reading its own ID/title/avatar.
        val blocks=Regex("""\"channelRenderer\"\s*:\s*\{(.*?)(?=,\"(?:trackingParams|navigationEndpoint|longBylineText)\"|\}\s*,\s*\"(?:channelRenderer|videoRenderer)|$)""",setOf(RegexOption.DOT_MATCHES_ALL)).findAll(searchHtml).toList()
        for(blockMatch in blocks) {
            val block=blockMatch.groupValues[1]
            val id=Regex(""""channelId"\s*:\s*"(UC[A-Za-z0-9_-]{22})"""").find(block)?.groupValues?.get(1) ?: continue
            val title=Regex(""""title"\s*:\s*\{\s*"simpleText"\s*:\s*"((?:\\.|[^"])*)"""").find(block)?.groupValues?.get(1)?.let(::decode).orEmpty()
            val avatar=Regex(""""thumbnails"\s*:\s*\{.*?"url"\s*:\s*"((?:\\.|[^"])*)"""",RegexOption.DOT_MATCHES_ALL).find(block)?.groupValues?.get(1)?.let(::decode).orEmpty()
            if(title.isNotBlank()) {
                candidateUrl="https://www.youtube.com/channel/$id"
                val description=Regex(""""descriptionSnippet"\s*:\s*\{.*?"text"\s*:\s*"((?:\\.|[^"])*)"""",RegexOption.DOT_MATCHES_ALL).find(block)?.groupValues?.get(1)?.let(::decode).orEmpty()
                return ResolvedYouTubeChannel(title,candidateUrl!!,avatar,description)
            }
        }
        // Fallback for alternate YouTube page markup: take the first channel ID, then resolve its own page.
        val id=Regex(""""channelId"\s*:\s*"(UC[A-Za-z0-9_-]{22})"""").find(searchHtml)?.groupValues?.get(1) ?: return null
        candidateUrl="https://www.youtube.com/channel/$id"
        html=fetch(candidateUrl!!)
    }

    val page=html ?: return null
    val canonical=Regex("""<link[^>]+rel=["']canonical["'][^>]+href=["']([^"']+)["']""",RegexOption.IGNORE_CASE).find(page)?.groupValues?.get(1)
    val finalUrl=canonical?.takeIf{it.contains("youtube.com")} ?: candidateUrl ?: return null
    val title=meta(page,"og:title").ifBlank { meta(page,"title") }.ifBlank { input }
    val image=meta(page,"og:image")
    val description=meta(page,"og:description")
    if(title.isBlank()) return null
    return ResolvedYouTubeChannel(title,finalUrl,image,description)
}
