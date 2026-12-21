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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The application title used to keep its own TMDB columns, external ids and
 * translations. The migration copies that data into the normalized TMDB tables, links
 * the title to them and keeps the release fallback name for unmatched titles.
 */
class TitleMigrationTest {

    private val directory = Files.createTempDirectory("kmovie-title-migration")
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

    private fun seedLegacyRows() {
        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate(
                    "INSERT INTO title (id, media_type, origin, name_key, release_year, poster_path, " +
                        "backdrop_path, vote_average, created_at, updated_at) VALUES " +
                        "(1, 'MOVIE', 'TMDB', 'dune', 2024, '/poster.jpg', '/backdrop.jpg', 8.1, 100, 100), " +
                        "(2, 'MOVIE', 'RELEASE', 'sintel', 2010, NULL, NULL, NULL, 200, 200)",
                )
                statement.executeUpdate(
                    "INSERT INTO title_external_id (title_id, source, media_type, external_id, created_at) " +
                        "VALUES (1, 'TMDB', 'MOVIE', '693134', 100)",
                )
                statement.executeUpdate(
                    "INSERT INTO title_translation (title_id, language, name, original_title, overview, " +
                        "updated_at) VALUES " +
                        "(1, 'RU', 'Дюна: Часть вторая', 'Dune: Part Two', 'overview', 100), " +
                        "(2, 'EN', 'Sintel', NULL, NULL, 200)",
                )
                statement.executeUpdate(
                    "INSERT INTO jackett_release (id, release_key, title, tracker, category, size_bytes, " +
                        "quality, seeders, peers, published_at, release_link, created_at) VALUES " +
                        "(1, 'magnet:sintel', 'Sintel 2010', 'rutracker', 'movie', 1000, '1080p', 1, 1, " +
                        "NULL, 'magnet:sintel', 200)",
                )
                statement.executeUpdate(
                    "INSERT INTO title_release (id, title_id, jackett_release_id, created_at) " +
                        "VALUES (1, 2, 1, 200)",
                )
            }
        }
    }

    @Test
    fun `legacy TMDB titles and translations move into the TMDB tables`() {
        // The first thirty-seven changesets are the schema before this migration.
        update(37)
        seedLegacyRows()

        update()

        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery(
                    "SELECT t.id, t.tmdb_title_id, t.fallback_name, tt.tmdb_id, tt.media_type, " +
                        "tt.poster_path, tt.backdrop_path, tt.release_date, tt.vote_average " +
                        "FROM title t LEFT JOIN tmdb_title tt ON tt.id = t.tmdb_title_id ORDER BY t.id",
                ).use { rows ->
                    rows.next()
                    val linkedId = rows.getLong("tmdb_title_id")
                    assertEquals(693134L, rows.getLong("tmdb_id"))
                    assertEquals("MOVIE", rows.getString("media_type"))
                    assertEquals("/poster.jpg", rows.getString("poster_path"))
                    assertEquals("/backdrop.jpg", rows.getString("backdrop_path"))
                    assertEquals("2024", rows.getString("release_date"))
                    assertEquals(8.1, rows.getDouble("vote_average"))
                    assertNull(rows.getString("fallback_name"))
                    assertNotNull(linkedId)

                    rows.next()
                    assertNull(rows.getObject("tmdb_title_id"))
                    assertEquals("Sintel", rows.getString("fallback_name"))
                }
                statement.executeQuery(
                    "SELECT ttr.language, ttr.title, ttr.original_title, ttr.overview " +
                        "FROM tmdb_title_translation ttr JOIN tmdb_title tt ON tt.id = ttr.tmdb_title_id " +
                        "WHERE tt.tmdb_id = 693134",
                ).use { rows ->
                    rows.next()
                    assertEquals("RU", rows.getString("language"))
                    assertEquals("Дюна: Часть вторая", rows.getString("title"))
                    assertEquals("Dune: Part Two", rows.getString("original_title"))
                    assertEquals("overview", rows.getString("overview"))
                }
                statement.executeQuery(
                    "SELECT title_id FROM title_release WHERE id = 1",
                ).use { rows ->
                    rows.next()
                    assertEquals(2L, rows.getLong(1))
                }
                assertLegacySchemaDropped(statement)
            }
        }
    }

    private fun assertLegacySchemaDropped(statement: Statement) {
        statement.executeQuery(
            "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' " +
                "AND name IN ('title_translation', 'title_external_id', 'episode_translation')",
        ).use { rows ->
            rows.next()
            assertEquals(0, rows.getInt(1), "the legacy tables are dropped")
        }
        statement.executeQuery("PRAGMA table_info(title)").use { rows ->
            val columns = buildList {
                while (rows.next()) add(rows.getString("name"))
            }
            assertTrue("tmdb_title_id" in columns)
            assertFalse("poster_path" in columns)
            assertFalse("backdrop_path" in columns)
            assertFalse("vote_average" in columns)
        }
    }

    @Test
    fun `an existing TMDB title is linked without duplicating it`() {
        update(37)
        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate(
                    "INSERT INTO tmdb_title (id, tmdb_id, media_type, poster_path, created_at, updated_at) " +
                        "VALUES (50, 693134, 'MOVIE', '/new.jpg', 300, 300)",
                )
                statement.executeUpdate(
                    "INSERT INTO tmdb_title_translation (tmdb_title_id, language, title, updated_at) " +
                        "VALUES (50, 'RU', 'Дюна (новое)', 300)",
                )
            }
        }
        seedLegacyRows()

        update()

        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery(
                    "SELECT t.tmdb_title_id, tt.poster_path, ttr.title " +
                        "FROM title t JOIN tmdb_title tt ON tt.id = t.tmdb_title_id " +
                        "JOIN tmdb_title_translation ttr ON ttr.tmdb_title_id = tt.id " +
                        "WHERE t.id = 1",
                ).use { rows ->
                    rows.next()
                    assertEquals(50L, rows.getLong("tmdb_title_id"))
                    assertEquals("/new.jpg", rows.getString("poster_path"))
                    assertEquals("Дюна (новое)", rows.getString("title"))
                }
                statement.executeQuery("SELECT COUNT(*) FROM tmdb_title WHERE tmdb_id = 693134").use { rows ->
                    rows.next()
                    assertEquals(1, rows.getInt(1))
                }
            }
        }
    }
}
