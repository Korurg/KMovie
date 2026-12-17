package com.github.korurg.feature.jackett

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.JackettConnection
import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.docker.DockerCli
import com.github.korurg.feature.docker.removeNetwork
import com.github.korurg.feature.jackett.domain.JackettConnectionState
import com.github.korurg.feature.jackett.domain.JackettContainers
import com.github.korurg.feature.jackett.domain.JackettIndexerInfo
import com.github.korurg.feature.jackett.domain.PreparedJackett
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

internal val logger = KotlinLogging.logger {}

/**
 * Lifecycle of the Jackett and FlareSolverr containers kmovie manages.
 *
 * Containers are created lazily: only when a search reaches the connection or the user
 * checks it. Names come from the connection id, so priority reordering never touches
 * them. Only containers carrying our connection label are ever stopped or removed.
 */
class JackettDockerService(
    internal val docker: DockerCli,
    internal val configuration: ConfigurationService,
    internal val clients: JackettDockerClients,
    internal val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    internal val statesFlow = MutableStateFlow<Map<String, JackettConnectionState>>(emptyMap())

    /** Current states. */
    val states: StateFlow<Map<String, JackettConnectionState>> = statesFlow.asStateFlow()

    private val startedConnectionIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val restartJobs = ConcurrentHashMap<String, Job>()

    fun stateOf(connectionId: String): JackettConnectionState =
        statesFlow.value[connectionId] ?: JackettConnectionState.Idle

    /** Starts the first-priority Docker connection on application startup when it is the top entry. */
    fun startInBackground() {
        val first = startupDockerConnection(configuration.appConfig.jackettConfig) ?: return
        scope.launch {
            runCatchingCancellable { prepare(first) }.onFailure { error ->
                if (error !is CancellationException) {
                    logger.warn(error) { "jackett ${first.id}: startup failed" }
                }
            }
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
                publish(connection.id, JackettConnectionState.Preparing("jackettConnecting", null))
                val ok = runCatchingCancellable { probeRemote(connection) }.getOrDefault(false)
                publish(
                    connection.id,
                    if (ok) {
                        JackettConnectionState.Running()
                    } else {
                        JackettConnectionState.Failed("jackettStartFailed", null)
                    },
                )
            }

            is DockerJackettConnection -> {
                // prepare publishes the failure itself; only cancellation has to propagate.
                runCatchingCancellable { prepare(connection) }
            }
        }
    }

    /** Remote connection needs both the server and a valid API key, not only an HTTP root. */
    private suspend fun probeRemote(connection: RemoteJackettInstance): Boolean {
        if (connection.url.isBlank() || connection.apiKey.isBlank()) return false
        return clients.nativeClient.apiKeyValid(connection.url, connection.apiKey)
    }

    /** Makes the connection ready to answer searches and returns its URL and API key. */
    suspend fun prepare(connection: DockerJackettConnection): PreparedJackett {
        val lock = locks.computeIfAbsent(connection.id) { Mutex() }
        return lock.withLock {
            withContext(ioDispatcher) {
                startedConnectionIds += connection.id
                runCatchingCancellable { ensureRunning(connection) }
                    .onFailure { error ->
                        if (error !is CancellationException) {
                            logger.warn(error) { "jackett ${connection.id}: cannot start" }
                            publish(connection.id, JackettConnectionState.Failed("jackettStartFailed", error.message))
                        }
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
                .firstOrNull { it.id == connectionId } ?: return@launch
            val snapshot = runCatchingCancellable {
                withContext(ioDispatcher) { docker.inspect(JackettContainers.jackettName(connectionId)) }
            }.getOrNull()
            if (snapshot == null || !snapshot.running ||
                !JackettContainers.ownsJackett(snapshot, connectionId)
            ) {
                return@launch
            }
            runCatchingCancellable { prepare(connection) }.onFailure { error ->
                if (error !is CancellationException) {
                    logger.warn(error) { "jackett $connectionId: restart after settings change failed" }
                }
            }
        }
    }

    /** Stops and removes every container this run started; idempotent and used on exit. */
    suspend fun stopAll() {
        withContext(ioDispatcher) {
            startedConnectionIds.toList().forEach { id ->
                stopConnection(id)
                startedConnectionIds -= id
                publish(id, JackettConnectionState.Idle)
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
                    stopContainer(
                        connectionId,
                        JackettContainers.jackettName(connectionId),
                        JackettContainers::ownsJackett,
                    )
                }.onFailure { logger.warn(it) { "jackett $connectionId: cannot stop Jackett container" } }
                runCatchingCancellable {
                    stopContainer(
                        connectionId,
                        JackettContainers.flareSolverrName(connectionId),
                        JackettContainers::ownsFlareSolverr,
                    )
                }.onFailure { logger.warn(it) { "jackett $connectionId: cannot stop FlareSolverr container" } }
                runCatchingCancellable {
                    docker.removeNetwork(JackettContainers.networkName(connectionId))
                }.onFailure { logger.warn(it) { "jackett $connectionId: cannot remove network" } }
                startedConnectionIds -= connectionId
                publish(connectionId, JackettConnectionState.Idle)
            }
        }
    }

    companion object {
        /** Restart delay millis. */
        const val RESTART_DELAY_MILLIS = 2_000L
    }
}
