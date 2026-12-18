package com.github.korurg.feature.proxy.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.ProxyConfig
import com.github.korurg.configuration.model.ProxyMode
import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.feature.proxy.AddressHealth
import com.github.korurg.feature.proxy.HttpClientFactory
import com.github.korurg.feature.proxy.ProxyHealthService
import com.github.korurg.feature.proxy.ProxyRouter
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID

private val logger = KotlinLogging.logger {}

/** Hoisted state and actions of the proxy settings screen. */
class ProxySettingsState(
    private val configurationService: ConfigurationService,
    private val router: ProxyRouter,
    private val health: ProxyHealthService,
    private val factory: HttpClientFactory,
    private val scope: CoroutineScope,
) {
    private val saved = configurationService.appConfig.proxyConfig

    /** Mode. */
    var mode by mutableStateOf(saved.mode)

    /** Servers. */
    var servers by mutableStateOf(saved.servers)

    /** Exclusions. */
    var exclusions by mutableStateOf(saved.excludePatterns.joinToString("\n"))

    /** Availability. */
    var availability by mutableStateOf<List<AddressHealth>>(emptyList())

    /** Whether checking. */
    var checking by mutableStateOf(false)

    /** Checked once. */
    var checkedOnce by mutableStateOf(false)

    /** Learned. */
    var learned by mutableStateOf(router.pastRoutes())
        private set

    private fun current(): ProxyConfig = configurationService.appConfig.proxyConfig

    private fun persist(next: ProxyConfig) {
        configurationService.save(appConfig = configurationService.appConfig.copy(proxyConfig = next))
        // A pinned client keeps the old credentials and type in its key: after an
        // edit, the next manual check must build a client from the new settings.
        factory.invalidatePinned()
    }

    /**
     * Saves the draft now. Called from every editor, so nothing is lost by leaving the
     * page or closing the window before pressing anything else.
     */
    private fun saveDraft(clearLearning: Boolean = false) {
        persist(
            current().copy(
                mode = mode,
                servers = servers,
                excludePatterns = exclusions.lines().map { it.trim() }.filter { it.isNotBlank() },
            ),
        )
        if (clearLearning) {
            // Learned routes were learned against the old server list; keeping them
            // would let a removed proxy stay "preferred" for a host.
            router.clearLearning()
            learned = router.pastRoutes()
        }
    }

    fun checkAll() {
        scope.launch {
            checking = true
            try {
                runCatchingCancellable { health.checkAll() }
                    .onSuccess { availability = it }
                    .onFailure { logger.error(it) { "proxy: availability check failed unexpectedly" } }
                checkedOnce = true
            } finally {
                checking = false
            }
        }
    }

    fun updateMode(next: ProxyMode) {
        mode = next
        saveDraft()
    }

    fun updateServer(index: Int, updated: ProxyServer) {
        val previous = servers[index]
        servers = servers.toMutableList().also { it[index] = updated }
        saveDraft(clearLearning = updated.enabled != previous.enabled)
    }

    fun removeServer(index: Int) {
        servers = servers.toMutableList().also { it.removeAt(index) }
        saveDraft(clearLearning = true)
    }

    fun addServer() {
        servers = servers + ProxyServer(
            id = UUID.randomUUID().toString(),
            host = "",
            port = DEFAULT_HTTP_PROXY_PORT,
        )
        saveDraft(clearLearning = true)
    }

    fun updateExclusions(value: String) {
        exclusions = value
        saveDraft()
    }

    fun forgetLearned() {
        router.clearLearning()
        learned = router.pastRoutes()
    }

    fun routeServers(): List<ProxyServer> = router.servers()
}
