package com.leafvibe.youtuberecovery

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

data class ChannelCatalogRollback(val channels: List<Channel>, val categories: List<String>)

data class ChannelCatalogResult(
    val channels: List<Channel>,
    val categories: List<String>,
    val added: Int,
    val merged: Int,
    val invalid: Int
) {
    val message: String
        get() = "$added nouvelle(s) chaîne(s) ajoutée(s), $merged doublon(s) fusionné(s), $invalid entrée(s) ignorée(s). Tes chaînes et leurs données ont été conservées."
}

/**
 * One-tap import of the bundled public-channel catalogue.
 * Existing user data is snapshotted before merging so the operation can be undone.
 */
object ChannelCatalogImporter {
    private const val PREFS = "leaf_youtube_recovery"
    private const val SNAPSHOT_KEY = "channel_catalog_rollback_json"
    private const val SNAPSHOT_TIME_KEY = "channel_catalog_rollback_time"
    private const val SNAPSHOT_CATEGORIES_KEY = "channel_catalog_rollback_categories"
    private const val DELETE_SNAPSHOT_KEY = "channel_manual_delete_rollback_json"
    private const val DELETE_CATEGORIES_KEY = "channel_manual_delete_rollback_categories"

    fun hasRollback(context: Context): Boolean =
        !context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(SNAPSHOT_KEY, null).isNullOrBlank()

    fun importBundled(
        context: Context,
        current: List<Channel>,
        currentCategories: List<String>
    ): ChannelCatalogResult {
        val root = context.assets.open("youtube_channels_catalogue.json").bufferedReader().use { JSONObject(it.readText()) }
        require(root.optString("format") == "LeafYoutubeRecovery") { "Catalogue non reconnu." }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val snapshot = JSONArray().apply { current.forEach { put(it.toJson()) } }
        prefs.edit()
            .putString(SNAPSHOT_KEY, snapshot.toString())
            .putLong(SNAPSHOT_TIME_KEY, System.currentTimeMillis())
            .putString(SNAPSHOT_CATEGORIES_KEY, JSONArray(currentCategories).toString())
            .apply()

        val byKey = linkedMapOf<String, Channel>()
        var merged = 0
        var added = 0
        var invalid = 0

        current.forEach { channel ->
            val key = identityKey(channel.url, channel.id, channel.name)
            val previous = byKey[key]
            if (previous == null) byKey[key] = channel
            else {
                byKey[key] = merge(previous, channel)
                merged++
            }
        }

        val incoming = root.optJSONArray("channels") ?: JSONArray()
        for (index in 0 until incoming.length()) {
            val item = incoming.optJSONObject(index)
            if (item == null) { invalid++; continue }
            val name = item.optString("name").trim()
            val url = normalizeChannelUrl(item.optString("url"))
            if (name.isBlank() || url == null) { invalid++; continue }
            val channel = Channel(
                id = item.optString("id").ifBlank { "catalog-$index" },
                name = name,
                url = url,
                category = item.optString("category").ifBlank { "Non classées" },
                notes = item.optString("notes"),
                videos = item.optString("videos"),
                playlists = item.optString("playlists"),
                favorite = item.optBoolean("favorite", false),
                collection = item.optString("collection"),
                description = item.optString("description"),
                videoFolders = item.optString("videoFolders", "{}"),
                avatarUrl = item.optString("avatarUrl"),
                socialLinks = item.optString("socialLinks")
            )
            val key = identityKey(channel.url, channel.id, channel.name)
            val previous = byKey[key]
            if (previous == null) {
                byKey[key] = channel
                added++
            } else {
                byKey[key] = merge(previous, channel)
                merged++
            }
        }

        val categories = (currentCategories + (root.optJSONArray("categories")?.toStringList() ?: emptyList()))
            .map { it.trim() }.filter { it.isNotBlank() }.distinct()
        return ChannelCatalogResult(byKey.values.toList(), categories, added, merged, invalid)
    }

    fun restoreLastImport(context: Context): ChannelCatalogRollback? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(SNAPSHOT_KEY, null) ?: return null
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return null
        val restored = (0 until array.length()).mapNotNull { index ->
            runCatching { array.getJSONObject(index).toChannel() }.getOrNull()
        }
        val categoryArray = runCatching { JSONArray(prefs.getString(SNAPSHOT_CATEGORIES_KEY, "[]")) }.getOrDefault(JSONArray())
        val categories = categoryArray.toStringList()
        prefs.edit().remove(SNAPSHOT_KEY).remove(SNAPSHOT_TIME_KEY).remove(SNAPSHOT_CATEGORIES_KEY).apply()
        return ChannelCatalogRollback(restored, categories)
    }

    fun backupBeforeManualDelete(context: Context, channels: List<Channel>, categories: List<String>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(DELETE_SNAPSHOT_KEY, JSONArray().apply { channels.forEach { put(it.toJson()) } }.toString())
            .putString(DELETE_CATEGORIES_KEY, JSONArray(categories).toString())
            .apply()
    }

    fun hasManualDeleteRollback(context: Context): Boolean =
        !context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(DELETE_SNAPSHOT_KEY, null).isNullOrBlank()

    fun restoreLastManualDelete(context: Context): ChannelCatalogRollback? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(DELETE_SNAPSHOT_KEY, null) ?: return null
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return null
        val restored = (0 until array.length()).mapNotNull { index ->
            runCatching { array.getJSONObject(index).toChannel() }.getOrNull()
        }
        val categories = runCatching { JSONArray(prefs.getString(DELETE_CATEGORIES_KEY, "[]")) }.getOrDefault(JSONArray()).toStringList()
        prefs.edit().remove(DELETE_SNAPSHOT_KEY).remove(DELETE_CATEGORIES_KEY).apply()
        return ChannelCatalogRollback(restored, categories)
    }

    fun mergeChannels(first: Channel, second: Channel): Channel = merge(first, second)

    fun mergeChannelJson(first: JSONObject, second: JSONObject): JSONObject =
        merge(first.toChannel(), second.toChannel()).toJson()

    private fun merge(first: Channel, second: Channel): Channel {
        fun combine(a: String, b: String): String =
            (a.lines() + b.lines()).map { it.trim() }.filter { it.isNotBlank() }.distinct().joinToString("\n")
        val folders = runCatching { JSONObject(first.videoFolders) }.getOrDefault(JSONObject())
        runCatching { JSONObject(second.videoFolders) }.getOrDefault(JSONObject()).keys().forEach { key ->
            if (!folders.has(key)) folders.put(key, runCatching { JSONObject(second.videoFolders).optString(key) }.getOrDefault("À classer"))
        }
        val videos = linkedMapOf<String, String>()
        (first.videos.lines() + second.videos.lines()).map { it.trim() }.filter { it.isNotBlank() }.forEach { url ->
            videos.putIfAbsent(videoKey(url), url)
        }
        return first.copy(
            name = first.name.ifBlank { second.name },
            url = normalizeChannelUrl(first.url) ?: second.url,
            category = first.category.ifBlank { second.category },
            notes = combine(first.notes, second.notes),
            videos = videos.values.joinToString("\n"),
            playlists = combine(first.playlists, second.playlists),
            favorite = first.favorite || second.favorite,
            collection = first.collection.ifBlank { second.collection },
            description = first.description.ifBlank { second.description },
            videoFolders = folders.toString(),
            avatarUrl = first.avatarUrl.ifBlank { second.avatarUrl },
            socialLinks = combine(first.socialLinks, second.socialLinks)
        )
    }

    fun identityKey(rawUrl: String, id: String = "", name: String = ""): String {
        val url = normalizeChannelUrl(rawUrl)
        if (url != null) {
            val uri = Uri.parse(url)
            val path = uri.path.orEmpty().trim('/')
            val handle = path.substringBefore('/').takeIf { it.startsWith("@") }
            val channelId = path.takeIf { it.startsWith("channel/UC") }?.substringAfter("channel/")
            return when {
                handle != null -> "handle:" + handle.lowercase()
                channelId != null -> "channel:" + channelId
                else -> "url:" + path.lowercase()
            }
        }
        return id.trim().takeIf { it.isNotBlank() }?.let { "id:$it" }
            ?: "name:" + name.trim().lowercase()
    }

    private fun normalizeChannelUrl(raw: String): String? {
        val value = raw.trim()
        if (value.isBlank()) return null
        if (value.matches(Regex("^UC[A-Za-z0-9_-]{22}$"))) return "https://www.youtube.com/channel/$value"
        val candidate = if (value.startsWith("http://") || value.startsWith("https://")) value else "https://www.youtube.com/" + value.removePrefix("/")
        return runCatching {
            val uri = Uri.parse(candidate)
            val host = uri.host.orEmpty().lowercase()
            val path = uri.path.orEmpty().trim('/')
            val validHost = host == "youtube.com" || host == "www.youtube.com" || host == "m.youtube.com"
            val validPath = path.startsWith("@") || path.startsWith("channel/UC") || path.startsWith("c/") || path.startsWith("user/")
            if (validHost && validPath) "https://www.youtube.com/$path" else null
        }.getOrNull()
    }

    private fun videoKey(raw: String): String {
        val uri = runCatching { Uri.parse(raw) }.getOrNull()
        val path = uri?.path.orEmpty().trim('/').split('/')
        val id = when {
            uri?.host == "youtu.be" -> path.firstOrNull()
            uri?.getQueryParameter("v") != null -> uri.getQueryParameter("v")
            path.firstOrNull() in setOf("shorts", "embed", "live") -> path.getOrNull(1)
            else -> null
        }
        return id?.takeIf { it.matches(Regex("^[A-Za-z0-9_-]{11}$")) }?.let { "yt:$it" }
            ?: "url:" + raw.trim().trimEnd('/').lowercase()
    }

    private fun JSONArray.toStringList(): List<String> =
        (0 until length()).mapNotNull { optString(it).takeIf(String::isNotBlank) }

    private fun Channel.toJson() = JSONObject()
        .put("id", id).put("name", name).put("url", url).put("category", category)
        .put("notes", notes).put("videos", videos).put("playlists", playlists)
        .put("favorite", favorite).put("collection", collection).put("description", description)
        .put("videoFolders", videoFolders).put("avatarUrl", avatarUrl).put("socialLinks", socialLinks)

    private fun JSONObject.toChannel() = Channel(
        optString("id"), optString("name"), optString("url"), optString("category", "Non classées"),
        optString("notes"), optString("videos"), optString("playlists"), optBoolean("favorite"),
        optString("collection"), optString("description"), optString("videoFolders", "{}"),
        optString("avatarUrl"), optString("socialLinks")
    )
}
