package com.github.korurg.feature.torrserver.settings

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.TorrServerConfig
import com.github.korurg.feature.torrserver.api.response.TorrServerSettings
import com.github.korurg.feature.torrserver.domain.TorrServerServerSettings
import com.github.korurg.feature.torrserver.domain.TorrServerSettingsData

/** Maps the stored config to the settings domain model. */
fun TorrServerConfig.toSettingsData(): TorrServerSettingsData = TorrServerSettingsData(
    image = image,
    port = port,
    cachePerTorrentBytes = cachePerTorrentBytes,
    cacheGlobalBytes = cacheGlobalBytes,
    torrentLifetimeSeconds = torrentLifetimeSeconds,
    deleteOlderThanDays = deleteOlderThanDays,
    seedingEnabled = seedingEnabled,
    cachePath = cachePath,
    configPath = configPath,
    manageContainer = manageContainer,
)

/** Applies the settings domain model onto the stored config. */
fun TorrServerSettingsData.toConfig(fallback: TorrServerConfig): TorrServerConfig = fallback.copy(
    image = image,
    port = port,
    cachePerTorrentBytes = cachePerTorrentBytes,
    cacheGlobalBytes = cacheGlobalBytes,
    torrentLifetimeSeconds = torrentLifetimeSeconds,
    deleteOlderThanDays = deleteOlderThanDays,
    seedingEnabled = seedingEnabled,
    cachePath = cachePath,
    configPath = configPath,
    manageContainer = manageContainer,
)

/** Saves the TorrServer section of the config. */
fun saveTorrServerConfig(configurationService: ConfigurationService, next: TorrServerSettingsData): Result<Unit> =
    configurationService.updateSection { current ->
        current.copy(torrServerConfig = next.toConfig(current.torrServerConfig))
    }

/** Maps desired server settings to the REST settings DTO, used only inside the client. */
internal fun TorrServerServerSettings.toApiSettings(): TorrServerSettings = TorrServerSettings(
    cacheSize = cacheSize,
    preloadCache = preloadCache,
    readerReadAHead = readerReadAHead,
    useDisk = useDisk,
    torrentsSavePath = torrentsSavePath,
    removeCacheOnDrop = removeCacheOnDrop,
    torrentDisconnectTimeout = torrentDisconnectTimeout,
    disableUpload = disableUpload,
    responsiveMode = responsiveMode,
    trackTimecode = trackTimecode,
)
