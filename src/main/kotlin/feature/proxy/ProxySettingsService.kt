package com.github.korurg.feature.proxy

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.ProxyConfig
import com.github.korurg.configuration.model.ProxyMode
import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.feature.proxy.client.HttpClientFactory
import com.github.korurg.feature.proxy.client.ProxyRouter
import com.github.korurg.feature.proxy.domain.AddressHealth
import com.github.korurg.feature.proxy.domain.HostPreference
import com.github.korurg.feature.proxy.domain.ProxyModeOption
import com.github.korurg.feature.proxy.domain.ProxyServerSpec
import com.github.korurg.feature.proxy.domain.ProxyServerUi
import com.github.korurg.feature.proxy.domain.ProxySettingsSnapshot
import com.github.korurg.feature.proxy.domain.Reachability
import com.github.korurg.feature.proxy.domain.Route
import com.github.korurg.shared.speed.SpeedResult
import java.util.UUID

/**
 * The scenario of the proxy settings screen: reading and saving the proxy section,
 * invalidating pinned clients after an edit, running checks and managing learned routes.
 */
class ProxySettingsService(
    private val configuration: ConfigurationService,
    private val router: ProxyRouter,
    private val health: ProxyHealthService,
    private val client: HttpClientFactory,
) {
    /** Initial settings values and learned routes. */
    fun initial(): ProxySettingsSnapshot {
        val config = configuration.appConfig.proxyConfig
        return ProxySettingsSnapshot(
            mode = config.mode.toOption(),
            servers = config.servers.map { it.toUi() },
            exclusions = config.excludePatterns.joinToString("\n"),
            learned = router.pastRoutes(),
        )
    }

    fun updateMode(mode: ProxyModeOption): Result<Unit> =
        updateProxy(configuration, client) { it.copy(mode = mode.toConfig()) }

    fun updateServer(index: Int, updated: ProxyServerUi): Result<Unit> {
        if (index !in configuration.appConfig.proxyConfig.servers.indices) return Result.success(Unit)
        var toggled = false
        val result = updateProxy(configuration, client) { current ->
            val previous = current.servers.getOrNull(index) ?: return@updateProxy current
            toggled = updated.enabled != previous.enabled
            val servers = current.servers.toMutableList().also { it[index] = updated.toConfig() }
            current.copy(servers = servers)
        }
        if (result.isSuccess && toggled) router.clearLearning()
        return result
    }

    fun removeServer(index: Int): Result<Unit> {
        if (index !in configuration.appConfig.proxyConfig.servers.indices) return Result.success(Unit)
        val result = updateProxy(configuration, client) { current ->
            if (index !in current.servers.indices) return@updateProxy current
            current.copy(servers = current.servers.toMutableList().also { it.removeAt(index) })
        }
        if (result.isSuccess) router.clearLearning()
        return result
    }

    fun addServer(): Result<ProxyServerUi> {
        val server = ProxyServerUi(
            id = UUID.randomUUID().toString(),
            host = "",
            port = ProxyServerUi.DEFAULT_PORT,
        )
        val result = updateProxy(configuration, client) { current ->
            current.copy(servers = current.servers + server.toConfig())
        }
        if (result.isSuccess) router.clearLearning()
        return result.map { server }
    }

    fun updateExclusions(text: String): Result<Unit> {
        val patterns = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        return updateProxy(configuration, client) { it.copy(excludePatterns = patterns) }
    }

    fun forgetLearned(): List<HostPreference> {
        router.clearLearning()
        return router.pastRoutes()
    }

    /** Servers that routing can actually select, for the availability legend. */
    fun routeServers(): List<ProxyServerUi> = router.servers().map { it.toUi() }

    suspend fun checkAll(): List<AddressHealth> = health.checkAll()

    suspend fun ping(server: ProxyServerUi): Reachability = health.ping(server.toSpec())

    suspend fun speed(server: ProxyServerUi): SpeedResult = health.speed(Route(server.toSpec()))
}

private fun updateProxy(
    configuration: ConfigurationService,
    client: HttpClientFactory,
    transform: (ProxyConfig) -> ProxyConfig,
): Result<Unit> {
    val result = configuration.updateSection { current ->
        current.copy(proxyConfig = transform(current.proxyConfig))
    }
    if (result.isSuccess) {
        // A pinned client keeps the old credentials and type in its key: after an
        // edit, the next manual check must build a client from the new settings.
        client.invalidatePinned()
    }
    return result
}

private fun ProxyMode.toOption(): ProxyModeOption = when (this) {
    ProxyMode.DIRECT_ONLY -> ProxyModeOption.DIRECT_ONLY
    ProxyMode.AUTO -> ProxyModeOption.AUTO
    ProxyMode.PROXY_PREFERRED -> ProxyModeOption.PROXY_PREFERRED
}

private fun ProxyModeOption.toConfig(): ProxyMode = when (this) {
    ProxyModeOption.DIRECT_ONLY -> ProxyMode.DIRECT_ONLY
    ProxyModeOption.AUTO -> ProxyMode.AUTO
    ProxyModeOption.PROXY_PREFERRED -> ProxyMode.PROXY_PREFERRED
}

private fun ProxyServer.toUi(): ProxyServerUi = ProxyServerUi(
    id = id,
    label = label,
    type = type,
    host = host,
    port = port,
    username = username,
    password = password,
    enabled = enabled,
)

private fun ProxyServerUi.toConfig(): ProxyServer = ProxyServer(
    id = id,
    label = label,
    type = type,
    host = host,
    port = port,
    username = username,
    password = password,
    enabled = enabled,
)

private fun ProxyServerSpec.toUi(): ProxyServerUi = ProxyServerUi(
    id = id,
    label = label,
    type = type,
    host = host,
    port = port,
    username = username,
    password = password,
    enabled = enabled,
)

private fun ProxyServerUi.toSpec(): ProxyServerSpec = ProxyServerSpec(
    id = id,
    label = label,
    type = type,
    host = host,
    port = port,
    username = username,
    password = password,
    enabled = enabled,
)
