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

/** Schema contract of the TMDB country, company and spoken-language links. */
class TmdbReferenceSchemaTest {

    private val directory = Files.createTempDirectory("kmovie-tmdb-reference-schema")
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
    fun `reference and title-link unique keys are created`() {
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
            "ux_tmdb_country_key",
            "ux_tmdb_title_country_key",
            "ux_tmdb_company_key",
            "ux_tmdb_title_company_key",
            "ux_tmdb_spoken_language_key",
            "ux_tmdb_title_spoken_language_key",
        )
        val missing = expected - indexes
        assertTrue(missing.isEmpty(), "missing unique indexes: $missing, got $indexes")
    }
}
