package com.github.korurg.feature.torrents

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.torrserver.TorrServerService
import kotlinx.coroutines.CoroutineScope

/** Collaborators of the torrents service grouped to keep its constructor small. */
data class TorrentsDependenciesService(
    /** TorrServer lifecycle and list API. */
    val torrServer: TorrServerService,
    /** Release/torrent link repository. */
    val releases: ReleaseTorrentRepository,
    /** Watch progress repository. */
    val progress: WatchProgressRepository,
    /** Release add pipeline. */
    val libraryAdd: LibraryAddService,
    /** Player. */
    val playback: PlaybackService,
    /** Application scope. */
    val scope: CoroutineScope,
)
