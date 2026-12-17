package com.github.korurg.feature.torrserver

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.domain.TorrentWithRelease
import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.feature.torrserver.client.TorrServerClient
import com.github.korurg.feature.torrserver.domain.StorageInfo
import com.github.korurg.feature.torrserver.exception.TorrServerUnavailableException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

private const val POLL_INTERVAL_MS = 1_500L
private const val STORAGE_EVERY_POLLS = 4

/** Live torrent list for the TorrServer screen: polls `/torrents list`. */
class TorrentsController(
    private val client: TorrServerClient,
    private val service: TorrServerService,
    private val repository: ReleaseTorrentRepository,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _torrents = MutableStateFlow<List<TorrentStatus>>(emptyList())

    /** Current torrents. */
    val torrents: StateFlow<List<TorrentStatus>> = _torrents.asStateFlow()

    /** Release data joined by infohash: tracker and quality, which TorrServer lacks. */
    private val _linked = MutableStateFlow<Map<String, TorrentWithRelease>>(emptyMap())

    /** Current linked. */
    val linked: StateFlow<Map<String, TorrentWithRelease>> = _linked.asStateFlow()

    private val _storage = MutableStateFlow(StorageInfo())

    /** Current storage. */
    val storage: StateFlow<StorageInfo> = _storage.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)

    /** Current error. */
    val error: StateFlow<String?> = _error.asStateFlow()

    private var polling: Job? = null

    /** Starts polling; calling it twice is harmless. */
    fun start() {
        if (polling?.isActive == true) return
        polling = scope.launch(ioDispatcher) {
            var tick = 0
            while (isActive) {
                refresh()
                // Disk usage changes slowly and a file-system call is not free,
                // so it is refreshed less often than the list itself.
                if (tick++ % STORAGE_EVERY_POLLS == 0) updateStorage()
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    fun stop() {
        polling?.cancel()
        polling = null
    }

    suspend fun refresh() {
        runCatchingCancellable { client.list() }
            .onSuccess { list ->
                _torrents.value = list
                _error.value = null
                refreshLinked(list)
            }
            .onFailure { error ->
                if (error is TorrServerUnavailableException) {
                    logger.debug(error) { "torrserver: unavailable while listing torrents" }
                    _error.value = "torrServerUnavailable"
                } else {
                    logger.warn(error) { "torrserver: list failed" }
                    _error.value = "torrServerListFailed"
                }
            }
    }

    /** Release rows for the current torrents; a failure here must not break the list. */
    private suspend fun refreshLinked(torrents: List<TorrentStatus>) {
        val hashes = torrents.map { it.hash }.filter { it.isNotBlank() }
        _linked.value = withContext(ioDispatcher) {
            runCatching { repository.linkedByHashes(hashes) }
                .onFailure { logger.warn(it) { "database: cannot read linked releases" } }
                .getOrDefault(emptyMap())
        }
    }

    suspend fun updateStorage() {
        _storage.value = service.storageInfo(_torrents.value)
    }

    /** Forced removal: `rem` wipes both the library entry and the disk cache. */
    suspend fun remove(hash: String): Result<Unit> = runCatchingCancellable {
        client.remove(hash)
        refresh()
        updateStorage()
    }.onFailure { logger.warn(it) { "torrserver: cannot remove $hash" } }

    /** Unloads from memory, keeping the torrent in the library. */
    suspend fun drop(hash: String): Result<Unit> = runCatchingCancellable {
        client.drop(hash)
        refresh()
    }.onFailure { logger.warn(it) { "torrserver: cannot drop $hash" } }
}
