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
 * The changelog runs more than once over the same database. The baseline is the only
 * migration, so a clean database gets the whole schema from that one changeset.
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
    fun `the baseline is the only changeset and uses the versioned name`() {
        update()

        val ids = appliedIds()
        val pattern = Regex("""\d{14}-[a-z0-9-]+""")

        assertEquals(1, ids.size, "expected one baseline changeset, got $ids")
        ids.forEach { id ->
            assertTrue(pattern.matches(id), "changeset id does not follow the versioned name: $id")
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
    fun `one changeset per yaml migration with a versioned file name`() {
        val changelogDir = File(
            requireNotNull(javaClass.classLoader.getResource("db/changelog/changelogs")) { "changelogs dir" }.toURI(),
        )
        val files = changelogDir.listFiles { file -> file.extension == "yaml" }.orEmpty()
        val namePattern = Regex("""V\d{14}__[a-z0-9_]+\.yaml""")

        assertTrue(files.isNotEmpty())
        files.forEach { file ->
            assertTrue(namePattern.matches(file.name), "unexpected migration file name: ${file.name}")
            val changesets = file.readText().split("changeSet:").size - 1
            assertEquals(1, changesets, "${file.name} holds $changesets changesets")
        }
    }
}
