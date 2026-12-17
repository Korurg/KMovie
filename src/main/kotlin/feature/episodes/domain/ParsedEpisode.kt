package com.github.korurg.feature.episodes.domain

/**
 * What a file name says about an episode, before any lookups.
 *
 * Every part is optional on purpose: `Severance.S02E03.mkv` gives all three, `03.mkv`
 * inside `Season 2` gives only the number (the season comes from the folder), and
 * `S02.1080p.WEB-DL.mkv` gives a season with no episode — that file holds the season.
 * The parser never throws and never guesses a value it did not see.
 */
data class ParsedEpisode(
    /** Season. */
    val season: Int?,
    /** Episode. */
    val episode: Int?,
    /** Episode end. */
    val episodeEnd: Int?,
) {
    /** True when the file is one episode (or a range), false for a whole season. */
    val hasEpisode: Boolean get() = episode != null
}
