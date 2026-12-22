package com.github.korurg.integration.database

import com.github.korurg.database.TitleRepository
import com.github.korurg.database.TitleStatusRepository
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus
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
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Collection statuses against the real changelog: one row per marked title, the
 * status and favourite mark survive each other's updates, and the row disappears
 * when the last mark is removed.
 */
class TitleStatusRepositoryTest {

    private val directory = Files.createTempDirectory("kmovie-title-status")
    private val databasePath = directory.resolve("kmovie.db")

    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${databasePath.absolutePathString()}"
            maximumPoolSize = 1
            addDataSourceProperty("busy_timeout", "5000")
            connectionInitSql = "PRAGMA foreign_keys = ON"
        },
    )

    private val repository: TitleStatusRepository
    private val titles: TitleRepository

    init {
        dataSource.connection.use { connection ->
            val database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(JdbcConnection(connection))
            Liquibase("db/changelog/db.changelog-master.yaml", ClassLoaderResourceAccessor(), database)
                .use { it.update(Contexts(), LabelExpression()) }
        }
        val client: KSqlClient = newKSqlClient {
            setDialect(SQLiteDialect())
            setConnectionManager(ConnectionManager.simpleConnectionManager(dataSource))
        }
        repository = TitleStatusRepository(client)
        titles = TitleRepository(client)
    }

    @AfterTest
    fun cleanUp() {
        dataSource.close()
        directory.toFile().deleteRecursively()
    }

    private fun saveTitle(name: String = "Sintel"): Long = titles.saveReleaseTitle(MediaType.MOVIE, name, 2010).id

    @Test
    fun `an untouched title has no status row`() {
        val titleId = saveTitle()

        assertNull(repository.find(titleId))
        assertTrue(repository.all().isEmpty())
    }

    @Test
    fun `setting a status stores it and reads it back`() {
        val titleId = saveTitle()

        val stored = repository.setStatus(titleId, TitleStatus.PLANNED, now = 100)

        assertEquals(titleId, stored.titleId)
        assertEquals(TitleStatus.PLANNED, stored.status)
        assertFalse(stored.favorite)
        assertEquals(100, stored.updatedAt)
        assertEquals(stored, repository.find(titleId))
    }

    @Test
    fun `changing the status keeps one row and its favourite mark`() {
        val titleId = saveTitle()
        repository.setFavorite(titleId, true, now = 100)

        val stored = repository.setStatus(titleId, TitleStatus.WATCHING, now = 200)

        assertEquals(TitleStatus.WATCHING, stored.status)
        assertTrue(stored.favorite)
        assertEquals(200, stored.updatedAt)
        assertEquals(1, repository.all().size)
    }

    @Test
    fun `favourite can be set without a status and survives status changes`() {
        val titleId = saveTitle()

        val favoriteOnly = assertNotNull(repository.setFavorite(titleId, true, now = 100))
        assertNull(favoriteOnly.status)
        assertTrue(favoriteOnly.favorite)

        val withStatus = repository.setStatus(titleId, TitleStatus.DROPPED, now = 200)
        assertTrue(withStatus.favorite)
        assertEquals(TitleStatus.DROPPED, withStatus.status)
    }

    @Test
    fun `removing the favourite mark keeps a status`() {
        val titleId = saveTitle()
        repository.setStatus(titleId, TitleStatus.POSTPONED, now = 100)
        repository.setFavorite(titleId, true, now = 150)

        val stored = assertNotNull(repository.setFavorite(titleId, false, now = 200))

        assertEquals(TitleStatus.POSTPONED, stored.status)
        assertFalse(stored.favorite)
        assertEquals(200, stored.updatedAt)
        assertNotNull(repository.find(titleId))
    }

    @Test
    fun `removing the last mark deletes the row`() {
        val titleId = saveTitle()
        repository.setFavorite(titleId, true, now = 100)

        assertNull(repository.setFavorite(titleId, false, now = 200))
        assertNull(repository.find(titleId))
        assertTrue(repository.all().isEmpty())
    }

    @Test
    fun `clearing favorite of an unmarked title is a no-op`() {
        val titleId = saveTitle()

        assertNull(repository.setFavorite(titleId, false, now = 100))
        assertTrue(repository.all().isEmpty())
    }

    @Test
    fun `batch lookup returns only marked titles`() {
        val first = saveTitle("First")
        val second = saveTitle("Second")
        val third = saveTitle("Third")
        repository.setStatus(first, TitleStatus.WATCHED, now = 100)
        repository.setFavorite(second, true, now = 100)

        val found = repository.findAll(listOf(first, second, third, first))

        assertEquals(setOf(first, second), found.keys)
        assertEquals(TitleStatus.WATCHED, found[first]?.status)
        assertNull(found[second]?.status)
        assertTrue(found[second]?.favorite == true)
        assertTrue(repository.findAll(emptyList()).isEmpty())
    }

    @Test
    fun `setStatusIfAbsent fills a favourite-only row and keeps the mark`() {
        val titleId = saveTitle()
        repository.setFavorite(titleId, true, now = 100)

        val stored = repository.setStatusIfAbsent(titleId, TitleStatus.AWAITING, now = 200)

        assertEquals(TitleStatus.AWAITING, stored.status)
        assertTrue(stored.favorite)
        assertEquals(200, stored.updatedAt)
        assertEquals(stored, repository.find(titleId))
    }

    @Test
    fun `setStatusIfAbsent keeps a status already stored`() {
        val titleId = saveTitle()
        repository.setStatus(titleId, TitleStatus.WATCHED, now = 100)

        val kept = repository.setStatusIfAbsent(titleId, TitleStatus.WATCHING, now = 200)

        assertEquals(TitleStatus.WATCHED, kept.status)
        assertEquals(100, kept.updatedAt)
        assertEquals(1, repository.all().size)
    }

    @Test
    fun `deleting a title removes its status row`() {
        val titleId = saveTitle()
        repository.setStatus(titleId, TitleStatus.WATCHED, now = 100)

        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate("DELETE FROM title WHERE id = $titleId")
            }
        }

        assertNull(repository.find(titleId))
        assertTrue(repository.all().isEmpty())
    }
}
