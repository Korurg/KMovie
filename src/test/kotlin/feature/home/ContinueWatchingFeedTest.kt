package feature.home

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.entity.JackettRelease
import com.github.korurg.database.TmdbRepository
import com.github.korurg.database.entity.TitleTranslation
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.feature.home.ContinueWatchingFeed
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.video.VideoQuality
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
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
import kotlinx.coroutines.runBlocking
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
        }
    )

    private val sql: KSqlClient
    private val feed: ContinueWatchingFeed
    private val progress: WatchProgressRepository
    private val releases: ReleaseTorrentRepository
    private val tmdb: TmdbRepository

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
        tmdb = TmdbRepository(sql)
        feed = ContinueWatchingFeed(progress, releases, tmdb) { Language.RU }
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    private fun watch(position: Int = 120, duration: Int = 600) {
        progress.savePosition(
            torrentHash = hash,
            filePath = filePath,
            fileIndex = 1,
            positionSeconds = position,
            durationSeconds = duration,
            finished = false,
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
    }

    @Test
    fun `a release title is used when there is no TMDB poster`() {
        watch()
        val torrent = releases.saveTorrent(hash = hash, title = "Dune")
        val release = saveRelease("magnet:dune", title = "Dune: Part Two 2024 2160p")
        releases.link(release, torrent)

        val item = assertNotNull(runBlocking { feed.load() }.firstOrNull())

        assertEquals("Dune: Part Two 2024 2160p", item.title)
        assertEquals("rutracker", item.tracker)
        assertEquals("2160p", item.quality)
        assertNull(item.tmdbPosterPath)
    }

    @Test
    fun `a TMDB title supplies the localized name and the poster`() {
        watch()
        val torrent = releases.saveTorrent(hash = hash, title = "Dune")
        val first = saveRelease("magnet:first", title = "Dune first offer")
        val second = saveRelease("magnet:second", title = "Dune second offer")
        releases.link(first, torrent)
        releases.link(second, torrent)

        val title = tmdb.saveTitle(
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
        )
        // The link is written for an equivalent-but-separately-loaded title draft:
        // only its id matters, so the stored row must come back with its columns.
        tmdb.linkRelease(assertNotNull(tmdb.byTmdbId(MediaType.MOVIE, 693134)), second)

        val item = assertNotNull(runBlocking { feed.load() }.firstOrNull())

        assertEquals("/dune.jpg", item.tmdbPosterPath)
        assertEquals("Дюна: Часть вторая", item.title)
    }

    @Test
    fun `a title without a translation in the current language falls back to English`() {
        watch()
        val torrent = releases.saveTorrent(hash = hash, title = "Dune")
        val release = saveRelease("magnet:dune", title = "Dune release")
        releases.link(release, torrent)
        val title = tmdb.saveTitle(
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
        )
        tmdb.linkRelease(title, release)

        // The feed is asked for Russian, which was never stored for this title.
        val item = assertNotNull(runBlocking { feed.load() }.firstOrNull())

        assertEquals("Dune: Part Two", item.title)
    }

    @Test
    fun `one card per torrent`() {
        watch()
        progress.savePosition(
            torrentHash = hash,
            filePath = "Dune.Part.Two.2024.E02.mkv",
            fileIndex = 2,
            positionSeconds = 60,
            durationSeconds = 600,
            finished = false,
        )

        assertEquals(1, runBlocking { feed.load() }.size)
    }

    private fun saveRelease(key: String, title: String): JackettRelease =
        releases.saveRelease(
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
        )
}
