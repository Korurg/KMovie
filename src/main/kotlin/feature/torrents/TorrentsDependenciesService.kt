package com.github.korurg.feature.torrents

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.feature.torrents.domain.TorrentAddPort
import com.github.korurg.feature.torrents.domain.TorrentPlayPort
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
    /** Library add port. */
    val addPort: TorrentAddPort,
    /** Playback port. */
    val playPort: TorrentPlayPort,
    /** Application scope. */
    val scope: CoroutineScope,
)
