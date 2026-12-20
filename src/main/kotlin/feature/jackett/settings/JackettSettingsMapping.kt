package com.github.korurg.feature.jackett.settings

import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.FlareSolverrConfig
import com.github.korurg.configuration.model.FlareSolverrMode
import com.github.korurg.configuration.model.IndexerPriorityConfig
import com.github.korurg.configuration.model.JackettConnection
import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.jackett.domain.FlareSolverrModeUi
import com.github.korurg.feature.jackett.domain.FlareSolverrSettingsUi
import com.github.korurg.feature.jackett.domain.IndexerPriorityUi
import com.github.korurg.feature.jackett.domain.JackettConnectionUi
import com.github.korurg.feature.jackett.domain.JackettProxyChoice

internal fun JackettConnection.toUi(): JackettConnectionUi = when (this) {
    is RemoteJackettInstance -> JackettConnectionUi.Remote(
        id = id,
        name = name,
        url = url,
        apiKey = apiKey,
        indexerPriority = indexerPriority.toUi(),
    )

    is DockerJackettConnection -> JackettConnectionUi.Docker(
        id = id,
        name = name,
        image = image,
        port = port,
        configPath = configPath,
        puid = puid,
        pgid = pgid,
        flareSolverr = flareSolverr.toUi(),
        useProxy = useProxy,
        proxyServerId = proxyServerId,
        indexerPriority = indexerPriority.toUi(),
    )
}

internal fun JackettConnectionUi.toConfig(): JackettConnection = when (this) {
    is JackettConnectionUi.Remote -> RemoteJackettInstance(
        id = id,
        name = name,
        url = url,
        apiKey = apiKey,
        indexerPriority = indexerPriority.toConfig(),
    )

    is JackettConnectionUi.Docker -> DockerJackettConnection(
        id = id,
        name = name,
        image = image,
        port = port,
        configPath = configPath,
        puid = puid,
        pgid = pgid,
        flareSolverr = flareSolverr.toConfig(),
        useProxy = useProxy,
        proxyServerId = proxyServerId,
        indexerPriority = indexerPriority.toConfig(),
    )
}

internal fun IndexerPriorityConfig.toUi(): IndexerPriorityUi = IndexerPriorityUi(
    enabled = enabled,
    batchSize = batchSize,
    order = order,
)

internal fun IndexerPriorityUi.toConfig(): IndexerPriorityConfig = IndexerPriorityConfig(
    enabled = enabled,
    batchSize = batchSize,
    order = order,
)

internal fun FlareSolverrConfig.toUi(): FlareSolverrSettingsUi = FlareSolverrSettingsUi(
    enabled = enabled,
    mode = when (mode) {
        FlareSolverrMode.DOCKER -> FlareSolverrModeUi.DOCKER
        FlareSolverrMode.REMOTE -> FlareSolverrModeUi.REMOTE
    },
    image = image,
    port = port,
    url = url,
    tmpfsMb = tmpfsMb,
)

internal fun FlareSolverrSettingsUi.toConfig(): FlareSolverrConfig = FlareSolverrConfig(
    enabled = enabled,
    mode = when (mode) {
        FlareSolverrModeUi.DOCKER -> FlareSolverrMode.DOCKER
        FlareSolverrModeUi.REMOTE -> FlareSolverrMode.REMOTE
    },
    image = image,
    port = port,
    url = url,
    tmpfsMb = tmpfsMb,
)

internal fun ProxyServer.toChoice(): JackettProxyChoice =
    JackettProxyChoice(id = id, displayName = displayName, host = host)
