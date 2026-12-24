package com.github.korurg.unit.feature.torrents.mapper

import com.github.korurg.feature.torrents.domain.TorrentAddFailure
import com.github.korurg.feature.torrents.domain.TorrentAddOutcome
import com.github.korurg.feature.torrents.mapper.toTorrentAddOutcome
import com.github.korurg.feature.torrserver.domain.AddTorrentFailure
import com.github.korurg.feature.torrserver.domain.AddTorrentResult
import com.github.korurg.feature.torrserver.domain.TorrentSnapshot
import com.github.korurg.shared.torrent.TorrentFile
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import kotlin.test.Test
import kotlin.test.assertEquals

class TorrentAddMapperTest {

    @Test
    fun `a ready torrent reports its hash and video file`() {
        val snapshot = mock<TorrentSnapshot>()
        whenever(snapshot.hash).thenReturn("hash")
        val file = TorrentFile(2, "Movie.mkv")

        assertEquals(
            TorrentAddOutcome.Ready("hash", file),
            AddTorrentResult.Ready(snapshot, file, "http://play").toTorrentAddOutcome(),
        )
    }

    @Test
    fun `a torrent without video maps to no video`() {
        assertEquals(
            TorrentAddOutcome.NoVideo,
            AddTorrentResult.NoVideo(status = null).toTorrentAddOutcome(),
        )
    }

    @Test
    fun `every add failure keeps its reason`() {
        val expected = mapOf(
            AddTorrentFailure.NO_LINK to TorrentAddFailure.NO_LINK,
            AddTorrentFailure.IN_PROGRESS to TorrentAddFailure.IN_PROGRESS,
            AddTorrentFailure.SERVER_UNAVAILABLE to TorrentAddFailure.SERVER_UNAVAILABLE,
            AddTorrentFailure.REQUEST_REJECTED to TorrentAddFailure.REQUEST_REJECTED,
            AddTorrentFailure.UNEXPECTED to TorrentAddFailure.UNEXPECTED,
        )

        expected.forEach { (addFailure, torrentFailure) ->
            assertEquals(
                TorrentAddOutcome.Failed(torrentFailure),
                AddTorrentResult.Failed(addFailure).toTorrentAddOutcome(),
            )
        }
    }
}
