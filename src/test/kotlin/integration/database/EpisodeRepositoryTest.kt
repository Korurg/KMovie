package com.github.korurg.integration.database

import com.github.korurg.database.domain.EpisodeFileMappingRequest
import com.github.korurg.database.domain.EpisodeKey
import com.github.korurg.shared.episode.EpisodeNameParser
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Rows and file mappings: what [com.github.korurg.database.EpisodeRepository] and [EpisodeFileMapper] write and
 * read back, against the real changelog.
 */
class EpisodeRepositoryTest : EpisodeDatabaseFixture() {

    @Test
    fun `episodes are keyed by season and number and keep their id`() {
        val titleId = createSeries()

        val first = episodes.saveEpisodes(titleId, listOf(EpisodeKey(1, 1), EpisodeKey(1, 2)))
        val second = episodes.saveEpisodes(titleId, listOf(EpisodeKey(1, 1), EpisodeKey(1, 3)))

        assertEquals(3, episodes.episodesOf(titleId).size)
        assertEquals(first.first().id, second.first().id, "an episode keeps its row across saves")
        assertEquals(listOf(1, 2, 3), episodes.episodesOf(titleId).map { it.episodeNumber })
    }

    @Test
    fun `a file mapping points at the episode and survives a re-parse`() {
        val titleId = createSeries()
        val episode = episodes.saveEpisodes(titleId, listOf(EpisodeKey(1, 4))).single()

        episodes.saveFileMapping(
            EpisodeFileMappingRequest(episode.id, hash, "S01E04.mkv", 4, EpisodeNameParser.VERSION),
        )
        episodes.saveFileMapping(
            EpisodeFileMappingRequest(episode.id, hash, "S01E04.mkv", 9, EpisodeNameParser.VERSION),
        )

        val mapping = assertNotNull(episodes.fileMapping(hash, "S01E04.mkv"))
        assertEquals(episode.id, mapping.episodeId)
        assertEquals(9, mapping.fileIndex, "the id follows the current file list")
    }

    @Test
    fun `mapping a pack creates the episodes it names`() = runBlocking {
        val titleId = createSeries()
        val files = torrent("Show/S01E01.mkv", "Show/S01E02.mkv", "Show/S01E03.mkv", "Show/notes.txt")

        val written = service.mapFiles(titleId, hash, files)

        assertEquals(3, written, "a non-video file is not an episode")
        assertEquals(listOf(1, 2, 3), episodes.episodesOf(titleId).map { it.episodeNumber })
        assertEquals(files[1].path, assertNotNull(episodes.fileMapping(hash, "Show/S01E02.mkv")).filePath)
    }
}
