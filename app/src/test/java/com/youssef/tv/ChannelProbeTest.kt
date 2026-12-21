package com.youssef.tv

import com.youssef.tv.data.ChannelProbe
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What counts as an answer from a stream server, without a network in the test. */
class ChannelProbeTest {

    @Test
    fun aManifestOrAPartialBodyIsAlive() {
        assertTrue(ChannelProbe.aliveForStatus(200))
        assertTrue(ChannelProbe.aliveForStatus(206))
        assertTrue(ChannelProbe.aliveForStatus(301))
        assertTrue(ChannelProbe.aliveForStatus(302))
    }

    @Test
    fun aRefusalOrAServerErrorIsNot() {
        assertFalse(ChannelProbe.aliveForStatus(400))
        assertFalse(ChannelProbe.aliveForStatus(403))
        assertFalse(ChannelProbe.aliveForStatus(404))
        assertFalse(ChannelProbe.aliveForStatus(410))
        assertFalse(ChannelProbe.aliveForStatus(500))
        assertFalse(ChannelProbe.aliveForStatus(503))
    }
}
