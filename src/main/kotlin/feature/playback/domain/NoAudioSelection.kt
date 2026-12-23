package com.github.korurg.feature.playback.domain

import com.github.korurg.shared.audio.AudioOption

/** No preferences: the default port used when a test or probe has no audio service. */
object NoAudioSelection : AudioSelectionPort {
    override suspend fun preferredStudioForTitle(titleId: Long): Long? = null

    override suspend fun preferredStudioForSeason(titleId: Long, seasonNumber: Int): Long? = null

    override suspend fun studioForStreamTitle(title: String?): Long? = null

    override suspend fun rememberStudioForStreamTitle(title: String?): Long? = null

    override suspend fun rememberTitleChoice(titleId: Long, studioId: Long) = Unit

    override suspend fun rememberSeasonChoice(titleId: Long, seasonNumber: Int, studioId: Long) = Unit

    override suspend fun optionsForStreams(streams: List<VlcAudioStream>): List<AudioOption> = emptyList()

    override suspend fun rateOption(option: AudioOption, rating: Int) = Unit
}
