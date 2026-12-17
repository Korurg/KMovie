package com.github.korurg.feature.library

import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.episodes.EpisodeCatalog
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.title.TitleService

/** Services the watch pipeline coordinates for one release. */
data class WatchReleaseServices(
    /** Library. */
    val library: LibraryService,
    /** Title service. */
    val titleService: TitleService,
    /** Catalog. */
    val catalog: EpisodeCatalog,
    /** Progress. */
    val progress: WatchProgressRepository,
    /** Audio. */
    val audio: AudioService,
    /** Player. */
    val player: PlaybackService,
)
