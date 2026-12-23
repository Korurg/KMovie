package com.github.korurg.feature.search.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.search.domain.SearchQueryRules
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.TmdbBadgeBackground
import com.github.korurg.ui.theme.TmdbBadgeForeground
import com.github.korurg.ui.widgets.AudioChoiceDialog

/** Stateless home search block: the strip plus results of the available source. */
@Composable
internal fun HomeSearchContent(state: SearchUiState, callbacks: HomeSearchCallbacks) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HomeSearchField(
            state = state,
            onValueChange = callbacks.onQueryChanged,
            onClear = callbacks.onQueryCleared,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.tmdbAvailable) {
            TmdbHomeResults(state, callbacks)
        } else {
            JackettHomeResults(state, callbacks)
        }
    }
    state.audioPicker?.let { picker ->
        AudioChoiceDialog(
            request = picker.request,
            onPick = callbacks.onAudioOptionPicked,
            onDismiss = callbacks.onAudioPickerDismissed,
            onRatingChange = callbacks.onAudioOptionRated,
        )
    }
}

@Composable
private fun HomeSearchField(
    state: SearchUiState,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = state.query,
        onValueChange = onValueChange,
        placeholder = { Text(localizedText("homeSearchPlaceholder")) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(
                    visible = state.tmdbAvailable && state.tmdbSearching,
                    enter = fadeIn(tween(FAST_ANIMATION_MILLIS)) +
                        scaleIn(tween(FAST_ANIMATION_MILLIS), initialScale = 0.8f),
                    exit = fadeOut(tween(FAST_ANIMATION_MILLIS)) +
                        scaleOut(tween(FAST_ANIMATION_MILLIS), targetScale = 0.8f),
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                }
                SourceBadge(tmdb = state.tmdbAvailable)
                AnimatedVisibility(
                    visible = state.query.isNotEmpty(),
                    enter = fadeIn(tween(FAST_ANIMATION_MILLIS)) +
                        scaleIn(tween(FAST_ANIMATION_MILLIS), initialScale = 0.8f),
                    exit = fadeOut(tween(FAST_ANIMATION_MILLIS)) +
                        scaleOut(tween(FAST_ANIMATION_MILLIS), targetScale = 0.8f),
                ) {
                    IconButton(onClick = onClear) {
                        Icon(Icons.Default.Close, contentDescription = localizedText("clear"))
                    }
                }
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun SourceBadge(tmdb: Boolean) {
    val background = if (tmdb) TmdbBadgeBackground else MaterialTheme.colorScheme.surfaceVariant
    val foreground = if (tmdb) TmdbBadgeForeground else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(color = background, shape = MaterialTheme.shapes.small) {
        Text(
            text = if (tmdb) "TMDB" else "JACKETT",
            style = MaterialTheme.typography.labelSmall,
            color = foreground,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun TmdbHomeResults(state: SearchUiState, callbacks: HomeSearchCallbacks) {
    val query = state.query.trim()
    val infoMessage = when {
        state.tmdbSearchError != null -> null

        query.length < SearchQueryRules.MIN_QUERY_LENGTH ->
            if (state.query.isNotEmpty()) localizedText("tmdbSearchHint") else null

        state.suggestions.isEmpty() &&
            !state.tmdbSearching &&
            state.tmdbAppliedQuery == query -> localizedText("nothingFound")

        else -> null
    }
    AnimatedContent(
        targetState = state.tmdbSearchError,
        transitionSpec = { fadeIn(tween(ANIMATION_MILLIS)) togetherWith fadeOut(tween(FAST_ANIMATION_MILLIS)) },
        label = "tmdbSearchError",
    ) { error ->
        if (error != null) {
            Text(localizedText(error), color = MaterialTheme.colorScheme.error)
        }
    }
    AnimatedContent(
        targetState = infoMessage,
        transitionSpec = { fadeIn(tween(ANIMATION_MILLIS)) togetherWith fadeOut(tween(FAST_ANIMATION_MILLIS)) },
        label = "tmdbSearchMessage",
    ) { message ->
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    AnimatedContent(
        targetState = state.suggestions,
        transitionSpec = {
            (
                fadeIn(tween(ANIMATION_MILLIS)) +
                    slideInVertically(tween(ANIMATION_MILLIS)) { height -> height / SLIDE_DIVISOR }
                ) togetherWith (
                fadeOut(tween(FAST_ANIMATION_MILLIS)) +
                    slideOutVertically(tween(FAST_ANIMATION_MILLIS)) { height -> -height / SLIDE_DIVISOR }
                )
        },
        label = "tmdbSuggestions",
    ) { suggestions ->
        if (suggestions.isNotEmpty()) {
            SearchSuggestionPosterGrid(
                query = state.query,
                suggestions = suggestions,
                onOpen = callbacks.onOpenSuggestion,
            )
        }
    }
}

@Composable
private fun JackettHomeResults(state: SearchUiState, callbacks: HomeSearchCallbacks) {
    val query = state.query.trim()
    val tooShort = query.isNotEmpty() && query.length < SearchQueryRules.MIN_QUERY_LENGTH
    AnimatedVisibility(
        visible = tooShort,
        enter = fadeIn(tween(ANIMATION_MILLIS)) + expandVertically(tween(ANIMATION_MILLIS)),
        exit = fadeOut(tween(FAST_ANIMATION_MILLIS)) + shrinkVertically(tween(FAST_ANIMATION_MILLIS)),
    ) {
        Text(
            text = localizedText("searchPlaceholder"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (query.length < SearchQueryRules.MIN_QUERY_LENGTH) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            JackettStatusRows(state, callbacks)
        }
        IconButton(
            enabled = !state.loading,
            onClick = callbacks.onRefresh,
        ) {
            Icon(Icons.Default.Refresh, contentDescription = localizedText("refreshSearch"))
        }
    }
    AnimatedVisibility(
        visible = state.searched || state.loading,
        enter = fadeIn(tween(ANIMATION_MILLIS)) + expandVertically(tween(ANIMATION_MILLIS)),
        exit = fadeOut(tween(FAST_ANIMATION_MILLIS)) + shrinkVertically(tween(FAST_ANIMATION_MILLIS)),
    ) {
        SearchFilterBar(state = state, callbacks = callbacks)
    }
    JackettResultsList(state, callbacks)
}

@Composable
private fun JackettResultsList(state: SearchUiState, callbacks: HomeSearchCallbacks) {
    AnimatedContent(
        targetState = state.response.items,
        transitionSpec = {
            (
                fadeIn(tween(ANIMATION_MILLIS)) +
                    slideInVertically(tween(ANIMATION_MILLIS)) { height -> height / SLIDE_DIVISOR }
                ) togetherWith (
                fadeOut(tween(FAST_ANIMATION_MILLIS)) +
                    slideOutVertically(tween(FAST_ANIMATION_MILLIS)) { height -> -height / SLIDE_DIVISOR }
                )
        },
        label = "jackettResults",
    ) { items ->
        if (items.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEach { result ->
                    key(result.key) {
                        SearchResultItem(
                            result = result,
                            state = SearchResultItemUiState(
                                adding = result.torrentLink?.let { state.adding.contains(it) } == true,
                                evaluation = state.evaluations[result.key],
                                isBest = result.key == state.bestKey,
                            ),
                            onClick = { callbacks.onOpenResult(result) },
                            onWatch = { callbacks.onWatch(result) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun JackettStatusRows(state: SearchUiState, callbacks: HomeSearchCallbacks) {
    AnimatedVisibility(
        visible = state.loading,
        enter = fadeIn(tween(ANIMATION_MILLIS)) + expandVertically(tween(ANIMATION_MILLIS)),
        exit = fadeOut(tween(FAST_ANIMATION_MILLIS)) + shrinkVertically(tween(FAST_ANIMATION_MILLIS)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp)
            Text(
                text = localizedText("searching"),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
    }
    AnimatedContent(
        targetState = state.error,
        transitionSpec = { fadeIn(tween(ANIMATION_MILLIS)) togetherWith fadeOut(tween(FAST_ANIMATION_MILLIS)) },
        label = "jackettError",
    ) { error ->
        if (error != null) {
            Text(localizedText(error), color = MaterialTheme.colorScheme.error)
        }
    }
    AnimatedContent(
        targetState = state.notice,
        transitionSpec = { fadeIn(tween(ANIMATION_MILLIS)) togetherWith fadeOut(tween(FAST_ANIMATION_MILLIS)) },
        label = "jackettNotice",
    ) { notice ->
        if (notice != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = localizedText(notice),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = callbacks.onNoticeDismissed) { Text(localizedText("close")) }
            }
        }
    }
    JackettResultStatus(state)
}

@Composable
private fun JackettResultStatus(state: SearchUiState) {
    AnimatedContent(
        targetState = state.response.failedIndexers,
        transitionSpec = { fadeIn(tween(ANIMATION_MILLIS)) togetherWith fadeOut(tween(FAST_ANIMATION_MILLIS)) },
        label = "jackettFailedIndexers",
    ) { failedIndexers ->
        if (failedIndexers.isNotEmpty()) {
            val unknownIndexer = localizedText("unknownIndexer")
            val names = failedIndexers.joinToString { it.ifBlank { unknownIndexer } }
            Text(
                text = "${localizedText("indexersFailed")}: $names",
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
    val noResultsKey = if (state.searched && state.response.items.isEmpty()) {
        if (state.response.failedIndexers.isNotEmpty() && state.response.totalResults == 0) {
            "noResultsIndexerFailure"
        } else {
            "nothingFound"
        }
    } else {
        null
    }
    AnimatedContent(
        targetState = noResultsKey,
        transitionSpec = { fadeIn(tween(ANIMATION_MILLIS)) togetherWith fadeOut(tween(FAST_ANIMATION_MILLIS)) },
        label = "jackettNoResults",
    ) { messageKey ->
        if (messageKey != null) {
            Text(localizedText(messageKey))
        }
    }
}

private const val ANIMATION_MILLIS = 220
private const val FAST_ANIMATION_MILLIS = 140
private const val SLIDE_DIVISOR = 16
