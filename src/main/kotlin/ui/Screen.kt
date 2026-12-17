package com.github.korurg.ui

import com.github.korurg.ui.sidepanel.HOME_KEY
import com.github.korurg.ui.sidepanel.SEARCH_KEY
import com.github.korurg.ui.sidepanel.SETTINGS_KEY
import com.github.korurg.ui.sidepanel.TORRENTS_KEY

/**
 * Screens of the window. The key doubles as the side panel's selection, so a screen
 * opened from anywhere (a popular poster, for example) also moves the highlight.
 */
enum class Screen(
    /** Panel key screen. */
    val panelKey: String,
) {
    /** Home screen. */
    HOME(HOME_KEY),

    /** Search screen. */
    SEARCH(SEARCH_KEY),

    /** Torrents screen. */
    TORRENTS(TORRENTS_KEY),

    /** Settings screen. */
    SETTINGS(SETTINGS_KEY),
}
