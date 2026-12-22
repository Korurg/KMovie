package com.github.korurg.integration.database

import com.github.korurg.database.domain.application.EpisodeFileMappingRequest
import com.github.korurg.database.domain.application.EpisodeKey
import com.github.korurg.database.domain.application.ReleaseSaveRequest
import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.TorrentSaveRequest
import com.github.korurg.database.domain.application.WatchStartRequest
import com.github.korurg.shared.media.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackHistoryRepositoryTest : EpisodeDatabaseFixture() {

    private fun saveSeries(name: String): TitleRecord = titles.saveReleaseTitle(MediaType.TV, name, 2024)

    private fun linkTorrent(hash: String, title: TitleRecord) {
        val release = releases.saveRelease(
            ReleaseSaveRequest(hash, "Release $hash", null, null, null, null, null, null, null, null),
        )
        val torrent = releases.saveTorrent(TorrentSaveRequest(hash = hash, title = "Torrent $hash"))
        releases.link(release, torrent)
        links.linkRelease(title, release)
    }

    private fun watch(hash: String, path: String, index: Int, episodeId: Long? = null) {
        progress.markWatched(WatchStartRequest(hash, path, index, episodeId = episodeId))
    }

    @Test
    fun `historyOfTitle returns title rows newest first and latestHistory picks the last`() {
        val title = saveSeries("Show A")
        val other = saveSeries("Show B")
        val episodeIds = episodes.saveEpisodes(title.id, listOf(EpisodeKey(1, 1), EpisodeKey(1, 2))).map { it.id }
        val otherEpisodeId = episodes.saveEpisodes(other.id, listOf(EpisodeKey(1, 1))).single().id
        linkTorrent("hash-title", title)
        linkTorrent("hash-other", other)

        watch("hash-title", "Show/S01E01.mkv", 1, episodeIds[0])
        Thread.sleep(10)
        watch("hash-title", "Show/S01E02.mkv", 2, episodeIds[1])
        Thread.sleep(10)
        watch("hash-title", "Show/movie.mkv", 3)
        watch("hash-other", "Other/S01E01.mkv", 1, otherEpisodeId)

        val rows = playbackHistory.historyOfTitle(title.id)

        assertEquals(
            listOf("Show/movie.mkv", "Show/S01E02.mkv", "Show/S01E01.mkv"),
            rows.map { it.filePath },
        )
        assertEquals("Show/movie.mkv", playbackHistory.latestHistory(title.id)?.filePath)
        assertEquals(
            listOf("Other/S01E01.mkv"),
            playbackHistory.historyOfTitle(other.id).map { it.filePath },
        )
        assertTrue(playbackHistory.historyOfTitle(999L).isEmpty())
        assertNull(playbackHistory.latestHistory(999L))
    }

    @Test
    fun `titlesByHashes resolves releases and titleOfFile prefers the mapped episode`() {
        val mappedTitle = saveSeries("Mapped")
        val hashTitle = saveSeries("Hash")
        linkTorrent("hash-mapped", mappedTitle)
        linkTorrent("hash-fallback", hashTitle)
        val episodeId = episodes.saveEpisodes(mappedTitle.id, listOf(EpisodeKey(1, 1))).single().id
        episodes.saveFileMapping(
            EpisodeFileMappingRequest(
                episodeId = episodeId,
                torrentHash = "hash-fallback",
                filePath = "mapped.mkv",
                fileIndex = 1,
                resolverVersion = 1,
            ),
        )

        val byHash = playbackHistory.titlesByHashes(listOf("hash-mapped".uppercase(), "hash-fallback"))

        assertEquals(mappedTitle.id, byHash["hash-mapped"]?.id)
        assertEquals(hashTitle.id, byHash["hash-fallback"]?.id)
        assertEquals(mappedTitle.id, playbackHistory.titleOfFile("hash-fallback", "mapped.mkv")?.id)
        assertEquals(hashTitle.id, playbackHistory.titleOfFile("hash-fallback", "fallback.mkv")?.id)
        assertNull(playbackHistory.titleOfFile("hash-missing", "unknown.mkv"))
    }
}
