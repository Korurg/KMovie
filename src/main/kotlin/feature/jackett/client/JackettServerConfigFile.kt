package com.github.korurg.feature.jackett.client

import com.github.korurg.feature.jackett.api.serverconfig.JackettServerConfig
import com.github.korurg.feature.jackett.domain.JackettProxyConfig
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

private val logger = KotlinLogging.logger {}

/** Reads the API key from Jackett's `ServerConfig.json` and patches managed fields. */
class JackettServerConfigFile(private val json: Json) {

    fun apiKey(path: Path): String? = readConfig(path)?.apiKey?.takeIf { it.isNotBlank() }

    fun flareSolverrUrl(path: Path): String? = readConfig(path)?.flareSolverrUrl?.takeIf { it.isNotBlank() }

    /**
     * Writes [url] and timeout into the existing config while keeping every other field.
     * The caller stops Jackett first: it reads the file on start and rewrites it itself.
     */
    fun patchFlareSolverr(path: Path, url: String, maxTimeoutMs: Int = DEFAULT_MAX_TIMEOUT_MS) {
        val current = readObject(path) ?: error("jackett: cannot read $path")
        val patched = JsonObject(
            current + buildMap {
                put("FlareSolverrUrl", JsonPrimitive(url))
                // Keep a timeout the user set in Jackett; only fill the default when absent.
                if (url.isNotBlank() && current["FlareSolverrMaxTimeout"] == null) {
                    put("FlareSolverrMaxTimeout", JsonPrimitive(maxTimeoutMs))
                }
            },
        )
        writeAtomically(path, patched)
    }

    fun proxy(path: Path): JackettProxyConfig? {
        val config = readConfig(path) ?: return null
        val type = config.proxyType ?: PROXY_HTTP
        if (type == JackettProxyConfig.TYPE_DISABLED) return null
        val host = config.proxyUrl.trim()
        if (host.isBlank()) return null
        val port = config.proxyPort ?: return null
        return JackettProxyConfig(
            host = host,
            port = port,
            type = type,
            username = config.proxyUsername,
            password = config.proxyPassword,
        )
    }

    /** Writes the proxy block; `null` disables Jackett's own proxy. */
    fun patchProxy(path: Path, proxy: JackettProxyConfig?) {
        val current = readObject(path) ?: error("jackett: cannot read $path")
        val fields = if (proxy == null) {
            mapOf(
                "ProxyType" to JsonPrimitive(JackettProxyConfig.TYPE_DISABLED),
                "ProxyUrl" to JsonPrimitive(""),
                "ProxyPort" to JsonNull,
                "ProxyUsername" to JsonPrimitive(""),
                "ProxyPassword" to JsonPrimitive(""),
                "ProxyIsAnonymous" to JsonPrimitive(true),
            )
        } else {
            mapOf(
                "ProxyType" to JsonPrimitive(proxy.type),
                "ProxyUrl" to JsonPrimitive(proxy.host),
                "ProxyPort" to JsonPrimitive(proxy.port),
                "ProxyUsername" to JsonPrimitive(proxy.username),
                "ProxyPassword" to JsonPrimitive(proxy.password),
                "ProxyIsAnonymous" to JsonPrimitive(proxy.username.isBlank() || proxy.password.isBlank()),
            )
        }
        writeAtomically(path, JsonObject(current + fields))
    }

    private fun readConfig(path: Path): JackettServerConfig? = readText(path)?.let { text ->
        runCatching { json.decodeFromString<JackettServerConfig>(text) }
            .onFailure { logger.warn(it) { "jackett: cannot parse $path" } }
            .getOrNull()
    }

    private fun readObject(path: Path): JsonObject? = readText(path)?.let { text ->
        runCatching { json.parseToJsonElement(text) as? JsonObject }
            .onFailure { logger.warn(it) { "jackett: cannot parse $path" } }
            .getOrNull()
    }

    private fun readText(path: Path): String? {
        if (!Files.exists(path)) return null
        return runCatching { Files.readString(path) }
            .onFailure { logger.warn(it) { "jackett: cannot read $path" } }
            .getOrNull()
    }

    private fun writeAtomically(path: Path, value: JsonObject) {
        val temp = path.resolveSibling("${path.fileName}.kmovie.tmp")
        Files.writeString(temp, json.encodeToString(JsonObject.serializer(), value))
        Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    companion object {
        /** Default max timeout ms. */
        const val DEFAULT_MAX_TIMEOUT_MS = 55_000

        /** Server config relative path. */
        const val SERVER_CONFIG_RELATIVE_PATH = "Jackett/ServerConfig.json"

        /** Proxy HTTP. */
        const val PROXY_HTTP = JackettProxyConfig.TYPE_HTTP
    }
}
