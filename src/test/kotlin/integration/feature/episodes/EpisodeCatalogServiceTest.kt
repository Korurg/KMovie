package com.github.korurg.integration.feature.episodes

import com.github.korurg.database.domain.application.EpisodeKey
import com.github.korurg.database.domain.tmdb.TmdbEpisodeSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbSeasonSaveRequest
import com.github.korurg.feature.episodes.EpisodeCatalogRefreshService
import com.github.korurg.feature.episodes.EpisodeCatalogService
import com.github.korurg.feature.tmdb.TmdbCatalogRefreshService
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.domain.TmdbEpisode
import com.github.korurg.feature.tmdb.domain.TmdbSeason
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import com.github.korurg.integration.database.EpisodeDatabaseFixture
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.unit.shared.coroutines.testIoDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * The episode catalog reads stored seasons and episodes first, fetches a season with
 * nothing stored synchronously, refreshes a stored season in the background when due,
 * and keeps the stored block when TMDB fails.
 */
class EpisodeCatalogServiceTest : EpisodeDatabaseFixture() {

    private val zone = ZoneId.of("Europe/Moscow")
    private val ioDispatcher = testIoDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private var now = ZonedDateTime.of(2026, 12, 21, 10, 0, 0, 0, zone)
    private val savedAt = ZonedDateTime.of(2026, 12, 21, 9, 0, 0, 0, zone).toInstant().toEpochMilli()

    @AfterTest
    fun stopScope() {
        scope.cancel()
    }

    private fun catalog(tmdb: TmdbService): EpisodeCatalogService = EpisodeCatalogService(
        torrentEpisodes = service,
        catalogRefresh = EpisodeCatalogRefreshService(
            episodes = episodes,
            tmdb = tmdb,
            tmdbTitles = tmdbTitles,
            refreshService = TmdbCatalogRefreshService(now = { now }),
            scope = scope,
            ioDispatcher = ioDispatcher,
        ),
        ioDispatcher = ioDispatcher,
        language = { Language.RU },
    )

    private fun tmdb(fetch: suspend (Int) -> List<TmdbEpisode>): TmdbService = mock {
        on { this.available } doReturn true
        on { episodes(any(), any(), any()) } doSuspendableAnswer { invocation ->
            // TMDB id is a value class and reaches Mockito unboxed, so only the season
            // number is read from the invocation.
            fetch(invocation.getArgument(2))
        }
    }

    private fun details(episodeCount: Int = 2) = TmdbTitleDetails(
        id = TmdbId.of(95396),
        type = MediaType.TV,
        title = "Разделение",
        originalTitle = null,
        overview = "",
        tagline = "",
        posterPath = null,
        backdropPath = null,
        releaseYear = 2022,
        voteAverage = 0.0,
        voteCount = 0,
        genres = emptyList(),
        countries = emptyList(),
        minutes = null,
        seasons = listOf(TmdbSeason(1, "Сезон 1", episodeCount, 2022, null)),
        numberOfSeasons = 1,
        numberOfEpisodes = episodeCount,
        imdbId = null,
        cast = emptyList(),
        directors = emptyList(),
        homepage = null,
    )

    private fun episode(number: Int, name: String) = TmdbEpisode(
        seasonNumber = 1,
        episodeNumber = number,
        name = name,
        overview = null,
        airDate = null,
        runtimeMinutes = null,
        stillPath = null,
    )

    private fun storedSeason(episodes: List<TmdbEpisode>) {
        val tmdbTitleId = assertNotNull(tmdbTitles.findTitle(MediaType.TV, 95396)).id
        tmdbTitles.saveSeasons(
            tmdbTitleId,
            listOf(
                TmdbSeasonSaveRequest(
                    seasonNumber = 1,
                    episodeCount = episodes.size,
                    language = Language.RU,
                    name = "Сезон 1",
                ),
            ),
            savedAt,
        )
        tmdbTitles.saveEpisodes(
            tmdbTitleId,
            seasonNumber = 1,
            episodes = episodes.map { episode ->
                TmdbEpisodeSaveRequest(
                    episodeNumber = episode.episodeNumber,
                    language = Language.RU,
                    name = episode.name,
                )
            },
            now = savedAt,
        )
    }

    @Test
    fun `a stored season is read from the database without calling TMDB`() = runBlocking {
        val titleId = createSeries()
        storedSeason(listOf(episode(1, "Первая"), episode(2, "Вторая")))
        episodes.saveEpisodes(titleId, listOf(EpisodeKey(1, 1), EpisodeKey(1, 2)), savedAt)
        val tmdb = tmdb { error("TMDB must not be called") }

        val service = catalog(tmdb)
        val seasons = service.prepareCatalog(titleId, details())
        val block = service.block(titleId, seasons, emptyMap())

        assertEquals(listOf("Первая", "Вторая"), block.seasons.single().episodes.map { it.name })
        verify(tmdb, never()).episodes(any(), any(), any())
    }

    @Test
    fun `a season with no stored episodes is fetched synchronously`() = runBlocking {
        val titleId = createSeries()
        var fetches = 0
        val tmdb = tmdb {
            fetches++
            listOf(episode(1, "Первая"), episode(2, "Вторая"))
        }

        val service = catalog(tmdb)
        val seasons = service.prepareCatalog(titleId, details())
        val block = service.block(titleId, seasons, emptyMap())

        assertEquals(1, fetches)
        assertEquals(2, seasons.single().episodeCount)
        assertEquals(listOf("Первая", "Вторая"), block.seasons.single().episodes.map { it.name })
        assertEquals(listOf(1, 2), episodes.episodesOf(titleId).map { it.episodeNumber })
    }

    @Test
    fun `a due background refresh adds a new episode and updates the block`() = runBlocking {
        val titleId = createSeries()
        storedSeason(listOf(episode(1, "Первая"), episode(2, "Вторая")))
        episodes.saveEpisodes(titleId, listOf(EpisodeKey(1, 1), EpisodeKey(1, 2)), savedAt)
        now = ZonedDateTime.of(2026, 12, 22, 10, 0, 0, 0, zone)
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val tmdb = tmdb {
            started.complete(Unit)
            release.await()
            listOf(episode(1, "Первая"), episode(2, "Вторая"), episode(3, "Третья"))
        }

        val service = catalog(tmdb)
        val update = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(5_000) { service.updates.first() }
        }
        val initial = service.block(titleId, service.prepareCatalog(titleId, details()), emptyMap())
        assertEquals(2, initial.seasons.single().episodes.size)
        started.await()
        release.complete(Unit)

        assertEquals("tv:95396", update.await().key)
        val refreshed = service.block(titleId, service.prepareCatalog(titleId, details()), emptyMap())
        assertEquals(3, refreshed.seasons.single().episodes.size)
        assertEquals("Третья", refreshed.seasons.single().episodes.last().name)
        assertEquals(listOf(1, 2, 3), episodes.episodesOf(titleId).map { it.episodeNumber })
    }

    @Test
    fun `a failing background refresh keeps the stored block`() = runBlocking {
        val titleId = createSeries()
        storedSeason(listOf(episode(1, "Первая"), episode(2, "Вторая")))
        episodes.saveEpisodes(titleId, listOf(EpisodeKey(1, 1), EpisodeKey(1, 2)), savedAt)
        now = ZonedDateTime.of(2026, 12, 22, 10, 0, 0, 0, zone)
        val attempted = CompletableDeferred<Unit>()
        val tmdb = tmdb {
            attempted.complete(Unit)
            throw TmdbUnreachableException("offline")
        }

        val service = catalog(tmdb)
        val block = service.block(titleId, service.prepareCatalog(titleId, details()), emptyMap())
        withTimeout(5_000) { attempted.await() }

        assertEquals(listOf("Первая", "Вторая"), block.seasons.single().episodes.map { it.name })
    }
}
