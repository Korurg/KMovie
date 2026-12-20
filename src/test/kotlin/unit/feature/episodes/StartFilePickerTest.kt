package com.github.korurg.unit.feature.episodes

import com.github.korurg.shared.episode.pickStart
import com.github.korurg.shared.torrent.TorrentFile
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Which file a new viewing starts with.
 *
 * A season pack holds every episode and the largest file is an arbitrary one, so
 * "start at the first episode" is a rule of its own and not a size comparison.
 */
class StartFilePickerTest {

    private fun torrent(vararg files: Pair<String, Long>) =
        files.mapIndexed { index, (path, length) -> TorrentFile(index + 1, path, length) }

    @Test
    fun `a film starts at its largest video`() {
        val files = torrent(
            "Dune.Part.Two.2024/sample.mkv" to 10,
            "Dune.Part.Two.2024.mkv" to 5_000,
        )

        assertEquals("Dune.Part.Two.2024.mkv", files.pickStart()?.path)
    }

    @Test
    fun `a season pack starts at its first episode, not its largest file`() {
        val files = torrent(
            "Show/S01E01.mkv" to 500,
            "Show/S01E02.mkv" to 600,
            "Show/S01E03.mkv" to 9_000,
        )

        assertEquals("Show/S01E01.mkv", files.pickStart()?.path)
    }

    @Test
    fun `the earliest season wins across seasons`() {
        val files = torrent(
            "Show/S02E01.mkv" to 9_000,
            "Show/S01E05.mkv" to 500,
        )

        assertEquals("Show/S01E05.mkv", files.pickStart()?.path)
    }

    @Test
    fun `names without an episode fall back to the largest video`() {
        val files = torrent(
            "Show/pilot.mkv" to 500,
            "Show/finale.mkv" to 9_000,
        )

        assertEquals("Show/finale.mkv", files.pickStart()?.path)
    }

    @Test
    fun `a non-video file is never picked`() {
        val files = torrent(
            "Show/S01E01.nfo" to 9_000,
            "Show/S01E02.mkv" to 500,
        )

        assertEquals("Show/S01E02.mkv", files.pickStart()?.path)
    }

    @Test
    fun `an empty torrent has no start file`() {
        assertEquals(null, emptyList<TorrentFile>().pickStart())
    }
}
