package com.github.korurg.feature.title.domain

import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.release.SearchResult

/** Dubbing options and ratings of a release, a port to the audio feature. */
interface TitleAudioPort {
    /** Options offered by [result]. */
    suspend fun optionsFor(result: SearchResult): List<AudioOption>

    /** Stores a rating of one option. */
    suspend fun rate(option: AudioOption, rating: Int)
}
