package com.github.korurg.unit.torrserver

import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.shared.torrent.TorrentFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * `file_stats` exists only while the torrent is loaded in memory. For a library
 * torrent the server keeps the list in `data`, and the UI must fall back to it,
 * otherwise files seem to disappear after the 30-60 s idle unload.
 */
class TorrentCachedFilesTest {

    private val payload = """
        {"TorrServer":{"Files":[
          {"id":1,"path":"Sintel/Sintel.ru.srt","length":2016},
          {"id":6,"path":"Sintel/Sintel.mp4","length":129241752}
        ]}}
    """.trimIndent()

    @Test
    fun `library torrent without file_stats still shows files`() {
        val torrent = TorrentStatus(stat = 5, data = payload)

        assertEquals(2, torrent.cachedFiles.size)
        assertEquals("Sintel/Sintel.mp4", torrent.allFiles[1].path)
        assertEquals(6, torrent.allFiles[1].id)
    }

    @Test
    fun `loaded torrent prefers its live file_stats`() {
        val live = listOf(TorrentFile(id = 1, path = "fresh.mp4", length = 10))
        val torrent = TorrentStatus(stat = 3, data = payload, files = live)

        assertEquals(live, torrent.allFiles)
    }

    @Test
    fun `the decoded list is reused, not rebuilt on every read`() {
        val torrent = TorrentStatus(stat = 5, data = payload)

        assertSame(torrent.cachedFiles, torrent.cachedFiles)
    }

    @Test
    fun `empty or broken data does not fail`() {
        assertTrue(TorrentStatus(stat = 5).allFiles.isEmpty())
        assertTrue(TorrentStatus(stat = 5, data = "{not json").allFiles.isEmpty())
        assertTrue(TorrentStatus(stat = 5, data = """{"Other":{}}""").allFiles.isEmpty())
    }
}
