package com.github.korurg.ui.shell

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
)
