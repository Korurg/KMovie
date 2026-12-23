package com.github.korurg.ui.shell

import com.github.korurg.feature.playback.domain.PlaybackAudioPromptEvent
import com.github.korurg.feature.title.domain.TitleOpenTarget

/** Navigation and notification callbacks the shell layout forwards. */
data class ShellActions(
    /** Side panel navigation by key. */
    val onNavigate: (String) -> Unit,
    /** Opens the title card. */
    val onTitleRequested: (TitleOpenTarget) -> Unit,
    /** Closes the title card. */
    val onTitleClosed: () -> Unit,
    /** Selects a settings page. */
    val onSettingsMenuSelected: (ActiveSettingsMenu) -> Unit,
    /** Dismisses the oldest notice. */
    val onNoticeDismissed: () -> Unit,
    /** Starts the available update from the update card. */
    val onUpdateRequested: () -> Unit,
    /** Retries the failed update step from the update card. */
    val onUpdateRetryRequested: () -> Unit,
    /** Hides the update card's version until the next launch. */
    val onUpdateNoticeDismissed: () -> Unit,
    /** Pauses or resumes the update card's auto-hide timer. */
    val onUpdateNoticeHoverChanged: (Boolean) -> Unit,
    /** Handles a user action in the post-start dubbing dialog. */
    val onAudioPromptEvent: (PlaybackAudioPromptEvent) -> Unit,
)
