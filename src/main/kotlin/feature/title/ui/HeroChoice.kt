package com.github.korurg.feature.title.ui

import com.github.korurg.feature.episodes.domain.EpisodeRef

/** Resolved hero action and its context for the current title card state. */
data class HeroChoice(
    /** Action. */
    val action: HeroAction?,
    /** Callback invoked on watch. */
    val onWatch: () -> Unit,
    /** Episode the player stopped at, when known. */
    val stopped: EpisodeRef?,
)
