package com.github.korurg.feature.jackett

import com.github.korurg.feature.jackett.domain.JackettProxyConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/** Reads the API key from Jackett's `ServerConfig.json` and patches managed fields. */
class JackettServerConfigFile(private val json: Json) {

    fun apiKey(path: Path): String? =
        readObject(path)?.get("APIKey")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }

    fun flareSolverrUrl(path: Path): String? =
        readObject(path)?.get("FlareSolverrUrl")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }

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
        val current = readObject(path) ?: return null
        val type = current["ProxyType"]?.jsonPrimitive?.content?.toIntOrNull() ?: PROXY_HTTP
        if (type == JackettProxyConfig.TYPE_DISABLED) return null
        val host = current["ProxyUrl"]?.jsonPrimitive?.content?.trim().orEmpty()
        if (host.isBlank()) return null
        val port = current["ProxyPort"]?.jsonPrimitive?.content?.toIntOrNull() ?: return null
        return JackettProxyConfig(
            host = host,
            port = port,
            type = type,
            username = current["ProxyUsername"]?.jsonPrimitive?.content.orEmpty(),
            password = current["ProxyPassword"]?.jsonPrimitive?.content.orEmpty(),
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

    private fun readObject(path: Path): JsonObject? {
        if (!Files.exists(path)) return null
        val text = runCatching { Files.readString(path) }
            .onFailure { logger.warn(it) { "jackett: cannot read $path" } }
            .getOrNull() ?: return null
        return runCatching { json.parseToJsonElement(text) as? JsonObject }
            .onFailure { logger.warn(it) { "jackett: cannot parse $path" } }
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
