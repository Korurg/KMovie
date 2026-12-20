package com.github.korurg.unit.feature.playback

import com.github.korurg.feature.playback.client.PlaybackSession
import com.github.korurg.feature.playback.client.VlcCommandBuilder
import com.github.korurg.feature.playback.domain.PlaybackSessionOptions
import com.github.korurg.feature.playback.domain.Playhead
import com.github.korurg.feature.playback.domain.VlcStatus
import com.github.korurg.unit.shared.coroutines.testDefaultDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The lifecycle of one player: it is a child process, it is stopped on demand, and
 * the last known position is stored even when tracking is cancelled — which is what
 * happens when the application window closes.
 *
 * The player is a real `sleep` process, not a stub: the point is that the class
 * really owns and kills a child.
 */
class PlaybackSessionTest {

    private val dispatcher = testDefaultDispatcher()

    private val launch = VlcCommandBuilder(portProvider = { 1 }, passwordProvider = { "pw" })
        .build("sh", "http://example/stream")

    private fun sleeper(): Process = ProcessBuilder("sleep", "30").start()

    private fun status(time: Int, length: Int = 100) =
        VlcStatus(state = "playing", time = time, length = length, position = 0f)

    @Test
    fun `the player is a child process and stops on demand`() = runBlocking {
        val process = sleeper()
        val session = PlaybackSession(
            launch = launch,
            process = process,
            initial = Playhead(0, 0, false),
            storage = {},
            statusOf = { null },
        )

        assertTrue(process.isAlive)
        val children = ProcessHandle.current().children().map { it.pid() }.toList()
        assertTrue(process.pid() in children, "the player must be a child of this process")

        session.stop()

        assertFalse(process.isAlive, "stop must terminate the child")
    }

    @Test
    fun `stopping twice is harmless`() = runBlocking {
        val process = sleeper()
        val session = PlaybackSession(launch, process, Playhead(0, 0, false), {}, { null })

        session.stop()
        session.stop()

        assertFalse(process.isAlive)
    }

    @Test
    fun `an already exited player is left alone`() = runBlocking {
        val process = ProcessBuilder("true").start()
        process.waitFor(5, TimeUnit.SECONDS)
        val session = PlaybackSession(launch, process, Playhead(0, 0, false), {}, { null })

        session.stop()

        assertFalse(process.isAlive)
    }

    @Test
    fun `the playhead is followed and stored periodically`() = runBlocking {
        val process = sleeper()
        val stored = CopyOnWriteArrayList<Playhead>()
        var reads = 0
        val session = PlaybackSession(
            launch = launch,
            process = process,
            initial = Playhead(0, 100, false),
            storage = { stored += it },
            statusOf = { status(time = ++reads * 10) },
            options = PlaybackSessionOptions(
                pollIntervalMs = 10,
                persistEveryMs = 0,
            ),
        )
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            delay(300)
            scope.cancel()
            session.track(scope)
        } finally {
            session.stop()
            scope.cancel()
        }

        assertTrue(stored.isNotEmpty(), "the playhead must be stored while playing")
        assertTrue(session.playhead.position > 0, "position: ${session.playhead.position}")
    }

    @Test
    fun `the last position is stored when tracking is cancelled`() = runBlocking {
        // This is the "application is closing" path: the coroutine is cancelled, and
        // the position seen before cancellation must still reach the database.
        val process = sleeper()
        val stored = CopyOnWriteArrayList<Playhead>()
        val session = PlaybackSession(
            launch = launch,
            process = process,
            initial = Playhead(0, 100, false),
            storage = { stored += it },
            statusOf = { status(time = 42) },
            options = PlaybackSessionOptions(
                pollIntervalMs = 10,
                persistEveryMs = 60_000,
            ),
        )
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            delay(100)
            scope.cancel()
            session.track(scope)
        } finally {
            session.stop()
            scope.cancel()
        }

        assertTrue(stored.isNotEmpty(), "a cancelled session must still store its position")
        assertEquals(42, stored.last().position)
    }

    @Test
    fun `the end of a film is stored as finished even though the status resets`() = runBlocking {
        val process = sleeper()
        val stored = CopyOnWriteArrayList<Playhead>()
        var reads = 0
        val session = PlaybackSession(
            launch = launch,
            process = process,
            initial = Playhead(0, 100, false),
            storage = { stored += it },
            statusOf = {
                // Nearly the end, then the reset VLC does when a file ends.
                if (++reads < 3) status(time = 95) else VlcStatus("stopped", 0, 0, 0f)
            },
            options = PlaybackSessionOptions(
                pollIntervalMs = 10,
                persistEveryMs = 10,
            ),
        )
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            delay(200)
            scope.cancel()
            session.track(scope)
        } finally {
            session.stop()
            scope.cancel()
        }

        assertTrue(stored.any { it.finished }, "stored: $stored")
    }
}
