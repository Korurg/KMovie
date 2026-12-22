package com.github.korurg.ui.shell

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

    /** Collection screen. */
    COLLECTION(COLLECTION_KEY),

    /** Torrents screen. */
    TORRENTS(TORRENTS_KEY),

    /** Settings screen. */
    SETTINGS(SETTINGS_KEY),
}
