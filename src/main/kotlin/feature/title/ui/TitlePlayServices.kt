package com.github.korurg.feature.title.ui

import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.library.WatchRelease
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.recommendation.ReleaseRecommender

/** Services the title card uses to play and rank releases. */
data class TitlePlayServices(
    /** Watch release. */
    val watchRelease: WatchRelease,
    /** Add service. */
    val addService: LibraryAddService,
    /** Play service. */
    val playService: PlaybackService,
    /** Recommender. */
    val recommender: ReleaseRecommender,
)
