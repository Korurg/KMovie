package com.github.korurg.feature.playback.domain

import com.github.korurg.shared.audio.AudioOption

/**
 * What the player needs from the audio feature, as a port.
 *
 * The player tracks which stream plays and must remember it, but it should not know
 * how studios or preferences are stored: that is the audio feature's. The callbacks
 * here are wired to `AudioService` in the root DI module, so `playback` depends on this
 * interface instead of on `audio`.
 */
interface AudioSelectionPort {
    /** Studio id of the title-wide preference, or `null` when none was chosen. */
    suspend fun preferredStudioForTitle(titleId: Long): Long?

    /** Studio id preferred for one season of a series, or `null` when none was chosen. */
    suspend fun preferredStudioForSeason(titleId: Long, seasonNumber: Int): Long?

    /** Studio id a bare stream name resolves to, without learning it. */
    suspend fun studioForStreamTitle(title: String?): Long?

    /**
     * The studio id a playing stream names, learning the spelling as its alias.
     *
     * `null` for a generic name (no studio in it), which is not worth remembering.
     */
    suspend fun rememberStudioForStreamTitle(title: String?): Long?

    /** Stores the title-wide choice for the title the session plays. */
    suspend fun rememberTitleChoice(titleId: Long, studioId: Long)

    /** Stores the season-wide choice for the series the session plays. */
    suspend fun rememberSeasonChoice(titleId: Long, seasonNumber: Int, studioId: Long)

    /** Real-track options of a playing session, keyed by their 0-based audio position. */
    suspend fun optionsForStreams(streams: List<VlcAudioStream>): List<AudioOption>

    /** Stores a rating of one studio option from the post-start dialog. */
    suspend fun rateOption(option: AudioOption, rating: Int)
}

/** Convenience for the player: the stream's own [VlcAudioStream.title]. */
suspend fun AudioSelectionPort.studioFor(stream: VlcAudioStream): Long? = studioForStreamTitle(stream.title)
