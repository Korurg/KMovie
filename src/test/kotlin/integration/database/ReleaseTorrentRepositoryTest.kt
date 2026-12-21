package com.github.korurg.integration.database

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.domain.application.ReleaseSaveRequest
import com.github.korurg.database.domain.application.TorrentSaveRequest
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
import org.babyfish.jimmer.sql.kt.newKSqlClient
import org.babyfish.jimmer.sql.runtime.ConnectionManager
import java.nio.file.Files
import kotlin.io.path.absolutePathString
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Runs the real Liquibase changelog against a temporary SQLite file and checks the
 * repository against it: deduplication, the release-torrent link and the join used
 * by the torrents screen.
 */
class ReleaseTorrentRepositoryTest {

    private val directory = Files.createTempDirectory("kmovie-db")
    private val databasePath = directory.resolve("kmovie.db")

    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${databasePath.absolutePathString()}"
            maximumPoolSize = 1
            addDataSourceProperty("busy_timeout", "5000")
            connectionInitSql = "PRAGMA foreign_keys = ON"
        },
    )

    private val repository: ReleaseTorrentRepository

    init {
        dataSource.connection.use { connection ->
            val database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(JdbcConnection(connection))
            Liquibase("db/changelog/db.changelog-master.yaml", ClassLoaderResourceAccessor(), database)
                .use { it.update(Contexts(), LabelExpression()) }
        }
        val client = newKSqlClient {
            setDialect(SQLiteDialect())
            setConnectionManager(ConnectionManager.simpleConnectionManager(dataSource))
        }
        repository = ReleaseTorrentRepository(client)
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `changelog creates the tables`() {
        val tables = dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT name FROM sqlite_master WHERE type='table'").use { rows ->
                    buildList { while (rows.next()) add(rows.getString(1)) }
                }
            }
        }

        assertTrue("jackett_release" in tables, "tables: $tables")
        assertTrue("torrserver_torrent" in tables, "tables: $tables")
        assertTrue("release_torrent" in tables, "tables: $tables")
        assertTrue("watch_progress" in tables, "tables: $tables")
        assertTrue("tmdb_genre" in tables, "tables: $tables")
        assertTrue("tmdb_genre_translation" in tables, "tables: $tables")
        assertTrue("tmdb_title" in tables, "tables: $tables")
        assertTrue("tmdb_title_translation" in tables, "tables: $tables")
        assertTrue("tmdb_title_genre" in tables, "tables: $tables")
        assertTrue("tmdb_season" in tables, "tables: $tables")
        assertTrue("tmdb_season_translation" in tables, "tables: $tables")
        assertTrue("tmdb_episode" in tables, "tables: $tables")
        assertTrue("tmdb_episode_translation" in tables, "tables: $tables")
        assertTrue("tmdb_person" in tables, "tables: $tables")
        assertTrue("tmdb_title_cast" in tables, "tables: $tables")
        assertTrue("tmdb_title_crew" in tables, "tables: $tables")
        assertTrue("tmdb_country" in tables, "tables: $tables")
        assertTrue("tmdb_title_country" in tables, "tables: $tables")
        assertTrue("tmdb_company" in tables, "tables: $tables")
        assertTrue("tmdb_title_company" in tables, "tables: $tables")
        assertTrue("tmdb_spoken_language" in tables, "tables: $tables")
        assertTrue("tmdb_title_spoken_language" in tables, "tables: $tables")
        assertTrue("tmdb_popular" in tables, "tables: $tables")
        // The legacy TMDB release link was replaced by title_release and is gone; its
        // absence is part of the schema contract now.
        assertFalse("tmdb_release" in tables, "legacy tables must be gone: $tables")
        assertFalse("tmdb_popular_cache" in tables, "the JSON popular cache must be gone: $tables")
        assertFalse("title_translation" in tables, "legacy title translations must be gone: $tables")
        assertFalse("title_external_id" in tables, "legacy external ids must be gone: $tables")
        assertFalse("episode_translation" in tables, "legacy episode translations must be gone: $tables")
    }

    @Test
    fun `saving the same release twice keeps one row`() {
        val magnet = "magnet:?xt=urn:btih:08ada5a7a6183aae1e09d831df6748d566095a10&dn=Dune"

        val first = repository.saveRelease(
            ReleaseSaveRequest(
                releaseKey = magnet,
                title = "Dune",
                tracker = "rutracker",
                category = "movie",
                sizeBytes = 100,
                quality = VideoQuality.P1080,
                seeders = 5,
                peers = 1,
                publishedAt = null,
                releaseLink = magnet,
            ),
        )
        val second = repository.saveRelease(
            ReleaseSaveRequest(
                releaseKey = magnet,
                title = "Dune: Part Two",
                tracker = "rutracker",
                category = "movie",
                sizeBytes = 200,
                quality = VideoQuality.P2160,
                seeders = 9,
                peers = 3,
                publishedAt = null,
                releaseLink = magnet,
            ),
        )

        assertEquals(first.id, second.id)
        assertEquals("Dune: Part Two", second.title)
        assertEquals(9, second.seeders)
        // A new row must receive a generated id, not the default one: an explicitly
        // specified id = 0 made Jimmer upsert every new release into a single row.
        assertTrue(first.id > 0, "new release must get a generated id, got ${first.id}")
    }

    @Test
    fun `different releases get different rows`() {
        val first = repository.saveRelease(
            ReleaseSaveRequest(
                releaseKey = "magnet:first", title = "First", tracker = null, category = null,
                sizeBytes = null, quality = null, seeders = null, peers = null,
                publishedAt = null, releaseLink = null,
            ),
        )
        val second = repository.saveRelease(
            ReleaseSaveRequest(
                releaseKey = "magnet:second", title = "Second", tracker = null, category = null,
                sizeBytes = null, quality = null, seeders = null, peers = null,
                publishedAt = null, releaseLink = null,
            ),
        )

        assertNotEquals(first.id, second.id)
        assertEquals("Second", assertNotNull(repository.byReleaseKey("magnet:second")).title)
        assertEquals("First", assertNotNull(repository.byReleaseKey("magnet:first")).title)
    }

    @Test
    fun `different torrents get different rows`() {
        val first = repository.saveTorrent(TorrentSaveRequest(hash = "aaa1", title = "A"))
        val second = repository.saveTorrent(TorrentSaveRequest(hash = "bbb2", title = "B"))

        assertNotEquals(first.id, second.id)
        assertEquals("B", assertNotNull(repository.byHash("bbb2")).title)
    }

    @Test
    fun `same torrent hash is not duplicated and can back several releases`() {
        val hash = "08ada5a7a6183aae1e09d831df6748d566095a10"
        val first = repository.saveTorrent(TorrentSaveRequest(hash = hash, title = "Dune"))
        val second = repository.saveTorrent(TorrentSaveRequest(hash = hash.uppercase(), title = "Dune (server title)"))

        assertEquals(first.id, second.id)

        val releaseA = repository.saveRelease(
            ReleaseSaveRequest(
                releaseKey = "magnet:a", title = "A", tracker = "t", category = null,
                sizeBytes = null, quality = null, seeders = null, peers = null,
                publishedAt = null, releaseLink = "magnet:a",
            ),
        )
        val releaseB = repository.saveRelease(
            ReleaseSaveRequest(
                releaseKey = "magnet:b", title = "B", tracker = "t", category = null,
                sizeBytes = null, quality = null, seeders = null, peers = null,
                publishedAt = null, releaseLink = "magnet:b",
            ),
        )
        repository.link(releaseA, first)
        repository.link(releaseB, first)
        // Linking the same pair twice must not fail or duplicate.
        repository.link(releaseA, first)

        val linked = repository.linkedByHashes(listOf(hash))

        assertNotNull(linked[hash])
        // One torrent can back several releases; the screen shows the first link
        // found, and the test pins that a link exists rather than which one.
        assertTrue(linked.getValue(hash).release.title in setOf("A", "B"))
    }

    @Test
    fun `linkedByHashes ignores unknown torrents`() {
        assertTrue(repository.linkedByHashes(listOf("deadbeef")).isEmpty())
        assertTrue(repository.linkedByHashes(emptyList()).isEmpty())
        assertTrue(repository.releasesByHashes(listOf("deadbeef")).isEmpty())
        assertTrue(repository.releasesByHashes(emptyList()).isEmpty())
    }

    @Test
    fun `releaseIdsByHashes returns every release behind a torrent`() {
        val hash = "08ada5a7a6183aae1e09d831df6748d566095a10"
        val torrent = repository.saveTorrent(TorrentSaveRequest(hash = hash, title = "Dune"))
        val releaseA = repository.saveRelease(
            ReleaseSaveRequest(
                releaseKey = "magnet:ra", title = "A", tracker = "t", category = null,
                sizeBytes = null, quality = null, seeders = null, peers = null,
                publishedAt = null, releaseLink = "magnet:ra",
            ),
        )
        val releaseB = repository.saveRelease(
            ReleaseSaveRequest(
                releaseKey = "magnet:rb", title = "B", tracker = "t", category = null,
                sizeBytes = null, quality = null, seeders = null, peers = null,
                publishedAt = null, releaseLink = "magnet:rb",
            ),
        )
        repository.link(releaseA, torrent)
        repository.link(releaseB, torrent)

        // The torrent list shows one release; the home screen needs both, because the
        // TMDB link may be attached to either of them.
        assertEquals(setOf("A", "B"), repository.releasesByHashes(listOf(hash)).getValue(hash).map { it.title }.toSet())
        assertEquals(1, repository.linkedByHashes(listOf(hash)).size)
    }
}
