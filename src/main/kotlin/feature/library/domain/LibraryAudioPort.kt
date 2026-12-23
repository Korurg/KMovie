package com.github.korurg.feature.library.domain

import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.release.SearchResult

/** What the watch pipeline needs from the audio feature, as a port. */
interface LibraryAudioPort {
    /** The dubbing choices offered for [result]. */
    suspend fun optionsFor(result: SearchResult): List<AudioOption>

    /** Studio id preferred for [titleId], when one was chosen. */
    suspend fun preferredStudioForTitle(titleId: Long): Long?

    /** Studio id preferred for one season of [titleId], when one was chosen. */
    suspend fun preferredStudioForSeason(titleId: Long, seasonNumber: Int): Long?

    /** Learns a studio by name and answers its id. */
    suspend fun ensureStudio(name: String): Long?

    /** Stores a studio as the preference for one season of [titleId]. */
    suspend fun rememberSeasonChoice(titleId: Long, seasonNumber: Int, studioId: Long)
}
