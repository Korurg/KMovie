package com.github.korurg.feature.torrserver.client

import com.github.korurg.feature.torrserver.api.request.SettingsRequest
import com.github.korurg.feature.torrserver.api.request.TorrentsRequest
import com.github.korurg.feature.torrserver.api.response.TorrServerSettings
import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.feature.torrserver.domain.TorrentState
import com.github.korurg.feature.torrserver.exception.TorrServerRequestException
import com.github.korurg.feature.torrserver.exception.TorrServerUnavailableException
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

private val logger = KotlinLogging.logger {}

/**
 * Minimal TorrServer REST client.
 *
 * `POST /settings` replaces the whole settings object instead of merging, so
 * settings are applied as read-modify-write (раздел «`POST /settings` — это полная замена, не merge» в docs/torrserver.md).
 */
class TorrServerClient(
    private val client: HttpClient,
    private val json: Json,
    private val baseUrlProvider: () -> String,
) {
    private val baseUrl: String get() = baseUrlProvider().trimEnd('/')

    suspend fun version(): String = call { client.get("$baseUrl/echo").bodyAsText().trim() }

    suspend fun isAvailable(): Boolean = try {
        version().isNotEmpty()
    } catch (e: TorrServerUnavailableException) {
        false
    }

    suspend fun list(): List<TorrentStatus> = call {
        json.decodeFromString(postTorrents(TorrentsRequest(action = "list")))
    }

    suspend fun status(hash: String): TorrentStatus? = try {
        call {
            json.decodeFromString<TorrentStatus>(postTorrents(TorrentsRequest(action = "get", hash = hash)))
        }
    } catch (_: NotFound) {
        null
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
    suspend fun awaitFiles(
        hash: String,
        attempts: Int = 15,
        delayMillis: Long = 1_000,
    ): List<TorrentFile>? {
        repeat(attempts) { attempt ->
            val current = try {
                status(hash)
            } catch (_: NotFound) {
                null
            }
            current?.files?.takeIf { it.isNotEmpty() }?.let { return it }
            if (current?.state == TorrentState.CLOSED) return null
            if (attempt < attempts - 1) delay(delayMillis)
        }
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

    private suspend fun mutate(action: String, hash: String) = call {
        postTorrents(TorrentsRequest(action = action, hash = hash))
        Unit
    }

    private suspend fun postTorrents(request: TorrentsRequest): String = client.post("$baseUrl/torrents") {
        contentType(ContentType.Application.Json)
        setBody(json.encodeToString(request))
    }.bodyAsText()

    private suspend fun postSettings(request: SettingsRequest): String = client.post("$baseUrl/settings") {
        contentType(ContentType.Application.Json)
        setBody(json.encodeToString(request))
    }.bodyAsText()

    private suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: ClientRequestException) {
        if (e.response.status == HttpStatusCode.NotFound) {
            logger.debug(e) { "torrserver: object not found" }
            throw NotFound()
        }
        throw TorrServerRequestException("torrserver: ${e.response.status} on ${e.response.call.request.url}")
    } catch (e: NotFound) {
        throw e
    } catch (e: TorrServerUnavailableException) {
        throw e
    } catch (e: TorrServerRequestException) {
        throw e
    } catch (e: Exception) {
        throw TorrServerUnavailableException("torrserver is unreachable at $baseUrl", e)
    }
}
