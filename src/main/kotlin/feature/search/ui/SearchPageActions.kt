package com.github.korurg.feature.search.ui

import com.github.korurg.feature.audio.ui.AudioPicker
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.jackett.ReleaseTitleParser
import com.github.korurg.feature.jackett.categoryKey
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.library.WatchRelease
import com.github.korurg.feature.title.ui.TitlePageState
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.shared.media.MediaType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** User actions of the search screen, kept apart from its layout. */
class SearchPageActions(
    private val state: SearchState,
    private val titlePage: TitlePageState,
    private val watchRelease: WatchRelease,
    private val scope: CoroutineScope,
    private val audioPicker: AudioPicker,
) {
    /** Current audio result. */
    var currentAudioResult: SearchResult? = null

    fun watch(result: SearchResult) {
        if (result.torrentLink == null) return
        currentAudioResult = result
        scope.launch {
            state.notice = watchRelease.watch(
                result = result,
                pickAudio = { options -> audioPicker.pick(options) },
            )
        }
    }

    /**
     * Opens a TMDB title.
     *
     * The card itself is loaded by [TitlePageHost], which owns the "TMDB optional"
     * logic; here only the entry point is chosen, so the same card opens from a
     * suggestion and from a Jackett result.
     */
    fun openTitle(title: TmdbTitle) {
        titlePage.open(
            TitleTarget.Tmdb(
                id = title.id,
                type = title.type,
                title = title.title,
                originalTitle = title.originalTitle,
                releaseYear = title.releaseYear,
            ),
        )
    }

    /** Opens a Jackett result as a title: its name and year are all the card needs. */
    fun openRelease(result: SearchResult) {
        val parsed = ReleaseTitleParser.parse(result.title)
        titlePage.open(
            TitleTarget.Release(
                name = parsed.name ?: result.title.orEmpty(),
                originalName = parsed.originalName,
                year = parsed.year ?: result.releaseYear,
                type = if (result.categoryKey() == "tv") MediaType.TV else MediaType.MOVIE,
            ),
        )
    }
}
