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

/** Genre seed contract: 17 properties, 68 statements, both languages and zero preferences. */
class TasteGenreSeedTest {

    private val directory = Files.createTempDirectory("kmovie-taste-genre-seed")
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
    fun `genre properties and statements are seeded with both translations`() {
        update()

        withStatement { statement ->
            assertEquals(
                17,
                statement.count("SELECT COUNT(*) FROM taste_property WHERE kind = 'GENRE'"),
            )
            assertEquals(
                0,
                statement.count("SELECT COUNT(*) FROM taste_property WHERE kind NOT IN ('GENRE', 'ASPECT')"),
            )
            assertEquals(
                68,
                statement.count(
                    "SELECT COUNT(*) FROM taste_statement s JOIN taste_property p ON p.id = s.property_id " +
                        "WHERE p.kind = 'GENRE'",
                ),
            )
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_property p WHERE p.kind = 'GENRE' AND " +
                        "(trim(p.name_ru) = '' OR trim(p.name_en) = '' " +
                        "OR (SELECT COUNT(*) FROM taste_statement s WHERE s.property_id = p.id) <> 4)",
                ),
            )
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_statement s JOIN taste_property p ON p.id = s.property_id " +
                        "WHERE p.kind = 'GENRE' AND s.delta NOT IN (-2, -1, 1, 2)",
                ),
            )
            assertEquals(
                136,
                statement.count(
                    "SELECT COUNT(*) FROM taste_statement_translation t " +
                        "JOIN taste_statement s ON s.id = t.statement_id " +
                        "JOIN taste_property p ON p.id = s.property_id WHERE p.kind = 'GENRE'",
                ),
            )
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_statement_translation t " +
                        "JOIN taste_statement s ON s.id = t.statement_id " +
                        "JOIN taste_property p ON p.id = s.property_id WHERE p.kind = 'GENRE' " +
                        "AND (t.language NOT IN ('RU', 'EN') OR trim(t.text) = '')",
                ),
            )
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_statement s JOIN taste_property p ON p.id = s.property_id " +
                        "WHERE p.kind = 'GENRE' AND (SELECT COUNT(*) FROM taste_statement_translation t " +
                        "WHERE t.statement_id = s.id) <> 2",
                ),
            )
        }
    }

    @Test
    fun `genre links and zero preferences cover all genre properties`() {
        update()

        withStatement { statement ->
            assertEquals(
                132,
                statement.count(
                    "SELECT COUNT(*) FROM taste_statement_genre g " +
                        "JOIN taste_statement s ON s.id = g.statement_id " +
                        "JOIN taste_property p ON p.id = s.property_id WHERE p.kind = 'GENRE'",
                ),
            )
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
                17,
                statement.count(
                    "SELECT COUNT(*) FROM taste_preference pr " +
                        "JOIN taste_property p ON p.id = pr.property_id WHERE p.kind = 'GENRE'",
                ),
            )
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_property p " +
                        "LEFT JOIN taste_preference pr ON pr.property_id = p.id " +
                        "WHERE p.kind = 'GENRE' AND (pr.property_id IS NULL OR pr.score <> 0 OR pr.answers_count <> 0)",
                ),
            )
            assertEquals(
                0,
                statement.count(
                    "SELECT COUNT(*) FROM taste_property p WHERE p.kind = 'GENRE' AND NOT EXISTS " +
                        "(SELECT 1 FROM taste_statement s " +
                        "JOIN taste_statement_genre g ON g.statement_id = s.id WHERE s.property_id = p.id)",
                ),
            )
        }
    }
}
