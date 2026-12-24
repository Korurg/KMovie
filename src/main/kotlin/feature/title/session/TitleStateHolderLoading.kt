package com.github.korurg.feature.title.session

import com.github.korurg.feature.title.domain.TitleLoadResult
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.title.domain.TitleSearchOutcome
import com.github.korurg.feature.title.domain.TitleSearchQuery
import com.github.korurg.feature.title.domain.releaseQuery
import com.github.korurg.feature.title.ui.TitleStateHolder
import com.github.korurg.feature.title.ui.toMessageKey
import com.github.korurg.feature.title.ui.withEpisodes
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val logger = KotlinLogging.logger {}

internal suspend fun TitleStateHolder.reloadBlocks(includeResumeFile: Boolean) {
    val snapshot = mutableState.value
    val titleId = snapshot.storedTitleId
    val titleCatalog = catalog
    if (titleId != null && titleCatalog != null) {
        val generation = loadGeneration
        val result = runCatchingCancellable {
            screen.reload(titleId, titleCatalog, snapshot.card?.resumeFile, includeResumeFile)
        }.onFailure { logger.error(it) { "title: cannot reload the title blocks" } }
            .getOrNull()
        if (generation == loadGeneration && result != null) {
            mutableState.update { current ->
                current.copy(torrents = result.torrents).withEpisodes(result.episodes, current.card)
            }
        }
    }
}

internal fun TitleStateHolder.startSearch() {
    val snapshot = mutableState.value
    val query = snapshot.releaseQuery
    if (query != null && snapshot.target != null) {
        searchJob?.cancel()
        val generation = ++searchGeneration
        val loadGenerationAtStart = loadGeneration
        val searchQuery = TitleSearchQuery(
            query = query.text,
            storedTitleId = snapshot.storedTitleId,
            targetSeason = snapshot.episodes.upNext?.ref?.season,
            category = snapshot.category,
            voice = snapshot.voice,
            quality = snapshot.quality,
            season = snapshot.season,
            sort = snapshot.sort,
            descending = snapshot.descending,
            generation = snapshot.refreshGeneration,
            monitorSize = monitorSize,
        )
        searchJob = scope.launch {
            mutableState.update { it.copy(releasesLoading = true, releasesError = null) }
            val outcome = runCatchingCancellable { releaseScenario.search(searchQuery) }
                .onFailure { logger.error(it) { "title: cannot search releases" } }
                .getOrNull()
            if (generation != searchGeneration || loadGenerationAtStart != loadGeneration) return@launch
            when (outcome) {
                is TitleSearchOutcome.Success -> mutableState.update { current ->
                    current.copy(
                        response = outcome.response,
                        responseSeason = outcome.responseSeason,
                        evaluations = outcome.evaluations,
                        bestKey = outcome.bestKey,
                        searched = true,
                        releasesLoading = false,
                        releasesError = null,
                    )
                }

                is TitleSearchOutcome.Failure -> mutableState.update { current ->
                    current.copy(
                        releasesLoading = false,
                        releasesError = outcome.error.toMessageKey(),
                    )
                }

                null -> mutableState.update { it.copy(releasesLoading = false) }
            }
        }
    }
}

internal fun TitleStateHolder.applyLoaded(result: TitleLoadResult) {
    catalog = result.catalog
    catalogKey = result.catalogKey
    mutableState.update { current ->
        current.copy(
            storedTitleId = result.storedTitleId,
            card = result.card,
            torrents = result.torrents,
            detailsError = result.detailsError?.toMessageKey(),
            detailsLoading = false,
            releaseQuery = result.card?.releaseQuery() ?: current.releaseQuery,
            resumeFileIndex = result.resumeFileIndex,
            status = result.status,
            favorite = result.favorite,
        ).withEpisodes(result.episodes, result.card)
    }
}

internal fun TitleStateHolder.startCatalogUpdates(target: TitleOpenTarget) {
    updatesJob?.cancel()
    latestCatalogUpdate = null
    updatesJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
        screen.catalogUpdates.collect { update ->
            latestCatalogUpdate = update.key
            val key = catalogKey ?: return@collect
            if (update.key == key) refreshFromCatalog(target, key)
        }
    }
}

internal fun TitleStateHolder.refreshFromCatalog(target: TitleOpenTarget, key: String) {
    val generation = loadGeneration
    refreshJob?.cancel()
    refreshJob = scope.launch {
        val result = runCatchingCancellable { screen.load(target) }
            .onFailure { logger.error(it) { "title: cannot reload the refreshed title" } }
            .getOrNull() ?: return@launch
        if (generation != loadGeneration || catalogKey != key) return@launch
        applyLoaded(result)
    }
}

internal fun TitleStateHolder.loadTitle(target: TitleOpenTarget) {
    loadJob?.cancel()
    val generation = loadGeneration
    loadJob = scope.launch {
        mutableState.update { it.copy(detailsLoading = true, detailsError = null) }
        val result = runCatchingCancellable { screen.load(target) }
            .onFailure { logger.error(it) { "title: cannot load the title card" } }
            .getOrNull()
        if (generation != loadGeneration) return@launch
        if (result == null) {
            mutableState.update { it.copy(detailsLoading = false) }
            return@launch
        }
        applyLoaded(result)
        val key = result.catalogKey
        if (key != null && key == latestCatalogUpdate) {
            refreshFromCatalog(target, key)
        }
        startSearch()
    }
}
