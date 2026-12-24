package com.github.korurg.integration.database

import com.github.korurg.database.domain.application.EpisodeFileMappingRequest
import com.github.korurg.database.domain.application.EpisodeKey
import com.github.korurg.database.domain.tmdb.TmdbEpisodeSaveRequest
import com.github.korurg.shared.episode.EpisodeNameParser
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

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

    @Test
    fun `a season-only file maps beside numbered episodes without failing`() = runBlocking {
        val titleId = createSeries()
        episodes.saveEpisodes(titleId, listOf(EpisodeKey(1, 1), EpisodeKey(1, 2)))
        val files = torrent("Show/Season 1.mkv")

        val written = service.mapFiles(titleId, hash, files)

        assertEquals(1, written)
        val seasonRow = episodes.episodesOf(titleId).single { it.episodeNumber == null }
        assertEquals(1, seasonRow.seasonNumber)
        assertEquals(
            seasonRow.id,
            assertNotNull(episodes.fileMapping(hash, "Show/Season 1.mkv")).episodeId,
        )
    }

    @Test
    fun `an episode number before a title maps to its catalog episode`() = runBlocking {
        val titleId = createSeries()
        episodes.saveEpisodes(titleId, listOf(EpisodeKey(1, 1), EpisodeKey(1, 2)))
        val files = torrent("Show/Season 1/01. Pilot.mkv", "Show/Season 1/02. Second.mkv")

        val written = service.mapFiles(titleId, hash, files)

        assertEquals(2, written)
        val mapping = assertNotNull(episodes.fileMapping(hash, "Show/Season 1/01. Pilot.mkv"))
        val episode = episodes.episodesOf(titleId).first { it.id == mapping.episodeId }
        assertEquals(1, episode.episodeNumber)
    }

    @Test
    fun `an episode links to its TMDB episode and keeps its id`() {
        val titleId = createSeries()
        val tmdbTitle = assertNotNull(tmdbTitles.findTitle(MediaType.TV, 95396))
        val first = episodes.saveEpisodes(titleId, listOf(EpisodeKey(1, 1))).single()

        tmdbTitles.saveEpisodes(
            tmdbTitle.id,
            seasonNumber = 1,
            episodes = listOf(
                TmdbEpisodeSaveRequest(
                    episodeNumber = 1,
                    airDate = "2022-02-18",
                    runtimeMinutes = 57,
                    stillPath = "/e1.jpg",
                    language = Language.RU,
                    name = "Доброе утро, мисс Кобел",
                ),
            ),
        )
        val second = episodes.saveEpisodes(titleId, listOf(EpisodeKey(1, 1))).single()

        assertEquals(first.id, second.id, "linking TMDB keeps the application episode")
        val text = assertNotNull(episodes.texts(listOf(first.id), Language.RU)[first.id])
        assertEquals("Доброе утро, мисс Кобел", text.name)
        assertEquals("2022-02-18", text.airDate)
        assertEquals(57, text.runtimeMinutes)
        assertEquals("/e1.jpg", text.stillPath)
    }

    @Test
    fun `refreshing TMDB episodes clears the link without losing the application episode`() {
        val titleId = createSeries()
        val tmdbTitle = assertNotNull(tmdbTitles.findTitle(MediaType.TV, 95396))
        tmdbTitles.saveEpisodes(
            tmdbTitle.id,
            seasonNumber = 1,
            episodes = listOf(TmdbEpisodeSaveRequest(episodeNumber = 1, language = Language.RU, name = "Серия 1")),
        )
        val episode = episodes.saveEpisodes(titleId, listOf(EpisodeKey(1, 1))).single()

        tmdbTitles.saveEpisodes(
            tmdbTitle.id,
            seasonNumber = 1,
            episodes = listOf(TmdbEpisodeSaveRequest(episodeNumber = 2, language = Language.RU, name = "Серия 2")),
        )

        assertEquals(episode.id, episodes.episodesOf(titleId).single().id)
        assertTrue(episodes.texts(listOf(episode.id), Language.RU).isEmpty())
    }
}
