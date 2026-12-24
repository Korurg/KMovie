package com.github.korurg.di

import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.library.WatchReleaseService
import com.github.korurg.feature.library.domain.LibraryFailure
import com.github.korurg.feature.library.domain.WatchOutcome
import com.github.korurg.feature.search.domain.SearchAudioPort
import com.github.korurg.feature.search.domain.SearchFailure
import com.github.korurg.feature.search.domain.SearchFailureClassifier
import com.github.korurg.feature.search.domain.SearchLibraryPort
import com.github.korurg.feature.search.domain.SearchWatchFailure
import com.github.korurg.feature.search.domain.SearchWatchOutcome
import com.github.korurg.feature.search.domain.SearchWatchPort
import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioChoiceResult
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.error.JackettAllUnavailableException
import com.github.korurg.shared.error.JackettNotConfiguredException
import com.github.korurg.shared.error.TmdbUnreachableException
import com.github.korurg.shared.release.SearchResult
import org.koin.dsl.module

/** Wires search ports to the recommendation, library and audio features. */
fun searchWiringModule() = module {
    single<SearchWatchPort> {
        val watch = get<WatchReleaseService>()
        object : SearchWatchPort {
            override suspend fun watch(
                result: SearchResult,
                pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
            ): SearchWatchOutcome = when (val outcome = watch.watch(result, pickAudio = pickAudio)) {
                WatchOutcome.Watching -> SearchWatchOutcome.Watching
                is WatchOutcome.Failed -> SearchWatchOutcome.Failed(outcome.reason.toSearchFailure())
            }
        }
    }
    single<SearchAudioPort> {
        val audio = get<AudioService>()
        object : SearchAudioPort {
            override suspend fun optionsFor(result: SearchResult): List<AudioOption> = audio.optionsFor(result)

            override suspend fun rate(option: AudioOption, rating: Int) {
                audio.rate(option, rating)
            }
        }
    }
    single<SearchLibraryPort> {
        val add = get<LibraryAddService>()
        object : SearchLibraryPort {
            override val inProgress = add.inProgress
        }
    }
    single<SearchFailureClassifier> {
        object : SearchFailureClassifier {
            override fun jackett(error: Throwable): SearchFailure = when (error) {
                is JackettNotConfiguredException -> SearchFailure.NOT_CONFIGURED
                is JackettAllUnavailableException -> SearchFailure.UNAVAILABLE
                else -> SearchFailure.FAILED
            }

            override fun tmdb(error: Throwable): SearchFailure = when (error) {
                is TmdbUnreachableException -> SearchFailure.UNREACHABLE
                else -> SearchFailure.FAILED
            }
        }
    }
}

private fun LibraryFailure.toSearchFailure(): SearchWatchFailure = when (this) {
    LibraryFailure.NO_LINK -> SearchWatchFailure.NO_LINK
    LibraryFailure.IN_PROGRESS -> SearchWatchFailure.IN_PROGRESS
    LibraryFailure.SERVER_UNAVAILABLE -> SearchWatchFailure.SERVER_UNAVAILABLE
    LibraryFailure.REQUEST_REJECTED -> SearchWatchFailure.REQUEST_REJECTED
    LibraryFailure.UNEXPECTED -> SearchWatchFailure.UNEXPECTED
    LibraryFailure.NO_VIDEO -> SearchWatchFailure.NO_VIDEO
    LibraryFailure.EPISODE_NOT_FOUND -> SearchWatchFailure.EPISODE_NOT_FOUND
}
