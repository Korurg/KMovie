package com.github.korurg.feature.docker.client

import com.github.korurg.feature.docker.domain.ContainerSnapshot
import com.github.korurg.feature.docker.domain.ContainerSpec
import com.github.korurg.feature.docker.domain.DockerNetworkPort
import com.github.korurg.feature.docker.domain.DockerProblem
import com.github.korurg.feature.docker.domain.ExecResult
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.error.DockerCommandException
import com.github.korurg.shared.error.DockerUnavailableException
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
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
    json: Json,
    internal val dockerBinary: String = "docker",
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : DockerNetworkPort {
    private val inspectParser = DockerInspectParser(json)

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

    override suspend fun runOnce(image: String, entrypoint: List<String>, timeoutSeconds: Long): ExecResult {
        require(entrypoint.isNotEmpty()) { "entrypoint is required" }
        val args =
            listOf(dockerBinary, "run", "--rm", "--network", "none", "--entrypoint", entrypoint.first(), image) +
                entrypoint.drop(1)
        return exec(args, timeoutSeconds)
    }

    override suspend fun ensureNetwork(name: String) {
        val inspect = exec(listOf(dockerBinary, "network", "inspect", name))
        if (inspect.exitCode == 0) return
        val args = listOf(dockerBinary, "network", "create", name)
        val result = exec(args)
        if (result.exitCode != 0) throw DockerCommandException(args, result.exitCode, result.output)
    }

    override suspend fun removeNetwork(name: String) {
        val args = listOf(dockerBinary, "network", "rm", name)
        val result = exec(args)
        if (result.exitCode != 0 && !result.output.contains("No such network", true)) {
            throw DockerCommandException(args, result.exitCode, result.output)
        }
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
        return inspectParser.parse(result.output, name)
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
