package com.leafvibe.youtuberecovery

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

data class LeafBackupImportResult(
    val filesRead:Int,
    val filesSkipped:Int,
    val channelsAdded:Int,
    val videosMerged:Int,
    val message:String,
    val channels:List<Channel>,
    val categories:List<String>
)

/**
 * Imports multiple LeafYoutubeRecovery JSON exports and ZIP archives.
 * Existing data wins for scalar fields; list-like data is merged without duplicates.
 */
object LeafBackupImporter {
    fun import(context:Context, uris:List<Uri>):LeafBackupImportResult {
        val prefs=context.getSharedPreferences("leaf_youtube_recovery",Context.MODE_PRIVATE)
        val seen=(prefs.getStringSet("backup_import_sha256",emptySet())?:emptySet()).toMutableSet()
        val payloads=mutableListOf<Pair<String,ByteArray>>()
        var skipped=0
        uris.forEach { uri ->
            val bytes=runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            if(bytes==null){skipped++;return@forEach}
            val digest=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
            if(!seen.add(digest)){skipped++;return@forEach}
            val name=uri.lastPathSegment.orEmpty().lowercase()
            if(name.endsWith(".zip") || bytes.take(4).toByteArray().contentEquals(byteArrayOf(0x50,0x4b,0x03,0x04))) {
                runCatching {
                    ZipInputStream(bytes.inputStream()).use { zip ->
                        while(true) {
                            val entry=zip.nextEntry ?: break
                            if(!entry.isDirectory && entry.name.endsWith(".json",true)) {
                                val out=ByteArrayOutputStream()
                                zip.copyTo(out)
                                payloads += entry.name to out.toByteArray()
                            }
                            zip.closeEntry()
                        }
                    }
                }.onFailure { skipped++ }
            } else payloads += (uri.lastPathSegment ?: "backup.json") to bytes
        }
        var filesRead=0
        var channelsAdded=0
        var videosMerged=0
        val currentChannels=readArray(prefs.getString("channels","[]"))
        val channelByKey=linkedMapOf<String,JSONObject>()
        for(i in 0 until currentChannels.length()) {
            val item=currentChannels.optJSONObject(i) ?: continue
            channelByKey[channelKey(item)]=JSONObject(item.toString())
        }
        val videoCategorySet=linkedSetOf<String>().apply { readArray(prefs.getString("video_categories","[]")).let { a -> for(i in 0 until a.length()) a.optString(i).takeIf{it.isNotBlank()}?.let(::add) } }
        if(videoCategorySet.isEmpty()) videoCategorySet.addAll(listOf("À classer","À regarder","À revoir","Favoris","Tutoriels","Musique","Divertissement","Jeux vidéo","Autres"))
        val categorySet=linkedSetOf<String>().apply {
            readArray(prefs.getString("categories","[]")).let { a -> for(i in 0 until a.length()) a.optString(i).takeIf{it.isNotBlank()}?.let(::add) }
        }
        val importedFavorites=linkedSetOf<String>().apply{addAll(prefs.getStringSet("video_favorites",emptySet())?:emptySet())}
        val importedHistory=linkedSetOf<String>().apply{addAll(prefs.getStringSet("video_history",emptySet())?:emptySet())}
        val importedQueue=linkedSetOf<String>().apply{addAll(prefs.getStringSet("video_queue",emptySet())?:emptySet())}
        val importedToolValues=mutableMapOf<String,String>()
        val times=JSONObject(prefs.getString("video_history_timestamps","{}")?:"{}")
        val statuses=JSONObject(prefs.getString("video_watch_statuses","{}")?:"{}")
        val playlists=runCatching{JSONObject(prefs.getString("global_video_playlists","{}")?:"{}")}.getOrDefault(JSONObject())

        payloads.forEach { (_,bytes) ->
            val root=runCatching{JSONObject(bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF"))}.getOrNull()
            if(root==null || (!root.has("channels") && !root.has("format") && !root.has("sites") && !root.has("favorites"))) { skipped++;return@forEach }
            filesRead++
            val array=root.optJSONArray("channels") ?: JSONArray()
            for(i in 0 until array.length()) {
                val incoming=array.optJSONObject(i) ?: continue
                val key=channelKey(incoming)
                val old=channelByKey[key]
                if(old==null) { channelByKey[key]=JSONObject(incoming.toString());channelsAdded++ }
                else {
                    val merged=JSONObject(old.toString())
                    listOf("videos","playlists","socialLinks","notes").forEach { field ->
                        val values=(old.optString(field).lines()+incoming.optString(field).lines()).map{it.trim()}.filter{it.isNotBlank()}.distinct()
                        if(values.isNotEmpty()) merged.put(field,values.joinToString("\n"))
                    }
                    listOf("description","avatarUrl","collection").forEach { field -> if(merged.optString(field).isBlank() && incoming.optString(field).isNotBlank()) merged.put(field,incoming.optString(field)) }
                    if(incoming.optBoolean("favorite")) merged.put("favorite",true)
                    val oldFolders=runCatching{JSONObject(old.optString("videoFolders","{}"))}.getOrDefault(JSONObject())
                    val newFolders=runCatching{JSONObject(incoming.optString("videoFolders","{}"))}.getOrDefault(JSONObject())
                    newFolders.keys().forEach { if(!oldFolders.has(it)) oldFolders.put(it,newFolders.optString(it)) }
                    merged.put("videoFolders",oldFolders.toString())
                    channelByKey[key]=merged
                }
                videosMerged += incoming.optString("videos").lines().count{it.isNotBlank()}
            }
            root.optJSONArray("categories")?.let { a -> for(i in 0 until a.length()) a.optString(i).takeIf{it.isNotBlank()}?.let(categorySet::add) }
            root.optJSONArray("videoCategories")?.let { a -> for(i in 0 until a.length()) a.optString(i).takeIf{it.isNotBlank()}?.let(videoCategorySet::add) }
            listOf("videoFavorites" to importedFavorites,"videoHistory" to importedHistory,"videoQueue" to importedQueue).forEach { (field,target) ->
                root.optJSONArray(field)?.let{a->for(i in 0 until a.length()) a.optString(i).takeIf{it.isNotBlank()}?.let(target::add)}
            }
            root.optJSONObject("videoHistoryTimestamps")?.let { incoming -> incoming.keys().forEach { k -> if(incoming.optLong(k)>times.optLong(k)) times.put(k,incoming.optLong(k)) } }
            root.optJSONObject("videoWatchStatuses")?.let { incoming -> incoming.keys().forEach { k -> if(!statuses.has(k)) statuses.put(k,incoming.optString(k)) } }
            root.optJSONObject("videoTools")?.let { incoming -> incoming.keys().forEach{k->if(!prefs.contains(k) && !importedToolValues.containsKey(k)) importedToolValues[k]=incoming.optString(k)} }
            val incomingPlaylists=root.optJSONObject("globalVideoPlaylists") ?: runCatching{JSONObject(root.optString("globalVideoPlaylists","{}"))}.getOrNull()
            incomingPlaylists?.keys()?.forEach { name ->
                val all=((playlists.optJSONArray(name)?.let{a->(0 until a.length()).map{a.optString(it)}}?:emptyList())+
                    (incomingPlaylists.optJSONArray(name)?.let{a->(0 until a.length()).map{a.optString(it)}}?:emptyList())).filter{it.isNotBlank()}.distinct()
                playlists.put(name,JSONArray(all))
            }
        }
        val outChannels=JSONArray()
        channelByKey.values.forEach{outChannels.put(it)}
        prefs.edit()
            .putString("channels",outChannels.toString())
            .putString("categories",JSONArray(categorySet.toList()).toString())
            .putString("video_categories",JSONArray(videoCategorySet.toList()).toString())
            .putStringSet("video_favorites",importedFavorites)
            .putStringSet("video_history",importedHistory)
            .putStringSet("video_queue",importedQueue)
            .putString("video_history_timestamps",times.toString())
            .putString("video_watch_statuses",statuses.toString())
            .putString("global_video_playlists",playlists.toString())
            .putStringSet("backup_import_sha256",seen)
            .also { editor -> importedToolValues.forEach { (key,value) -> editor.putString(key,value) } }
            .apply()
        val message="$filesRead fichier(s) importé(s), $skipped ignoré(s), $channelsAdded nouvelle(s) chaîne(s)."
        val decoded=channelByKey.values.map { o -> Channel(o.optString("id"),o.optString("name"),o.optString("url"),o.optString("category","Non classées"),o.optString("notes"),o.optString("videos"),o.optString("playlists"),o.optBoolean("favorite"),o.optString("collection"),o.optString("description"),o.optString("videoFolders","{}"),o.optString("avatarUrl"),o.optString("socialLinks")) }
        return LeafBackupImportResult(filesRead,skipped,channelsAdded,videosMerged,message,decoded,categorySet.toList())
    }

    private fun readArray(value:String?):JSONArray=runCatching{JSONArray(value?: "[]")}.getOrDefault(JSONArray())
    private fun channelKey(o:JSONObject):String {
        val url=o.optString("url").trim().lowercase()
        val id=o.optString("id").trim()
        return when { url.isNotBlank()->url; id.isNotBlank()->id; else->o.optString("name").trim().lowercase() }
    }
}
