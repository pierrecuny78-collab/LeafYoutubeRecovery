package com.leafvibe.youtuberecovery

import android.content.SharedPreferences
import org.json.JSONArray

/**
 * Ordered, persistent LeafQueue. The old Set-based key is kept in sync
 * so older app builds can still read the queue.
 */
object LeafQueueStore {
    private const val ORDER_KEY = "video_queue_order"
    private const val LEGACY_KEY = "video_queue"

    fun read(prefs: SharedPreferences): List<String> {
        val raw = prefs.getString(ORDER_KEY, null)
        val ordered = raw?.let { value ->
            runCatching {
                val array = JSONArray(value)
                (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }.distinct()
            }.getOrNull()
        }
        if (ordered != null) return ordered
        val migrated = (prefs.getStringSet(LEGACY_KEY, emptySet()) ?: emptySet()).toList().sorted()
        write(prefs, migrated)
        return migrated
    }

    fun write(prefs: SharedPreferences, items: List<String>) {
        val clean = items.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        prefs.edit()
            .putString(ORDER_KEY, JSONArray(clean).toString())
            .putStringSet(LEGACY_KEY, clean.toSet())
            .apply()
    }

    fun add(prefs: SharedPreferences, id: String): List<String> {
        val current = read(prefs)
        if (id.isBlank() || id in current) return current
        return (current + id).also { write(prefs, it) }
    }

    fun remove(prefs: SharedPreferences, id: String): List<String> =
        read(prefs).filterNot { it == id }.also { write(prefs, it) }

    fun move(prefs: SharedPreferences, id: String, offset: Int): List<String> {
        val current = read(prefs).toMutableList()
        val from = current.indexOf(id)
        val to = from + offset
        if (from < 0 || to !in current.indices) return current
        val item = current.removeAt(from)
        current.add(to, item)
        write(prefs, current)
        return current
    }

    fun clear(prefs: SharedPreferences) = write(prefs, emptyList())
}
