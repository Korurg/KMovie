package com.github.korurg.unit.feature.torrserver

import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.feature.torrserver.domain.TorrentState
import com.github.korurg.shared.torrent.TorrentFile
import com.github.korurg.shared.torrent.pickVideo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TorrentStatusTest {

    private fun status(stat: Int) = TorrentStatus(stat = stat)

    @Test
    fun `state is decoded from the numeric stat`() {
        assertEquals(TorrentState.IN_DB, status(5).state)
        assertEquals(TorrentState.WORKING, status(3).state)
        assertEquals(TorrentState.UNKNOWN, status(42).state)
    }

    @Test
    fun `progress is unknown without size`() {
        assertNull(status(3).progress)
        assertEquals(0.5f, status(3).copy(torrentSize = 100, loadedSize = 50).progress)
    }

    @Test
    fun `video is picked by extension and size not by id`() {
        val files = listOf(
            TorrentFile(id = 1, path = "release/poster.jpg", length = 90_000),
            TorrentFile(id = 5, path = "release/movie.mkv", length = 1_000_000),
            TorrentFile(id = 9, path = "release/extra.mkv", length = 2_000_000),
            TorrentFile(id = 7, path = "release/movie.ru.srt", length = 2_000),
        )

        assertEquals(9, files.pickVideo()?.id)
        assertNull(listOf(TorrentFile(1, "a.jpg", 1)).pickVideo())
    }

    @Test
    fun `age counts from the add timestamp`() {
        val torrent = TorrentStatus(timestamp = 1_000)

        assertEquals(60L, torrent.ageSeconds(nowSeconds = 1_060))
        assertEquals(0L, torrent.ageSeconds(nowSeconds = 990))
    }
}
