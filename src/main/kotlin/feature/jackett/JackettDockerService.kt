package com.github.korurg.feature.jackett

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.JackettConfig
import com.github.korurg.configuration.model.JackettConnection
import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.docker.DockerNetworkService
import com.github.korurg.feature.docker.DockerService
import com.github.korurg.feature.jackett.client.JackettDockerClients
import com.github.korurg.feature.jackett.docker.JackettDockerConfigService
import com.github.korurg.feature.jackett.docker.JackettDockerContainerService
import com.github.korurg.feature.jackett.docker.JackettDockerDependenciesService
import com.github.korurg.feature.jackett.docker.JackettDockerSpecService
import com.github.korurg.feature.jackett.docker.JackettDockerStatesService
import com.github.korurg.feature.jackett.docker.JackettDockerWaitService
import com.github.korurg.feature.jackett.domain.JackettConnectionState
import com.github.korurg.feature.jackett.domain.JackettContainers
import com.github.korurg.feature.jackett.domain.JackettIndexerInfo
import com.github.korurg.feature.jackett.domain.PreparedJackett
import com.github.korurg.feature.jackett.exception.JackettAllUnavailableException
import com.github.korurg.feature.jackett.exception.JackettDockerException
import com.github.korurg.feature.jackett.exception.JackettNotConfiguredException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ServerResponseException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import java.util.concurrent.ConcurrentHashMap

private val logger = KotlinLogging.logger {}

/**
 * Lifecycle of the Jackett and FlareSolverr containers kmovie manages.
 *
 * Containers are created lazily: only when a search reaches the connection or the user
 * checks it. Names come from the connection id, so priority reordering never touches
 * them. Only containers carrying our connection label are ever stopped or removed.
 */
class JackettDockerService(
    internal val docker: DockerService,
    internal val network: DockerNetworkService,
    internal val configuration: ConfigurationService,
    internal val clients: JackettDockerClients,
    internal val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val statesService = JackettDockerStatesService()
    private val dependencies = JackettDockerDependenciesService(
        docker = docker,
        network = network,
        configuration = configuration,
        clients = clients,
        scope = scope,
        ioDispatcher = ioDispatcher,
        states = statesService,
    )
    private val spec = JackettDockerSpecService(dependencies)
    private val wait = JackettDockerWaitService(dependencies)
    private val config = JackettDockerConfigService(dependencies, spec)
    private val container = JackettDockerContainerService(dependencies, spec, wait, config)

    private val startedConnectionIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val restartJobs = ConcurrentHashMap<String, Job>()

    /** Current states. */
    val states: StateFlow<Map<String, JackettConnectionState>> = statesService.states

    fun stateOf(connectionId: String): JackettConnectionState = statesService.stateOf(connectionId)

    /** Starts the first-priority Docker connection on application startup when it is the top entry. */
    fun startInBackground() {
        val first = startupDockerConnection(configuration.appConfig.jackettConfig) ?: return
        logger.debug { "jackett ${first.id}: preparing the first connection on startup" }
        scope.launch {
            runCatchingCancellable { prepare(first) }
                .onFailure { error -> statesService.logFailure(error, "jackett ${first.id}: cannot start") }
        }
    }

    /** Lists configured indexers for the settings screen; starts a Docker connection lazily. */
    suspend fun loadIndexers(connection: JackettConnection): List<JackettIndexerInfo> = when (connection) {
        is RemoteJackettInstance -> {
            check(connection.url.isNotBlank() && connection.apiKey.isNotBlank()) {
                "remote Jackett is incomplete"
            }
            clients.nativeClient.indexers(connection.url.trimEnd('/'), connection.apiKey)
        }

        is DockerJackettConnection -> {
            val prepared = prepare(connection)
            clients.nativeClient.indexers(prepared.url, prepared.apiKey)
        }
    }

    /** Makes any connection ready and reports the outcome in the shared states flow. */
    suspend fun check(connection: JackettConnection) {
        when (connection) {
            is RemoteJackettInstance -> {
                statesService.publish(connection.id, JackettConnectionState.Preparing("jackettConnecting", null))
                val ok = runCatchingCancellable {
                    if (connection.url.isBlank() || connection.apiKey.isBlank()) {
                        false
                    } else {
                        clients.nativeClient.apiKeyValid(connection.url, connection.apiKey)
                    }
                }.onFailure { error ->
                    statesService.logFailure(error, "jackett ${connection.id}: remote check failed")
                }.getOrDefault(false)
                if (ok) {
                    logger.info { "jackett ${connection.id}: remote connection is available" }
                } else {
                    logger.warn { "jackett ${connection.id}: remote connection is unavailable" }
                }
                statesService.publish(
                    connection.id,
                    if (ok) {
                        JackettConnectionState.Running()
                    } else {
                        JackettConnectionState.Failed("jackettStartFailed", null)
                    },
                )
            }

            is DockerJackettConnection -> {
                runCatchingCancellable { prepare(connection) }
                    .onFailure { error -> statesService.logFailure(error, "jackett ${connection.id}: cannot start") }
            }
        }
    }

    /** Makes the connection ready to answer searches and returns its URL and API key. */
    suspend fun prepare(connection: DockerJackettConnection): PreparedJackett {
        val lock = locks.computeIfAbsent(connection.id) { Mutex() }
        return lock.withLock {
            withContext(ioDispatcher) {
                startedConnectionIds += connection.id
                runCatchingCancellable { container.ensureRunning(connection) }
                    .onFailure { error ->
                        statesService.publish(
                            connection.id,
                            JackettConnectionState.Failed("jackettStartFailed", error.message),
                        )
                    }
                    .getOrThrow()
            }
        }
    }

    /**
     * Restarts a running container after settings toggles settle. A second toggle within
     * [RESTART_DELAY_MILLIS] cancels the pending restart and reads the latest config, so
     * enabling both proxy and FlareSolverr restarts the container once.
     */
    fun scheduleRestart(connectionId: String) {
        restartJobs.remove(connectionId)?.cancel()
        restartJobs[connectionId] = scope.launch {
            delay(RESTART_DELAY_MILLIS)
            val connection = configuration.appConfig.jackettConfig.normalized().ordered
                .filterIsInstance<DockerJackettConnection>()
                .firstOrNull { it.id == connectionId }
            if (connection == null) {
                logger.debug { "jackett $connectionId: no longer configured, skip restart" }
                return@launch
            }
            val snapshot = runCatchingCancellable {
                withContext(ioDispatcher) { container.inspectOwned(JackettContainers.jackettName(connectionId)) }
            }.onFailure { error ->
                statesService.logFailure(error, "jackett $connectionId: cannot inspect before restart")
            }.getOrNull()
            if (snapshot == null || !snapshot.running ||
                !JackettContainers.ownsJackett(snapshot, connectionId)
            ) {
                logger.debug { "jackett $connectionId: no running container to restart" }
                return@launch
            }
            logger.info { "jackett $connectionId: restarting after settings change" }
            runCatchingCancellable { prepare(connection) }
                .onFailure { error -> statesService.logFailure(error, "jackett $connectionId: cannot start") }
        }
    }

    /** Stops and removes every container this run started; idempotent and used on exit. */
    suspend fun stopAll() {
        withContext(ioDispatcher) {
            val ids = startedConnectionIds.toList()
            if (ids.isNotEmpty()) logger.info { "jackett: stopping ${ids.size} connection(s)" }
            ids.forEach { id ->
                stopConnection(id)
                startedConnectionIds -= id
                statesService.publish(id, JackettConnectionState.Idle)
            }
        }
    }

    /** Stops one connection in the service scope, so leaving the settings screen does not cancel it. */
    fun stopConnectionInBackground(connectionId: String) {
        scope.launch { stopConnection(connectionId) }
    }

    /** Stops one connection's containers and its network; a failure on one does not skip the rest. */
    suspend fun stopConnection(connectionId: String) {
        restartJobs.remove(connectionId)?.cancel()
        val lock = locks.computeIfAbsent(connectionId) { Mutex() }
        lock.withLock {
            withContext(ioDispatcher) {
                runCatchingCancellable {
                    container.stopContainer(
                        connectionId,
                        JackettContainers.jackettName(connectionId),
                        JackettContainers::ownsJackett,
                    )
                }.onFailure { error ->
                    statesService.logFailure(error, "jackett $connectionId: cannot stop Jackett container")
                }
                runCatchingCancellable {
                    container.stopContainer(
                        connectionId,
                        JackettContainers.flareSolverrName(connectionId),
                        JackettContainers::ownsFlareSolverr,
                    )
                }.onFailure { error ->
                    statesService.logFailure(error, "jackett $connectionId: cannot stop FlareSolverr container")
                }
                runCatchingCancellable {
                    network.removeNetwork(JackettContainers.networkName(connectionId))
                }.onFailure { error ->
                    statesService.logFailure(error, "jackett $connectionId: cannot remove network")
                }
                startedConnectionIds -= connectionId
                statesService.publish(connectionId, JackettConnectionState.Idle)
            }
        }
    }

    companion object {
        /** Restart delay millis. */
        const val RESTART_DELAY_MILLIS = 2_000L

        /** The Docker connection that should warm up on application start: only the first priority one. */
        internal fun startupDockerConnection(config: JackettConfig): DockerJackettConnection? =
            config.normalized().ordered.firstOrNull() as? DockerJackettConnection

        /** Network, Docker and Jackett-unavailable failures are expected; anything else is a bug or broken data. */
        internal fun isExpectedFailure(error: Throwable): Boolean = error is JackettDockerException ||
            error is JackettNotConfiguredException ||
            error is JackettAllUnavailableException ||
            error is IOException ||
            error is HttpRequestTimeoutException ||
            error is ConnectTimeoutException ||
            error is SocketTimeoutException ||
            error is ClientRequestException ||
            error is ServerResponseException ||
            error.javaClass.simpleName == "DockerUnavailableException" ||
            error.javaClass.simpleName == "DockerCommandException"
    }
}
