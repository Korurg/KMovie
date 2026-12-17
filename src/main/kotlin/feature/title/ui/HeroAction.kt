package com.github.korurg.feature.title.ui

/**
 * What the primary button does: a film presses Watch, a series names the next episode.
 *
 * [season] and [episode] are set when the button starts an episode; the label then
 * reads "Watch season 2 episode 5" instead of a generic "Watch".
 */
data class HeroAction(
    /** Label key. */
    val labelKey: String,
    val season: Int? = null,
    val episode: Int? = null,
)
