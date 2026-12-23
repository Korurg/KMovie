package com.github.korurg.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.collection.domain.CollectionTitleRef
import com.github.korurg.feature.collection.ui.CollectionPage
import com.github.korurg.feature.home.domain.ContinueWatchingItem
import com.github.korurg.feature.home.domain.HomePopularTitle
import com.github.korurg.feature.home.ui.HomePage
import com.github.korurg.feature.playback.domain.PlaybackAudioPromptEvent
import com.github.korurg.feature.search.domain.SearchOpenTarget
import com.github.korurg.feature.search.ui.HomeSearchHost
import com.github.korurg.feature.taste.ui.TasteSurveyHost
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.title.ui.TitlePageHost
import com.github.korurg.feature.torrents.ui.TorrentsPage
import com.github.korurg.shared.format.formatSize
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.window.MonitorSize
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.AudioChoiceDialog
import com.github.korurg.ui.widgets.UpdateNotification
import com.github.korurg.ui.widgets.UpdateNotificationModel

/** Stateless layout of the window shell. */
@Composable
fun ShellContent(state: ShellUiState, monitorSize: MonitorSize?, actions: ShellActions) {
    Box(Modifier.fillMaxSize()) {
        Surface(Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxSize()) {
                SidePanel(
                    selected = state.currentScreen.panelKey,
                    onNavigate = actions.onNavigate,
                    torrServerRunning = state.torrServerRunning,
                )
                Row(Modifier.weight(1f)) {
                    when (state.currentScreen) {
                        Screen.HOME -> HomeScreenContent(state, monitorSize, actions)

                        Screen.COLLECTION -> CollectionScreenContent(state, monitorSize, actions)

                        Screen.TORRENTS -> TorrentsPage()

                        Screen.SETTINGS -> SettingsMenu(
                            active = state.activeSettingsMenu,
                            currentVersion = state.currentVersion,
                            onSelect = actions.onSettingsMenuSelected,
                        )
                    }
                }
            }
        }
        state.updateNotice?.let { notice ->
            Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) { UpdateNoticeOverlay(notice, actions) }
        }
    }
    state.notices.firstOrNull()?.let { notice ->
        AlertDialog(
            onDismissRequest = actions.onNoticeDismissed,
            title = { Text(localizedText("notice")) },
            text = { Text(localizedText(notice.key)) },
            confirmButton = {
                TextButton(onClick = actions.onNoticeDismissed) { Text(localizedText("close")) }
            },
        )
    }
    state.pendingAudio?.let { request ->
        AudioChoiceDialog(
            request = request,
            onPick = { option, rememberForSeason ->
                actions.onAudioPromptEvent(PlaybackAudioPromptEvent.Picked(option, rememberForSeason))
            },
            onDismiss = { actions.onAudioPromptEvent(PlaybackAudioPromptEvent.Dismissed) },
            onRatingChange = { option, rating ->
                actions.onAudioPromptEvent(PlaybackAudioPromptEvent.Rated(option, rating))
            },
        )
    }
}

@Composable
private fun UpdateNoticeOverlay(notice: UpdateNoticeUiState, actions: ShellActions) {
    val progress = notice.progress
    val progressText = progress?.totalBytes?.let { total ->
        localizedText(
            "updateProgress",
            "downloaded" to formatSize(progress.downloadedBytes),
            "total" to formatSize(total),
        )
    }
    UpdateNotification(
        state = UpdateNotificationModel(
            version = notice.version,
            downloading = notice.downloading,
            progressFraction = progress?.fraction,
            progressText = progressText,
            errorMessage = notice.errorMessageKey?.let { localizedText(it) },
            canRetry = notice.canRetry,
        ),
        onUpdate = actions.onUpdateRequested,
        onRetry = actions.onUpdateRetryRequested,
        onDismiss = actions.onUpdateNoticeDismissed,
        onHoverChanged = actions.onUpdateNoticeHoverChanged,
    )
}

@Composable
private fun HomeScreenContent(state: ShellUiState, monitorSize: MonitorSize?, actions: ShellActions) {
    val target = state.titleTarget.takeIf { state.titleOrigin == null || state.titleOrigin == Screen.HOME }
    if (target != null) {
        TitlePageHost(
            target = target,
            monitorSize = monitorSize,
            onBack = actions.onTitleClosed,
        )
    } else {
        HomePage(
            onOpenContinue = { item -> actions.onTitleRequested(item.toTitleTarget()) },
            onOpenPopular = { title -> actions.onTitleRequested(title.toTitleTarget()) },
            searchHeader = {
                HomeSearchHost(
                    onOpenTitle = { openTarget ->
                        actions.onTitleRequested(openTarget.toTitleTarget())
                    },
                )
            },
            tasteSurvey = { TasteSurveyHost() },
        )
    }
}

@Composable
private fun CollectionScreenContent(state: ShellUiState, monitorSize: MonitorSize?, actions: ShellActions) {
    val target = state.titleTarget.takeIf { state.titleOrigin == Screen.COLLECTION }
    if (target != null) {
        TitlePageHost(
            target = target,
            monitorSize = monitorSize,
            onBack = actions.onTitleClosed,
        )
    } else {
        CollectionPage(
            onOpenTitle = { ref -> actions.onTitleRequested(ref.toTitleTarget()) },
        )
    }
}

internal fun CollectionTitleRef.toTitleTarget(): TitleOpenTarget = tmdbId?.let { id ->
    TitleOpenTarget.Tmdb(
        id = TmdbId.of(id),
        type = mediaType,
        title = name,
        releaseYear = releaseYear,
    )
} ?: TitleOpenTarget.Release(
    name = name,
    originalName = null,
    year = releaseYear,
    type = mediaType,
)

private fun ContinueWatchingItem.toTitleTarget(): TitleOpenTarget = TitleOpenTarget.Resume(
    torrentHash = torrentHash,
    filePath = filePath,
    fileName = filePath.substringAfterLast('/'),
    name = title,
    year = null,
    type = mediaType,
    season = season,
    episode = episode,
)

private fun HomePopularTitle.toTitleTarget(): TitleOpenTarget = TitleOpenTarget.Tmdb(
    id = TmdbId(id.toLong()),
    type = type,
    title = title,
    originalTitle = originalTitle,
    releaseYear = releaseYear,
)

private fun SearchOpenTarget.toTitleTarget(): TitleOpenTarget = when (this) {
    is SearchOpenTarget.Tmdb -> TitleOpenTarget.Tmdb(
        id = TmdbId(id.toLong()),
        type = type,
        title = title,
        originalTitle = originalTitle,
        releaseYear = releaseYear,
    )

    is SearchOpenTarget.Release -> TitleOpenTarget.Release(
        name = name,
        originalName = originalName,
        year = year,
        type = type,
    )
}
