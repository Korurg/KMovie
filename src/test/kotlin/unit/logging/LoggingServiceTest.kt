package com.github.korurg.unit.logging

import com.github.korurg.configuration.model.LogLevel
import com.github.korurg.logging.LoggingService
import io.github.oshai.kotlinlogging.KotlinLogging
import java.nio.file.Files
import java.util.logging.Logger
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The app writes one rolling log with every level and a second log with only errors.
 * The level is read from the config and can change while the app is running, so both
 * file layout and runtime level changes are pinned here.
 */
class LoggingServiceTest {

    private val logger = KotlinLogging.logger {}
    private val directory = Files.createTempDirectory("kmovie-logs")
    private var service: LoggingService? = null

    @AfterTest
    fun cleanUp() {
        service?.stop()
        directory.toFile().deleteRecursively()
    }

    @Test
    fun `main log gets every level and error log gets only errors`() {
        val logging = configure(LogLevel.DEBUG)
        logger.debug { "debug-marker" }
        logger.info { "info-marker" }
        logger.warn { "warn-marker" }
        logger.error { "error-marker" }
        logging.stop()

        val main = directory.resolve("kmovie.log").readText()
        val error = directory.resolve("error.log").readText()

        assertTrue(main.contains("debug-marker"))
        assertTrue(main.contains("info-marker"))
        assertTrue(main.contains("warn-marker"))
        assertTrue(main.contains("error-marker"))
        assertTrue(error.contains("error-marker"))
        assertFalse(error.contains("debug-marker"))
        assertFalse(error.contains("info-marker"))
        assertFalse(error.contains("warn-marker"))
        val infoLine = main.lineSequence().first { it.contains("info-marker") }
        assertTrue(
            Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}\.\d{3} INFO\s+\[.*] .* - info-marker""").matches(infoLine),
            infoLine,
        )
    }

    @Test
    fun `java util logging is bridged into the app log format`() {
        val logging = configure(LogLevel.INFO)
        Logger.getLogger("liquibase.changelog").info("jul-marker")
        logging.stop()

        val main = directory.resolve("kmovie.log").readText()

        val line = main.lineSequence().first { it.contains("jul-marker") }
        assertTrue(
            Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}\.\d{3} INFO\s+\[.*] .* - jul-marker""").matches(line),
            line,
        )
    }

    @Test
    fun `changing the level takes effect immediately`() {
        val logging = configure(LogLevel.DEBUG)
        logger.debug { "debug-before" }
        logging.setLevel(LogLevel.WARN)
        logger.info { "info-after" }
        logger.warn { "warn-after" }
        logging.stop()

        val main = directory.resolve("kmovie.log").readText()

        assertTrue(main.contains("debug-before"))
        assertFalse(main.contains("info-after"))
        assertTrue(main.contains("warn-after"))
    }

    @Test
    fun `grown log files are rolled into gzip archives`() {
        val logging = LoggingService(
            logsDir = directory,
            maxFileSize = "1KB",
            maxHistory = 2,
            totalSizeCap = "1MB",
            console = false,
        )
        service = logging
        logging.configure(LogLevel.INFO)
        repeat(200) { index ->
            logger.info { "rotation-line-${index.toString().padStart(3, '0')}-${"x".repeat(80)}" }
        }
        logging.stop()

        val files = Files.list(directory).use { stream -> stream.map { it.fileName.toString() }.toList() }

        assertTrue(
            files.any { it.matches(Regex("""kmovie\.\d{4}-\d{2}-\d{2}\.\d+\.log\.gz""")) },
            "expected a rolled archive, got $files",
        )
    }

    private fun configure(level: LogLevel): LoggingService {
        val logging = LoggingService(directory, console = false).also { service = it }
        logging.configure(level)
        return logging
    }
}
