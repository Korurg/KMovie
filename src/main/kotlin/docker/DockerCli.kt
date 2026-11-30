package com.github.korurg.docker

import com.github.korurg.docker.domain.ContainerSnapshot
import com.github.korurg.docker.domain.ContainerSpec
import com.github.korurg.docker.domain.DockerProblem
import com.github.korurg.docker.domain.MountPoint
import com.github.korurg.docker.domain.TorrServerContainer
import com.github.korurg.docker.exception.DockerCommandException
import com.github.korurg.docker.exception.DockerUnavailableException
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.concurrent.TimeUnit

private val logger = KotlinLogging.logger {}

/**
 * Wrapper over the `docker` CLI. Arguments are passed as a list, never through a
 * shell: cache and config paths come from settings and may contain spaces.
 *
 * The package knows nothing about TorrServer: a container is described by
 * [ContainerSpec], and anything kmovie creates carries the `kmovie.managed` label
 * plus the `[TorrServerContainer]` name, so a foreign container with the same name is
 * never touched.
 */
class DockerCli(
    private val json: Json,
    private val dockerBinary: String = "docker",
) {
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
                    val hostPort = binding["HostPort"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val hostIp = binding["HostIp"]?.jsonPrimitive?.content.orEmpty()
                    "$hostIp:$hostPort:${containerPort.substringBefore('/')}"
                }
                .orEmpty(),
            managedByKm = labels[TorrServerContainer.MANAGED_LABEL] == TorrServerContainer.MANAGED_LABEL_VALUE,
        )
    }

    suspend fun run(spec: ContainerSpec) {
        val args = buildList {
            add(dockerBinary); add("run"); add("-d")
            add("--name"); add(spec.name)
            add("--label"); add("${TorrServerContainer.MANAGED_LABEL}=${TorrServerContainer.MANAGED_LABEL_VALUE}")
            // Otherwise the daemon restarts TorrServer after kmovie has exited.
            add("--restart"); add("no")
            add("-p"); add("127.0.0.1:${spec.port}:${spec.port}")
            add("-e"); add("TS_PORT=${spec.port}")
            add("-e"); add("TS_CONF_PATH=${spec.configPathInContainer}")
            add("-e"); add("TS_TORR_DIR=${spec.cachePathInContainer}")
            add("-v"); add("${spec.configPathOnHost}:${spec.configPathInContainer}")
            add("-v"); add("${spec.cachePathOnHost}:${spec.cachePathInContainer}")
            add("--rm")
            add(spec.image)
        }
        val result = exec(args, timeoutSeconds = 180)
        if (result.exitCode != 0) throw DockerCommandException(args, result.exitCode, result.output)
    }

    suspend fun start(name: String) {
        val args = listOf(dockerBinary, "start", name)
        val result = exec(args, timeoutSeconds = 60)
        if (result.exitCode != 0) throw DockerCommandException(args, result.exitCode, result.output)
    }

    suspend fun stop(name: String) {
        // No TS_DONTKILL on the container side, so SIGTERM shuts TorrServer down cleanly.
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

    private data class ExecResult(val exitCode: Int, val output: String)

    private suspend fun exec(command: List<String>, timeoutSeconds: Long = 60): ExecResult =
        withContext(Dispatchers.IO) {
            logger.debug { "docker: ${command.joinToString(" ")}" }
            val process = try {
                ProcessBuilder(command).redirectErrorStream(true).start()
            } catch (e: Exception) {
                throw DockerUnavailableException("cannot run ${command.firstOrNull() ?: "docker"}", e)
            }
            val output = withTimeoutOrNull(timeoutSeconds * 1000) {
                process.inputStream.bufferedReader().use { it.readText() }
            } ?: run {
                process.destroyForcibly()
                throw DockerUnavailableException("docker command timed out after ${timeoutSeconds}s")
            }
            if (!process.waitFor(5, TimeUnit.SECONDS)) process.destroyForcibly()
            ExecResult(process.exitValue(), output)
        }
}
