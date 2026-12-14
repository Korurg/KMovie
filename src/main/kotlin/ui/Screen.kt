package com.github.korurg.ui

import com.github.korurg.ui.sidepanel.HOME_KEY
import com.github.korurg.ui.sidepanel.SEARCH_KEY
import com.github.korurg.ui.sidepanel.SETTINGS_KEY
import com.github.korurg.ui.sidepanel.TORRENTS_KEY

/**
 * Screens of the window. The key doubles as the side panel's selection, so a screen
 * opened from anywhere (a popular poster, for example) also moves the highlight.
 */
enum class Screen(val panelKey: String) {
    HOME(HOME_KEY),
    SEARCH(SEARCH_KEY),
    TORRENTS(TORRENTS_KEY),
    SETTINGS(SETTINGS_KEY),
}
