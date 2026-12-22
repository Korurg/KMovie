package com.github.korurg.unit.launcher

import com.github.korurg.launcher.KmovieLauncher
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KmovieLauncherTest {

    private val directory = Files.createTempDirectory("kmovie-launcher")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `latest release jar is picked numerically and other files are ignored`() {
        Files.writeString(directory.resolve("kmovie-0.9.0.jar"), "")
        Files.writeString(directory.resolve("kmovie-0.10.0.jar"), "")
        Files.writeString(directory.resolve("kmovie.jar"), "")
        Files.writeString(directory.resolve("kmovie-0.11.0.jar.part"), "")
        Files.writeString(directory.resolve("kmovie-1.0.jar"), "")
        Files.writeString(directory.resolve("nightly-9.9.9.jar"), "")
        Files.createDirectory(directory.resolve("kmovie-9.0.0.jar"))

        val latest = KmovieLauncher.findLatestJar(directory)

        assertEquals("kmovie-0.10.0.jar", latest?.fileName?.toString())
    }

    @Test
    fun `a directory without release jars has no latest jar`() {
        Files.writeString(directory.resolve("kmovie.jar"), "")
        Files.writeString(directory.resolve("kmovie-1.2.3.jar.part"), "")

        assertNull(KmovieLauncher.findLatestJar(directory))
        assertNull(KmovieLauncher.findLatestJar(directory.resolve("missing")))
    }

    @Test
    fun `launch command uses the same java jar and forwards arguments`() {
        val java = Path.of("/opt/java/bin/java")
        val jar = directory.resolve("kmovie-1.2.3.jar")

        assertEquals(
            listOf("/opt/java/bin/java", "-jar", jar.toString(), "--flag", "value"),
            KmovieLauncher.launchCommand(java, jar, arrayOf("--flag", "value")),
        )
    }
}
