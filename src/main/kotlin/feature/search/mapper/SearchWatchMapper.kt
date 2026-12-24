package com.github.korurg.feature.search.mapper

import com.github.korurg.feature.library.domain.LibraryFailure
import com.github.korurg.feature.library.domain.WatchOutcome
import com.github.korurg.feature.search.domain.SearchWatchFailure
import com.github.korurg.feature.search.domain.SearchWatchOutcome

/** Maps the library watch outcome to the search screen outcome. */
fun WatchOutcome.toSearchWatchOutcome(): SearchWatchOutcome = when (this) {
    WatchOutcome.Watching -> SearchWatchOutcome.Watching
    is WatchOutcome.Failed -> SearchWatchOutcome.Failed(reason.toSearchWatchFailure())
}

/** Maps the library failure reason to the search screen failure reason. */
fun LibraryFailure.toSearchWatchFailure(): SearchWatchFailure = when (this) {
    LibraryFailure.NO_LINK -> SearchWatchFailure.NO_LINK
    LibraryFailure.IN_PROGRESS -> SearchWatchFailure.IN_PROGRESS
    LibraryFailure.SERVER_UNAVAILABLE -> SearchWatchFailure.SERVER_UNAVAILABLE
    LibraryFailure.REQUEST_REJECTED -> SearchWatchFailure.REQUEST_REJECTED
    LibraryFailure.UNEXPECTED -> SearchWatchFailure.UNEXPECTED
    LibraryFailure.NO_VIDEO -> SearchWatchFailure.NO_VIDEO
    LibraryFailure.EPISODE_NOT_FOUND -> SearchWatchFailure.EPISODE_NOT_FOUND
}
