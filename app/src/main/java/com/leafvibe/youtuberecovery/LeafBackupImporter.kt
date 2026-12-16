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
            if(digest in seen){skipped++;return@forEach}
            val name=uri.lastPathSegment.orEmpty().lowercase()
            val before=payloads.size
            fun addSupportedPayload(fileName:String,payload:ByteArray) {
                val json=runCatching{JSONObject(payload.toString(Charsets.UTF_8).removePrefix("\uFEFF"))}.getOrNull()
                if(json!=null && json.has("channels") && (json.optString("format").isBlank() || json.optString("format")=="LeafYoutubeRecovery")) payloads += fileName to payload else skipped++
            }
            if(name.endsWith(".zip") || bytes.take(4).toByteArray().contentEquals(byteArrayOf(0x50,0x4b,0x03,0x04))) {
                runCatching {
                    ZipInputStream(bytes.inputStream()).use { zip ->
                        while(true) {
                            val entry=zip.nextEntry ?: break
                            if(!entry.isDirectory && entry.name.endsWith(".json",true)) {
                                val out=ByteArrayOutputStream()
                                zip.copyTo(out)
                                addSupportedPayload(entry.name,out.toByteArray())
                            }
                            zip.closeEntry()
                        }
                    }
                }.onFailure { skipped++ }
            } else addSupportedPayload(uri.lastPathSegment ?: "backup.json",bytes)
            if(payloads.size>before) seen.add(digest)
        }
        var filesRead=0
        var channelsAdded=0
        var videosMerged=0
        val currentChannels=readArray(prefs.getString("channels","[]"))
        val channelByKey=linkedMapOf<String,JSONObject>()
        for(i in 0 until currentChannels.length()) {
            val item=currentChannels.optJSONObject(i) ?: continue
            val key = channelKey(item)
            val previous = channelByKey[key]
            channelByKey[key] = if (previous == null) JSONObject(item.toString())
                else ChannelCatalogImporter.mergeChannelJson(previous, item)
        }
        val videoCategorySet=linkedSetOf<String>().apply { readArray(prefs.getString("video_categories","[]")).let { a -> for(i in 0 until a.length()) a.optString(i).takeIf{it.isNotBlank()}?.let(::add) } }
        if(videoCategorySet.isEmpty()) videoCategorySet.addAll(listOf("À classer","À regarder","À revoir","Favoris","Tutoriels","Musique","Divertissement","Jeux vidéo","Autres"))
        val categorySet=linkedSetOf<String>().apply {
            readArray(prefs.getString("categories","[]")).let { a -> for(i in 0 until a.length()) a.optString(i).takeIf{it.isNotBlank()}?.let(::add) }
        }
        val importedFavorites=linkedSetOf<String>().apply{addAll(prefs.getStringSet("video_favorites",emptySet())?:emptySet())}
        val importedHistory=linkedSetOf<String>().apply{addAll(prefs.getStringSet("video_history",emptySet())?:emptySet())}
        val importedQueue=linkedSetOf<String>().apply{addAll(LeafQueueStore.read(prefs))}
        val importedToolValues=mutableMapOf<String,String>()
        val times=JSONObject(prefs.getString("video_history_timestamps","{}")?:"{}")
        val statuses=JSONObject(prefs.getString("video_watch_statuses","{}")?:"{}")
        val playlists=runCatching{JSONObject(prefs.getString("global_video_playlists","{}")?:"{}")}.getOrDefault(JSONObject())
        val standaloneFolders=runCatching{JSONObject(prefs.getString("video_library_folders","{}")?:"{}")}.getOrDefault(JSONObject())
        val homeTools=(prefs.getStringSet("home_tools",emptySet())?:emptySet()).toMutableSet()
        val activeVideoTools=(prefs.getStringSet("active_video_tools",emptySet())?:emptySet()).toMutableSet()

        payloads.forEach { (_,bytes) ->
            val root=runCatching{JSONObject(bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF"))}.getOrNull()
            if(root==null || !root.has("channels") || (root.optString("format").isNotBlank() && root.optString("format")!="LeafYoutubeRecovery")) { skipped++;return@forEach }
            filesRead++
            val array=root.optJSONArray("channels") ?: JSONArray()
            for(i in 0 until array.length()) {
                val incoming=array.optJSONObject(i) ?: continue
                val key=channelKey(incoming)
                val old=channelByKey[key]
                val videoMerge=mergeVideoLines(old?.optString("videos").orEmpty(),incoming.optString("videos"))
                if(old==null) {
                    val fresh=JSONObject(incoming.toString()).put("videos",videoMerge.first)
                    channelByKey[key]=fresh
                    channelsAdded++
                } else {
                    val merged=JSONObject(old.toString())
                    listOf("playlists","socialLinks","notes").forEach { field ->
                        val values=(old.optString(field).lines()+incoming.optString(field).lines()).map{it.trim()}.filter{it.isNotBlank()}.distinct()
                        if(values.isNotEmpty()) merged.put(field,values.joinToString("\n"))
                    }
                    merged.put("videos",videoMerge.first)
                    listOf("description","avatarUrl","collection").forEach { field -> if(merged.optString(field).isBlank() && incoming.optString(field).isNotBlank()) merged.put(field,incoming.optString(field)) }
                    if(incoming.optBoolean("favorite")) merged.put("favorite",true)
                    val oldFolders=runCatching{JSONObject(old.optString("videoFolders","{}"))}.getOrDefault(JSONObject())
                    val newFolders=runCatching{JSONObject(incoming.optString("videoFolders","{}"))}.getOrDefault(JSONObject())
                    newFolders.keys().forEach { if(!oldFolders.has(it)) oldFolders.put(it,newFolders.optString(it)) }
                    merged.put("videoFolders",oldFolders.toString())
                    channelByKey[key]=merged
                }
                videosMerged += videoMerge.second
            }
            root.optJSONArray("categories")?.let { a -> for(i in 0 until a.length()) a.optString(i).takeIf{it.isNotBlank()}?.let(categorySet::add) }
            root.optJSONArray("videoCategories")?.let { a -> for(i in 0 until a.length()) a.optString(i).takeIf{it.isNotBlank()}?.let(videoCategorySet::add) }
            listOf("videoFavorites" to importedFavorites,"videoHistory" to importedHistory).forEach { (field,target) ->
                root.optJSONArray(field)?.let{a->for(i in 0 until a.length()) a.optString(i).takeIf{it.isNotBlank()}?.let(target::add)}
            }
            root.optJSONArray("videoQueueOrder")?.let{a->for(i in 0 until a.length()) a.optString(i).takeIf{it.isNotBlank()}?.let(importedQueue::add)}
            root.optJSONArray("videoQueue")?.let{a->for(i in 0 until a.length()) a.optString(i).takeIf{it.isNotBlank()}?.let(importedQueue::add)}
            root.optJSONObject("videoHistoryTimestamps")?.let { incoming -> incoming.keys().forEach { k -> if(incoming.optLong(k)>times.optLong(k)) times.put(k,incoming.optLong(k)) } }
            root.optJSONObject("videoWatchStatuses")?.let { incoming -> incoming.keys().forEach { k -> if(!statuses.has(k)) statuses.put(k,incoming.optString(k)) } }
            root.optJSONObject("videoTools")?.let { incoming -> incoming.keys().forEach{k->if(!prefs.contains(k) && !importedToolValues.containsKey(k)) importedToolValues[k]=incoming.optString(k)} }
            root.optJSONObject("videoLibraryFolders")?.let{incoming->incoming.keys().forEach{k->if(!standaloneFolders.has(k))standaloneFolders.put(k,incoming.optString(k,"À classer"))}}
            root.optJSONArray("homeTools")?.let{a->for(i in 0 until a.length())a.optString(i).takeIf{it.isNotBlank()}?.let(homeTools::add)}
            root.optJSONArray("activeVideoTools")?.let{a->activeVideoTools.clear();for(i in 0 until a.length())a.optString(i).takeIf{it.isNotBlank()}?.let(activeVideoTools::add)}
            val incomingPlaylists=root.optJSONObject("globalVideoPlaylists") ?: runCatching{JSONObject(root.optString("globalVideoPlaylists","{}"))}.getOrNull()
            incomingPlaylists?.keys()?.forEach { name ->
                val all=mergeVideoLines(
                    (playlists.optJSONArray(name)?.let{a->(0 until a.length()).map{a.optString(it)}.joinToString("\n")}?: ""),
                    (incomingPlaylists.optJSONArray(name)?.let{a->(0 until a.length()).map{a.optString(it)}.joinToString("\n")}?: "")
                ).first.lines().filter{it.isNotBlank()}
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
            .putString("video_queue_order",JSONArray(importedQueue.toList()).toString())
            .putString("video_history_timestamps",times.toString())
            .putString("video_watch_statuses",statuses.toString())
            .putString("global_video_playlists",playlists.toString())
            .putString("video_library_folders",standaloneFolders.toString())
            .putStringSet("home_tools",homeTools)
            .putStringSet("active_video_tools",activeVideoTools)
            .putStringSet("backup_import_sha256",seen)
            .also { editor -> importedToolValues.forEach { (key,value) -> editor.putString(key,value) } }
            .apply()
        val message="$filesRead fichier(s) importé(s), $skipped ignoré(s), $channelsAdded nouvelle(s) chaîne(s)."
        val decoded=channelByKey.values.map { o -> Channel(o.optString("id"),o.optString("name"),o.optString("url"),o.optString("category","Non classées"),o.optString("notes"),o.optString("videos"),o.optString("playlists"),o.optBoolean("favorite"),o.optString("collection"),o.optString("description"),o.optString("videoFolders","{}"),o.optString("avatarUrl"),o.optString("socialLinks")) }
        return LeafBackupImportResult(filesRead,skipped,channelsAdded,videosMerged,message,decoded,categorySet.toList())
    }

    fun importJson(context:Context,jsonText:String,currentChannels:List<Channel>,currentCategories:List<String>):LeafBackupImportResult {
        val root=JSONObject(jsonText.trim().removePrefix("\uFEFF"))
        require(root.optString("format")=="LeafYoutubeRecovery" && root.has("channels")) { "Ce fichier n’est pas une sauvegarde LeafYoutubeRecovery." }
        val prefs=context.getSharedPreferences("leaf_youtube_recovery",Context.MODE_PRIVATE)
        fun key(c:Channel)=ChannelCatalogImporter.identityKey(c.url,c.id,c.name)
        val merged=linkedMapOf<String,Channel>()
        currentChannels.forEach{channel->
            val channelKey = key(channel)
            val previous = merged[channelKey]
            merged[channelKey] = if(previous==null) channel else ChannelCatalogImporter.mergeChannels(previous,channel)
        }
        var added=0
        var mergedCount=0
        val array=root.optJSONArray("channels") ?: JSONArray()
        for(i in 0 until array.length()) {
            val o=array.optJSONObject(i) ?: continue
            val incoming=Channel(o.optString("id").ifBlank{System.currentTimeMillis().toString()+i},o.optString("name"),o.optString("url"),o.optString("category","Non classées"),o.optString("notes"),o.optString("videos"),o.optString("playlists"),o.optBoolean("favorite"),o.optString("collection"),o.optString("description"),o.optString("videoFolders","{}"),o.optString("avatarUrl"),o.optString("socialLinks"))
            val k=key(incoming)
            val old=merged[k]
            if(old==null){merged[k]=incoming.copy(videos=mergeVideoLines("",incoming.videos).first);added++}else{
                fun combine(a:String,b:String)= (a.lines()+b.lines()).map{it.trim()}.filter{it.isNotBlank()}.distinct().joinToString("\n")
                val videoMerge=mergeVideoLines(old.videos,incoming.videos)
                val folders=runCatching{JSONObject(old.videoFolders)}.getOrDefault(JSONObject())
                runCatching{JSONObject(incoming.videoFolders)}.getOrDefault(JSONObject()).keys().forEach{if(!folders.has(it))folders.put(it,runCatching{JSONObject(incoming.videoFolders).optString(it)}.getOrDefault("À classer"))}
                merged[k]=old.copy(
                    notes=combine(old.notes,incoming.notes),videos=videoMerge.first,
                    playlists=combine(old.playlists,incoming.playlists),socialLinks=combine(old.socialLinks,incoming.socialLinks),
                    favorite=old.favorite||incoming.favorite,
                    collection=old.collection.ifBlank{incoming.collection},
                    description=old.description.ifBlank{incoming.description},
                    avatarUrl=old.avatarUrl.ifBlank{incoming.avatarUrl},
                    videoFolders=folders.toString()
                )
                mergedCount+=videoMerge.second
            }
        }
        val incomingCategories=root.optJSONArray("categories")?.let{a->(0 until a.length()).map{a.optString(it)}}?:emptyList()
        val categories=(currentCategories+incomingCategories).filter{it.isNotBlank()}.distinct()
        val videoCategories=linkedSetOf<String>().apply{
            readArray(prefs.getString("video_categories","[]")).let{for(i in 0 until it.length())it.optString(i).takeIf{v->v.isNotBlank()}?.let(::add)}
            root.optJSONArray("videoCategories")?.let{for(i in 0 until it.length())it.optString(i).takeIf{v->v.isNotBlank()}?.let(::add)}
            if(isEmpty())addAll(listOf("À classer","À regarder","À revoir","Favoris","Tutoriels","Musique","Divertissement","Jeux vidéo","Autres"))
            if(!contains("À classer"))add("À classer")
        }
        fun mergedSet(prefKey:String,jsonKey:String):Set<String> {
            val values=(prefs.getStringSet(prefKey,emptySet())?:emptySet()).toMutableSet()
            root.optJSONArray(jsonKey)?.let{for(i in 0 until it.length())it.optString(i).takeIf{v->v.isNotBlank()}?.let(values::add)}
            return values
        }
        val favorites=mergedSet("video_favorites","videoFavorites")
        val history=mergedSet("video_history","videoHistory")
        val queue=mergedSet("video_queue","videoQueue")
        val orderedQueue=linkedSetOf<String>().apply { addAll(LeafQueueStore.read(prefs)); root.optJSONArray("videoQueueOrder")?.let{a->for(i in 0 until a.length()) a.optString(i).takeIf{it.isNotBlank()}?.let(::add)}; addAll(queue) }
        val times=runCatching{JSONObject(prefs.getString("video_history_timestamps","{}")?:"{}")}.getOrDefault(JSONObject())
        root.optJSONObject("videoHistoryTimestamps")?.let{incoming->incoming.keys().forEach{k->if(incoming.optLong(k)>times.optLong(k))times.put(k,incoming.optLong(k))}}
        val statuses=runCatching{JSONObject(prefs.getString("video_watch_statuses","{}")?:"{}")}.getOrDefault(JSONObject())
        root.optJSONObject("videoWatchStatuses")?.let{incoming->incoming.keys().forEach{k->if(!statuses.has(k))statuses.put(k,incoming.optString(k))}}
        val playlists=runCatching{JSONObject(prefs.getString("global_video_playlists","{}")?:"{}")}.getOrDefault(JSONObject())
        val standaloneFolders=runCatching{JSONObject(prefs.getString("video_library_folders","{}")?:"{}")}.getOrDefault(JSONObject())
        root.optJSONObject("videoLibraryFolders")?.let{incoming->incoming.keys().forEach{k->if(!standaloneFolders.has(k))standaloneFolders.put(k,incoming.optString(k,"À classer"))}}
        val homeTools=(prefs.getStringSet("home_tools",emptySet())?:emptySet()).toMutableSet()
        val activeVideoTools=(prefs.getStringSet("active_video_tools",emptySet())?:emptySet()).toMutableSet()
        root.optJSONArray("activeVideoTools")?.let{a->activeVideoTools.clear();for(i in 0 until a.length())a.optString(i).takeIf{it.isNotBlank()}?.let(activeVideoTools::add)}
        root.optJSONArray("homeTools")?.let{a->for(i in 0 until a.length())a.optString(i).takeIf{it.isNotBlank()}?.let(homeTools::add)}
        root.optJSONObject("globalVideoPlaylists")?.let{incoming->incoming.keys().forEach{name->
            val urls=mergeVideoLines(
                (0 until (playlists.optJSONArray(name)?.length()?:0)).map{playlists.optJSONArray(name)!!.optString(it)}.joinToString("\n"),
                (0 until (incoming.optJSONArray(name)?.length()?:0)).map{incoming.optJSONArray(name)!!.optString(it)}.joinToString("\n")
            ).first.lines().filter{it.isNotBlank()}
            playlists.put(name,JSONArray(urls))
        }}
        val editor=prefs.edit().putString("video_categories",JSONArray(videoCategories.toList()).toString())
            .putStringSet("video_favorites",favorites).putStringSet("video_history",history).putStringSet("video_queue",orderedQueue)
            .putString("video_queue_order",JSONArray(orderedQueue.toList()).toString())
            .putString("video_history_timestamps",times.toString()).putString("video_watch_statuses",statuses.toString())
            .putString("global_video_playlists",playlists.toString())
            .putString("video_library_folders",standaloneFolders.toString())
            .putStringSet("home_tools",homeTools)
            .putStringSet("active_video_tools",activeVideoTools)
        root.optJSONObject("videoTools")?.let{tools->
            val allowed=listOf("notes_","chapters_","links_","transcript_","translation_","summary_","subtitles_","vocabulary_","video_title_")
            tools.keys().forEach{k->if(allowed.any{k.startsWith(it)} && !prefs.contains(k))editor.putString(k,tools.optString(k))}
        }
        editor.apply()
        return LeafBackupImportResult(1,0,added,mergedCount,"Sauvegarde importée : $added nouvelle(s) chaîne(s), vidéos fusionnées et données associées conservées.",merged.values.toList(),categories)
    }


    /** Keep the first URL for each YouTube video ID, even when URL formats differ. */
    private fun mergeVideoLines(existing:String,incoming:String):Pair<String,Int> {
        val seen=linkedSetOf<String>()
        val kept=mutableListOf<String>()
        var added=0
        existing.lines().map{it.trim()}.filter{it.isNotBlank()}.forEach { url ->
            if(seen.add(videoIdentityKey(url))) kept.add(url)
        }
        incoming.lines().map{it.trim()}.filter{it.isNotBlank()}.forEach { url ->
            if(seen.add(videoIdentityKey(url))) { kept.add(url); added++ }
        }
        return kept.joinToString("\n") to added
    }

    private fun videoIdentityKey(raw:String):String {
        val value=raw.trim()
        if(value.matches(Regex("^[A-Za-z0-9_-]{11}$"))) return "yt:$value"
        val uri=runCatching{android.net.Uri.parse(if(value.startsWith("http://",true)||value.startsWith("https://",true)) value else "https://$value")}.getOrNull()
        val host=uri?.host.orEmpty().lowercase()
        val path=uri?.path.orEmpty().trim('/').split('/').filter{it.isNotBlank()}
        val id=when {
            host=="youtu.be" || host.endsWith(".youtu.be") -> path.firstOrNull()
            path.firstOrNull() in setOf("embed","shorts","live","v") -> path.getOrNull(1)
            else -> uri?.getQueryParameter("v")
        }?.takeIf{it.matches(Regex("^[A-Za-z0-9_-]{11}$"))}
        return id?.let{"yt:$it"} ?: "url:"+value.trimEnd('/').lowercase()
    }

    private fun readArray(array:JSONArray?):JSONArray=array ?: JSONArray()
    private fun readArray(value:String?):JSONArray=runCatching{JSONArray(value?: "[]")}.getOrDefault(JSONArray())
    private fun channelKey(o:JSONObject):String =
        ChannelCatalogImporter.identityKey(o.optString("url"),o.optString("id"),o.optString("name"))
}
