package com.github.korurg.feature.update.client

import com.github.korurg.feature.update.domain.AppVersion
import com.github.korurg.feature.update.exception.UpdateException
import io.github.oshai.kotlinlogging.KotlinLogging
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

private val logger = KotlinLogging.logger {}

/**
 * Installs a verified update JAR next to the running one and starts it with the same
 * Java runtime.
 *
 * The running JAR is never overwritten: the new version gets its own
 * `kmovie-X.Y.Z.jar` name and stays on disk as a manual fallback. Outside a JAR (IDE,
 * classes directory) installation is unavailable.
 */
class UpdateInstaller(
    private val currentJar: Path? = detectCurrentJar(),
    private val javaExecutable: Path = detectJavaExecutable(),
    private val processStarter: (List<String>) -> Unit = ::startProcess,
    /** Directory where dev builds keep verified downloads for inspection. */
    val devDownloadDirectory: Path = Path.of(System.getProperty("java.io.tmpdir", "/tmp")),
) {
    /** Whether the app runs from a JAR and can install a new one next to it. */
    fun isSupported(): Boolean = currentJar != null

    /** Directory containing the running JAR, or `null` outside a JAR. */
    fun targetDirectory(): Path? = currentJar?.toAbsolutePath()?.parent

    /** Checks that the directory of the running JAR accepts new files. */
    fun isWritable(): Boolean {
        val directory = targetDirectory() ?: return false
        return try {
            val probe = Files.createTempFile(directory, ".kmovie-update-", ".tmp")
            try {
                Files.deleteIfExists(probe)
                true
            } catch (e: IOException) {
                logger.error(e) { "update: cannot remove write probe $probe" }
                false
            }
        } catch (e: IOException) {
            logger.debug(e) { "update: cannot write to $directory" }
            false
        }
    }

    /** Moves the verified `.part` into [directory] as `kmovie-<version>.jar`. */
    fun saveDownloaded(downloadedPart: Path, version: AppVersion, directory: Path): Path {
        val target = directory.resolve("kmovie-$version.jar")
        return try {
            Files.move(
                downloadedPart,
                target,
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
            target
        } catch (e: IOException) {
            logger.error(e) { "update: cannot write $target" }
            throw UpdateException("Cannot write new JAR", e)
        }
    }

    /** Moves the verified `.part` next to the running JAR as `kmovie-<version>.jar`. */
    fun install(downloadedPart: Path, version: AppVersion): Path {
        val directory = targetDirectory() ?: failUnsupported()
        return saveDownloaded(downloadedPart, version, directory)
    }

    /** Starts [jar] with the same Java runtime; returns whether the process was launched. */
    fun launch(jar: Path): Boolean = try {
        processStarter(listOf(javaExecutable.toString(), "-jar", jar.toString()))
        true
    } catch (e: IOException) {
        logger.error(e) { "update: cannot start ${jar.fileName}; start it manually" }
        false
    }

    private fun failUnsupported(): Nothing {
        logger.warn { "update: installation is only available from a JAR" }
        throw UpdateException("Installation is only available from a JAR")
    }
}

private fun startProcess(command: List<String>) {
    ProcessBuilder(command).inheritIO().start()
}

private fun detectCurrentJar(): Path? = runCatching {
    val location = UpdateInstaller::class.java.protectionDomain?.codeSource?.location
        ?: return@runCatching null
    if (location.protocol != "file") return@runCatching null
    Path.of(location.toURI()).takeIf(::isJar)
}.onFailure { logger.debug(it) { "update: cannot locate the running JAR" } }
    .getOrNull()

private fun isJar(path: Path): Boolean =
    Files.isRegularFile(path) && path.fileName.toString().endsWith(".jar", ignoreCase = true)

private fun detectJavaExecutable(): Path {
    val home = Path.of(System.getProperty("java.home"))
    val binary = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) "java.exe" else "java"
    return home.resolve("bin").resolve(binary)
}
