package com.github.korurg.feature.torrents.ui

import com.github.korurg.feature.torrents.TorrentsService
import com.github.korurg.feature.torrents.domain.TorrentFilter
import com.github.korurg.feature.torrents.domain.TorrentsIntent
import com.github.korurg.feature.torrents.domain.isValidTorrentLink
import com.github.korurg.feature.torrents.session.toMessageKey
import com.github.korurg.feature.torrents.session.toNotice
import com.github.korurg.feature.torrents.session.withDerived
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val logger = KotlinLogging.logger {}

/** State and actions of the torrents screen. */
class TorrentsStateHolder(private val service: TorrentsService, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(TorrentsUiState())

    /** Current screen state. */
    val state: StateFlow<TorrentsUiState> = _state.asStateFlow()

    private var entered = false
    private var progressJob: Job? = null

    init {
        scope.launch {
            service.torrents.collect { torrents ->
                val previousHashes = _state.value.torrents.map { it.hash.lowercase() }.toSet()
                updateState { it.copy(torrents = torrents) }
                val hashes = torrents.map { it.hash.lowercase() }.filter { it.isNotBlank() }.distinct()
                if (hashes.toSet() != previousHashes) reloadProgress()
            }
        }
        scope.launch { service.linked.collect { linked -> updateState { it.copy(linked = linked) } } }
        scope.launch { service.storage.collect { storage -> updateState { it.copy(storage = storage) } } }
        scope.launch { service.error.collect { error -> updateState { it.copy(error = error?.toMessageKey()) } } }
        scope.launch {
            service.serverState.collect { serverState -> updateState { it.copy(serverState = serverState) } }
        }
        scope.launch {
            service.loading.collect { loading -> updateState { it.copy(loading = loading) } }
        }
    }

    /** Starts polling when the screen becomes visible. */
    fun onScreenEntered() {
        if (entered) return
        entered = true
        service.start()
        reloadProgress()
    }

    /** Stops polling when the screen leaves. */
    fun onScreenExited() {
        if (!entered) return
        entered = false
        progressJob?.cancel()
        progressJob = null
        service.stop()
    }

    /** Refreshes the list and storage. */
    fun onRefresh() {
        scope.launch {
            service.refresh()
            service.updateStorage()
            reloadProgress()
        }
    }

    /** Updates the query and filter selection. */
    fun onSearchChanged(query: String, filter: TorrentFilter) {
        updateState { it.copy(query = query, filter = filter) }
    }

    /** Handles a torrent card action. */
    fun onTorrentAction(intent: TorrentsIntent) {
        when (intent) {
            is TorrentsIntent.ToggleExpanded -> updateState { current ->
                val expanded = if (intent.hash in current.expanded) {
                    current.expanded - intent.hash
                } else {
                    current.expanded + intent.hash
                }
                current.copy(expanded = expanded)
            }

            is TorrentsIntent.RemoveRequested -> updateState { it.copy(pendingRemoval = intent.torrent) }

            TorrentsIntent.RemoveDismissed -> updateState { it.copy(pendingRemoval = null) }

            TorrentsIntent.RemoveConfirmed -> {
                val torrent = _state.value.pendingRemoval ?: return
                updateState { it.copy(pendingRemoval = null) }
                scope.launch { service.remove(torrent.hash) }
            }

            is TorrentsIntent.Drop -> scope.launch { service.drop(intent.hash) }

            is TorrentsIntent.PlayFile -> service.playFile(intent.torrent, intent.file)
        }
    }

    /** Opens or closes the magnet dialog. */
    fun onMagnetVisibilityChanged(open: Boolean) {
        updateState {
            if (open) {
                it.copy(magnetOpen = true, magnetLink = "", magnetTitle = "", magnetLinkValid = false)
            } else {
                it.copy(magnetOpen = false)
            }
        }
    }

    /** Updates the magnet dialog link and title text. */
    fun onMagnetChanged(link: String, title: String) {
        updateState { it.copy(magnetLink = link, magnetTitle = title, magnetLinkValid = isValidTorrentLink(link)) }
    }

    /** Submits the magnet dialog. */
    fun onMagnetSubmitted() {
        val current = _state.value
        if (!current.magnetLinkValid) return
        val link = current.magnetLink.trim()
        val title = current.magnetTitle.trim().takeIf { it.isNotEmpty() }
        updateState { it.copy(magnetOpen = false, magnetLink = "", magnetTitle = "", magnetLinkValid = false) }
        scope.launch {
            val notice = runCatchingCancellable { service.addMagnet(link, title) }
                .onFailure { error -> logger.error(error) { "torrserver: cannot add a magnet" } }
                .getOrNull()
                .toNotice()
            updateState { it.copy(notice = notice) }
            reloadProgress()
        }
    }

    /** Closes the notice dialog. */
    fun onNoticeDismissed() {
        updateState { it.copy(notice = null) }
    }

    private fun reloadProgress() {
        progressJob?.cancel()
        val hashes = _state.value.torrents.map { it.hash.lowercase() }.filter { it.isNotBlank() }.distinct()
        progressJob = scope.launch {
            val progress = service.loadResumePoints(hashes)
            updateState { it.copy(progressByHash = progress) }
        }
    }

    private fun updateState(transform: (TorrentsUiState) -> TorrentsUiState) {
        _state.update { current -> transform(current).withDerived(service.cacheLimitBytes) }
    }
}
