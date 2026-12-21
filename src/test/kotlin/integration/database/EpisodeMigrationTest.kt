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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The application episodes used to keep their own names and descriptions in
 * `episode_translation`. The migration copies that text into the normalized TMDB
 * season/episode tables and links each episode to its TMDB episode.
 */
class EpisodeMigrationTest {

    private val directory = Files.createTempDirectory("kmovie-episode-migration")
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

    private fun seedLegacyRows() {
        withStatement { statement ->
            statement.executeUpdate(
                "INSERT INTO tmdb_title (id, tmdb_id, media_type, created_at, updated_at) " +
                    "VALUES (1, 95396, 'TV', 100, 100)",
            )
            statement.executeUpdate(
                "INSERT INTO title (id, media_type, origin, name_key, tmdb_title_id, release_year, " +
                    "created_at, updated_at) VALUES (1, 'TV', 'TMDB', 'severance', 1, 2022, 100, 100)",
            )
            statement.executeUpdate(
                "INSERT INTO episode (id, title_id, season_number, episode_number, created_at, updated_at) " +
                    "VALUES (1, 1, 1, 1, 100, 100), (2, 1, 1, 2, 100, 100), " +
                    "(3, 1, 1, 3, 100, 100), (4, 1, 1, NULL, 100, 100)",
            )
            statement.executeUpdate(
                "INSERT INTO episode_translation (episode_id, language, name, overview, air_date, " +
                    "runtime_minutes, still_path, updated_at) VALUES " +
                    "(1, 'EN', 'Good News About Hell', 'en overview', '2022-02-18', 57, '/e1.jpg', 100), " +
                    "(1, 'RU', 'Доброе утро, мисс Кобел', 'ru overview', '2022-02-18', 57, '/e1.jpg', 200), " +
                    "(2, 'EN', 'Half Loop', 'second overview', '2022-02-25', 53, '/e2.jpg', 150)",
            )
        }
    }

    private fun seedExistingTmdbRows() {
        withStatement { statement ->
            statement.executeUpdate(
                "INSERT INTO tmdb_title (id, tmdb_id, media_type, created_at, updated_at) " +
                    "VALUES (1, 95396, 'TV', 100, 100)",
            )
            statement.executeUpdate(
                "INSERT INTO tmdb_season (id, tmdb_title_id, season_number, episode_count, " +
                    "created_at, updated_at) VALUES (50, 1, 1, 1, 300, 300)",
            )
            statement.executeUpdate(
                "INSERT INTO tmdb_episode (id, season_id, episode_number, air_date, runtime_minutes, " +
                    "still_path, created_at, updated_at) VALUES " +
                    "(60, 50, 1, 'old date', 40, '/old.jpg', 300, 300)",
            )
            statement.executeUpdate(
                "INSERT INTO tmdb_episode_translation (episode_id, language, name, updated_at) " +
                    "VALUES (60, 'RU', 'Старое', 300)",
            )
            statement.executeUpdate(
                "INSERT INTO title (id, media_type, origin, name_key, tmdb_title_id, release_year, " +
                    "created_at, updated_at) VALUES (1, 'TV', 'TMDB', 'severance', 1, 2022, 100, 100)",
            )
            statement.executeUpdate(
                "INSERT INTO episode (id, title_id, season_number, episode_number, created_at, updated_at) " +
                    "VALUES (1, 1, 1, 1, 100, 100)",
            )
            statement.executeUpdate(
                "INSERT INTO episode_translation (episode_id, language, name, overview, air_date, " +
                    "runtime_minutes, still_path, updated_at) VALUES " +
                    "(1, 'RU', 'Новое', 'new overview', '2022-02-18', 57, '/new.jpg', 200)",
            )
        }
    }

    @Test
    fun `legacy episode texts move into the TMDB tables and episodes are linked`() {
        // The first thirty-eight changesets are the schema before this migration.
        update(38)
        seedLegacyRows()

        update()

        withStatement { statement ->
            assertEpisodeLinks(statement)
            assertCopiedTexts(statement)
        }
    }

    @Test
    fun `an existing TMDB episode is linked without duplicating it`() {
        update(38)
        seedExistingTmdbRows()

        update()

        withStatement { statement ->
            statement.executeQuery(
                "SELECT e.tmdb_episode_id, te.air_date, te.runtime_minutes, te.still_path " +
                    "FROM episode e JOIN tmdb_episode te ON te.id = e.tmdb_episode_id WHERE e.id = 1",
            ).use { rows ->
                rows.next()
                assertEquals(60L, rows.getLong("tmdb_episode_id"))
                assertEquals("old date", rows.getString("air_date"))
                assertEquals(40, rows.getInt("runtime_minutes"))
                assertEquals("/old.jpg", rows.getString("still_path"))
            }
            assertEquals(1, count(statement, "tmdb_season"))
            assertEquals(1, count(statement, "tmdb_episode"))
            statement.executeQuery(
                "SELECT name FROM tmdb_episode_translation WHERE episode_id = 60 AND language = 'RU'",
            ).use { rows ->
                rows.next()
                assertEquals("Старое", rows.getString("name"))
            }
        }
    }

    private fun assertEpisodeLinks(statement: Statement) {
        statement.executeQuery(
            "SELECT e.id, e.tmdb_episode_id, te.episode_number, te.air_date, te.runtime_minutes, " +
                "te.still_path FROM episode e " +
                "LEFT JOIN tmdb_episode te ON te.id = e.tmdb_episode_id ORDER BY e.id",
        ).use { rows ->
            rows.next()
            val firstLink = rows.getLong("tmdb_episode_id")
            assertEquals(1, rows.getInt("episode_number"))
            assertEquals("2022-02-18", rows.getString("air_date"))
            assertEquals(57, rows.getInt("runtime_minutes"))
            assertEquals("/e1.jpg", rows.getString("still_path"))

            rows.next()
            val secondLink = rows.getLong("tmdb_episode_id")
            assertEquals(2, rows.getInt("episode_number"))
            assertEquals("2022-02-25", rows.getString("air_date"))
            assertEquals(53, rows.getInt("runtime_minutes"))
            assertEquals("/e2.jpg", rows.getString("still_path"))
            assertTrue(firstLink > 0 && secondLink > 0, "both described episodes are linked")

            rows.next()
            assertNull(rows.getObject("tmdb_episode_id"), "an episode without text is not invented")
            rows.next()
            assertNull(rows.getObject("tmdb_episode_id"), "a season pack row has no TMDB episode")
        }
        assertEquals(
            2,
            count(
                statement,
                "tmdb_episode WHERE season_id IN " +
                    "(SELECT id FROM tmdb_season WHERE tmdb_title_id = 1 AND season_number = 1)",
            ),
        )
        statement.executeQuery(
            "SELECT episode_count FROM tmdb_season WHERE tmdb_title_id = 1 AND season_number = 1",
        ).use { season ->
            season.next()
            assertEquals(2, season.getInt(1))
        }
    }

    private fun assertCopiedTexts(statement: Statement) {
        statement.executeQuery(
            "SELECT ttr.language, ttr.name, ttr.overview " +
                "FROM tmdb_episode_translation ttr " +
                "JOIN tmdb_episode te ON te.id = ttr.episode_id " +
                "WHERE te.episode_number = 1 ORDER BY ttr.language",
        ).use { rows ->
            rows.next()
            assertEquals("EN", rows.getString("language"))
            assertEquals("Good News About Hell", rows.getString("name"))
            assertEquals("en overview", rows.getString("overview"))
            rows.next()
            assertEquals("RU", rows.getString("language"))
            assertEquals("Доброе утро, мисс Кобел", rows.getString("name"))
            assertEquals("ru overview", rows.getString("overview"))
        }
        assertEquals(3, count(statement, "tmdb_episode_translation"), "every legacy language is kept")
        assertEquals(
            0,
            count(statement, "sqlite_master WHERE type = 'table' AND name = 'episode_translation'"),
            "the legacy table is dropped",
        )
    }

    private fun count(statement: Statement, source: String): Int =
        statement.executeQuery("SELECT COUNT(*) FROM $source").use { rows ->
            rows.next()
            rows.getInt(1)
        }
}
