package com.github.korurg.integration.database

import liquibase.Contexts
import liquibase.LabelExpression
import liquibase.Liquibase
import liquibase.database.DatabaseFactory
import liquibase.database.jvm.JdbcConnection
import liquibase.resource.ClassLoaderResourceAccessor
import java.io.File
import java.nio.file.Files
import java.sql.DriverManager
import kotlin.io.path.absolutePathString
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The changelog runs more than once over the same database. This matters because
 * `id` is part of a changeset's identity, so renaming files must not break a
 * database that already has the old rows.
 */
class LiquibaseIdempotencyTest {

    private val directory = Files.createTempDirectory("kmovie-liquibase")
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

    private fun appliedIds(): List<String> =
        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT id FROM DATABASECHANGELOG ORDER BY orderexecuted").use { rows ->
                    buildList { while (rows.next()) add(rows.getString(1)) }
                }
            }
        }

    @Test
    fun `every changeset is named yyyy-mm-dd-description`() {
        update()

        val ids = appliedIds()
        val pattern = Regex("""\d{4}-\d{2}-\d{2}-[a-z0-9-]+""")

        assertEquals(38, ids.size, "expected thirty-eight changesets, got $ids")
        ids.forEach { id ->
            assertTrue(pattern.matches(id), "changeset id does not follow yyyy-mm-dd-description: $id")
        }
    }

    @Test
    fun `running the changelog twice applies nothing the second time`() {
        update()
        val first = appliedIds()
        update()
        val second = appliedIds()

        assertEquals(first, second)
    }

    @Test
    fun `one changeset per file`() {
        val changelogDir = File(
            requireNotNull(javaClass.classLoader.getResource("db/changelog/changelogs")) { "changelogs dir" }.toURI(),
        )
        val files = changelogDir.listFiles { file -> file.extension == "yaml" }.orEmpty()

        assertTrue(files.isNotEmpty())
        files.forEach { file ->
            val occurrences = file.readText().split("changeSet:").size - 1
            assertEquals(1, occurrences, "${file.name} holds $occurrences changesets")
        }
    }
}
