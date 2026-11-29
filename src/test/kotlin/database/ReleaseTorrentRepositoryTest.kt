package database

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.jackett.domain.SearchResult
import com.github.korurg.jackett.domain.VideoQuality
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
            connectionInitSql = "PRAGMA foreign_keys = ON"
        }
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

    private fun result(title: String, magnet: String) = SearchResult(
        title = title,
        size = 1024L,
        quality = VideoQuality.P1080,
        categories = listOf("2000"),
        audio = emptyList(),
        seasons = emptyList(),
        seeders = 10,
        peers = 2,
        episodeCount = 0,
        avgEpisodeSeconds = null,
        totalSeconds = null,
        magnetUri = magnet,
        tracker = "rutracker",
    )

    @Test
    fun `changelog creates the three tables`() {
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
    }

    @Test
    fun `saving the same release twice keeps one row`() {
        val magnet = "magnet:?xt=urn:btih:08ada5a7a6183aae1e09d831df6748d566095a10&dn=Dune"

        val first = repository.saveRelease(
            releaseKey = magnet,
            title = "Dune",
            tracker = "rutracker",
            category = "movie",
            sizeBytes = 100,
            quality = "P1080",
            seeders = 5,
            peers = 1,
            publishedAt = null,
            releaseLink = magnet,
        )
        val second = repository.saveRelease(
            releaseKey = magnet,
            title = "Dune: Part Two",
            tracker = "rutracker",
            category = "movie",
            sizeBytes = 200,
            quality = "P2160",
            seeders = 9,
            peers = 3,
            publishedAt = null,
            releaseLink = magnet,
        )

        assertEquals(first.id, second.id)
        assertEquals("Dune: Part Two", second.title)
        assertEquals(9, second.seeders)
    }

    @Test
    fun `same torrent hash is not duplicated and can back several releases`() {
        val hash = "08ada5a7a6183aae1e09d831df6748d566095a10"
        val first = repository.saveTorrent(hash = hash, title = "Dune")
        val second = repository.saveTorrent(hash = hash.uppercase(), title = "Dune (server title)")

        assertEquals(first.id, second.id)

        val releaseA = repository.saveRelease(
            releaseKey = "magnet:a", title = "A", tracker = "t", category = null,
            sizeBytes = null, quality = null, seeders = null, peers = null,
            publishedAt = null, releaseLink = "magnet:a",
        )
        val releaseB = repository.saveRelease(
            releaseKey = "magnet:b", title = "B", tracker = "t", category = null,
            sizeBytes = null, quality = null, seeders = null, peers = null,
            publishedAt = null, releaseLink = "magnet:b",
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
    }
}
