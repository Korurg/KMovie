package com.github.korurg.feature.library.domain

import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.shared.audio.AudioOption

/** What the watch pipeline needs from the audio feature, as a port. */
interface LibraryAudioPort {
    /** The dubbing choices offered for [result]. */
    suspend fun optionsFor(result: SearchResult): List<AudioOption>

    /** Studio id preferred for [titleId], when one was chosen. */
    suspend fun preferredStudioForTitle(titleId: Long): Long?

    /** Learns a studio by name and answers its id. */
    suspend fun ensureStudio(name: String): Long?
}
