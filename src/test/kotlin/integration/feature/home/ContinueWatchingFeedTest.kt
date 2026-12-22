package com.github.korurg.integration.feature.home

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.PlaybackHistoryRepository
import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TitleKeys
import com.github.korurg.database.TitleLinksRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.TitleStatusRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.ReleaseRecord
import com.github.korurg.database.domain.application.ReleaseSaveRequest
import com.github.korurg.database.domain.application.TitleSaveRequest
import com.github.korurg.database.domain.application.TitleTranslation
import com.github.korurg.database.domain.application.TorrentSaveRequest
import com.github.korurg.database.domain.application.WatchPositionUpdate
import com.github.korurg.feature.home.ContinueWatchingService
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.serialization.AppJson
import com.github.korurg.shared.status.TitleStatus
import com.github.korurg.shared.video.VideoQuality
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.runBlocking
import liquibase.Contexts
import liquibase.LabelExpression
import liquibase.Liquibase
import liquibase.database.DatabaseFactory
import liquibase.database.jvm.JdbcConnection
import liquibase.resource.ClassLoaderResourceAccessor
import org.babyfish.jimmer.sql.dialect.SQLiteDialect
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.newKSqlClient
import org.babyfish.jimmer.sql.runtime.ConnectionManager
import java.nio.file.Files
import kotlin.io.path.absolutePathString
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * "Continue watching" joins watch progress, the release link and the TMDB title.
 *
 * The behaviour worth pinning is the fallback: a poster needs a TMDB title, but the
 * resume point must appear even when nothing links the torrent to one, and the card's
 * title comes from the current language's translation.
 */
class ContinueWatchingFeedTest {

    private val directory = Files.createTempDirectory("kmovie-home")
    private val databasePath = directory.resolve("kmovie.db")
    private val hash = "08ada5a7a6183aae1e09d831df6748d566095a10"
    private val filePath = "Dune.Part.Two.2024.mkv"

    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${databasePath.absolutePathString()}"
            maximumPoolSize = 1
            addDataSourceProperty("busy_timeout", "5000")
            connectionInitSql = "PRAGMA foreign_keys = ON"
        },
    )

    private val sql: KSqlClient
    private val feed: ContinueWatchingService
    private val progress: WatchProgressRepository
    private val releases: ReleaseTorrentRepository
    private val tmdb: TitleRepository
    private val links: TitleLinksRepository
    private val statuses: TitleStatusRepository

    init {
        dataSource.connection.use { connection ->
            val database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(JdbcConnection(connection))
            Liquibase("db/changelog/db.changelog-master.yaml", ClassLoaderResourceAccessor(), database)
                .use { it.update(Contexts(), LabelExpression()) }
        }
        sql = newKSqlClient {
            setDialect(SQLiteDialect())
            setConnectionManager(ConnectionManager.simpleConnectionManager(dataSource))
        }
        progress = WatchProgressRepository(sql)
        releases = ReleaseTorrentRepository(sql)
        tmdb = TitleRepository(sql)
        links = TitleLinksRepository(sql)
        statuses = TitleStatusRepository(sql)
        val configuration = ConfigurationService(AppJson.file, directory.resolve("config.json"))
        configuration.save(
            appConfig = configuration.appConfig.copy(
                generalConfig = configuration.appConfig.generalConfig.copy(language = Language.RU),
            ),
        )
        feed = ContinueWatchingService(
            history = PlaybackHistoryRepository(sql),
            releases = releases,
            links = links,
            titleStatuses = statuses,
            configurationService = configuration,
        )
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    private fun watch(position: Int = 120, duration: Int = 600) {
        progress.savePosition(
            WatchPositionUpdate(
                torrentHash = hash,
                filePath = filePath,
                fileIndex = 1,
                positionSeconds = position,
                durationSeconds = duration,
                finished = false,
            ),
        )
    }

    @Test
    fun `a resume point without a release still becomes a card`() {
        watch()

        val item = assertNotNull(runBlocking { feed.load() }.firstOrNull())

        assertEquals(hash, item.torrentHash)
        assertEquals(filePath, item.filePath)
        assertEquals(120, item.positionSeconds)
        assertEquals(600, item.durationSeconds)
        // No release and no TMDB title: the file name stands in for the title.
        assertEquals("Dune.Part.Two.2024", item.title)
        assertNull(item.tmdbPosterPath)
        assertNull(item.tracker)
        // A film has no season or episode to name.
        assertEquals(MediaType.MOVIE, item.mediaType)
        assertNull(item.season)
        assertNull(item.episode)
    }

    @Test
    fun `a series card names the season and episode it stopped at`() {
        progress.savePosition(
            WatchPositionUpdate(
                torrentHash = hash,
                filePath = "Show/S02E05.mkv",
                fileIndex = 5,
                positionSeconds = 120,
                durationSeconds = 2400,
                finished = false,
            ),
        )

        val item = assertNotNull(runBlocking { feed.load() }.firstOrNull())

        assertEquals(MediaType.TV, item.mediaType)
        assertEquals(2, item.season)
        assertEquals(5, item.episode)
    }

    @Test
    fun `a release title is used when there is no TMDB poster`() {
        watch()
        val torrent = releases.saveTorrent(TorrentSaveRequest(hash = hash, title = "Dune"))
        val release = saveRelease("magnet:dune", title = "Dune: Part Two 2024 2160p")
        releases.link(release, torrent)

        val item = assertNotNull(runBlocking { feed.load() }.firstOrNull())

        assertEquals("Dune: Part Two 2024 2160p", item.title)
        assertEquals("rutracker", item.tracker)
        assertEquals("2160p", item.quality)
        assertNull(item.tmdbPosterPath)
    }

    @Test
    fun `a release-born title shows its release-name fallback`() {
        watch()
        val torrent = releases.saveTorrent(TorrentSaveRequest(hash = hash, title = "Dune"))
        val release = saveRelease("magnet:dune", title = "Dune 2024 release")
        releases.link(release, torrent)
        val title = tmdb.saveReleaseTitle(MediaType.MOVIE, "Dune: Part Two", 2024)
        links.linkRelease(title, release)

        val item = assertNotNull(runBlocking { feed.load() }.firstOrNull())

        assertEquals("Dune: Part Two", item.title)
        assertEquals("Dune: Part Two", item.tmdbTitle)
        assertNull(item.tmdbPosterPath)
    }

    @Test
    fun `a TMDB title supplies the localized name and the poster`() {
        watch()
        val torrent = releases.saveTorrent(TorrentSaveRequest(hash = hash, title = "Dune"))
        val first = saveRelease("magnet:first", title = "Dune first offer")
        val second = saveRelease("magnet:second", title = "Dune second offer")
        releases.link(first, torrent)
        releases.link(second, torrent)

        tmdb.saveTitle(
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
        // The link is written for an equivalent-but-separately-loaded title draft:
        // only its id matters, so the stored row must come back with its columns.
        links.linkRelease(
            assertNotNull(tmdb.byExternalId(TitleKeys.EXTERNAL_SOURCE_TMDB, MediaType.MOVIE, "693134")),
            second,
        )

        val item = assertNotNull(runBlocking { feed.load() }.firstOrNull())

        assertEquals("/dune.jpg", item.tmdbPosterPath)
        assertEquals("Дюна: Часть вторая", item.title)
    }

    @Test
    fun `a title without a translation in the current language falls back to English`() {
        watch()
        val torrent = releases.saveTorrent(TorrentSaveRequest(hash = hash, title = "Dune"))
        val release = saveRelease("magnet:dune", title = "Dune release")
        releases.link(release, torrent)
        val title = tmdb.saveTitle(
            TitleSaveRequest(
                mediaType = MediaType.MOVIE,
                tmdbId = 693134,
                translation = TitleTranslation(
                    language = Language.EN,
                    title = "Dune: Part Two",
                    originalTitle = "Dune: Part Two",
                    overview = null,
                ),
                posterPath = "/dune.jpg",
                backdropPath = null,
                releaseYear = 2024,
                voteAverage = 8.1,
            ),
        )
        links.linkRelease(title, release)

        // The feed is asked for Russian, which was never stored for this title.
        val item = assertNotNull(runBlocking { feed.load() }.firstOrNull())

        assertEquals("Dune: Part Two", item.title)
    }

    @Test
    fun `one card per torrent`() {
        watch()
        progress.savePosition(
            WatchPositionUpdate(
                torrentHash = hash,
                filePath = "Dune.Part.Two.2024.E02.mkv",
                fileIndex = 2,
                positionSeconds = 60,
                durationSeconds = 600,
                finished = false,
            ),
        )

        assertEquals(1, runBlocking { feed.load() }.size)
    }

    @Test
    fun `two torrents of the same film take one card`() {
        // The same film downloaded twice: a different release link, a different
        // infohash, the same title. The rail must not show it twice.
        val secondHash = "1".repeat(40)
        watch()
        progress.savePosition(
            WatchPositionUpdate(
                torrentHash = secondHash,
                filePath = "Dune.Part.Two.2024.WEB-DL.mkv",
                fileIndex = 1,
                positionSeconds = 30,
                durationSeconds = 600,
                finished = false,
            ),
        )
        releases.saveTorrent(TorrentSaveRequest(hash = hash, title = "Dune disk one"))
        releases.saveTorrent(TorrentSaveRequest(hash = secondHash, title = "Dune disk two"))

        val items = runBlocking { feed.load() }

        assertEquals(1, items.size)
        // The copy watched last is the one the rail keeps.
        assertEquals(secondHash, items.first().torrentHash)
    }

    @Test
    fun `two copies of one TMDB title take one card even when the releases differ`() {
        val secondHash = "1".repeat(40)
        watch()
        progress.savePosition(
            WatchPositionUpdate(
                torrentHash = secondHash,
                filePath = "Dune.Part.Two.2024.2160p.mkv",
                fileIndex = 1,
                positionSeconds = 30,
                durationSeconds = 600,
                finished = false,
            ),
        )
        val firstTorrent = releases.saveTorrent(TorrentSaveRequest(hash = hash, title = "Dune first"))
        val secondTorrent = releases.saveTorrent(TorrentSaveRequest(hash = secondHash, title = "Dune second"))
        val first = saveRelease("magnet:first", title = "Дюна: Часть вторая / Dune 2024")
        val second = saveRelease("magnet:second", title = "Dune.Part.Two.2024.2160p")
        releases.link(first, firstTorrent)
        releases.link(second, secondTorrent)
        val title = tmdb.saveTitle(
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
        links.linkRelease(title, first)
        links.linkRelease(title, second)

        assertEquals(1, runBlocking { feed.load() }.size)
    }

    @Test
    fun `different films without metadata keep their own cards`() {
        watch()
        val otherHash = "2".repeat(40)
        progress.savePosition(
            WatchPositionUpdate(
                torrentHash = otherHash,
                filePath = "Alien.1979.mkv",
                fileIndex = 1,
                positionSeconds = 30,
                durationSeconds = 600,
                finished = false,
            ),
        )
        releases.saveTorrent(TorrentSaveRequest(hash = hash, title = "Dune disk"))
        releases.saveTorrent(TorrentSaveRequest(hash = otherHash, title = "Alien disk"))

        assertEquals(2, runBlocking { feed.load() }.size)
    }

    @Test
    fun `a title moved out of watching leaves the continue watching rail`() {
        watch()
        val torrent = releases.saveTorrent(TorrentSaveRequest(hash = hash, title = "Dune"))
        val release = saveRelease("magnet:dune", title = "Dune release")
        releases.link(release, torrent)
        val title = tmdb.saveReleaseTitle(MediaType.MOVIE, "Dune", 2024)
        links.linkRelease(title, release)

        assertEquals(1, runBlocking { feed.load() }.size)

        for (status in listOf(TitleStatus.PLANNED, TitleStatus.DROPPED, TitleStatus.POSTPONED)) {
            statuses.setStatus(title.id, status)
            assertEquals(emptyList(), runBlocking { feed.load() }, "status $status must be hidden")
        }
        for (status in listOf(TitleStatus.WATCHING, TitleStatus.WATCHED, TitleStatus.AWAITING)) {
            statuses.setStatus(title.id, status)
            assertEquals(1, runBlocking { feed.load() }.size, "status $status must stay visible")
        }
    }

    private fun saveRelease(key: String, title: String): ReleaseRecord = releases.saveRelease(
        ReleaseSaveRequest(
            releaseKey = key,
            title = title,
            tracker = "rutracker",
            category = "movie",
            sizeBytes = 1024,
            quality = VideoQuality.P2160,
            seeders = 10,
            peers = 1,
            publishedAt = null,
            releaseLink = key,
        ),
    )
}
