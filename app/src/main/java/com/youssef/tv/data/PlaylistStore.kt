package com.youssef.tv.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** What the app keeps on the device: the channels, where they came from, and when. */
data class Playlist(
    val channels: List<Channel> = emptyList(),
    val source: String = "",
    val updatedAt: Long = 0L
) {
    val isEmpty: Boolean get() = channels.isEmpty()
}

/**
 * The playlist and the starred channels, both in app-private storage.
 *
 * A refresh replaces the playlist wholesale; the stars are kept by address, so a channel that
 * disappears from the playlist and comes back later comes back starred.
 */
class PlaylistStore(context: Context) {

    private val app = context.applicationContext
    private val file = File(app.filesDir, "playlist.json")
    private val prefs = app.getSharedPreferences("tv_playlist", Context.MODE_PRIVATE)

    fun load(): Playlist {
        if (!file.exists()) return Playlist()
        return runCatching {
            val root = JSONObject(file.readText())
            val array = root.optJSONArray("channels") ?: JSONArray()
            val channels = ArrayList<Channel>(array.length())
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val url = o.optString("url")
                if (url.isEmpty()) continue
                channels.add(
                    Channel(
                        name = o.optString("name"),
                        url = url,
                        group = o.optString("group"),
                        logo = o.optString("logo").takeIf { it.isNotEmpty() },
                        tvgId = o.optString("tvgId").takeIf { it.isNotEmpty() },
                        index = i
                    )
                )
            }
            Playlist(
                channels = channels,
                source = root.optString("source"),
                updatedAt = root.optLong("updatedAt")
            )
        }.getOrDefault(Playlist())
    }

    fun save(playlist: Playlist) {
        val array = JSONArray()
        playlist.channels.forEach { c ->
            array.put(
                JSONObject()
                    .put("name", c.name)
                    .put("url", c.url)
                    .put("group", c.group)
                    .put("logo", c.logo ?: "")
                    .put("tvgId", c.tvgId ?: "")
            )
        }
        val root = JSONObject()
            .put("source", playlist.source)
            .put("updatedAt", playlist.updatedAt)
            .put("channels", array)
        runCatching { file.writeText(root.toString()) }
    }

    fun favorites(): Set<String> = prefs.getStringSet(KEY_FAVORITES, emptySet()) ?: emptySet()

    fun setFavorites(keys: Set<String>) {
        prefs.edit().putStringSet(KEY_FAVORITES, keys).apply()
    }

    private companion object {
        const val KEY_FAVORITES = "favorites"
    }
}
