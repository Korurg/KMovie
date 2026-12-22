package com.github.korurg.ui.shell

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary

internal val topSidePanelItems = listOf(
    SidePanelNavItem(HOME_KEY, Icons.Default.Home, "home"),
    SidePanelNavItem(COLLECTION_KEY, Icons.Default.VideoLibrary, "collection"),
)

internal val bottomSidePanelItems = listOf(
    SidePanelNavItem(TORRENTS_KEY, Icons.Default.CloudDownload, "torrents"),
    SidePanelNavItem(SETTINGS_KEY, Icons.Default.Settings, "settings"),
)
