package com.github.korurg.ui.shell

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.rememberWindowState
import com.github.korurg.ui.i18n.LocalLanguage
import com.github.korurg.ui.theme.AppColorScheme
import com.github.korurg.ui.widgets.LocalPosterImageStore
import com.github.korurg.ui.widgets.PosterImageStore
import com.github.korurg.ui.window.rememberMonitorSize
import org.koin.compose.koinInject

/** Application window entry point. */
@Composable
fun MainWindow(onCloseRequest: () -> Unit) {
    val stateHolder: ShellStateHolder = koinInject()
    val posterStore: PosterImageStore = koinInject()
    val state by stateHolder.state.collectAsState()
    val windowState = rememberWindowState(placement = WindowPlacement.Maximized)
    LaunchedEffect(state.restartPending) {
        if (state.restartPending) onCloseRequest()
    }
    val actions = remember(stateHolder) {
        ShellActions(
            onNavigate = stateHolder::onNavigate,
            onTitleRequested = stateHolder::onTitleRequested,
            onTitleClosed = stateHolder::onTitleClosed,
            onSettingsMenuSelected = stateHolder::onSettingsMenuSelected,
            onNoticeDismissed = stateHolder::onNoticeDismissed,
            onUpdateRequested = stateHolder::onUpdateRequested,
            onUpdateRetryRequested = stateHolder::onUpdateRetryRequested,
            onUpdateNoticeDismissed = stateHolder::onUpdateNoticeDismissed,
            onUpdateNoticeHoverChanged = stateHolder::onUpdateNoticeHoverChanged,
            onAudioPromptEvent = stateHolder::onAudioPromptEvent,
        )
    }

    CompositionLocalProvider(
        LocalLanguage provides state.language,
        LocalPosterImageStore provides posterStore,
    ) {
        Window(
            onCloseRequest = onCloseRequest,
            title = "KMovie",
            state = windowState,
        ) {
            val monitorSize = rememberMonitorSize(window)
            MaterialTheme(colorScheme = AppColorScheme) {
                ShellContent(
                    state = state,
                    monitorSize = monitorSize,
                    actions = actions,
                )
            }
        }
    }
}
