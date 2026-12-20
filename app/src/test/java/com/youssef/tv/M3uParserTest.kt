package com.youssef.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The parser's job is to survive real playlists: byte-order marks, CRLF, attributes nobody uses,
 * VLC option lines between a channel and its address, and names that contain commas.
 */
class M3uParserTest {

    @Test
    fun readsTheAttributesAndTheName() {
        val list = M3uParser.parse(
            """
            #EXTM3U
            #EXTINF:-1 tvg-id="Globo.br" tvg-logo="https://x/globo.png" group-title="TV Aberta",Globo
            https://streamer.example/globo/index.m3u8?token=abc
            """.trimIndent()
        )
        assertEquals(1, list.size)
        val c = list[0]
        assertEquals("Globo", c.name)
        assertEquals("TV Aberta", c.group)
        assertEquals("https://x/globo.png", c.logo)
        assertEquals("Globo.br", c.tvgId)
        assertEquals("https://streamer.example/globo/index.m3u8?token=abc", c.url)
    }

    @Test
    fun aCommaInsideAnAttributeIsNotTheEndOfTheHeader() {
        val list = M3uParser.parse(
            "#EXTINF:-1 group-title=\"News, World\" tvg-logo=\"a.png\",CNN, International\n" +
                "https://example.com/cnn.m3u8"
        )
        assertEquals("CNN, International", list[0].name)
        assertEquals("News, World", list[0].group)
    }

    @Test
    fun extgrpSetsTheGroupForWhatFollows() {
        val list = M3uParser.parse(
            """
            #EXTM3U
            #EXTGRP:رياضة
            #EXTINF:-1,beIN 1
            https://example.com/bein1.m3u8
            #EXTINF:-1,beIN 2
            https://example.com/bein2.m3u8
            """.trimIndent()
        )
        assertEquals(listOf("رياضة", "رياضة"), list.map { it.group })
    }

    @Test
    fun vlcOptionLinesBetweenTheHeaderAndTheAddressAreSkipped() {
        val list = M3uParser.parse(
            """
            #EXTINF:-1 group-title="أخبار",الجزيرة
            #EXTVLCOPT:http-user-agent=Mozilla/5.0
            #EXTVLCOPT:network-caching=1000
            https://example.com/aj.m3u8
            """.trimIndent()
        )
        assertEquals(1, list.size)
        assertEquals("الجزيرة", list[0].name)
        assertEquals("https://example.com/aj.m3u8", list[0].url)
    }

    @Test
    fun aPlaylistOfBareAddressesStillReads() {
        val list = M3uParser.parse(
            "https://example.com/one.m3u8\nhttps://example.com/two.m3u8\n"
        )
        assertEquals(2, list.size)
        assertEquals("one.m3u8", list[0].name)
        assertEquals("two.m3u8", list[1].name)
        assertEquals("", list[0].group)
        assertNull(list[0].logo)
    }

    @Test
    fun theSameAddressTwiceIsOneChannel() {
        val list = M3uParser.parse(
            """
            #EXTINF:-1,One
            https://example.com/same.m3u8
            #EXTINF:-1,One again
            https://example.com/same.m3u8
            """.trimIndent()
        )
        assertEquals(1, list.size)
        assertEquals("One", list[0].name)
    }

    @Test
    fun aByteOrderMarkAndWindowsLineEndingsDoNotEatTheFirstChannel() {
        val text = "\uFEFF#EXTM3U\r\n#EXTINF:-1 group-title=\"عام\",الأولى\r\nhttps://example.com/1.m3u8\r\n"
        val list = M3uParser.parse(text)
        assertEquals(1, list.size)
        assertEquals("الأولى", list[0].name)
        assertEquals("عام", list[0].group)
    }

    @Test
    fun unquotedAttributesAreReadToo() {
        val list = M3uParser.parse(
            "#EXTINF:-1 tvg-id=abc group-title=أطفال,كرتون\nhttps://example.com/cn.m3u8"
        )
        assertEquals("abc", list[0].tvgId)
        assertEquals("أطفال", list[0].group)
    }

    @Test
    fun groupsKeepTheOrderTheyFirstAppearIn() {
        val list = M3uParser.parse(
            """
            #EXTINF:-1 group-title="ب",B1
            https://example.com/b1
            #EXTINF:-1 group-title="أ",A1
            https://example.com/a1
            #EXTINF:-1 group-title="ب",B2
            https://example.com/b2
            """.trimIndent()
        )
        val groups = M3uParser.group(list)
        assertEquals(listOf("ب", "أ"), groups.map { it.first })
        assertEquals(listOf("B1", "B2"), groups[0].second.map { it.name })
    }

    @Test
    fun aHeaderWithNoNameFallsBackToTheAddress() {
        val list = M3uParser.parse("#EXTINF:-1 tvg-id=\"x\",\nhttps://example.com/live/stream.m3u8")
        assertTrue(list[0].name.endsWith("stream.m3u8"))
    }
}
