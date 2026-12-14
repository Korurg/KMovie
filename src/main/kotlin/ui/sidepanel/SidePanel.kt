package com.github.korurg.ui.sidepanel

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.common.SidePanelItem
import com.github.korurg.ui.localizedText
import com.github.korurg.ui.theme.SuccessColor

/** Keys of the navigation items; [selected] is one of them. */
const val HOME_KEY = "home"
const val SEARCH_KEY = "search"
const val TORRENTS_KEY = "torrents"
const val SETTINGS_KEY = "settings"

@Composable
fun SidePanel(
    /** Key of the screen that is open right now; the panel only reflects it. */
    selected: String,
    onSettingsClick: () -> Unit,
    onHomeClick: () -> Unit,
    onSearchClick: () -> Unit,
    onTorrentsClick: () -> Unit,
    torrServerRunning: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    val panelWidth by animateDpAsState(
        targetValue = if (expanded) 200.dp else 52.dp,
        label = "sidePanelWidth",
    )

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(panelWidth)
            .background(MaterialTheme.colorScheme.background),
        verticalArrangement = Arrangement.Bottom,
    ) {
        IconButton(onClick = { expanded = !expanded }) {
            Icon(
                imageVector = if (expanded) {
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft
                } else {
                    Icons.AutoMirrored.Filled.KeyboardArrowRight
                },
                contentDescription = localizedText("expandSidePanel"),
            )
        }

        SidePanelItem(
            Icons.Default.Home,
            localizedText("home"),
            selected = selected == HOME_KEY,
            onClick = onHomeClick,
            expanded = expanded,
        )

        SidePanelItem(
            Icons.Default.Search,
            localizedText("search"),
            selected = selected == SEARCH_KEY,
            onClick = onSearchClick,
            expanded = expanded,
        )

        // Torrents sits right above Settings: the two "services" of the app stay
        // together at the bottom, apart from navigation.
        Spacer(modifier = Modifier.weight(1f))

        SidePanelItem(
            Icons.Default.CloudDownload,
            localizedText("torrents"),
            selected = selected == TORRENTS_KEY,
            onClick = onTorrentsClick,
            expanded = expanded,
            indicator = if (torrServerRunning) SuccessColor else null,
        )

        SidePanelItem(
            Icons.Default.Settings,
            localizedText("settings"),
            selected = selected == SETTINGS_KEY,
            onClick = onSettingsClick,
            expanded = expanded,
        )
    }
}
