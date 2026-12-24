package com.github.korurg.unit.feature.torrents.mapper

import com.github.korurg.feature.torrents.mapper.torrentPlaybackRequest
import com.github.korurg.shared.torrent.TorrentFile
import kotlin.test.Test
import kotlin.test.assertEquals

class TorrentPlaybackMapperTest {

    @Test
    fun `a torrent file becomes a player request with the file as fallback`() {
        val file = TorrentFile(3, "Movie.mkv")

        val request = torrentPlaybackRequest("hash", file)

        assertEquals("hash", request.torrentHash)
        assertEquals("Movie.mkv", request.filePath)
        assertEquals(3, request.fileIndex)
        assertEquals(file, request.fallbackFile)
    }
}
