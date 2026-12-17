package com.github.korurg.feature.torrents.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.github.korurg.feature.episodes.pickStart
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.playback.ResumePoints
import com.github.korurg.feature.playback.domain.PlaybackRequest
import com.github.korurg.feature.torrserver.TorrentsController
import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.feature.torrserver.domain.AddTorrentResult
import com.github.korurg.shared.torrent.TorrentFile
import com.github.korurg.ui.MessageKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Hoisted state and actions of the torrents screen. */
class TorrentsPageState(
    private val controller: TorrentsController,
    private val addService: LibraryAddService,
    private val playService: PlaybackService,
    private val resumePoints: ResumePoints,
    private val scope: CoroutineScope,
) {
    /** Filter. */
    var filter by mutableStateOf(TorrentFilter.ALL)

    /** Query. */
    var query by mutableStateOf("")

    // A set, not a single hash: several cards can stay open at once, and each one
    // closes only when its own card is clicked again.

    /** Whether expanded. */
    var expanded by mutableStateOf<Set<String>>(emptySet())

    /** Pending removal. */
    var pendingRemoval by mutableStateOf<TorrentStatus?>(null)

    /** Magnet open. */
    var magnetOpen by mutableStateOf(false)

    /** Notice. */
    var notice by mutableStateOf<MessageKey?>(null)

    /** Progress by hash. */
    var progressByHash by mutableStateOf<Map<String, Map<String, Int>>>(emptyMap())

    fun refresh() {
        scope.launch {
            controller.refresh()
            controller.updateStorage()
        }
    }

    fun toggle(hash: String) {
        expanded = if (hash in expanded) expanded - hash else expanded + hash
    }

    fun drop(hash: String) {
        scope.launch { controller.drop(hash) }
    }

    suspend fun loadProgress(hashes: Collection<String>) {
        progressByHash = resumePoints.byFilePath(hashes)
    }

    fun playFile(torrent: TorrentStatus, file: TorrentFile) {
        playService.play(
            PlaybackRequest(
                torrentHash = torrent.hash,
                filePath = file.path,
                fileIndex = file.id,
                fallbackFile = file,
            ),
        )
    }

    fun removePending() {
        val torrent = pendingRemoval ?: return
        pendingRemoval = null
        scope.launch { controller.remove(torrent.hash) }
    }

    fun addMagnet(link: String, title: String?) {
        magnetOpen = false
        scope.launch {
            when (val result = addService.addManual(link, title, pick = { _, files -> files.pickStart() })) {
                is AddTorrentResult.Ready -> {
                    notice = MessageKey.TORRENT_ADDED
                    playService.play(
                        PlaybackRequest(
                            torrentHash = result.status.hash,
                            filePath = result.video.path,
                            fileIndex = result.video.id,
                            fallbackFile = result.video,
                        ),
                    )
                }

                is AddTorrentResult.NoVideo -> notice = MessageKey.TORRENT_ADDED_NO_VIDEO

                is AddTorrentResult.Failed -> notice = MessageKey.of(result.messageKey)
            }
            controller.refresh()
            controller.updateStorage()
        }
    }
}
