package com.github.korurg.feature.search.domain

import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.release.SearchResult

/** Dubbing options and ratings of a search release. */
interface SearchAudioPort {
    /** Loads the dubbing options of [result]. */
    suspend fun optionsFor(result: SearchResult): List<AudioOption>

    /** Stores the user's rating of [option]. */
    suspend fun rate(option: AudioOption, rating: Int)
}
