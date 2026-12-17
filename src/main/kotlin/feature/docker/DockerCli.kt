package com.github.korurg.feature.docker

import com.github.korurg.feature.docker.domain.ContainerSnapshot
import com.github.korurg.feature.docker.domain.ContainerSpec
import com.github.korurg.feature.docker.domain.DockerProblem
import com.github.korurg.feature.docker.domain.ExecResult
import com.github.korurg.feature.docker.domain.MountPoint
import com.github.korurg.feature.docker.domain.PortBinding
import com.github.korurg.feature.docker.exception.DockerCommandException
import com.github.korurg.feature.docker.exception.DockerUnavailableException
import io.github.oshai.kotlinlogging.KotlinLogging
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
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

private val logger = KotlinLogging.logger {}

/**
 * Wrapper over the `docker` CLI. Arguments are passed as a list, never through a
 * shell: cache and config paths come from settings and may contain spaces.
 *
 * The CLI knows no product: a container is described by [ContainerSpec], and the
 * labels that mark a container as ours are supplied by the caller, never here.
 */
class DockerCli(private val json: Json, private val dockerBinary: String = "docker") {
    /** Checks that the CLI exists and the daemon answers. */
    suspend fun available(): Boolean = runCatching {
        exec(listOf(dockerBinary, "version", "--format", "{{.Server.Version}}")).exitCode == 0
    }.getOrDefault(false)

    /** Why Docker is unusable, or `null` when it is fine. */
    suspend fun unavailableReason(): DockerProblem? = runCatching {
        val result = exec(listOf(dockerBinary, "version", "--format", "{{.Server.Version}}"))
        when {
            result.exitCode == 0 -> null

            result.output.contains("permission denied", true) ->
                DockerProblem("dockerSocketPermissionDenied", null)

            else -> DockerProblem(
                "dockerUnavailable",
                result.output.lineSequence().firstOrNull { it.isNotBlank() },
            )
        }
    }.getOrElse { DockerProblem("dockerCliMissing", it.message) }

    suspend fun imagePresent(image: String): Boolean =
        exec(listOf(dockerBinary, "image", "inspect", image)).exitCode == 0

    /** Creates a user-defined network when it does not exist yet. */
    suspend fun ensureNetwork(name: String) {
        val inspect = exec(listOf(dockerBinary, "network", "inspect", name))
        if (inspect.exitCode == 0) return
        val args = listOf(dockerBinary, "network", "create", name)
        val result = exec(args)
        if (result.exitCode != 0) throw DockerCommandException(args, result.exitCode, result.output)
    }

    suspend fun removeNetwork(name: String) {
        val args = listOf(dockerBinary, "network", "rm", name)
        val result = exec(args)
        if (result.exitCode != 0 && !result.output.contains("No such network", true)) {
            throw DockerCommandException(args, result.exitCode, result.output)
        }
    }

    /** Runs a one-off container from [image] with [entrypoint] and captures its output. */
    suspend fun runOnce(image: String, entrypoint: List<String>, timeoutSeconds: Long = 60): ExecResult {
        require(entrypoint.isNotEmpty()) { "entrypoint is required" }
        val args =
            listOf(dockerBinary, "run", "--rm", "--network", "none", "--entrypoint", entrypoint.first(), image) +
                entrypoint.drop(1)
        return exec(args, timeoutSeconds)
    }

    /** `docker pull` with line-by-line progress. */
    fun pull(image: String): Flow<String> = callbackFlow {
        val process = ProcessBuilder(dockerBinary, "pull", image)
            .redirectErrorStream(true)
            .start()
        try {
            process.inputStream.bufferedReader().forEachLine { line ->
                if (line.isNotBlank()) trySend(line)
            }
            val exit = process.waitFor()
            if (exit != 0) trySend("docker pull exited with code $exit")
        } finally {
            process.destroy()
            close()
        }
        awaitClose { process.destroy() }
    }.flowOn(Dispatchers.IO)

    suspend fun inspect(name: String): ContainerSnapshot? {
        val result = exec(listOf(dockerBinary, "inspect", name))
        if (result.exitCode != 0) return null
        val root = runCatching {
            (json.parseToJsonElement(result.output) as? JsonArray)?.firstOrNull()?.jsonObject
        }.getOrNull() ?: return null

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

    suspend fun run(spec: ContainerSpec) {
        val args = runArguments(dockerBinary, spec)
        val result = exec(args, timeoutSeconds = 180)
        if (result.exitCode != 0) throw DockerCommandException(args, result.exitCode, result.output)
    }

    suspend fun start(name: String) {
        val args = listOf(dockerBinary, "start", name)
        val result = exec(args, timeoutSeconds = 60)
        if (result.exitCode != 0) throw DockerCommandException(args, result.exitCode, result.output)
    }

    /** `docker stop`: SIGTERM first, then SIGKILL after the grace period. */
    suspend fun stop(name: String) {
        val args = listOf(dockerBinary, "stop", "-t", "15", name)
        val result = exec(args, timeoutSeconds = 40)
        if (result.exitCode != 0 && !result.output.contains("No such container", true)) {
            throw DockerCommandException(args, result.exitCode, result.output)
        }
    }

    suspend fun remove(name: String) {
        val args = listOf(dockerBinary, "rm", "-f", name)
        val result = exec(args, timeoutSeconds = 60)
        if (result.exitCode != 0 && !result.output.contains("No such container", true)) {
            throw DockerCommandException(args, result.exitCode, result.output)
        }
    }

    /** Container log tail, for diagnosing startup failures. */
    suspend fun logs(name: String, tail: Int = 60): String =
        exec(listOf(dockerBinary, "logs", "--tail", tail.toString(), name)).output

    private suspend fun exec(command: List<String>, timeoutSeconds: Long = 60): ExecResult =
        withContext(Dispatchers.IO) {
            logger.debug { "docker: ${command.joinToString(" ")}" }
            val process = try {
                ProcessBuilder(command).redirectErrorStream(true).start()
            } catch (e: Exception) {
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
                    process.destroyForcibly()
                    throw DockerUnavailableException("docker command timed out after ${timeoutSeconds}s")
                } catch (e: ExecutionException) {
                    throw DockerUnavailableException("cannot read ${command.firstOrNull() ?: "docker"} output", e.cause)
                }
                if (!process.waitFor(5, TimeUnit.SECONDS)) process.destroyForcibly()
                ExecResult(process.exitValue(), text)
            } finally {
                reader.shutdownNow()
                if (process.isAlive) process.destroyForcibly()
            }
        }
}
