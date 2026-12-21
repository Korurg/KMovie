package com.github.korurg.integration.database

import liquibase.Contexts
import liquibase.LabelExpression
import liquibase.Liquibase
import liquibase.database.DatabaseFactory
import liquibase.database.jvm.JdbcConnection
import liquibase.resource.ClassLoaderResourceAccessor
import java.nio.file.Files
import java.sql.DriverManager
import java.sql.Statement
import kotlin.io.path.absolutePathString
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The cleanup migration drops the legacy tables and the old TMDB columns of `title`
 * without touching application titles, episodes, TMDB rows or watch history.
 */
class LegacyCleanupMigrationTest {

    private val directory = Files.createTempDirectory("kmovie-cleanup-migration")
    private val databasePath = directory.resolve("kmovie.db")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    private fun update(count: Int? = null) {
        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            val database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(JdbcConnection(connection))
            Liquibase("db/changelog/db.changelog-master.yaml", ClassLoaderResourceAccessor(), database)
                .use { liquibase ->
                    if (count == null) {
                        liquibase.update(Contexts(), LabelExpression())
                    } else {
                        liquibase.update(count, Contexts(), LabelExpression())
                    }
                }
        }
    }

    private fun withStatement(block: (Statement) -> Unit) {
        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            connection.createStatement().use(block)
        }
    }

    private fun seedRows() {
        withStatement { statement ->
            statement.executeUpdate(
                "INSERT INTO tmdb_title (id, tmdb_id, media_type, created_at, updated_at) " +
                    "VALUES (1, 95396, 'TV', 100, 100)",
            )
            statement.executeUpdate(
                "INSERT INTO tmdb_season (id, tmdb_title_id, season_number, episode_count, " +
                    "created_at, updated_at) VALUES (10, 1, 1, 1, 100, 100)",
            )
            statement.executeUpdate(
                "INSERT INTO tmdb_episode (id, season_id, episode_number, created_at, updated_at) " +
                    "VALUES (20, 10, 1, 100, 100)",
            )
            statement.executeUpdate(
                "INSERT INTO title (id, media_type, origin, name_key, tmdb_title_id, fallback_name, " +
                    "release_year, poster_path, backdrop_path, vote_average, created_at, updated_at) " +
                    "VALUES (1, 'TV', 'TMDB', 'severance', 1, 'Север', 2022, '/poster.jpg', " +
                    "'/backdrop.jpg', 8.7, 100, 100)",
            )
            statement.executeUpdate(
                "INSERT INTO title_external_id (title_id, source, media_type, external_id, created_at) " +
                    "VALUES (1, 'TMDB', 'TV', '95396', 100)",
            )
            statement.executeUpdate(
                "INSERT INTO title_translation (title_id, language, name, original_title, overview, " +
                    "updated_at) VALUES (1, 'RU', 'Разделение', 'Severance', 'overview', 100)",
            )
            statement.executeUpdate(
                "INSERT INTO episode (id, title_id, season_number, episode_number, tmdb_episode_id, " +
                    "created_at, updated_at) VALUES (5, 1, 1, 1, 20, 100, 100)",
            )
            statement.executeUpdate(
                "INSERT INTO episode_translation (episode_id, language, name, updated_at) " +
                    "VALUES (5, 'RU', 'Первая', 100)",
            )
            statement.executeUpdate(
                "INSERT INTO watch_progress (torrent_hash, file_path, file_index, position_seconds, " +
                    "duration_seconds, finished, watch_count, first_watched_at, last_watched_at, " +
                    "episode_id) VALUES ('abc', 'show/S01E01.mkv', 1, 120, 600, 0, 1, 100, 200, 5)",
            )
        }
    }

    @Test
    fun `cleanup drops legacy schema and keeps application and TMDB rows`() {
        update(39)
        seedRows()

        update()

        withStatement { statement ->
            assertEquals(0, legacyTables(statement))
            assertTitleColumns(statement)
            assertRowsKept(statement)
        }
    }

    @Test
    fun `running the cleanup changelog again changes nothing`() {
        update(39)
        seedRows()
        update()
        val firstChangesets = changesetCount()
        val firstTitle = titleRow()

        update()

        assertEquals(firstChangesets, changesetCount())
        assertEquals(firstTitle, titleRow())
        withStatement { statement -> assertRowsKept(statement) }
    }

    private fun legacyTables(statement: Statement): Int = statement.executeQuery(
        "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' " +
            "AND name IN ('title_translation', 'title_external_id', 'episode_translation')",
    ).use { rows ->
        rows.next()
        rows.getInt(1)
    }

    private fun assertTitleColumns(statement: Statement) {
        statement.executeQuery("PRAGMA table_info(title)").use { rows ->
            val columns = buildList {
                while (rows.next()) add(rows.getString("name"))
            }
            assertTrue("tmdb_title_id" in columns)
            assertTrue("fallback_name" in columns)
            assertTrue("name_key" in columns)
            assertFalse("poster_path" in columns)
            assertFalse("backdrop_path" in columns)
            assertFalse("vote_average" in columns)
        }
    }

    private fun assertRowsKept(statement: Statement) {
        statement.executeQuery(
            "SELECT t.fallback_name, t.tmdb_title_id, e.tmdb_episode_id, wp.episode_id, " +
                "wp.position_seconds, wp.finished FROM title t " +
                "JOIN episode e ON e.title_id = t.id " +
                "LEFT JOIN watch_progress wp ON wp.episode_id = e.id WHERE t.id = 1",
        ).use { rows ->
            rows.next()
            assertEquals("Север", rows.getString("fallback_name"))
            assertEquals(1L, rows.getLong("tmdb_title_id"))
            assertEquals(20L, rows.getLong("tmdb_episode_id"))
            assertEquals(5L, rows.getLong("episode_id"))
            assertEquals(120, rows.getInt("position_seconds"))
            assertEquals(0, rows.getInt("finished"))
        }
        assertEquals(1, count(statement, "tmdb_title WHERE id = 1"))
        assertEquals(1, count(statement, "tmdb_season WHERE id = 10"))
        assertEquals(1, count(statement, "tmdb_episode WHERE id = 20"))
    }

    private fun count(statement: Statement, source: String): Int =
        statement.executeQuery("SELECT COUNT(*) FROM $source").use { rows ->
            rows.next()
            rows.getInt(1)
        }

    private fun changesetCount(): Int = withResult { statement ->
        count(statement, "DATABASECHANGELOG")
    }

    private fun titleRow(): String = withResult { statement ->
        statement.executeQuery(
            "SELECT name_key || '|' || fallback_name || '|' || tmdb_title_id FROM title WHERE id = 1",
        ).use { rows ->
            rows.next()
            rows.getString(1)
        }
    }

    private fun <T> withResult(block: (Statement) -> T): T {
        var result: T? = null
        withStatement { result = block(it) }
        return checkNotNull(result)
    }
}
