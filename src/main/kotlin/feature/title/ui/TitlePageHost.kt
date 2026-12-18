package com.github.korurg.feature.title.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.audio.ui.AudioPicker
import com.github.korurg.feature.audio.ui.AudioPickerDialogHost
import com.github.korurg.feature.audio.ui.rememberAudioPicker
import com.github.korurg.feature.episodes.EpisodeCatalog
import com.github.korurg.feature.episodes.domain.TitleCard
import com.github.korurg.feature.episodes.domain.facts
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.library.WatchRelease
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.recommendation.ReleaseRecommender
import com.github.korurg.feature.recommendation.domain.MonitorSize
import com.github.korurg.feature.title.TitleService
import com.github.korurg.feature.tmdb.ReleaseQuery
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.torrserver.client.TorrServerClient
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

private val logger = KotlinLogging.logger {}

/**
 * Loads a title card and renders it.
 *
 * The loading itself is the place where "TMDB is optional" is implemented: details are
 * fetched when the integration is available and the card does not depend on them. The
 * same flow runs for a TMDB suggestion and for a Jackett result, only the entry point
 * differs — which is why there is one screen instead of two.
 */
@Composable
fun TitlePageHost(state: TitlePageState, onBack: () -> Unit, monitorSize: MonitorSize? = null) {
    val scope = rememberCoroutineScope()
    val audioPicker = rememberAudioPicker()
    val titleService: TitleService = koinInject()
    val episodeCatalog: EpisodeCatalog = koinInject()
    val tmdbService: TmdbService = koinInject()
    val searchService: SearchService = koinInject()
    val watchRelease: WatchRelease = koinInject()
    val addService: LibraryAddService = koinInject()
    val playService: PlaybackService = koinInject()
    val torrServer: TorrServerClient = koinInject()
    val recommender: ReleaseRecommender = koinInject()
    val cardServices = remember(titleService, episodeCatalog, tmdbService, searchService, torrServer) {
        TitleCardServices(titleService, episodeCatalog, tmdbService, searchService, torrServer)
    }
    val playServices = remember(watchRelease, addService, playService, recommender) {
        TitlePlayServices(watchRelease, addService, playService, recommender)
    }
    val target = state.target ?: return
    val releaseQuery = remember(state.details, target) { releaseQueryOf(state, target) }
    TitleLoadEffects(state, target, cardServices)
    TitleReleaseEffect(state, releaseQuery, cardServices, playServices, monitorSize)
    TitlePlaybackEffects(state, cardServices, playServices)
    val card = state.card ?: return
    val adding by addService.inProgress.collectAsState()
    val callbacks = remember(state, scope, audioPicker, cardServices, playServices, onBack) {
        TitlePageCallbacks(state, scope, audioPicker, cardServices, playServices, onBack)
    }
    TitleDetailsPage(
        adding = adding,
        model = buildDetailsModel(state, card, releaseQuery),
        actions = callbacks.buildActions(),
    )
    TitleAudioPickerHost(audioPicker, callbacks, state)
}

private fun buildDetailsModel(state: TitlePageState, card: TitleCard, releaseQuery: ReleaseQuery): TitleDetailsModel =
    TitleDetailsModel(
        card = card,
        episodes = state.episodes,
        selectedSeason = state.selectedSeason,
        torrents = state.torrents,
        currentTorrentHash = card.resumeFile?.torrentHash,
        releaseQuery = releaseQuery,
        response = state.response,
        responseSeason = state.responseSeason,
        evaluations = state.evaluations,
        bestKey = state.bestKey,
        loading = state.releasesLoading,
        error = state.releasesError,
        notice = state.notice,
        facts = card.facts(),
        people = card.cast.map { PersonRow(it.name, it.role) } +
            card.directors.map { PersonRow(it, null) },
        filters = ReleaseFilters(
            category = state.category,
            voice = state.voice,
            quality = state.quality,
            season = state.season,
            sort = state.sort,
            descending = state.descending,
        ),
    )

@Composable
private fun TitleAudioPickerHost(
    audioPicker: AudioPicker,
    callbacks: TitlePageCallbacks,
    state: TitlePageState,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    val audioService: AudioService = koinInject()
    AudioPickerDialogHost(
        picker = audioPicker,
        onRatingChange = { option, rating ->
            val updated = withContext(ioDispatcher) {
                runCatching { audioService.rate(option, rating) }
                    .onFailure { logger.error(it) { "audio: cannot save the audio rating" } }
                val result = callbacks.currentAudioResult ?: return@withContext emptyList()
                runCatching { audioService.optionsFor(result) }
                    .onFailure { logger.error(it) { "audio: cannot read the audio options" } }
                    .getOrDefault(emptyList())
            }
            state.rankingRevision++
            updated
        },
    )
}
