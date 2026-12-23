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

/** Foreign keys of `watch_progress` keep the history when a linked episode or studio is removed. */
class WatchProgressForeignKeyTest {

    private val directory = Files.createTempDirectory("kmovie-watch-fk")
    private val databasePath = directory.resolve("kmovie.db")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    private fun migrate() {
        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            val database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(JdbcConnection(connection))
            Liquibase("db/changelog/db.changelog-master.yaml", ClassLoaderResourceAccessor(), database)
                .use { it.update(Contexts(), LabelExpression()) }
        }
    }

    private fun <T> withStatement(block: (Statement) -> T): T =
        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate("PRAGMA foreign_keys = ON")
                block(statement)
            }
        }

    @Test
    fun `episode and studio links are foreign keys with set null on delete`() {
        migrate()

        val foreignKeys = withStatement { statement ->
            statement.executeQuery("PRAGMA foreign_key_list(watch_progress)").use { rows ->
                buildList {
                    while (rows.next()) {
                        add(
                            listOf(
                                rows.getString("table"),
                                rows.getString("from"),
                                rows.getString("to"),
                                rows.getString("on_delete"),
                            ),
                        )
                    }
                }
            }
        }

        assertEquals(
            setOf(
                listOf("episode", "episode_id", "id", "SET NULL"),
                listOf("audio_studio", "audio_studio_id", "id", "SET NULL"),
            ),
            foreignKeys.toSet(),
        )
    }

    @Test
    fun `deleting a linked episode or studio keeps watch progress`() {
        migrate()

        withStatement { statement ->
            statement.executeUpdate(
                "INSERT INTO title (id, media_type, origin, created_at, updated_at) " +
                    "VALUES (1, 'TV', 'TMDB', 1, 1)",
            )
            statement.executeUpdate(
                "INSERT INTO episode (id, title_id, season_number, episode_number, created_at, updated_at) " +
                    "VALUES (10, 1, 1, 1, 1, 1)",
            )
            statement.executeUpdate(
                "INSERT INTO audio_studio (id, canonical_name, created_at, updated_at) " +
                    "VALUES (200, 'Test Studio', 1, 1)",
            )
            statement.executeUpdate(
                "INSERT INTO watch_progress (id, torrent_hash, file_path, episode_id, audio_studio_id, " +
                    "position_seconds, duration_seconds, finished, watch_count, first_watched_at, " +
                    "last_watched_at) VALUES (30, 'abc', 'file.mkv', 10, 200, 120, 600, 0, 1, 1, 2)",
            )

            statement.executeUpdate("DELETE FROM episode WHERE id = 10")
            statement.executeUpdate("DELETE FROM audio_studio WHERE id = 200")

            statement.executeQuery(
                "SELECT episode_id, audio_studio_id, position_seconds FROM watch_progress WHERE id = 30",
            ).use { rows ->
                rows.next()
                assertNull(rows.getObject("episode_id"))
                assertNull(rows.getObject("audio_studio_id"))
                assertEquals(120, rows.getInt("position_seconds"))
            }
        }
    }
}
