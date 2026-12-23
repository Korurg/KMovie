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
import kotlin.test.assertTrue

/** Schema contract of the taste survey tables: tables, cascades and unique keys. */
class TasteSchemaTest {

    private val directory = Files.createTempDirectory("kmovie-taste-schema")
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

    private fun <T> withStatement(block: (Statement) -> T): T =
        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate("PRAGMA foreign_keys = ON")
                block(statement)
            }
        }

    private fun Statement.strings(sql: String): Set<String> =
        executeQuery(sql).use { rows -> buildSet { while (rows.next()) add(rows.getString(1)) } }

    private fun Statement.foreignKeys(table: String): Set<String> =
        executeQuery("PRAGMA foreign_key_list($table)").use { rows ->
            buildSet {
                while (rows.next()) {
                    val from = "${rows.getString("table")}.${rows.getString("from")}"
                    add("$from->${rows.getString("to")}:${rows.getString("on_delete")}")
                }
            }
        }

    private fun Statement.scalar(sql: String): Int = executeQuery(sql).use { rows ->
        rows.next()
        rows.getInt(1)
    }

    private fun Statement.count(table: String): Int = scalar("SELECT COUNT(*) FROM $table")

    @Test
    fun `all taste tables and unique keys are created`() {
        update()

        val tables = withStatement { it.strings("SELECT name FROM sqlite_master WHERE type = 'table'") }
        val expectedTables = "taste_property taste_statement taste_statement_translation taste_statement_genre " +
            "taste_preference taste_review taste_review_statement"
        val missing = expectedTables.split(' ').toSet() - tables
        assertTrue(missing.isEmpty(), "missing taste tables: $missing")

        val uniqueIndexes = withStatement {
            it.strings("SELECT name FROM sqlite_master WHERE type = 'index' AND sql LIKE '%UNIQUE%'")
        }
        val expectedIndexes = "ux_taste_property_code ux_taste_statement_translation_key " +
            "ux_taste_statement_genre_key ux_taste_review_title ux_taste_review_statement_slot " +
            "ux_taste_review_statement_statement"
        val missingIndexes = expectedIndexes.split(' ').toSet() - uniqueIndexes
        assertTrue(missingIndexes.isEmpty(), "missing unique indexes: $missingIndexes")
    }

    @Test
    fun `taste foreign keys cascade on delete`() {
        update()

        val expected = mapOf(
            "taste_statement" to setOf("taste_property.property_id->id:CASCADE"),
            "taste_statement_translation" to setOf("taste_statement.statement_id->id:CASCADE"),
            "taste_statement_genre" to setOf("taste_statement.statement_id->id:CASCADE"),
            "taste_preference" to setOf("taste_property.property_id->id:CASCADE"),
            "taste_review" to setOf("title.title_id->id:CASCADE"),
            "taste_review_statement" to setOf(
                "taste_review.review_id->id:CASCADE",
                "taste_statement.statement_id->id:CASCADE",
            ),
        )
        withStatement { statement ->
            expected.forEach { (table, keys) ->
                assertEquals(keys, statement.foreignKeys(table), "foreign keys of $table")
            }
        }
    }

    @Test
    fun `deleting a title or review cascades to survey rows`() {
        update()
        withStatement { statement ->
            statement.executeUpdate(
                "INSERT INTO title (id, media_type, origin, created_at, updated_at) " +
                    "VALUES (1, 'MOVIE', 'TMDB', 1, 1), (2, 'TV', 'TMDB', 1, 1)",
            )
            statement.executeUpdate(
                "INSERT INTO taste_property (id, code, name_ru, name_en, kind) " +
                    "VALUES (910, 'schema_probe', 'Темп', 'Pacing', 'ASPECT')",
            )
            statement.executeUpdate("INSERT INTO taste_statement (id, property_id, delta) VALUES (920, 910, 2)")
            statement.executeUpdate(
                "INSERT INTO taste_statement_translation (statement_id, language, text) " +
                    "VALUES (920, 'RU', 'Хорошо, что фильм динамичный')",
            )
            statement.executeUpdate(
                "INSERT INTO taste_statement_genre (statement_id, media_type, tmdb_genre_id) " +
                    "VALUES (920, 'MOVIE', 28)",
            )
            statement.executeUpdate(
                "INSERT INTO taste_review (id, title_id, shown_at, expires_at, created_at, updated_at) " +
                    "VALUES (40, 1, 100, 200, 100, 100), (41, 2, 100, 200, 100, 100)",
            )
            statement.executeUpdate(
                "INSERT INTO taste_review_statement (review_id, slot, statement_id, selected) " +
                    "VALUES (40, 1, 920, 1), (41, 1, 920, 0)",
            )
            statement.executeUpdate("DELETE FROM title WHERE id = 1")
            assertEquals(1, statement.count("taste_review"))
            assertEquals(1, statement.count("taste_review_statement"))
            statement.executeUpdate("DELETE FROM taste_review WHERE id = 41")
            assertEquals(0, statement.count("taste_review"))
            assertEquals(0, statement.count("taste_review_statement"))
            statement.executeUpdate("DELETE FROM title WHERE id = 2")
            assertEquals(1, statement.scalar("SELECT COUNT(*) FROM taste_statement WHERE id = 920"))
        }
    }
}
