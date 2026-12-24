package com.github.korurg.feature.torrents

import com.github.korurg.feature.torrents.domain.TorrentAddOutcome
import com.github.korurg.feature.torrents.domain.TorrentItem
import com.github.korurg.feature.torrents.domain.TorrentLinkData
import com.github.korurg.feature.torrents.domain.TorrentStorage
import com.github.korurg.feature.torrents.domain.TorrentsError
import com.github.korurg.feature.torrents.domain.TorrentsLoadingState
import com.github.korurg.feature.torrents.domain.TorrentsServerState
import com.github.korurg.feature.torrents.mapper.toLinkData
import com.github.korurg.feature.torrents.mapper.toTorrentAddOutcome
import com.github.korurg.feature.torrents.mapper.toTorrentItem
import com.github.korurg.feature.torrents.mapper.toTorrentStorage
import com.github.korurg.feature.torrents.mapper.toTorrentsServerState
import com.github.korurg.feature.torrents.mapper.torrentPlaybackRequest
import com.github.korurg.feature.torrserver.domain.TorrentSnapshot
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.episode.pickStart
import com.github.korurg.shared.error.TorrServerRequestException
import com.github.korurg.shared.error.TorrServerUnavailableException
import com.github.korurg.shared.error.findCause
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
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

/** Live torrent list for the torrents screen: polls TorrServer and joins release data. */
class TorrentsService(
    dependencies: TorrentsDependenciesService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val torrServer = dependencies.torrServer
    private val releases = dependencies.releases
    private val progress = dependencies.progress
    private val libraryAdd = dependencies.libraryAdd
    private val playback = dependencies.playback
    private val scope = dependencies.scope
    private val _torrents = MutableStateFlow<List<TorrentItem>>(emptyList())

    /** Current torrents. */
    val torrents: StateFlow<List<TorrentItem>> = _torrents.asStateFlow()

    private val _linked = MutableStateFlow<Map<String, TorrentLinkData>>(emptyMap())

    /** Release data joined by infohash: tracker and quality, which TorrServer lacks. */
    val linked: StateFlow<Map<String, TorrentLinkData>> = _linked.asStateFlow()

    private val _storage = MutableStateFlow(TorrentStorage())

    /** Current storage. */
    val storage: StateFlow<TorrentStorage> = _storage.asStateFlow()

    private val _error = MutableStateFlow<TorrentsError?>(null)

    /** Current list error. */
    val error: StateFlow<TorrentsError?> = _error.asStateFlow()

    private val _serverState = MutableStateFlow<TorrentsServerState>(TorrentsServerState.Idle)

    /** Current TorrServer lifecycle. */
    val serverState: StateFlow<TorrentsServerState> = _serverState.asStateFlow()

    private val _loading = MutableStateFlow(true)

    /** Whether the first list is still pending or TorrServer is preparing. */
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    /** Cache limit per torrent from the current configuration. */
    val cacheLimitBytes: Long get() = torrServer.config.cachePerTorrentBytes

    private var snapshots: List<TorrentSnapshot> = emptyList()
    private var polling: Job? = null
    private val loadingState = TorrentsLoadingState()

    /** `null` after a success, otherwise whether the last poll failed with unavailability. */
    private var lastUnavailable: Boolean? = null

    init {
        scope.launch {
            torrServer.state.collect { state ->
                _serverState.value = state.toTorrentsServerState()
                _loading.value = loadingState.isLoading(_serverState.value)
            }
        }
    }

    /** Starts polling; calling it twice is harmless. */
    fun start() {
        if (polling?.isActive == true) return
        lastUnavailable = null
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

    /** Stops polling. */
    fun stop() {
        polling?.cancel()
        polling = null
    }

    /** Refreshes the torrent list and its linked release rows. */
    suspend fun refresh() {
        runCatchingCancellable { torrServer.list() }
            .onSuccess { list ->
                if (lastUnavailable != null) logger.info { "torrserver: torrent list restored" }
                lastUnavailable = null
                snapshots = list
                _torrents.value = list.map { it.toTorrentItem() }
                _error.value = null
                refreshLinked(list)
            }
            .onFailure { error ->
                val unavailable = error.findCause<TorrServerUnavailableException>() != null
                val repeated = lastUnavailable == unavailable
                when {
                    repeated -> logger.debug(error) { "torrserver: torrent list is still failing" }

                    unavailable -> logger.warn(error) { "torrserver: unavailable while listing torrents" }

                    error.findCause<TorrServerRequestException>() != null ->
                        logger.warn(error) { "torrserver: list request was rejected" }

                    else -> logger.error(error) { "torrserver: list failed" }
                }
                lastUnavailable = unavailable
                _error.value = if (unavailable) TorrentsError.UNAVAILABLE else TorrentsError.LIST_FAILED
            }
        loadingState.onInitialListFinished()
        _loading.value = loadingState.isLoading(_serverState.value)
    }

    /** Release rows for the current torrents; a failure here must not break the list. */
    private suspend fun refreshLinked(torrents: List<TorrentSnapshot>) {
        val hashes = torrents.map { it.hash }.filter { it.isNotBlank() }
        _linked.value = withContext(ioDispatcher) {
            runCatchingCancellable { releases.linkedByHashes(hashes) }
                .onFailure { logger.error(it) { "database: cannot read linked releases" } }
                .getOrDefault(emptyMap())
                .mapValues { (_, linked) -> linked.toLinkData() }
        }
    }

    /** Refreshes disk usage from the last polled torrents. */
    suspend fun updateStorage() {
        _storage.value = torrServer.storageInfo(snapshots).toTorrentStorage()
    }

    /** Forced removal: `rem` wipes both the library entry and the disk cache. */
    suspend fun remove(hash: String): Result<Unit> = runCatchingCancellable {
        torrServer.remove(hash)
        refresh()
        updateStorage()
    }.onFailure { error -> logActionFailure(error, "torrserver: cannot remove $hash") }

    /** Unloads from memory, keeping the torrent in the library. */
    suspend fun drop(hash: String): Result<Unit> = runCatchingCancellable {
        torrServer.drop(hash)
        refresh()
    }.onFailure { error -> logActionFailure(error, "torrserver: cannot drop $hash") }

    /** Adds a magnet or URL and starts playback when a video file is found. */
    suspend fun addMagnet(link: String, title: String?): TorrentAddOutcome {
        val outcome = libraryAdd
            .addManual(link = link, title = title, pick = { _, files -> files.pickStart() })
            .toTorrentAddOutcome()
        if (outcome is TorrentAddOutcome.Ready) {
            playback.play(torrentPlaybackRequest(outcome.torrentHash, outcome.file))
        }
        refresh()
        updateStorage()
        return outcome
    }

    /** Starts playback of [file] from [item]. */
    fun playFile(item: TorrentItem, file: TorrentFile) {
        playback.play(torrentPlaybackRequest(item.hash, file))
    }

    /** Stored resume positions keyed by hash and then by file path. */
    suspend fun loadResumePoints(hashes: Collection<String>): Map<String, Map<String, Int>> =
        withContext(ioDispatcher) {
            runCatchingCancellable {
                progress.byHashes(hashes).mapValues { (_, rows) ->
                    rows.associate { it.filePath to it.positionSeconds }
                }
            }.onFailure { logger.error(it) { "database: cannot read resume points" } }
                .getOrDefault(emptyMap())
        }

    private fun logActionFailure(error: Throwable, message: String) {
        if (error.findCause<TorrServerUnavailableException>() != null ||
            error.findCause<TorrServerRequestException>() != null
        ) {
            logger.warn(error) { message }
        } else {
            logger.error(error) { message }
        }
    }
}
