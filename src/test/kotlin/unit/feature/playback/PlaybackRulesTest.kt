package com.github.korurg.unit.feature.playback

import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.feature.playback.domain.Playhead
import com.github.korurg.feature.playback.domain.VlcStatus
import com.github.korurg.feature.playback.domain.isWatchedToEnd
import com.github.korurg.feature.playback.domain.nextPlayhead
import com.github.korurg.feature.playback.domain.pickFile
import com.github.korurg.feature.playback.domain.resumePosition
import com.github.korurg.feature.playback.domain.startPosition
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.torrent.TorrentFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The rules that decide where playback starts and what is remembered. They are pure
 * functions so the edge cases seen in a live VLC run are testable without a player:
 * `time` resets to 0 on stop, and `length` drops to 0 when the file ends.
 */
class PlaybackRulesTest {

    private fun progressRecord(position: Int, duration: Int = 0, finished: Boolean = false) = WatchProgressRecord(
        torrentHash = "abc",
        filePath = "Sintel.mkv",
        fileIndex = 6,
        positionSeconds = position,
        durationSeconds = duration,
        finished = finished,
        watchCount = 1,
        firstWatchedAt = 0,
        lastWatchedAt = 0,
        episodeId = null,
        audioStudioId = null,
        audioTrackIndex = null,
    )

    private fun status(state: String = "playing", time: Int = 0, length: Int = 0, position: Float = 0f) =
        VlcStatus(state = state, time = time, length = length, position = position)

    private fun playhead(position: Int = 0, duration: Int = 0, finished: Boolean = false) =
        Playhead(position, duration, finished)

    @Test
    fun `no history starts from the beginning`() {
        assertEquals(0, resumePosition(null))
    }

    @Test
    fun `a stored position is resumed`() {
        assertEquals(754, resumePosition(progressRecord(754, duration = 888).positionSeconds))
    }

    @Test
    fun `a finished file still resumes where it stopped`() {
        // "Finished" is a share of the length, so the verdict is a guess: the last
        // minutes may be unwatched, and refusing to resume them would hide the very
        // thing the user is looking for.
        assertEquals(880, resumePosition(progressRecord(880, duration = 888, finished = true).positionSeconds))
    }

    @Test
    fun `an explicit replay of a watched episode starts from zero`() {
        val watched = progressRecord(880, duration = 888, finished = true)

        assertEquals(0, startPosition(watched.positionSeconds, restartFromBeginning = true))
        assertEquals(880, startPosition(watched.positionSeconds, restartFromBeginning = false))
        assertEquals(
            754,
            startPosition(progressRecord(754, duration = 888).positionSeconds, restartFromBeginning = false),
        )
    }

    @Test
    fun `a position at the very end is still resumed`() {
        assertEquals(884, resumePosition(progressRecord(884, duration = 888).positionSeconds))
        assertEquals(870, resumePosition(progressRecord(870, duration = 888).positionSeconds))
    }

    @Test
    fun `a negative stored position is clamped`() {
        assertEquals(0, resumePosition(progressRecord(-5, duration = 888).positionSeconds))
    }

    @Test
    fun `finished is a share of the length, not a number of seconds`() {
        // 95% of the length, so a 20-minute episode finishes at 19 minutes and a
        // two-hour film at 1h54 — the same guess for both, which seconds cannot give.
        assertFalse(isWatchedToEnd(position = 900, duration = 1_200))
        assertTrue(isWatchedToEnd(position = 1_140, duration = 1_200))
        assertFalse(isWatchedToEnd(position = 6_000, duration = 7_200))
        assertTrue(isWatchedToEnd(position = 6_840, duration = 7_200))
    }

    @Test
    fun `nothing is finished while the length is unknown`() {
        assertFalse(isWatchedToEnd(position = 500, duration = 0))
    }

    @Test
    fun `the playhead only moves forward`() {
        assertEquals(playhead(760, 888), nextPlayhead(playhead(754), status(time = 760, length = 888)))
        // Rewinding in the player is not something to remember as the resume point.
        assertEquals(playhead(754, 888), nextPlayhead(playhead(754), status(time = 100, length = 888)))
        // VLC resets time to 0 on stop; that must not erase the resume point.
        assertEquals(
            playhead(754, 888),
            nextPlayhead(playhead(754, 888), status(state = "stopped", time = 0, length = 888)),
        )
    }

    @Test
    fun `the end of a file is recognised even though length drops to zero`() {
        // Verified against VLC 3.0: at the end the status is `stopped` with both
        // `time` and `length` = 0, so the longest duration seen must be kept.
        val nearlyDone = playhead(position = 885, duration = 888)
        val ended = nextPlayhead(nearlyDone, status(state = "stopped", time = 0, length = 0))

        assertTrue(ended.finished)
        assertEquals(888, ended.duration)
    }

    @Test
    fun `a session that reached the end stays finished after a partial re-watch`() {
        // The flag records what happened in a session; a later partial re-watch is
        // a new viewing and must not claim the file was never finished.
        val ended = playhead(position = 885, duration = 888, finished = true)
        val rewatched = nextPlayhead(ended, status(state = "playing", time = 120, length = 888))

        assertTrue(rewatched.finished)
        assertEquals(885, rewatched.position, "the playhead only moves forward")
    }

    @Test
    fun `an episode reaching its own share of the length is finished`() {
        // A 20-minute episode: 95% is 19 minutes. The old fixed 15-second margin did
        // not treat 18 minutes as the end, and a film's margin does not scale.
        val episode = playhead(position = 1_140, duration = 1_200)
        val watched = nextPlayhead(episode, status(state = "playing", time = 1_140, length = 1_200))

        assertTrue(watched.finished)
    }

    @Test
    fun `a file stopped in the middle is not finished`() {
        val stopped = nextPlayhead(playhead(120, 888), status(state = "stopped", time = 0, length = 0))

        assertFalse(stopped.finished)
        assertEquals(120, stopped.position)
    }

    @Test
    fun `a status with no duration yet does not mark anything finished`() {
        val first = nextPlayhead(playhead(), status(time = 5, length = 0))

        assertFalse(first.finished)
        assertEquals(5, first.position)
        assertEquals(0, first.duration)
    }

    @Test
    fun `a file is chosen by path even when the list reorders ids`() {
        val files = listOf(
            TorrentFile(id = 1, path = "S01E01.mkv", length = 100),
            TorrentFile(id = 2, path = "S01E02.mkv", length = 200),
        )
        val request = PlaybackRequest(torrentHash = "abc", filePath = "S01E02.mkv", fileIndex = 1)

        assertEquals("S01E02.mkv", pickFile(files, request)?.path)
    }

    @Test
    fun `a fallback file is used only for the requested path`() {
        val fallback = TorrentFile(id = 6, path = "Sintel.mkv", length = 100)

        assertEquals(
            fallback,
            pickFile(emptyList(), PlaybackRequest("abc", "Sintel.mkv", 6, fallback)),
        )
        assertNull(pickFile(emptyList(), PlaybackRequest("abc", "other.mkv", 6, fallback)))
    }

    @Test
    fun `nothing is picked when the file is gone`() {
        val files = listOf(TorrentFile(id = 1, path = "S01E01.mkv", length = 100))

        assertNull(pickFile(files, PlaybackRequest("abc", "S01E09.mkv", 9)))
    }
}
