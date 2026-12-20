package com.github.korurg.unit.feature.playback

import com.github.korurg.feature.playback.client.VlcCommandBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VlcCommandBuilderTest {

    private val builder = VlcCommandBuilder(portProvider = { 1234 }, passwordProvider = { "secret" })
    private val playUrl = "http://127.0.0.1:8090/play/08ada5a7a6183aae1e09d831df6748d566095a10/6"

    @Test
    fun `a fresh session passes no start time`() {
        val launch = builder.build("/usr/bin/vlc", playUrl)

        assertEquals("/usr/bin/vlc", launch.command.first())
        assertEquals(playUrl, launch.command.last())
        assertTrue(launch.command.none { it.startsWith("--start-time") })
    }

    @Test
    fun `resume passes the position as start time`() {
        val launch = builder.build("/usr/bin/vlc", playUrl, startSeconds = 754)

        assertTrue("--start-time=754" in launch.command)
    }

    @Test
    fun `the http interface is always enabled on a fixed port`() {
        val launch = builder.build("vlc", playUrl)

        assertTrue("--extraintf=http" in launch.command)
        assertTrue("--http-host=127.0.0.1" in launch.command)
        assertTrue("--http-port=1234" in launch.command)
        assertTrue("--http-password=secret" in launch.command)
        assertEquals("http://127.0.0.1:1234/requests/status.xml", launch.statusUrl())
    }

    @Test
    fun `one-instance is disabled so the tracked process is the player`() {
        val launch = builder.build("vlc", playUrl)

        assertTrue("--no-one-instance" in launch.command)
    }

    @Test
    fun `every session gets its own password`() {
        val first = VlcCommandBuilder(portProvider = { 1 }).build("vlc", playUrl)
        val second = VlcCommandBuilder(portProvider = { 2 }).build("vlc", playUrl)

        assertTrue(first.httpPassword.isNotBlank())
        assertTrue(first.httpPassword != second.httpPassword)
    }

    @Test
    fun `a remembered dubbing is passed as audio track`() {
        val launch = builder.build("/usr/bin/vlc", playUrl, startSeconds = 754, audioTrackIndex = 1)

        assertTrue("--audio-track=1" in launch.command)
        assertTrue("--start-time=754" in launch.command)
    }

    @Test
    fun `no dubbing passes no audio track`() {
        val launch = builder.build("/usr/bin/vlc", playUrl)

        assertTrue(launch.command.none { it.startsWith("--audio-track") })
        val noTrack = builder.build("/usr/bin/vlc", playUrl, audioTrackIndex = -1)
        assertTrue(noTrack.command.none { it.startsWith("--audio-track") })
    }

    @Test
    fun `the safe command line hides the http password`() {
        val launch = builder.build("vlc", playUrl, startSeconds = 754)

        val safe = launch.safeCommand()
        assertTrue(safe.none { it.contains("secret") }, "the password must not stay in a log line")
        assertTrue("--http-password=***" in safe)
        assertTrue("--start-time=754" in safe)
        // Everything else stays diagnosable.
        assertEquals(launch.command.size, safe.size)
        assertEquals(playUrl, safe.last())
    }
}
