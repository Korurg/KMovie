package com.github.korurg.feature.title

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.domain.ReleaseSaveRequest
import com.github.korurg.database.domain.TitleSaveRequest
import com.github.korurg.database.domain.TitleTranslation
import com.github.korurg.database.domain.TorrentSaveRequest
import com.github.korurg.database.linkRelease
import com.github.korurg.di.configurationModule
import com.github.korurg.di.databaseModule
import com.github.korurg.di.httpClientModule
import com.github.korurg.di.serializationModule
import com.github.korurg.feature.home.di.homeModule
import com.github.korurg.feature.jackett.di.jackettModule
import com.github.korurg.feature.library.di.libraryModule
import com.github.korurg.feature.playback.di.playerModule
import com.github.korurg.feature.search.di.searchModule
import com.github.korurg.feature.title.di.titleModule
import com.github.korurg.feature.tmdb.di.tmdbModule
import com.github.korurg.feature.torrserver.di.torrServerModule
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.video.VideoQuality
import kotlinx.coroutines.runBlocking
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.mp.KoinPlatform
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The title card's torrent block: which torrents the library holds for a title.
 *
 * The join is the point — a torrent alone knows nothing about a title, and a title
 * knows nothing about a torrent — so the test writes both sides through the real
 * repositories instead of mocking the join.
 */
class TitleTorrentsTest {

    private val directory = Files.createTempDirectory("kmovie-title-torrents")

    @AfterTest
    fun cleanUp() {
        stopKoin()
        directory.toFile().deleteRecursively()
    }

    private fun startAppKoin() {
        startKoin {
            modules(
                databaseModule(databasePath = { directory.resolve("kmovie.db") }),
                configurationModule(configurationPath = directory.resolve("config.json")),
                serializationModule(),
                httpClientModule(),
                jackettModule(),
                torrServerModule(),
                playerModule(),
                tmdbModule(),
                titleModule(),
                searchModule(),
                homeModule(),
                libraryModule(),
            )
        }
    }

    @Test
    fun `a title lists the torrents of its releases, newest first`() {
        startAppKoin()
        val koin = KoinPlatform.getKoin()
        val service = koin.get<TitleService>()
        val titles = koin.get<TitleRepository>()
        val releases = koin.get<ReleaseTorrentRepository>()

        val title = titles.saveTitle(
            TitleSaveRequest(
                mediaType = MediaType.MOVIE,
                tmdbId = 693134,
                translation = TitleTranslation(
                    language = Language.RU,
                    title = "Дюна: Часть вторая",
                    originalTitle = "Dune: Part Two",
                    overview = null,
                ),
                posterPath = "/dune.jpg",
                backdropPath = null,
                releaseYear = 2024,
                voteAverage = 8.1,
            ),
        )
        val older = releases.saveTorrent(
            TorrentSaveRequest(hash = "a".repeat(40), title = "Dune 1080p", addedAt = 1_000),
        )
        val newer = releases.saveTorrent(
            TorrentSaveRequest(hash = "b".repeat(40), title = "Dune 2160p", addedAt = 2_000),
        )
        val firstRelease = releases.saveRelease(
            ReleaseSaveRequest(
                releaseKey = "magnet:first", title = "Dune 1080p", tracker = "rutracker", category = "movie",
                sizeBytes = 1_000, quality = VideoQuality.P1080, seeders = 5, peers = 1,
                publishedAt = null, releaseLink = "magnet:first",
            ),
        )
        val secondRelease = releases.saveRelease(
            ReleaseSaveRequest(
                releaseKey = "magnet:second", title = "Dune 2160p", tracker = "kinozal", category = "movie",
                sizeBytes = 2_000, quality = VideoQuality.P2160, seeders = 9, peers = 2,
                publishedAt = null, releaseLink = "magnet:second",
            ),
        )
        releases.link(firstRelease, older)
        releases.link(secondRelease, newer)
        titles.linkRelease(title, firstRelease)
        titles.linkRelease(title, secondRelease)

        val torrents = runBlocking { service.torrentsOf(title.id) }

        assertEquals(2, torrents.size)
        // The newest torrent is what the block calls the current one.
        assertEquals("b".repeat(40), torrents.first().hash)
        assertEquals("kinozal", torrents.first().tracker)
        assertEquals("2160p", torrents.first().quality)
        assertEquals(2_000, torrents.first().sizeBytes)
    }

    @Test
    fun `a title nobody downloaded has no torrents`() {
        startAppKoin()
        val koin = KoinPlatform.getKoin()
        val service = koin.get<TitleService>()
        val titles = koin.get<TitleRepository>()

        val title = titles.saveTitle(
            TitleSaveRequest(
                mediaType = MediaType.MOVIE,
                tmdbId = 603,
                translation = TitleTranslation(
                    language = Language.RU,
                    title = "Матрица",
                    originalTitle = "The Matrix",
                    overview = null,
                ),
                posterPath = null,
                backdropPath = null,
                releaseYear = 1999,
                voteAverage = 8.2,
            ),
        )

        assertTrue(runBlocking { service.torrentsOf(title.id) }.isEmpty())
    }
}
