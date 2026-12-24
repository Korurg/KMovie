package com.github.korurg.feature.title.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.window.MonitorSize
import com.github.korurg.ui.widgets.AudioChoiceDialog
import org.koin.compose.koinInject

/**
 * Entry point of the title card.
 *
 * The holder is hoisted above the screen switcher, so the card survives navigation.
 * The shell owns the overlay and passes the open target; this host only wires the
 * holder, renders the stateless page and shows the dubbing dialog when a pick is
 * pending.
 */
@Composable
fun TitlePageHost(target: TitleOpenTarget?, monitorSize: MonitorSize? = null, onBack: () -> Unit) {
    val holder: TitleStateHolder = koinInject()
    val state by holder.state.collectAsState()
    LaunchedEffect(target) {
        holder.onOpen(target)
    }
    LaunchedEffect(monitorSize) {
        holder.onMonitorSizeChanged(monitorSize)
    }
    val openTarget = state.target ?: return
    val actions = remember(holder, onBack) {
        TitleDetailsActions(
            onSeasonSelected = holder::onSeasonSelected,
            onPlayEpisode = holder::onPlayEpisode,
            onFilterChange = holder::onFilterChange,
            onWatch = holder::onWatch,
            onResumeFile = holder::onResumeFile,
            onBack = {
                holder.onOpen(null)
                onBack()
            },
            onRefresh = holder::onRefresh,
            onNoticeDismiss = holder::onNoticeDismiss,
            onStatusSelected = holder.onStatusSelected,
            onFavoriteToggle = holder.onFavoriteToggle,
        )
    }
    val model = TitleDetailsModel.from(state)
    if (model == null) {
        if (state.detailsLoading) {
            TitleDetailsSkeleton(
                isSeries = openTarget.isSeries(),
                onBack = actions.onBack,
            )
        }
        return
    }
    TitleDetailsPage(
        model = model,
        actions = actions,
        adding = state.adding,
    )
    state.pendingAudio?.let { request ->
        AudioChoiceDialog(
            request = request,
            onPick = holder::onAudioPicked,
            onDismiss = { holder.onAudioPicked(null) },
            onRatingChange = holder::onAudioRatingChanged,
        )
    }
}

private fun TitleOpenTarget.isSeries(): Boolean = when (this) {
    is TitleOpenTarget.Tmdb -> type == MediaType.TV
    is TitleOpenTarget.Release -> type == MediaType.TV
    is TitleOpenTarget.Resume -> type == MediaType.TV
}
