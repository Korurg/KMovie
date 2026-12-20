package com.github.korurg.feature.playback

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.playback.client.VlcLocator
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/** Reads, saves and detects the VLC executable for the settings screen. */
class VlcSettingsService(
    private val configuration: ConfigurationService,
    private val locator: VlcLocator,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /** The saved path of the VLC executable. */
    fun executablePath(): String = configuration.appConfig.vlcConfig.executablePath

    /** Saves a new executable path into the configuration. */
    fun saveExecutablePath(path: String) {
        val config = configuration.appConfig
        runCatching {
            configuration.save(
                appConfig = config.copy(vlcConfig = config.vlcConfig.copy(executablePath = path)),
            )
        }.onFailure { logger.error(it) { "configuration: cannot save the VLC path" } }
    }

    /** Finds a working VLC executable, or `null` when none was found. */
    suspend fun detect(): String? = withContext(ioDispatcher) {
        runCatchingCancellable { locator.detect() }
            .onFailure { logger.error(it) { "vlc: detection failed unexpectedly" } }
            .getOrNull()
    }
}
