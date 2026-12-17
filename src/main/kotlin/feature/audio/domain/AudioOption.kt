package com.github.korurg.feature.audio.domain

/**
 * One dubbing choice offered in the picker.
 *
 * [studioId] is null for a name nobody ever chose before: the row is created on
 * the pick, not on the browse, so searching never writes to the database.
 * [audioTrackIndex] is the 0-based position among the release's audio tracks
 * (the probe order VLC accepts as `--audio-track`); it is null for a name that
 * came from the tracker's voice list, where no track order is known.
 * [matchedName] is the name as it was seen — the alias the choice is learned from.
 */
data class AudioOption(
    val studioId: Long?,
    /** Display name. */
    val displayName: String,
    /** Rating. */
    val rating: Int,
    val audioTrackIndex: Int?,
    val matchedName: String,
)
