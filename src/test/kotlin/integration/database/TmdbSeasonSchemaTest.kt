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
import kotlin.test.assertTrue

/**
 * Schema contract of the TMDB season and episode tables: the unique keys that make
 * repeated season refreshes idempotent must exist in the migrated database.
 */
class TmdbSeasonSchemaTest {

    private val directory = Files.createTempDirectory("kmovie-tmdb-season-schema")
    private val databasePath = directory.resolve("kmovie.db")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    private fun update() {
        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            val database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(JdbcConnection(connection))
            Liquibase("db/changelog/db.changelog-master.yaml", ClassLoaderResourceAccessor(), database)
                .use { it.update(Contexts(), LabelExpression()) }
        }
    }

    @Test
    fun `season and episode unique keys are created`() {
        update()

        val indexes = DriverManager
            .getConnection("jdbc:sqlite:${databasePath.absolutePathString()}")
            .use { connection ->
                connection.createStatement().use { statement ->
                    statement.executeQuery("SELECT name FROM sqlite_master WHERE type = 'index'").use { rows ->
                        buildList { while (rows.next()) add(rows.getString(1)) }.toSet()
                    }
                }
            }

        val expected = setOf(
            "ux_tmdb_season_key",
            "ux_tmdb_season_translation_key",
            "ux_tmdb_episode_key",
            "ux_tmdb_episode_translation_key",
        )
        val missing = expected - indexes
        assertTrue(missing.isEmpty(), "missing unique indexes: $missing, got $indexes")
    }
}
