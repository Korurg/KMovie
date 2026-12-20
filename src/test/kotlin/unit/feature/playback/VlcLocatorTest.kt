package com.github.korurg.unit.feature.playback

import com.github.korurg.feature.playback.client.VlcLocator
import com.github.korurg.feature.playback.client.defaultLocations
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermission
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Detection is probed against a temporary directory only: the machine running the
 * tests may or may not have VLC, and the result must not depend on that.
 */
class VlcLocatorTest {

    private val directory = Files.createTempDirectory("kmovie-vlc")

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    private fun executable(name: String, executable: Boolean = true): Path {
        val file = directory.resolve(name)
        Files.writeString(file, "#!/bin/sh\n")
        if (executable) {
            Files.setPosixFilePermissions(
                file,
                setOf(
                    PosixFilePermission.OWNER_READ,
                    PosixFilePermission.OWNER_WRITE,
                    PosixFilePermission.OWNER_EXECUTE,
                ),
            )
        }
        return file
    }

    private fun locator(path: String = directory.toString(), os: String = "Linux", known: List<String> = emptyList()) =
        VlcLocator(
            environment = mapOf("PATH" to path),
            osName = os,
            knownLocations = { known },
        )

    @Test
    fun `finds vlc on path`() = runBlocking {
        val vlc = executable("vlc")

        assertEquals(vlc.toString(), locator().detect())
    }

    @Test
    fun `a vlc without the executable bit is not accepted`() = runBlocking {
        executable("vlc", executable = false)

        assertNull(locator().detect())
    }

    @Test
    fun `an empty path finds nothing instead of throwing`() = runBlocking {
        assertNull(locator(path = "").detect())
    }

    @Test
    fun `known locations win over path`() = runBlocking {
        val onPath = executable("vlc")
        val known = executable("vlc-known")

        assertEquals(known.toString(), locator(known = listOf(known.toString())).detect())
        assertTrue(onPath.toFile().exists())
    }

    @Test
    fun `windows looks for vlc exe on path`() = runBlocking {
        val vlc = executable("vlc.exe")

        assertEquals(vlc.toString(), locator(os = "Windows 11").detect())
    }

    @Test
    fun `validates a user supplied path`() = runBlocking {
        val vlc = executable("vlc")
        val verifier = locator()

        assertTrue(verifier.isValid(vlc.toString()))
        assertFalse(verifier.isValid(directory.resolve("missing").toString()))
        assertFalse(verifier.isValid(""))
    }

    @Test
    fun `linux defaults include the usual install folders`() {
        val locations = defaultLocations(mapOf("HOME" to "/home/user"), "Linux")

        assertTrue("/usr/bin/vlc" in locations)
        assertTrue("/snap/bin/vlc" in locations)
        assertTrue("/home/user/.local/share/flatpak/exports/bin/org.videolan.VLC" in locations)
    }

    @Test
    fun `mac defaults point into the application bundle`() {
        val locations = defaultLocations(emptyMap(), "Mac OS X")

        assertEquals("/Applications/VLC.app/Contents/MacOS/VLC", locations.first())
    }

    @Test
    fun `windows defaults come from the program folders`() {
        val locations = defaultLocations(mapOf("ProgramFiles" to "C:\\Program Files"), "Windows 10")

        assertEquals(listOf("""C:\Program Files\VideoLAN\VLC\vlc.exe"""), locations)
    }
}
