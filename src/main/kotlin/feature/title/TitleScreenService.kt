package com.github.korurg.feature.title

import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.feature.title.domain.TitleCatalog
import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.TitleLoadResult
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.title.domain.TitleReloadResult
import com.github.korurg.feature.title.domain.TitleSearchOutcome
import com.github.korurg.feature.title.domain.TitleSearchQuery
import com.github.korurg.feature.title.domain.TitleWatchOutcome
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.playback.PlaybackRequest
import kotlinx.coroutines.flow.StateFlow

/** The title card's scenario facade: loading, releases, dubbing, watch and playback. */
interface TitleScreenService {
    /** Loads metadata, stores the title and builds its blocks. */
    suspend fun load(target: TitleOpenTarget): TitleLoadResult

    /** Rebuilds the series block and torrents after playback or a watch. */
    suspend fun reload(
        titleId: Long,
        catalog: TitleCatalog,
        resumeFile: TitleCardModel.ResumeFile?,
        includeResumeFile: Boolean,
    ): TitleReloadResult

    /** Searches and ranks releases for the open title. */
    suspend fun search(query: TitleSearchQuery): TitleSearchOutcome

    /** Watches a release known to the current search results. */
    suspend fun watch(
        releaseKey: String,
        titleId: Long?,
        continued: EpisodeRef?,
        pickAudio: suspend (List<AudioOption>) -> AudioOption?,
    ): TitleWatchOutcome

    /** Audio options of a release known to the current search results. */
    suspend fun audioOptions(releaseKey: String): List<AudioOption>

    /** Rates one audio option and returns the refreshed options of its release. */
    suspend fun rateAudio(releaseKey: String, option: AudioOption, rating: Int): List<AudioOption>

    /** Plays one mapped episode row. */
    suspend fun playEpisode(titleId: Long?, episode: TitleEpisodeRow)

    /** Continues the file the card was opened from, when it was opened from one. */
    fun playResume(titleId: Long?, resume: TitleCardModel.ResumeFile?, resumeFileIndex: Int)

    /** The session currently playing, `null` when none. */
    val activePlayback: StateFlow<PlaybackRequest?>

    /** Keys of releases that are being added to the library right now. */
    val adding: StateFlow<Set<String>>
}
