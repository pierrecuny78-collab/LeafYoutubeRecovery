package com.leafvibe.youtuberecovery

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class ResolvedYouTubeChannel(val name:String,val url:String,val avatarUrl:String,val description:String)

fun resolveYouTubeChannel(query:String):ResolvedYouTubeChannel? {
    fun fetch(address:String):String? = runCatching {
        val connection=URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout=9000
        connection.readTimeout=12000
        connection.setRequestProperty("User-Agent","Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
        connection.setRequestProperty("Accept-Language","fr-FR,fr;q=0.9,en;q=0.8")
        try { connection.inputStream.bufferedReader().use{it.readText()} } finally { connection.disconnect() }
    }.getOrNull()
    fun decode(value:String)=value.replace("&amp;","&").replace("&quot;","\"").replace("&#39;","'").replace("&lt;","<").replace("&gt;",">").replace("\\u0026","&").replace("\\/","/")
    fun meta(html:String,key:String):String {
        for(match in Regex("<meta[^>]+>",RegexOption.IGNORE_CASE).findAll(html)){
            val tag=match.value
            val property=Regex("""(?:property|name)=["']([^"']+)["']""",RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1)
            if(property.equals(key,true)) return decode(Regex("""content=["']([^"']*)["']""",RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1).orEmpty())
        }
        return ""
    }
    var channelUrl=query.trim()
    if(!channelUrl.startsWith("http",true)){
        val search=fetch("https://www.youtube.com/results?search_query="+URLEncoder.encode(channelUrl,"UTF-8")) ?: return null
        val id=Regex(""""channelRenderer":\{.{0,12000}?"channelId":"(UC[A-Za-z0-9_-]{22})"""",setOf(RegexOption.DOT_MATCHES_ALL)).find(search)?.groupValues?.get(1)
            ?: Regex("""https://www.youtube.com/channel/(UC[A-Za-z0-9_-]{22})""").find(search)?.groupValues?.get(1)
            ?: return null
        channelUrl="https://www.youtube.com/channel/$id"
    } else {
        val uri=runCatching{java.net.URI(channelUrl)}.getOrNull()
        if(uri?.host?.contains("youtube.com",true)!=true)return null
    }
    val html=fetch(channelUrl) ?: return null
    val canonical=Regex("""<link[^>]+rel=["']canonical["'][^>]+href=["']([^"']+)["']""",RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)
    val finalUrl=canonical?.takeIf{it.contains("youtube.com")} ?: channelUrl
    val title=meta(html,"og:title").ifBlank { query.trim() }
    val image=meta(html,"og:image")
    val description=meta(html,"og:description")
    if(title.isBlank() || image.isBlank()) return null
    return ResolvedYouTubeChannel(title,finalUrl,image,description)
}
