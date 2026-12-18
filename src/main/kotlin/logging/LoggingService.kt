package com.github.korurg.logging

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.LoggerContext
import ch.qos.logback.classic.encoder.PatternLayoutEncoder
import ch.qos.logback.classic.filter.ThresholdFilter
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.ConsoleAppender
import ch.qos.logback.core.rolling.RollingFileAppender
import ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy
import ch.qos.logback.core.util.FileSize
import com.github.korurg.configuration.model.LogLevel
import org.slf4j.LoggerFactory
import org.slf4j.bridge.SLF4JBridgeHandler
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/**
 * Configures Logback without an XML file: one console appender, the main rolling log
 * and a separate rolling error log.
 *
 * The logs folder lives next to `config.json`; [configure] creates it before attaching
 * the file appenders. [setLevel] changes the root logger in place, so a new level takes
 * effect without restarting the app.
 */
class LoggingService(
    private val logsDir: Path,
    private val maxFileSize: String = DEFAULT_MAX_FILE_SIZE,
    private val maxHistory: Int = DEFAULT_MAX_HISTORY,
    private val totalSizeCap: String = DEFAULT_TOTAL_SIZE_CAP,
    private val console: Boolean = true,
) {
    private val loggerContext: LoggerContext = LoggerFactory.getILoggerFactory() as LoggerContext

    /** Builds the appenders and applies [level] to the root logger. */
    fun configure(level: LogLevel) {
        if (!loggerContext.isStarted) loggerContext.start()
        val root = loggerContext.getLogger(Logger.ROOT_LOGGER_NAME)
        root.detachAndStopAllAppenders()
        if (console) root.addAppender(consoleAppender())
        if (ensureLogsDirectory()) {
            root.addAppender(rollingFileAppender(MAIN_LOG_FILE, MAIN_ARCHIVE_PREFIX))
            root.addAppender(rollingFileAppender(ERROR_LOG_FILE, ERROR_ARCHIVE_PREFIX, minimumLevel = "ERROR"))
        }
        setLevel(level)
        installJulBridge()
    }

    /** Changes the root logger level immediately. */
    fun setLevel(level: LogLevel) {
        loggerContext.getLogger(Logger.ROOT_LOGGER_NAME).setLevel(toLogbackLevel(level))
    }

    /** Stops the Logback context and flushes the appenders. */
    fun stop() {
        loggerContext.stop()
    }

    private fun toLogbackLevel(level: LogLevel): Level = when (level) {
        LogLevel.DEBUG -> Level.DEBUG
        LogLevel.INFO -> Level.INFO
        LogLevel.WARN -> Level.WARN
        LogLevel.ERROR -> Level.ERROR
    }

    /**
     * Sends `java.util.logging` (used by Liquibase's default LogService) into the same
     * Logback context, so its lines get the app format and the app log level.
     */
    private fun installJulBridge() {
        if (SLF4JBridgeHandler.isInstalled()) return
        SLF4JBridgeHandler.removeHandlersForRootLogger()
        SLF4JBridgeHandler.install()
    }

    private fun ensureLogsDirectory(): Boolean = try {
        Files.createDirectories(logsDir)
        true
    } catch (e: IOException) {
        System.err.println("logging: cannot create $logsDir: ${e.message}")
        false
    }

    private fun patternEncoder(): PatternLayoutEncoder = PatternLayoutEncoder().apply {
        setContext(loggerContext)
        setPattern(LOG_PATTERN)
        start()
    }

    private fun consoleAppender(): ConsoleAppender<ILoggingEvent> = ConsoleAppender<ILoggingEvent>().apply {
        setContext(loggerContext)
        setEncoder(patternEncoder())
        start()
    }

    private fun rollingFileAppender(
        fileName: String,
        archivePrefix: String,
        minimumLevel: String? = null,
    ): RollingFileAppender<ILoggingEvent> {
        val policy = SizeAndTimeBasedRollingPolicy<ILoggingEvent>().apply {
            setContext(loggerContext)
            setFileNamePattern(logsDir.resolve("$archivePrefix.%d{yyyy-MM-dd}.%i.log.gz").toString())
            setMaxFileSize(FileSize.valueOf(this@LoggingService.maxFileSize))
            setMaxHistory(this@LoggingService.maxHistory)
            setTotalSizeCap(FileSize.valueOf(this@LoggingService.totalSizeCap))
        }
        val appender = RollingFileAppender<ILoggingEvent>().apply {
            setContext(loggerContext)
            setFile(logsDir.resolve(fileName).toString())
            setEncoder(patternEncoder())
            setAppend(true)
            setRollingPolicy(policy)
        }
        policy.setParent(appender)
        policy.start()
        minimumLevel?.let { level ->
            appender.addFilter(
                ThresholdFilter().apply {
                    setLevel(level)
                    start()
                },
            )
        }
        appender.start()
        return appender
    }

    companion object {
        /** Name of the logs folder inside the settings directory. */
        const val LOGS_DIR_NAME = "logs"

        private const val LOG_PATTERN = "%d{yyyy-MM-dd HH:mm:ss.SSS} %-5level [%thread] %logger{36} - %msg%n"
        private const val MAIN_LOG_FILE = "kmovie.log"
        private const val ERROR_LOG_FILE = "error.log"
        private const val MAIN_ARCHIVE_PREFIX = "kmovie"
        private const val ERROR_ARCHIVE_PREFIX = "error"
        private const val DEFAULT_MAX_FILE_SIZE = "10MB"
        private const val DEFAULT_MAX_HISTORY = 30
        private const val DEFAULT_TOTAL_SIZE_CAP = "1GB"

        /** Logs folder next to [configPath]. */
        fun logsDirFor(configPath: Path): Path = configPath.toAbsolutePath().parent.resolve(LOGS_DIR_NAME)
    }
}
