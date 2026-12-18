package com.github.korurg.feature.torrserver.client

import com.github.korurg.feature.torrserver.api.request.SettingsRequest
import com.github.korurg.feature.torrserver.api.request.TorrentsRequest
import com.github.korurg.feature.torrserver.api.response.TorrServerSettings
import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.feature.torrserver.domain.TorrentState
import com.github.korurg.feature.torrserver.exception.TorrServerRequestException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

private val logger = KotlinLogging.logger {}

private const val HASH_PREFIX_LENGTH = 10

/**
 * Minimal TorrServer REST client.
 *
 * `POST /settings` replaces the whole settings object instead of merging, so
 * settings are applied as read-modify-write (раздел «`POST /settings` — это полная
 * замена, не merge» в docs/torrserver.md).
 */
class TorrServerClient(
    internal val client: HttpClient,
    internal val json: Json,
    private val baseUrlProvider: () -> String,
) {
    internal val baseUrl: String get() = baseUrlProvider().trimEnd('/')

    suspend fun version(): String = call { client.get("$baseUrl/echo").bodyAsText().trim() }

    suspend fun isAvailable(): Boolean = runCatchingCancellable { version().isNotEmpty() }.getOrDefault(false)

    suspend fun list(): List<TorrentStatus> = call {
        json.decodeFromString(postTorrents(TorrentsRequest(action = "list")))
    }

    suspend fun status(hash: String): TorrentStatus? = runCatchingCancellable {
        call {
            json.decodeFromString<TorrentStatus>(postTorrents(TorrentsRequest(action = "get", hash = hash)))
        }
    }.getOrElse { error ->
        if (error is NotFound) null else throw error
    }

    /**
     * Adds a torrent and returns its status. `saveToDb = true` puts it into the
     * TorrServer library: it shows up on the torrents screen and keeps its disk
     * cache across restarts.
     */
    suspend fun add(
        link: String,
        title: String? = null,
        category: String? = null,
        saveToDb: Boolean = true,
    ): TorrentStatus = call {
        json.decodeFromString(
            postTorrents(
                TorrentsRequest(
                    action = "add",
                    link = link,
                    title = title?.takeIf { it.isNotBlank() },
                    category = category?.takeIf { it.isNotBlank() },
                    saveToDb = saveToDb,
                ),
            ),
        )
    }

    /** Deletes the torrent from the database and its disk cache (`rem`). */
    suspend fun remove(hash: String) = mutate("rem", hash)

    /** Unloads the torrent from memory, keeping it in the library and on disk (`drop`). */
    suspend fun drop(hash: String) = mutate("drop", hash)

    /**
     * Waits for magnet metadata: `add` answers before the file list exists
     * (раздел «Ожидание метаданных и выбор файла» в docs/torrserver.md). Returns `null` when metadata never arrives.
     */
    suspend fun awaitFiles(hash: String, attempts: Int = 15, delayMillis: Long = 1_000): List<TorrentFile>? {
        repeat(attempts) { attempt ->
            val current = runCatchingCancellable { status(hash) }.getOrElse { error ->
                if (error is NotFound) null else throw error
            }
            current?.files?.takeIf { it.isNotEmpty() }?.let { return it }
            if (current?.state == TorrentState.CLOSED) {
                logger.debug { "torrserver: ${hash.take(HASH_PREFIX_LENGTH)} is closed before files appeared" }
                return null
            }
            if (attempt < attempts - 1) delay(delayMillis)
        }
        logger.debug { "torrserver: metadata did not arrive for ${hash.take(HASH_PREFIX_LENGTH)}" }
        return null
    }

    /** Stable stream URL for a player: `/play/{hash}/{id}`. */
    fun playUrl(hash: String, fileId: Int): String = "$baseUrl/play/$hash/$fileId"

    suspend fun settings(): TorrServerSettings = call {
        json.decodeFromString(postSettings(SettingsRequest(action = "get")))
    }

    /**
     * Applies [desired] over the current server settings: reads the whole object,
     * patches only managed keys and sends it back. Also recreates the BT client,
     * so active streams are interrupted.
     */
    suspend fun applySettings(desired: TorrServerSettings) = call {
        val current = json.parseToJsonElement(postSettings(SettingsRequest(action = "get"))) as? JsonObject
            ?: throw TorrServerRequestException("unexpected /settings response")
        val patched = JsonObject(current + desired.asJsonFields())
        postSettings(SettingsRequest(action = "set", sets = patched))
        Unit
    }
}
