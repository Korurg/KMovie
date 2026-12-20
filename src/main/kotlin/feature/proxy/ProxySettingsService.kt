package com.github.korurg.feature.proxy

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.ProxyConfig
import com.github.korurg.configuration.model.ProxyMode
import com.github.korurg.configuration.model.ProxyServer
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
    private val client: ProxyClientService,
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

    fun updateMode(mode: ProxyModeOption) {
        val current = configuration.appConfig.proxyConfig
        persist(configuration, client, current.copy(mode = mode.toConfig()))
    }

    fun updateServer(index: Int, updated: ProxyServerUi) {
        val current = configuration.appConfig.proxyConfig
        val previous = current.servers.getOrNull(index) ?: return
        val servers = current.servers.toMutableList().also { it[index] = updated.toConfig() }
        persist(configuration, client, current.copy(servers = servers))
        if (updated.enabled != previous.enabled) router.clearLearning()
    }

    fun removeServer(index: Int) {
        val current = configuration.appConfig.proxyConfig
        if (index !in current.servers.indices) return
        val servers = current.servers.toMutableList().also { it.removeAt(index) }
        persist(configuration, client, current.copy(servers = servers))
        router.clearLearning()
    }

    fun addServer(): ProxyServerUi {
        val server = ProxyServerUi(
            id = UUID.randomUUID().toString(),
            host = "",
            port = ProxyServerUi.DEFAULT_PORT,
        )
        val current = configuration.appConfig.proxyConfig
        persist(configuration, client, current.copy(servers = current.servers + server.toConfig()))
        router.clearLearning()
        return server
    }

    fun updateExclusions(text: String) {
        val patterns = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        val current = configuration.appConfig.proxyConfig
        persist(configuration, client, current.copy(excludePatterns = patterns))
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

private fun persist(configuration: ConfigurationService, client: ProxyClientService, next: ProxyConfig) {
    configuration.save(appConfig = configuration.appConfig.copy(proxyConfig = next))
    // A pinned client keeps the old credentials and type in its key: after an
    // edit, the next manual check must build a client from the new settings.
    client.invalidatePinned()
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
