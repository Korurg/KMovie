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

/** Aspect seed and whole taste dictionary contract. */
class TasteAspectSeedTest {

    private val directory = Files.createTempDirectory("kmovie-taste-aspect-seed")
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

    private fun Statement.count(sql: String): Int = executeQuery(sql).use { rows ->
        rows.next()
        rows.getInt(1)
    }

    @Test
    fun `aspect properties and statements complete the dictionary with both translations`() {
        update()

        withStatement { statement ->
            assertEquals(39, statement.count("SELECT COUNT(*) FROM taste_property"))
            assertEquals(22, statement.count("SELECT COUNT(*) FROM taste_property WHERE kind = 'ASPECT'"))
            assertEquals(17, statement.count("SELECT COUNT(*) FROM taste_property WHERE kind = 'GENRE'"))
            assertEquals(160, statement.count("SELECT COUNT(*) FROM taste_statement"))
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_property p WHERE trim(p.name_ru) = '' OR trim(p.name_en) = '' " +
                        "OR (SELECT COUNT(*) FROM taste_statement s WHERE s.property_id = p.id) < 4 " +
                        "OR (p.kind = 'ASPECT' AND (SELECT COUNT(*) FROM taste_statement s " +
                        "WHERE s.property_id = p.id) > 5)",
                ),
            )
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_property p WHERE NOT EXISTS " +
                        "(SELECT 1 FROM taste_statement s WHERE s.property_id = p.id AND s.delta > 0) " +
                        "OR NOT EXISTS (SELECT 1 FROM taste_statement s WHERE s.property_id = p.id AND s.delta < 0)",
                ),
            )
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_statement s " +
                        "LEFT JOIN taste_property p ON p.id = s.property_id WHERE p.id IS NULL",
                ),
            )
            assertEquals(320, statement.count("SELECT COUNT(*) FROM taste_statement_translation"))
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_statement_translation " +
                        "WHERE language NOT IN ('RU', 'EN') OR trim(text) = ''",
                ),
            )
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_statement s WHERE " +
                        "(SELECT COUNT(*) FROM taste_statement_translation t WHERE t.statement_id = s.id) <> 2",
                ),
            )
        }
    }

    @Test
    fun `genre links and zero preferences cover the whole dictionary`() {
        update()

        withStatement { statement ->
            assertEquals(39, statement.count("SELECT COUNT(*) FROM taste_preference"))
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_property p " +
                        "LEFT JOIN taste_preference pr ON pr.property_id = p.id " +
                        "WHERE pr.property_id IS NULL OR pr.score <> 0 OR pr.answers_count <> 0",
                ),
            )
            assertEquals(204, statement.count("SELECT COUNT(*) FROM taste_statement_genre"))
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_statement_genre g " +
                        "LEFT JOIN taste_statement s ON s.id = g.statement_id WHERE s.id IS NULL",
                ),
            )
            assertEquals(
                0,
                statement.count("SELECT COUNT(*) FROM taste_statement_genre WHERE media_type NOT IN ('MOVIE', 'TV')"),
            )
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_statement_genre g " +
                        "JOIN taste_statement s ON s.id = g.statement_id " +
                        "JOIN taste_property p ON p.id = s.property_id " +
                        "WHERE p.kind = 'ASPECT' AND p.code NOT IN ('grimness', 'violence')",
                ),
            )
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_statement s " +
                        "JOIN taste_property p ON p.id = s.property_id " +
                        "WHERE p.code IN ('grimness', 'violence') AND " +
                        "(SELECT COUNT(*) FROM taste_statement_genre g WHERE g.statement_id = s.id) <> 9",
                ),
            )
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_statement_genre g " +
                        "JOIN taste_statement s ON s.id = g.statement_id " +
                        "JOIN taste_property p ON p.id = s.property_id " +
                        "WHERE p.code IN ('grimness', 'violence') AND g.media_type NOT IN ('MOVIE', 'TV')",
                ),
            )
        }
    }
}
