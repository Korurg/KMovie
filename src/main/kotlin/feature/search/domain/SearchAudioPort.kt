package com.github.korurg.feature.search.domain

import com.github.korurg.shared.audio.AudioOption

/** Audio adapter for the search screen's picker and rating changes. */
interface SearchAudioPort {
    /** Dubbing choices offered for [result]. */
    suspend fun optionsFor(result: SearchRelease): List<AudioOption>

    /** Stores the global rating of the studio behind [option]. */
    suspend fun rate(option: AudioOption, rating: Int)
}
