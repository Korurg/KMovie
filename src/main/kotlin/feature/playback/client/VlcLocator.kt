package com.github.korurg.feature.playback.client

import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

private val logger = KotlinLogging.logger {}

/**
 * Finds a VLC executable without asking the user first.
 *
 * The configured path always wins: if the user typed something, detection is not
 * run over it. Otherwise the usual install locations of the three target platforms
 * are probed, then `PATH`.
 */
class VlcLocator(
    private val environment: Map<String, String> = System.getenv(),
    private val osName: String = System.getProperty("os.name").orEmpty(),
    /** Extra places to probe before [PATH]; a test may replace them entirely. */
    private val knownLocations: () -> List<String> = { defaultLocations(environment, osName) },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /** Absolute path of a working VLC, or `null` when nothing was found. */
    suspend fun detect(): String? = withContext(ioDispatcher) {
        val candidates = (knownLocations() + pathCandidates()).distinct()
        val detected = candidates.firstOrNull(::isExecutable)
        if (detected == null) {
            logger.warn { "vlc: executable not found" }
        } else {
            logger.info { "vlc: detected at $detected" }
        }
        detected
    }

    /** Checks a user-supplied path: it must exist and be executable. */
    suspend fun isValid(path: String): Boolean = withContext(ioDispatcher) {
        isExecutable(path.trim())
    }

    private fun isExecutable(rawPath: String): Boolean {
        if (rawPath.isBlank()) return false
        val path = expandHome(rawPath)
        val file = Path.of(path)
        return Files.isRegularFile(file) && Files.isExecutable(file)
    }

    private fun expandHome(path: String): String {
        if (!path.startsWith("~/")) return path
        val home = environment["HOME"] ?: return path
        return home + path.removePrefix("~")
    }

    /** `PATH` entries, in order, so a locally installed VLC is found too. */
    private fun pathCandidates(): List<String> = environment["PATH"].orEmpty().split(File.pathSeparatorChar)
        .filter { it.isNotBlank() }
        .map { "$it${File.separator}${if (isWindows()) "vlc.exe" else "vlc"}" }

    private fun isWindows(): Boolean = osName.startsWith("Windows", ignoreCase = true)
}

/** The platform's usual install locations, most likely first. */
internal fun defaultLocations(environment: Map<String, String>, osName: String): List<String> = when {
    osName.startsWith("Windows", ignoreCase = true) -> buildList {
        environment["ProgramFiles"]?.let { add("""$it\VideoLAN\VLC\vlc.exe""") }
        environment["ProgramFiles(x86)"]?.let { add("""$it\VideoLAN\VLC\vlc.exe""") }
        environment["LOCALAPPDATA"]?.let { add("""$it\Programs\VideoLAN\VLC\vlc.exe""") }
    }

    osName.startsWith("Mac", ignoreCase = true) -> listOfNotNull(
        "/Applications/VLC.app/Contents/MacOS/VLC",
        environment["HOME"]?.let { "$it/Applications/VLC.app/Contents/MacOS/VLC" },
    )

    else -> buildList {
        add("/usr/bin/vlc")
        add("/usr/local/bin/vlc")
        add("/snap/bin/vlc")
        add("/var/lib/flatpak/exports/bin/org.videolan.VLC")
        environment["HOME"]?.let { add("$it/.local/share/flatpak/exports/bin/org.videolan.VLC") }
    }
}
