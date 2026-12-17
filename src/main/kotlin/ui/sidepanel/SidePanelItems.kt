package com.github.korurg.ui.sidepanel

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings

internal val topSidePanelItems = listOf(
    SidePanelNavItem(HOME_KEY, Icons.Default.Home, "home"),
    SidePanelNavItem(SEARCH_KEY, Icons.Default.Search, "search"),
)

internal val bottomSidePanelItems = listOf(
    SidePanelNavItem(TORRENTS_KEY, Icons.Default.CloudDownload, "torrents"),
    SidePanelNavItem(SETTINGS_KEY, Icons.Default.Settings, "settings"),
)
