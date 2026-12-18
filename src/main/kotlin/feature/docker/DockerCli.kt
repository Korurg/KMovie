package com.github.korurg.feature.docker

import com.github.korurg.feature.docker.domain.ContainerSnapshot
import com.github.korurg.feature.docker.domain.ContainerSpec
import com.github.korurg.feature.docker.domain.DockerProblem
import com.github.korurg.feature.docker.domain.ExecResult
import com.github.korurg.feature.docker.domain.MountPoint
import com.github.korurg.feature.docker.domain.PortBinding
import com.github.korurg.feature.docker.exception.DockerUnavailableException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

private val logger = KotlinLogging.logger {}

/** Seconds a finished docker command is given to exit after its output was read. */
internal const val PROCESS_EXIT_TIMEOUT_SECONDS = 5L

/**
 * Wrapper over the `docker` CLI. Arguments are passed as a list, never through a
 * shell: cache and config paths come from settings and may contain spaces.
 *
 * The CLI knows no product: a container is described by [ContainerSpec], and the
 * labels that mark a container as ours are supplied by the caller, never here.
 */
class DockerCli(
    private val json: Json,
    internal val dockerBinary: String = "docker",
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Checks that the CLI exists and the daemon answers. */
    suspend fun available(): Boolean = runCatchingCancellable {
        exec(listOf(dockerBinary, "version", "--format", "{{.Server.Version}}")).exitCode == 0
    }.onFailure { logger.debug(it) { "docker: availability check failed" } }
        .getOrDefault(false)

    /** Why Docker is unusable, or `null` when it is fine. */
    suspend fun unavailableReason(): DockerProblem? = runCatchingCancellable {
        val result = exec(listOf(dockerBinary, "version", "--format", "{{.Server.Version}}"))
        when {
            result.exitCode == 0 -> null

            result.output.contains("permission denied", true) ->
                DockerProblem("dockerSocketPermissionDenied", null).also {
                    logger.warn { "docker: socket permission denied" }
                }

            else -> DockerProblem(
                "dockerUnavailable",
                result.output.lineSequence().firstOrNull { it.isNotBlank() },
            ).also { problem ->
                logger.warn { "docker: unavailable: ${problem.detail.orEmpty()}" }
            }
        }
    }.getOrElse { error ->
        logger.warn(error) { "docker: CLI is missing or cannot run" }
        DockerProblem("dockerCliMissing", error.message)
    }

    suspend fun imagePresent(image: String): Boolean =
        exec(listOf(dockerBinary, "image", "inspect", image)).exitCode == 0

    /** Creates a user-defined network when it does not exist yet. */
    suspend fun runOnce(image: String, entrypoint: List<String>, timeoutSeconds: Long = 60): ExecResult {
        require(entrypoint.isNotEmpty()) { "entrypoint is required" }
        val args =
            listOf(dockerBinary, "run", "--rm", "--network", "none", "--entrypoint", entrypoint.first(), image) +
                entrypoint.drop(1)
        return exec(args, timeoutSeconds)
    }

    /** `docker pull` with line-by-line progress. */
    fun pull(image: String): Flow<String> = callbackFlow {
        val process = try {
            ProcessBuilder(dockerBinary, "pull", image)
                .redirectErrorStream(true)
                .start()
        } catch (e: IOException) {
            logger.warn(e) { "docker: cannot run pull for $image" }
            throw e
        }
        try {
            process.inputStream.bufferedReader().forEachLine { line ->
                if (line.isNotBlank()) trySend(line)
            }
            val exit = process.waitFor()
            if (exit != 0) {
                logger.warn { "docker: pull $image exited with code $exit" }
                trySend("docker pull exited with code $exit")
            }
        } finally {
            process.destroy()
            close()
        }
        awaitClose { process.destroy() }
    }.flowOn(ioDispatcher)

    suspend fun inspect(name: String): ContainerSnapshot? {
        val result = exec(listOf(dockerBinary, "inspect", name))
        if (result.exitCode != 0) {
            logger.debug { "docker: inspect $name exited with code ${result.exitCode}" }
            return null
        }
        val parsed = runCatching {
            (json.parseToJsonElement(result.output) as? JsonArray)?.firstOrNull()?.jsonObject
        }.onFailure { logger.error(it) { "docker: cannot parse inspect output for $name" } }
        val root = parsed.getOrNull() ?: run {
            if (parsed.isSuccess) logger.error { "docker: unexpected inspect output for $name" }
            return null
        }

        val config = root["Config"] as? JsonObject
        val state = root["State"] as? JsonObject
        val hostConfig = root["HostConfig"] as? JsonObject
        val labels = (config?.get("Labels") as? JsonObject)
            ?.mapValues { it.value.jsonPrimitive.content }
            .orEmpty()
        return ContainerSnapshot(
            id = root["Id"]?.jsonPrimitive?.content.orEmpty(),
            image = config?.get("Image")?.jsonPrimitive?.content.orEmpty(),
            running = (state?.get("Running")?.jsonPrimitive?.booleanOrNull) == true,
            status = state?.get("Status")?.jsonPrimitive?.content.orEmpty(),
            mountPoints = (root["Mounts"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
                .mapNotNull { mount ->
                    val source = mount["Source"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val destination = mount["Destination"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    MountPoint(source, destination)
                },
            portBindings = (hostConfig?.get("PortBindings") as? JsonObject)
                ?.mapNotNull { (containerPort, value) ->
                    val binding = (value as? JsonArray)?.firstOrNull()?.jsonObject ?: return@mapNotNull null
                    val hostPort = binding["HostPort"]?.jsonPrimitive?.content?.toIntOrNull() ?: return@mapNotNull null
                    val port = containerPort.substringBefore('/').toIntOrNull() ?: return@mapNotNull null
                    PortBinding(
                        hostPort = hostPort,
                        containerPort = port,
                        hostIp = binding["HostIp"]?.jsonPrimitive?.content.orEmpty(),
                    )
                }
                .orEmpty(),
            labels = labels,
            networks = ((root["NetworkSettings"] as? JsonObject)?.get("Networks") as? JsonObject)
                ?.keys?.toList().orEmpty(),
            environment = (config?.get("Env") as? JsonArray)
                ?.mapNotNull { it.jsonPrimitive.content }
                ?.mapNotNull { entry ->
                    val separator = entry.indexOf('=')
                    if (separator <= 0) null else entry.substring(0, separator) to entry.substring(separator + 1)
                }
                ?.toMap()
                .orEmpty(),
        )
    }

    internal suspend fun exec(command: List<String>, timeoutSeconds: Long = 60): ExecResult =
        withContext(ioDispatcher) {
            logger.debug { "docker: ${command.joinToString(" ")}" }
            val process = try {
                ProcessBuilder(command).redirectErrorStream(true).start()
            } catch (e: IOException) {
                logger.warn(e) { "docker: cannot run ${command.firstOrNull() ?: "docker"}" }
                throw DockerUnavailableException("cannot run ${command.firstOrNull() ?: "docker"}", e)
            }
            // The read happens on a worker of its own: `withTimeoutOrNull` around a
            // blocking `readText()` cannot interrupt it, so a process that never writes
            // would hold the caller forever. The future bounds the wait, and the process
            // is killed when the deadline passes.
            val reader = Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "kmovie-docker-read").apply { isDaemon = true }
            }
            try {
                val output = reader.submit(Callable { process.inputStream.bufferedReader().use { it.readText() } })
                val text = try {
                    output.get(timeoutSeconds, TimeUnit.SECONDS)
                } catch (e: TimeoutException) {
                    logger.warn(e) { "docker: command timed out after ${timeoutSeconds}s" }
                    process.destroyForcibly()
                    throw DockerUnavailableException("docker command timed out after ${timeoutSeconds}s", e)
                } catch (e: ExecutionException) {
                    logger.error(e) { "docker: cannot read ${command.firstOrNull() ?: "docker"} output" }
                    throw DockerUnavailableException("cannot read ${command.firstOrNull() ?: "docker"} output", e)
                }
                if (!process.waitFor(PROCESS_EXIT_TIMEOUT_SECONDS, TimeUnit.SECONDS)) process.destroyForcibly()
                ExecResult(process.exitValue(), text)
            } finally {
                reader.shutdownNow()
                if (process.isAlive) process.destroyForcibly()
            }
        }
}
