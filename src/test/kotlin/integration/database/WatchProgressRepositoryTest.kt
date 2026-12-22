package com.github.korurg.integration.database

import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.EpisodeKey
import com.github.korurg.database.domain.application.WatchPositionUpdate
import com.github.korurg.database.domain.application.WatchStartRequest
import com.github.korurg.shared.media.MediaType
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Watch history and resume points against the real changelog: one row per file, a
 * start bumps the counter without moving the playhead, and a finished file keeps its
 * position so the last minutes can still be resumed.
 */
class WatchProgressRepositoryTest {

    private val directory = Files.createTempDirectory("kmovie-watch")
    private val databasePath = directory.resolve("kmovie.db")
    private val hash = "08ada5a7a6183aae1e09d831df6748d566095a10"

    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${databasePath.absolutePathString()}"
            maximumPoolSize = 1
            addDataSourceProperty("busy_timeout", "5000")
            // The same settings the app's pool uses: a test database without foreign
            // keys hides a cascade bug the app would hit.
            connectionInitSql = "PRAGMA foreign_keys = ON"
        },
    )

    private val repository: WatchProgressRepository
    private val titles: TitleRepository
    private val episodes: EpisodeRepository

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
        repository = WatchProgressRepository(client)
        titles = TitleRepository(client)
        episodes = EpisodeRepository(client)
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `there is nothing to resume before the first session`() {
        assertNull(repository.find(hash, "Sintel.mkv"))
    }

    @Test
    fun `marking watched creates the row but keeps the playhead`() {
        val created = repository.markWatched(WatchStartRequest(hash, "Sintel.mkv", fileIndex = 6))

        assertEquals("Sintel.mkv", created.filePath, "the saved row is read back whole, got $created")
        val stored = assertNotNull(repository.find(hash, "Sintel.mkv"))
        assertEquals(1, stored.watchCount)
        assertEquals(6, stored.fileIndex)
        assertEquals(0, stored.positionSeconds)
    }

    @Test
    fun `saving a position stores it for the same file`() {
        repository.markWatched(WatchStartRequest(hash, "Sintel.mkv", 6))
        repository.savePosition(
            WatchPositionUpdate(hash, "Sintel.mkv", 6, positionSeconds = 754, durationSeconds = 888, finished = false),
        )

        val stored = assertNotNull(repository.find(hash, "Sintel.mkv"))
        assertEquals(754, stored.positionSeconds)
        assertEquals(888, stored.durationSeconds)
        assertEquals(1, stored.watchCount, "saving a position must not count as a new session")
    }

    @Test
    fun `a second session keeps one row and bumps the counter`() {
        repository.markWatched(WatchStartRequest(hash, "Sintel.mkv", 6))
        repository.savePosition(WatchPositionUpdate(hash, "Sintel.mkv", 6, 754, 888, finished = false))
        repository.markWatched(WatchStartRequest(hash, "Sintel.mkv", 6))

        val stored = assertNotNull(repository.find(hash, "Sintel.mkv"))
        assertEquals(2, stored.watchCount)
        assertEquals(754, stored.positionSeconds, "starting again must not lose the resume point")
    }

    @Test
    fun `a finished file keeps its position and its duration`() {
        repository.markWatched(WatchStartRequest(hash, "Sintel.mkv", 6))
        repository.savePosition(WatchPositionUpdate(hash, "Sintel.mkv", 6, 880, 888, finished = true))

        val stored = assertNotNull(repository.find(hash, "Sintel.mkv"))
        assertTrue(stored.finished)
        // "Finished" comes from a share of the length, so it is a guess: the resume
        // point is kept and Watch continues at it instead of starting over.
        assertEquals(880, stored.positionSeconds)
        assertEquals(888, stored.durationSeconds)
    }

    @Test
    fun `watching part of a finished film again does not unmark it`() {
        repository.markWatched(WatchStartRequest(hash, "Sintel.mkv", 6))
        repository.savePosition(WatchPositionUpdate(hash, "Sintel.mkv", 6, 880, 888, finished = true))
        repository.markWatched(WatchStartRequest(hash, "Sintel.mkv", 6))
        repository.savePosition(WatchPositionUpdate(hash, "Sintel.mkv", 6, 120, 888, finished = false))

        val stored = assertNotNull(repository.find(hash, "Sintel.mkv"))
        assertTrue(stored.finished)
        // The new playhead is the last thing the user saw, even though the file is
        // still marked as watched: the marker and the resume point are independent.
        assertEquals(120, stored.positionSeconds)
        assertEquals(2, stored.watchCount)
    }

    @Test
    fun `different files of one torrent are separate rows`() {
        repository.markWatched(WatchStartRequest(hash, "S01E01.mkv", 1))
        repository.markWatched(WatchStartRequest(hash, "S01E02.mkv", 2))
        repository.savePosition(WatchPositionUpdate(hash, "S01E01.mkv", 1, 100, 3000, finished = false))

        val byHash = repository.byHashes(listOf(hash))
        assertEquals(2, byHash[hash]?.size)
        assertEquals(100, byHash[hash]?.first { it.filePath == "S01E01.mkv" }?.positionSeconds)
    }

    @Test
    fun `the hash is matched case-insensitively`() {
        repository.markWatched(WatchStartRequest(hash, "Sintel.mkv", 6))

        assertNotNull(repository.find(hash.uppercase(), "Sintel.mkv"))
    }

    @Test
    fun `history is ordered by the last session`() {
        repository.markWatched(WatchStartRequest(hash, "first.mkv", 1))
        repository.markWatched(WatchStartRequest(hash, "second.mkv", 2))

        val oldest = assertNotNull(repository.find(hash, "first.mkv"))
        val newest = assertNotNull(repository.find(hash, "second.mkv"))
        assertTrue(newest.lastWatchedAt >= oldest.lastWatchedAt)

        assertEquals(listOf("second.mkv", "first.mkv"), repository.history().take(2).map { it.filePath })
    }

    @Test
    fun `history pages keep the order and skip the first rows`() {
        repository.markWatched(WatchStartRequest(hash, "first.mkv", 1))
        Thread.sleep(2)
        repository.markWatched(WatchStartRequest(hash, "second.mkv", 2))
        Thread.sleep(2)
        repository.markWatched(WatchStartRequest(hash, "third.mkv", 3))

        assertEquals(listOf("third.mkv", "second.mkv"), repository.history(limit = 2).map { it.filePath })
        assertEquals(listOf("second.mkv", "first.mkv"), repository.history(limit = 2, offset = 1).map { it.filePath })
    }

    @Test
    fun `deleting by hashes or episodes removes matching rows and keeps others`() {
        val titleId = titles.saveReleaseTitle(MediaType.TV, "Show", 2020).id
        val episodeId = episodes.saveEpisodes(titleId, listOf(EpisodeKey(1, 1))).single().id
        repository.markWatched(WatchStartRequest("hash-a", "by-hash.mkv", 1))
        repository.markWatched(WatchStartRequest("hash-b", "by-episode.mkv", 1, episodeId = episodeId))
        repository.markWatched(WatchStartRequest("hash-c", "keep.mkv", 1))

        assertEquals(2, repository.delete(listOf("HASH-A"), listOf(episodeId)))

        assertNull(repository.find("hash-a", "by-hash.mkv"))
        assertNull(repository.find("hash-b", "by-episode.mkv"))
        assertNotNull(repository.find("hash-c", "keep.mkv"))
        assertEquals(0, repository.delete(emptyList(), emptyList()))
    }
}
