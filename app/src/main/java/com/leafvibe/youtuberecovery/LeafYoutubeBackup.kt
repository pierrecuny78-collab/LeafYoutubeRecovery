package com.leafvibe.youtuberecovery

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

fun buildLeafYoutubeBackup(context:Context,channels:List<Channel>,categories:List<String>):String {
    val prefs=context.getSharedPreferences("leaf_youtube_recovery",Context.MODE_PRIVATE)
    val channelArray=JSONArray()
    channels.forEach { channel ->
        channelArray.put(JSONObject()
            .put("id",channel.id).put("name",channel.name).put("url",channel.url)
            .put("category",channel.category).put("notes",channel.notes).put("videos",channel.videos)
            .put("playlists",channel.playlists).put("favorite",channel.favorite)
            .put("collection",channel.collection).put("description",channel.description)
            .put("videoFolders",channel.videoFolders).put("avatarUrl",channel.avatarUrl)
            .put("socialLinks",channel.socialLinks))
    }
    val textKeys=listOf("notes_","chapters_","links_","transcript_","translation_","summary_","subtitles_","vocabulary_","video_title_")
    val savedText=JSONObject()
    prefs.all.filterKeys { key -> textKeys.any(key::startsWith) }.forEach { (key,value) ->
        if(value is String) savedText.put(key,value)
    }
    fun setArray(key:String)=JSONArray((prefs.getStringSet(key,emptySet())?:emptySet()).toList())
    return JSONObject()
        .put("format","LeafYoutubeRecovery")
        .put("version",6)
        .put("exportedAt",System.currentTimeMillis())
        .put("categories",JSONArray(categories))
        .put("videoCategories",runCatching{JSONArray(prefs.getString("video_categories","[]")?:"[]")}.getOrDefault(JSONArray()))
        .put("videoLibraryFolders",runCatching{JSONObject(prefs.getString("video_library_folders","{}")?:"{}")}.getOrDefault(JSONObject()))
        .put("homeTools",setArray("home_tools"))
        .put("activeVideoTools",setArray("active_video_tools"))
        .put("channels",channelArray)
        .put("globalVideoPlaylists",runCatching{JSONObject(prefs.getString("global_video_playlists","{}")?:"{}")}.getOrDefault(JSONObject()))
        .put("videoTools",savedText)
        .put("videoFavorites",setArray("video_favorites"))
        .put("videoHistory",setArray("video_history"))
        .put("videoHistoryTimestamps",runCatching{JSONObject(prefs.getString("video_history_timestamps","{}")?:"{}")}.getOrDefault(JSONObject()))
        .put("videoWatchStatuses",runCatching{JSONObject(prefs.getString("video_watch_statuses","{}")?:"{}")}.getOrDefault(JSONObject()))
        .put("videoQueue",setArray("video_queue"))
        .put("videoQueueOrder",JSONArray(LeafQueueStore.read(prefs)))
        .toString(2)
}
