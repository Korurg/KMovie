package com.github.korurg.integration.database

import liquibase.Contexts
import liquibase.LabelExpression
import liquibase.Liquibase
import liquibase.database.DatabaseFactory
import liquibase.database.jvm.JdbcConnection
import liquibase.resource.ClassLoaderResourceAccessor
import java.nio.file.Files
import java.sql.DriverManager
import kotlin.io.path.absolutePathString
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * The genre catalog used to keep a localized name in the genre row itself. The
 * migration must move the old rows into the normalized genre/translation pair instead
 * of dropping them with the old table.
 */
class LegacyGenreMigrationTest {

    private val directory = Files.createTempDirectory("kmovie-genre-migration")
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

    @Test
    fun `old genre names are copied into normalized genres and translations`() {
        // The first twenty-seven changesets are the schema before this task.
        update(27)
        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate(
                    "INSERT INTO tmdb_genre (language, media, genre_id, name) VALUES " +
                        "('EN', 'MOVIE', 28, 'Action'), " +
                        "('RU', 'MOVIE', 28, 'Боевик'), " +
                        "('EN', 'TV', 10759, 'Action & Adventure')",
                )
            }
        }

        update()

        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT COUNT(*) FROM tmdb_genre").use { rows ->
                    rows.next()
                    assertEquals(2, rows.getInt(1), "one genre row per media type")
                }
                statement.executeQuery("SELECT COUNT(*) FROM tmdb_genre_translation").use { rows ->
                    rows.next()
                    assertEquals(3, rows.getInt(1), "every old language name is kept")
                }
                statement.executeQuery(
                    "SELECT g.media, t.language, t.name FROM tmdb_genre g " +
                        "JOIN tmdb_genre_translation t ON t.genre_id = g.id " +
                        "WHERE g.media = 'MOVIE' ORDER BY t.language",
                ).use { rows ->
                    val names = buildList {
                        while (rows.next()) add(rows.getString("language") to rows.getString("name"))
                    }
                    assertEquals(listOf("EN" to "Action", "RU" to "Боевик"), names)
                }
                statement.executeQuery(
                    "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'tmdb_genre_legacy'",
                ).use { rows ->
                    assertFalse(rows.next(), "the legacy genre table is removed")
                }
            }
        }
    }

    @Test
    fun `new title tables exist after the migration`() {
        update()

        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery(
                    "SELECT name FROM sqlite_master WHERE type = 'table' " +
                        "AND name IN ('tmdb_title', 'tmdb_title_translation', 'tmdb_title_genre')",
                ).use { rows ->
                    val tables = buildList { while (rows.next()) add(rows.getString(1)) }.toSet()
                    assertEquals(setOf("tmdb_title", "tmdb_title_translation", "tmdb_title_genre"), tables)
                }
            }
        }
    }
}
