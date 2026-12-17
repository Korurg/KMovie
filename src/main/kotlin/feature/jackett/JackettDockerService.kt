package com.github.korurg.feature.jackett

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.FlareSolverrConfig
import com.github.korurg.configuration.model.FlareSolverrMode
import com.github.korurg.configuration.model.JackettConnection
import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.docker.DockerCli
import com.github.korurg.feature.docker.domain.ContainerSnapshot
import com.github.korurg.feature.docker.domain.ContainerSpec
import com.github.korurg.feature.docker.domain.MountPoint
import com.github.korurg.feature.docker.domain.PortBinding
import com.github.korurg.feature.docker.exception.DockerCommandException
import com.github.korurg.feature.docker.exception.DockerUnavailableException
import com.github.korurg.feature.jackett.domain.JackettConnectionState
import com.github.korurg.feature.jackett.domain.JackettContainers
import com.github.korurg.feature.jackett.domain.JackettIndexerInfo
import com.github.korurg.feature.jackett.domain.JackettProxyConfig
import com.github.korurg.feature.jackett.domain.PreparedJackett
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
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
    private val docker: DockerCli,
    private val configuration: ConfigurationService,
    private val nativeClient: JackettNativeClient,
    private val flareSolverrClient: FlareSolverrClient,
    private val serverConfigFile: JackettServerConfigFile,
    private val scope: CoroutineScope,
) {
    private val _states = MutableStateFlow<Map<String, JackettConnectionState>>(emptyMap())
    val states: StateFlow<Map<String, JackettConnectionState>> = _states.asStateFlow()

    private val startedConnectionIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val restartJobs = ConcurrentHashMap<String, Job>()

    fun stateOf(connectionId: String): JackettConnectionState =
        _states.value[connectionId] ?: JackettConnectionState.Idle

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
            if (connection.url.isBlank() || connection.apiKey.isBlank()) {
                throw IllegalStateException("remote Jackett is incomplete")
            }
            nativeClient.indexers(connection.url.trimEnd('/'), connection.apiKey)
        }

        is DockerJackettConnection -> {
            val prepared = prepare(connection)
            nativeClient.indexers(prepared.url, prepared.apiKey)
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
        return nativeClient.apiKeyValid(connection.url, connection.apiKey)
    }

    /** Makes the connection ready to answer searches and returns its URL and API key. */
    suspend fun prepare(connection: DockerJackettConnection): PreparedJackett {
        val lock = locks.computeIfAbsent(connection.id) { Mutex() }
        return lock.withLock {
            withContext(Dispatchers.IO) {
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
                withContext(Dispatchers.IO) { docker.inspect(JackettContainers.jackettName(connectionId)) }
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

    private suspend fun ensureRunning(connection: DockerJackettConnection): PreparedJackett {
        prepareDocker(connection)
        val selectedProxy = selectedProxy(connection)
        val hostNetwork = selectedProxy != null &&
            JackettProxyRules.isLoopback(selectedProxy.host) &&
            JackettProxyRules.supportsHostNetwork()
        val desiredProxy = selectedProxy?.let { proxy ->
            JackettProxyRules.toConfig(
                proxy = proxy,
                hostNetwork = hostNetwork,
                preferHttp = proxy.isSocks && ProxyHttpProbe.supportsHttp(proxy.host, proxy.port),
            )
        }
        val fs = connection.flareSolverr
        val remoteFlareSolverrUrl = remoteFlareSolverrUrl(fs)
        if (fs.enabled && fs.mode == FlareSolverrMode.DOCKER) {
            prepareFlareSolverrDocker(connection, hostNetwork)
        }
        prepareDirectories(connection)
        runCatchingCancellable { seedPublicIndexersIfNeeded(connection) }.onFailure { error ->
            // A custom Jackett image may have no definitions or shell; do not block startup.
            logger.warn(error) { "jackett ${connection.id}: cannot seed public indexers" }
        }
        val configPath = serverConfigPath(connection)
        val desiredUrl = when {
            !fs.enabled -> ""
            fs.mode == FlareSolverrMode.DOCKER -> flareSolverrUrlFor(connection, hostNetwork)
            else -> remoteFlareSolverrUrl.orEmpty()
        }
        var apiKey = serverConfigFile.apiKey(configPath)
        if (apiKey != null && applyManagedConfigIfChanged(connection, configPath, desiredUrl, desiredProxy)) {
            apiKey = serverConfigFile.apiKey(configPath)
        }
        ensureJackettContainer(connection, desiredProxy, hostNetwork)
        waitUntilReady(connection)
        if (apiKey == null) {
            apiKey = waitForApiKey(connection, configPath)
            if (applyManagedConfigIfChanged(connection, configPath, desiredUrl, desiredProxy)) {
                publish(connection.id, JackettConnectionState.Preparing("jackettRecreating", null))
                docker.remove(JackettContainers.jackettName(connection.id))
                patchManagedConfig(configPath, desiredUrl, desiredProxy)
                recreateJackett(connection, desiredProxy, hostNetwork)
                waitUntilReady(connection)
                apiKey = waitForApiKey(connection, configPath)
            }
        }
        if (!fs.enabled || fs.mode != FlareSolverrMode.DOCKER) {
            stopContainer(
                connection.id,
                JackettContainers.flareSolverrName(connection.id),
                JackettContainers::ownsFlareSolverr,
            )
        }
        val baseUrl = "http://127.0.0.1:${connection.port}"
        publish(connection.id, JackettConnectionState.Running())
        return PreparedJackett(baseUrl, apiKey)
    }

    private suspend fun remoteFlareSolverrUrl(fs: FlareSolverrConfig): String? {
        if (!fs.enabled || fs.mode != FlareSolverrMode.REMOTE) return null
        val url = fs.url.trim().trimEnd('/')
        if (url.isBlank()) throw DockerUnavailableException("FlareSolverr URL is required for remote mode")
        if (!flareSolverrClient.healthy(url)) {
            throw DockerUnavailableException(
                "FlareSolverr is unreachable at $url",
            )
        }
        return url
    }

    /** Patches the existing file before the container starts; a running container is removed first. */
    private suspend fun applyManagedConfigIfChanged(
        connection: DockerJackettConnection,
        configPath: Path,
        desiredUrl: String,
        desiredProxy: JackettProxyConfig?,
    ): Boolean {
        val fsChanged = serverConfigFile.flareSolverrUrl(configPath).orEmpty() != desiredUrl
        val proxyChanged = serverConfigFile.proxy(configPath) != desiredProxy
        if (!fsChanged && !proxyChanged) return false
        val snapshot = docker.inspect(JackettContainers.jackettName(connection.id))
        if (snapshot != null && snapshot.running) {
            publish(connection.id, JackettConnectionState.Preparing("jackettRecreating", null))
            docker.remove(JackettContainers.jackettName(connection.id))
        }
        patchManagedConfig(configPath, desiredUrl, desiredProxy)
        return true
    }

    private fun patchManagedConfig(configPath: Path, desiredUrl: String, desiredProxy: JackettProxyConfig?) {
        if (serverConfigFile.flareSolverrUrl(configPath).orEmpty() != desiredUrl) {
            serverConfigFile.patchFlareSolverr(configPath, desiredUrl)
        }
        if (serverConfigFile.proxy(configPath) != desiredProxy) {
            serverConfigFile.patchProxy(configPath, desiredProxy)
        }
    }

    /** Stops and removes every container this run started; idempotent and used on exit. */
    suspend fun stopAll() {
        withContext(Dispatchers.IO) {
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
            withContext(Dispatchers.IO) {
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

    private suspend fun recreateJackett(
        connection: DockerJackettConnection,
        proxy: JackettProxyConfig?,
        hostNetwork: Boolean,
    ) {
        publish(connection.id, JackettConnectionState.Preparing("jackettStarting", null))
        docker.run(jackettSpec(connection, proxy, hostNetwork))
    }

    /** The proxy chosen for this connection, or the first usable one when no id was picked. */
    private fun selectedProxy(connection: DockerJackettConnection): ProxyServer? {
        if (!connection.useProxy) return null
        val usable = configuration.appConfig.proxyConfig.usableServers
        val selectedId = connection.proxyServerId
        if (selectedId != null) {
            return usable.firstOrNull { it.id == selectedId }
                ?: throw DockerUnavailableException("selected proxy is disabled or missing")
        }
        return usable.firstOrNull()
            ?: throw DockerUnavailableException("no enabled proxy is configured for Jackett")
    }

    private suspend fun stopContainer(id: String, name: String, owns: (ContainerSnapshot, String) -> Boolean) {
        val snapshot = docker.inspect(name) ?: return
        if (!owns(snapshot, id)) return
        if (snapshot.running) docker.stop(name)
        docker.remove(name)
    }

    private suspend fun prepareDocker(connection: DockerJackettConnection) {
        if (!docker.available()) {
            val problem = docker.unavailableReason()
            throw DockerUnavailableException(problem?.detail ?: problem?.messageKey ?: "docker unavailable")
        }
        val snapshot = docker.inspect(JackettContainers.jackettName(connection.id))
        if (snapshot != null && !JackettContainers.ownsJackett(snapshot, connection.id)) {
            throw DockerUnavailableException("container name ${JackettContainers.jackettName(connection.id)} is taken")
        }
    }

    private suspend fun prepareFlareSolverrDocker(connection: DockerJackettConnection, hostNetwork: Boolean) {
        val fs = connection.flareSolverr
        val name = JackettContainers.flareSolverrName(connection.id)
        val snapshot = docker.inspect(name)
        if (snapshot != null && !JackettContainers.ownsFlareSolverr(snapshot, connection.id)) {
            throw DockerUnavailableException("container name $name is taken")
        }
        val network = JackettContainers.networkName(connection.id)
        if (!hostNetwork) docker.ensureNetwork(network)
        if (snapshot == null || flareSolverrDrifted(snapshot, connection, hostNetwork)) {
            if (snapshot != null) {
                publish(connection.id, JackettConnectionState.Preparing("jackettRecreating", null))
                docker.remove(name)
            }
            ensureImage(fs.image, connection.id)
            publish(connection.id, JackettConnectionState.Preparing("jackettStarting", null))
            docker.run(flareSolverrSpec(connection, hostNetwork))
        } else if (!snapshot.running) {
            publish(connection.id, JackettConnectionState.Preparing("jackettStarting", null))
            docker.start(name)
        }
        val url = "http://127.0.0.1:${fs.port}"
        val ready = waitFor(30_000) { flareSolverrClient.healthy(url) }
        if (!ready) throw DockerUnavailableException("FlareSolverr did not become ready at $url")
    }

    private suspend fun ensureJackettContainer(
        connection: DockerJackettConnection,
        proxy: JackettProxyConfig?,
        hostNetwork: Boolean,
    ) {
        val name = JackettContainers.jackettName(connection.id)
        val network = JackettContainers.networkName(connection.id)
        docker.ensureNetwork(network)
        val snapshot = docker.inspect(name)
        if (snapshot == null || jackettDrifted(snapshot, connection, hostNetwork)) {
            if (snapshot != null) {
                publish(connection.id, JackettConnectionState.Preparing("jackettRecreating", null))
                docker.remove(name)
            }
            ensureImage(connection.image, connection.id)
            publish(connection.id, JackettConnectionState.Preparing("jackettStarting", null))
            docker.run(jackettSpec(connection, proxy, hostNetwork))
        } else if (!snapshot.running) {
            publish(connection.id, JackettConnectionState.Preparing("jackettStarting", null))
            docker.start(name)
        } else {
            publish(connection.id, JackettConnectionState.Preparing("jackettConnecting", null))
        }
    }

    private suspend fun waitUntilReady(connection: DockerJackettConnection) {
        val url = "http://127.0.0.1:${connection.port}"
        val ready = waitFor(60_000) { nativeClient.reachable(url) }
        if (!ready) throw DockerUnavailableException("Jackett did not become ready at $url")
    }

    private suspend fun waitForApiKey(connection: DockerJackettConnection, configPath: Path): String {
        val deadline = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < deadline) {
            val key = serverConfigFile.apiKey(configPath)
            if (!key.isNullOrBlank()) return key
            delay(500)
        }
        throw DockerUnavailableException("Jackett did not produce ${configPath.fileName}")
    }

    private suspend fun waitFor(timeoutMillis: Long, check: suspend () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            if (check()) return true
            delay(1_000)
        }
        return false
    }

    private suspend fun ensureImage(image: String, connectionId: String) {
        if (docker.imagePresent(image)) return
        publish(connectionId, JackettConnectionState.Preparing("jackettPulling", image))
        docker.pull(image).collect { line ->
            publish(connectionId, JackettConnectionState.Preparing("jackettPulling", line.take(120)))
        }
        if (!docker.imagePresent(image)) {
            throw DockerCommandException(listOf("docker", "pull", image), -1, "image is still missing")
        }
    }

    private fun prepareDirectories(connection: DockerJackettConnection) {
        val dir = File(configDirectory(connection))
        if (!dir.exists() && !dir.mkdirs()) {
            throw DockerUnavailableException("cannot create directory ${dir.path}")
        }
    }

    private suspend fun seedPublicIndexersIfNeeded(connection: DockerJackettConnection) {
        val indexersDir = Path.of(configDirectory(connection), JackettPublicIndexers.INDEXERS_RELATIVE_PATH)
        val marker = indexersDir.resolve(JackettPublicIndexers.MARKER_FILE)
        if (Files.exists(marker)) return
        ensureImage(connection.image, connection.id)
        publish(connection.id, JackettConnectionState.Preparing("jackettSeedingIndexers", null))
        val result = docker.runOnce(connection.image, listOf("sh", "-c", JackettPublicIndexers.LIST_SCRIPT))
        if (result.exitCode != 0) {
            throw DockerUnavailableException(
                "cannot list public Jackett indexers: ${result.output.lineSequence().firstOrNull { it.isNotBlank() }}",
            )
        }
        val ids = JackettPublicIndexers.parseIds(result.output)
        if (ids.isEmpty()) throw DockerUnavailableException("no public Jackett indexers found")
        val created = JackettPublicIndexers.seed(indexersDir, ids)
        Files.writeString(marker, ids.size.toString())
        if (created > 0) {
            // A running container read indexers on start; drop it so the next step recreates it.
            val snapshot = docker.inspect(JackettContainers.jackettName(connection.id))
            if (snapshot != null && snapshot.running && JackettContainers.ownsJackett(snapshot, connection.id)) {
                docker.remove(JackettContainers.jackettName(connection.id))
            }
        }
    }

    private fun configDirectory(connection: DockerJackettConnection): String =
        configuration.paths.resolve(connection.resolvedConfigPath)

    private fun serverConfigPath(connection: DockerJackettConnection): Path =
        Path.of(configDirectory(connection), JackettServerConfigFile.SERVER_CONFIG_RELATIVE_PATH)

    private fun flareSolverrUrlFor(connection: DockerJackettConnection, hostNetwork: Boolean): String {
        val fs = connection.flareSolverr
        return if (fs.mode == FlareSolverrMode.DOCKER) {
            if (hostNetwork) {
                "http://127.0.0.1:${fs.port}"
            } else {
                "http://${JackettContainers.flareSolverrName(connection.id)}:${FlareSolverrConfig.CONTAINER_PORT}"
            }
        } else {
            fs.url.trim().trimEnd('/')
        }
    }

    private fun jackettSpec(
        connection: DockerJackettConnection,
        proxy: JackettProxyConfig?,
        hostNetwork: Boolean,
    ): ContainerSpec {
        val network = JackettContainers.networkName(connection.id)
        val extraHosts = if (!hostNetwork && proxy?.host == JackettProxyRules.HOST_GATEWAY) {
            listOf("${JackettProxyRules.HOST_GATEWAY}:host-gateway")
        } else {
            emptyList()
        }
        val environment = buildMap {
            put("PUID", connection.puid.toString())
            put("PGID", connection.pgid.toString())
            put("TZ", "UTC")
            put("AUTO_UPDATE", "false")
            if (hostNetwork) {
                // Host networking has no port publishing: pass the port and loopback-only bind.
                put("RUN_OPTS", "-p ${connection.port} -z")
            }
        }
        return ContainerSpec(
            name = JackettContainers.jackettName(connection.id),
            image = connection.image,
            labels = mapOf(
                JackettContainers.MANAGED_LABEL to JackettContainers.JACKETT_LABEL_VALUE,
                JackettContainers.CONNECTION_LABEL to connection.id,
                JackettContainers.HOST_NETWORK_LABEL to hostNetwork.toString(),
            ),
            environment = environment,
            ports = if (hostNetwork) {
                emptyList()
            } else {
                listOf(
                    PortBinding(
                        hostIp = "127.0.0.1",
                        hostPort = connection.port,
                        containerPort = DockerJackettConnection.DEFAULT_CONTAINER_PORT,
                    ),
                )
            },
            mounts = listOf(
                MountPoint(configDirectory(connection), DockerJackettConnection.CONFIG_IN_CONTAINER),
            ),
            restartPolicy = "no",
            removeOnExit = true,
            network = if (hostNetwork) "host" else network,
            extraHosts = extraHosts,
        )
    }

    private fun flareSolverrSpec(connection: DockerJackettConnection, hostNetwork: Boolean): ContainerSpec {
        val fs = connection.flareSolverr
        val network = JackettContainers.networkName(connection.id)
        val tmpfsMb = fs.tmpfsMb.coerceAtLeast(16)
        val environment = buildMap {
            put("LOG_LEVEL", "info")
            put("PORT", if (hostNetwork) fs.port.toString() else FlareSolverrConfig.CONTAINER_PORT.toString())
            if (hostNetwork) {
                // Keep the host-network FlareSolverr bound to loopback, not exposed on LAN.
                put("HOST", "127.0.0.1")
            }
        }
        return ContainerSpec(
            name = JackettContainers.flareSolverrName(connection.id),
            image = fs.image,
            labels = mapOf(
                JackettContainers.MANAGED_LABEL to JackettContainers.FLARESOLVERR_LABEL_VALUE,
                JackettContainers.CONNECTION_LABEL to connection.id,
                JackettContainers.TMPFS_MB_LABEL to tmpfsMb.toString(),
                JackettContainers.HOST_NETWORK_LABEL to hostNetwork.toString(),
            ),
            environment = environment,
            ports = if (hostNetwork) {
                emptyList()
            } else {
                listOf(
                    PortBinding(
                        hostIp = "127.0.0.1",
                        hostPort = fs.port,
                        containerPort = FlareSolverrConfig.CONTAINER_PORT,
                    ),
                )
            },
            restartPolicy = "no",
            removeOnExit = true,
            tmpfs = listOf("/tmp:size=${tmpfsMb}M,mode=1777"),
            network = if (hostNetwork) "host" else network,
        )
    }

    private fun jackettDrifted(
        snapshot: ContainerSnapshot,
        connection: DockerJackettConnection,
        hostNetwork: Boolean,
    ): Boolean {
        val mount = MountPoint(configDirectory(connection), DockerJackettConnection.CONFIG_IN_CONTAINER)
        val expectedHostNetwork = hostNetwork.toString()
        if (snapshot.labels[JackettContainers.HOST_NETWORK_LABEL] != expectedHostNetwork) return true
        val networkDrifted = if (hostNetwork) {
            false
        } else {
            val port = PortBinding(
                hostIp = "127.0.0.1",
                hostPort = connection.port,
                containerPort = DockerJackettConnection.DEFAULT_CONTAINER_PORT,
            )
            val network = JackettContainers.networkName(connection.id)
            !snapshot.portBindings.contains(port) || (snapshot.networks.isNotEmpty() && network !in snapshot.networks)
        }
        val expectedRunOpts = if (hostNetwork) "-p ${connection.port} -z" else null
        val runOptsChanged = snapshot.environment.isNotEmpty() && snapshot.environment["RUN_OPTS"] != expectedRunOpts
        return snapshot.image != connection.image ||
            !snapshot.mountPoints.contains(mount) ||
            networkDrifted ||
            runOptsChanged ||
            (
                snapshot.environment.isNotEmpty() &&
                    (
                        snapshot.environment["PUID"] != connection.puid.toString() ||
                            snapshot.environment["PGID"] != connection.pgid.toString()
                        )
                )
    }

    private fun flareSolverrDrifted(
        snapshot: ContainerSnapshot,
        connection: DockerJackettConnection,
        hostNetwork: Boolean,
    ): Boolean {
        val fs = connection.flareSolverr
        val network = JackettContainers.networkName(connection.id)
        val port = PortBinding(
            hostIp = "127.0.0.1",
            hostPort = fs.port,
            containerPort = FlareSolverrConfig.CONTAINER_PORT,
        )
        val tmpfsMb = fs.tmpfsMb.coerceAtLeast(16)
        // Docker's inspect representation of --tmpfs differs across versions, so the
        // desired size travels as our own label instead of being parsed back from it.
        val tmpfsChanged = snapshot.labels[JackettContainers.TMPFS_MB_LABEL]?.toIntOrNull() != tmpfsMb
        val expectedPort = if (hostNetwork) fs.port.toString() else FlareSolverrConfig.CONTAINER_PORT.toString()
        val portChanged = snapshot.environment.isNotEmpty() && snapshot.environment["PORT"] != expectedPort
        val networkChanged = if (hostNetwork) {
            snapshot.labels[JackettContainers.HOST_NETWORK_LABEL] != "true"
        } else {
            snapshot.labels[JackettContainers.HOST_NETWORK_LABEL] == "true" ||
                !snapshot.portBindings.contains(port) ||
                (snapshot.networks.isNotEmpty() && network !in snapshot.networks)
        }
        return snapshot.image != fs.image ||
            networkChanged ||
            tmpfsChanged ||
            portChanged
    }

    private fun publish(connectionId: String, state: JackettConnectionState) {
        _states.update { it + (connectionId to state) }
    }

    companion object {
        const val RESTART_DELAY_MILLIS = 2_000L
    }
}
