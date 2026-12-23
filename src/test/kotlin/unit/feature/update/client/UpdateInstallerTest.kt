package com.github.korurg.unit.feature.update.client

import com.github.korurg.feature.update.client.UpdateInstaller
import com.github.korurg.feature.update.domain.AppVersion
import com.github.korurg.feature.update.exception.UpdateException
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdateInstallerTest {

    private val directory = Files.createTempDirectory("kmovie-update-install")
    private val version = checkNotNull(AppVersion.parse("1.2.3"))
    private val java = Path.of("/opt/java/bin/java")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    private fun currentJar(name: String = "kmovie-1.2.2.jar"): Path =
        directory.resolve(name).also { Files.writeString(it, "current jar") }

    private fun installer(currentJar: Path?, starter: (List<String>) -> Unit = {}) =
        UpdateInstaller(currentJar = currentJar, javaExecutable = java, processStarter = starter)

    @Test
    fun `write check succeeds next to a running JAR and leaves no probe files`() {
        val jar = currentJar()

        val installer = installer(jar)

        assertTrue(installer.isSupported())
        assertEquals(directory, installer.targetDirectory())
        assertTrue(installer.isWritable())
        val entries = Files.list(directory).use { stream -> stream.map { it.fileName.toString() }.toList() }
        assertEquals(listOf(jar.fileName.toString()), entries)
    }

    @Test
    fun `write check fails when the JAR directory does not exist`() {
        val jar = directory.resolve("missing").resolve("kmovie.jar")

        assertFalse(installer(jar).isWritable())
    }

    @Test
    fun `saves the verified part into an explicit directory outside a JAR`() {
        val targetDirectory = directory.resolve("tmp").also { Files.createDirectories(it) }
        val part = directory.resolve("kmovie-1.2.3.jar.part").also { Files.writeString(it, "new jar") }

        val saved = installer(currentJar = null).saveDownloaded(part, version, targetDirectory)

        assertEquals(targetDirectory.resolve("kmovie-1.2.3.jar"), saved)
        assertEquals("new jar", Files.readString(saved))
        assertFalse(Files.exists(part))
    }

    @Test
    fun `installs the verified part next to the current JAR and keeps the old JAR`() {
        val current = currentJar()
        val part = directory.resolve("kmovie-1.2.3.jar.part").also { Files.writeString(it, "new jar") }

        val installed = installer(current).install(part, version)

        assertEquals(directory.resolve("kmovie-1.2.3.jar"), installed)
        assertEquals("new jar", Files.readString(installed))
        assertFalse(Files.exists(part))
        assertEquals("current jar", Files.readString(current))
    }

    @Test
    fun `installation replaces an existing JAR of the same version`() {
        currentJar()
        val target = directory.resolve("kmovie-1.2.3.jar").also { Files.writeString(it, "old target") }
        val part = directory.resolve("kmovie-1.2.3.jar.part").also { Files.writeString(it, "new jar") }

        installer(currentJar()).install(part, version)

        assertEquals("new jar", Files.readString(target))
        assertFalse(Files.exists(part))
    }

    @Test
    fun `installation is unavailable outside a JAR`() {
        val part = directory.resolve("kmovie-1.2.3.jar.part").also { Files.writeString(it, "new jar") }
        val installer = installer(currentJar = null)

        assertFalse(installer.isSupported())
        assertFalse(installer.isWritable())
        assertFailsWith<UpdateException> { installer.install(part, version) }
        assertTrue(Files.exists(part))
    }

    @Test
    fun `launch builds the java jar command with the test launcher`() {
        val jar = directory.resolve("kmovie-1.2.3.jar")
        val commands = mutableListOf<List<String>>()

        val launched = installer(currentJar()) { commands += it }.launch(jar)

        assertTrue(launched)
        assertEquals(listOf(listOf(java.toString(), "-jar", jar.toString())), commands)
    }

    @Test
    fun `a failed process start is reported as not launched`() {
        val installer = installer(currentJar()) { throw IOException("cannot start") }

        assertFalse(installer.launch(directory.resolve("kmovie-1.2.3.jar")))
    }
}
