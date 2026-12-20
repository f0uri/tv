package com.youssef.tv.data

/**
 * One line of an M3U playlist, after the file has been read.
 *
 * [group] is the EXTINF `group-title`, or the `#EXTGRP` that applies to it, or empty when the
 * playlist names no group. [index] is the channel's position in the playlist: it is what the app
 * remembers when a channel is starred, so a refresh that reorders the list keeps the stars on
 * the right channels only when the address is the same — which is why the address is the key.
 */
data class Channel(
    val name: String,
    val url: String,
    val group: String = "",
    val logo: String? = null,
    val tvgId: String? = null,
    val index: Int = 0
) {
    /** Stable identity: the address, without the trailing whitespace playlists sometimes carry. */
    val key: String get() = url.trim()
}

/**
 * Reads M3U / M3U8 playlists.
 *
 * The format has one rule and a pile of local habits: an `#EXTINF` line describes the entry that
 * follows it, `#EXTGRP` sets the group for everything after it, and a line that is neither a
 * comment nor blank is the address. Every playlist in the wild also carries at least one of: a
 * byte-order mark, CRLF endings, attributes nobody uses, and `#EXTVLCOPT` lines wedged between
 * the description and the address.
 */
object M3uParser {

    private val ATTR = Regex("""([A-Za-z0-9_-]+)\s*=\s*"([^"]*)"""")
    private val ATTR_BARE = Regex("""([A-Za-z0-9_-]+)\s*=\s*([^\s,]+)""")
    private val ADDRESS = Regex("""^(https?|rtmp|rtmps|rtsp|udp|rtp|mms)://""", RegexOption.IGNORE_CASE)

    /**
     * True when the body carries the format's own markers. A web page, an error document or a
     * redirect stub is not a playlist, and saying so is more useful than blaming the connection.
     */
    fun looksLikePlaylist(text: String): Boolean {
        val head = text.removePrefix("\uFEFF").trimStart()
        return head.contains("#EXTM3U", ignoreCase = true) || head.contains("#EXTINF", ignoreCase = true)
    }

    fun parse(text: String): List<Channel> {
        // A byte-order mark at the head is part of the first line otherwise, and the playlist's
        // first entry silently loses its name.
        val clean = text.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val out = ArrayList<Channel>()
        val seen = HashSet<String>()
        var pending: Pending? = null
        var extGroup: String = ""

        for (raw in clean.split('\n')) {
            val line = raw.trim()
            if (line.isEmpty()) continue

            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    pending = readExtInf(line)
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    extGroup = line.substringAfter(':').trim()
                }
                // #EXTM3U, #EXTVLCOPT, #EXT-X-* and every other directive describe the file or
                // the next entry; none of them is an address.
                line.startsWith("#") -> Unit
                ADDRESS.containsMatchIn(line) -> {
                    val url = line
                    if (seen.add(url)) {
                        val p = pending
                        out.add(
                            Channel(
                                name = p?.name?.takeIf { it.isNotBlank() }
                                    ?: p?.attributes?.get("tvg-name")?.takeIf { it.isNotBlank() }
                                    ?: nameFromUrl(url),
                                url = url,
                                group = p?.attributes?.get("group-title")?.trim()
                                    ?.takeIf { it.isNotEmpty() }
                                    ?: extGroup,
                                logo = p?.attributes?.get("tvg-logo")?.trim()?.takeIf { it.isNotEmpty() },
                                tvgId = p?.attributes?.get("tvg-id")?.trim()?.takeIf { it.isNotEmpty() },
                                index = out.size
                            )
                        )
                    }
                    pending = null
                }
            }
        }
        return out
    }

    /** Groups in the order they first appear, each with its channels in playlist order. */
    fun group(channels: List<Channel>): List<Pair<String, List<Channel>>> {
        val order = LinkedHashMap<String, MutableList<Channel>>()
        for (c in channels) order.getOrPut(c.group) { ArrayList() }.add(c)
        return order.map { it.key to it.value }
    }

    private class Pending(val attributes: Map<String, String>, val name: String?)

    private fun readExtInf(line: String): Pending {
        // Everything after the duration and its attributes, past the first comma that is not
        // inside a quoted attribute value: that is the display name, and it may itself hold commas.
        var inQuotes = false
        var nameAt = -1
        for (i in line.indices) {
            val c = line[i]
            if (c == '"') inQuotes = !inQuotes
            if (c == ',' && !inQuotes) {
                nameAt = i
                break
            }
        }
        val head = if (nameAt >= 0) line.substring(0, nameAt) else line
        val name = if (nameAt >= 0) line.substring(nameAt + 1).trim().takeIf { it.isNotEmpty() } else null
        val attributes = LinkedHashMap<String, String>()
        for (m in ATTR.findAll(head)) attributes[m.groupValues[1].lowercase()] = m.groupValues[2]
        for (m in ATTR_BARE.findAll(head)) {
            val key = m.groupValues[1].lowercase()
            if (!attributes.containsKey(key)) attributes[key] = m.groupValues[2]
        }
        return Pending(attributes, name)
    }

    private fun nameFromUrl(url: String): String {
        val path = url.substringBefore('?').substringBefore('#').trimEnd('/')
        val last = path.substringAfterLast('/')
        return last.ifEmpty { url }
    }
}
