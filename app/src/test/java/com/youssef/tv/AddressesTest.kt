package com.youssef.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a person pastes into the field, before it is fetched: links arrive with spaces, invisible
 * characters, a second line, or no scheme at all, and all of them have to reach the same address.
 */
class AddressesTest {

    @Test
    fun anAddressWithASchemeIsLeftAlone() {
        val url = "https://iptv-org.github.io/iptv/index.m3u"
        assertEquals(url, Addresses.normalize(url))
    }

    @Test
    fun aMissingSchemeBecomesHttps() {
        assertEquals(
            "https://iptv-org.github.io/iptv/index.m3u",
            Addresses.normalize("iptv-org.github.io/iptv/index.m3u")
        )
    }

    @Test
    fun spacesAndInvisibleCharactersAreDropped() {
        assertEquals(
            "https://example.com/list.m3u",
            Addresses.normalize("  \u200F https://example.com/list.m3u \u200B ")
        )
    }

    @Test
    fun aMultiLinePasteKeepsTheAddressLine() {
        assertEquals(
            "https://example.com/list.m3u",
            Addresses.normalize("قائمة القنوات\nhttps://example.com/list.m3u\nآخر تحديث: اليوم")
        )
    }

    @Test
    fun aSentenceWithALinkInItStillFindsTheLink() {
        assertEquals(
            "https://example.com/list.m3u",
            Addresses.normalize("خذ هاد القائمة https://example.com/list.m3u وعندك")
        )
    }

    @Test
    fun theSchemeIsNotCaseSensitive() {
        assertEquals("HTTPS://example.com/a.m3u", Addresses.normalize("HTTPS://example.com/a.m3u"))
    }

    @Test
    fun anythingThatIsNotWebIsRefused() {
        assertNull(Addresses.normalize("ftp://example.com/list.m3u"))
        assertNull(Addresses.normalize(""))
        assertNull(Addresses.normalize("   "))
        assertNull(Addresses.normalize("مرحبا"))
    }

    @Test
    fun httpsIsTriedFirstAndHttpIsTheSecondChance() {
        val candidates = Addresses.candidates("https://example.com/a.m3u")
        assertEquals("https://example.com/a.m3u", candidates[0])
        assertEquals("http://example.com/a.m3u", candidates[1])
    }

    @Test
    fun anHttpAddressKeepsItsOwnOrder() {
        val candidates = Addresses.candidates("http://example.com/a.m3u")
        assertEquals("http://example.com/a.m3u", candidates[0])
        assertEquals("https://example.com/a.m3u", candidates[1])
    }

    @Test
    fun aPlaylistIsRecognisedByItsOwnMarker() {
        assertTrue(M3uParser.looksLikePlaylist("#EXTM3U\n#EXTINF:-1,A\nhttps://x/a.m3u8"))
        assertTrue(M3uParser.looksLikePlaylist("\uFEFF  #EXTINF:-1,A\nhttps://x/a.m3u8"))
        assertFalse(M3uParser.looksLikePlaylist("<!doctype html><html><body>404</body></html>"))
        assertFalse(M3uParser.looksLikePlaylist(""))
    }
}
