package com.youssef.tv.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Which channels answered the last health check.
 *
 * Only the dead ones are kept: every other channel is either alive or was never checked, and
 * neither needs a row. That keeps the file small enough for an 11,000-entry playlist while still
 * being exact about what it says — a channel is dimmed because it is in this set, nothing else.
 */
data class Health(
    val dead: Set<String> = emptySet(),
    val checkedAt: Long = 0L,
    val checkedCount: Int = 0
) {
    fun isDead(url: String): Boolean = dead.contains(url)
}

class HealthStore(context: Context) {

    private val file = File(context.applicationContext.filesDir, "health.json")

    fun load(): Health = runCatching {
        if (!file.exists()) return Health()
        val root = JSONObject(file.readText())
        val array = root.optJSONArray("dead") ?: JSONArray()
        val dead = HashSet<String>(array.length())
        for (i in 0 until array.length()) {
            val url = array.optString(i)
            if (url.isNotEmpty()) dead.add(url)
        }
        Health(
            dead = dead,
            checkedAt = root.optLong("checkedAt"),
            checkedCount = root.optInt("checkedCount")
        )
    }.getOrDefault(Health())

    fun save(health: Health) {
        val array = JSONArray()
        health.dead.forEach { array.put(it) }
        val root = JSONObject()
            .put("checkedAt", health.checkedAt)
            .put("checkedCount", health.checkedCount)
            .put("dead", array)
        runCatching { file.writeText(root.toString()) }
    }
}
