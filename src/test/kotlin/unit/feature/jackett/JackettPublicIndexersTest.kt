package com.github.korurg.unit.feature.jackett

import com.github.korurg.feature.jackett.client.JackettPublicIndexers
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Public indexer ids are collected from definitions and seeded once without overwriting. */
class JackettPublicIndexersTest {

    private val directory = Files.createTempDirectory("kmovie-public-indexers")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `parsing keeps valid ids and drops noise`() {
        val ids = JackettPublicIndexers.parseIds(
            """
            1337x

            ../evil
            rutor
            alpha
            alpha
            """.trimIndent(),
        )

        assertEquals(listOf("1337x", "alpha", "rutor"), ids)
    }

    @Test
    fun `seeding creates new configs and keeps existing ones`() {
        Files.createDirectories(directory)
        Files.writeString(directory.resolve("1337x.json"), """[{"id":"site","value":"custom"}]""")

        val created = JackettPublicIndexers.seed(directory, listOf("1337x", "rutor"))

        assertEquals(1, created)
        assertEquals("[]", Files.readString(directory.resolve("rutor.json")))
        assertTrue(Files.readString(directory.resolve("1337x.json")).contains("custom"))
    }
}
