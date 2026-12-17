package com.github.korurg.feature.search.ui

import androidx.compose.runtime.Composable
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.library.WatchRelease
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.recommendation.ReleaseRecommender
import com.github.korurg.feature.title.ui.TitlePageState
import com.github.korurg.feature.title.ui.TmdbState
import com.github.korurg.feature.tmdb.TmdbGenreLoader
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.shared.language.LanguageState
import org.koin.compose.koinInject

internal data class SearchPageServices(
    val service: SearchService,
    val watchRelease: WatchRelease,
    val addService: LibraryAddService,
    val playService: PlaybackService,
    val tmdbService: TmdbService,
    val tmdbState: TmdbState,
    val titlePage: TitlePageState,
    val genreLoader: TmdbGenreLoader,
    val language: LanguageState,
    val recommender: ReleaseRecommender,
)

@Composable
internal fun rememberSearchPageServices(): SearchPageServices {
    val service: SearchService = koinInject()
    val watchRelease: WatchRelease = koinInject()
    val addService: LibraryAddService = koinInject()
    val playService: PlaybackService = koinInject()
    val tmdbService: TmdbService = koinInject()
    val tmdbState: TmdbState = koinInject()
    val titlePage: TitlePageState = koinInject()
    val genreLoader: TmdbGenreLoader = koinInject()
    val language: LanguageState = koinInject()
    val recommender: ReleaseRecommender = koinInject()
    return SearchPageServices(
        service = service,
        watchRelease = watchRelease,
        addService = addService,
        playService = playService,
        tmdbService = tmdbService,
        tmdbState = tmdbState,
        titlePage = titlePage,
        genreLoader = genreLoader,
        language = language,
        recommender = recommender,
    )
}
