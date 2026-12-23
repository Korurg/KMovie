package com.github.korurg.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.CardColor
import com.github.korurg.ui.widgets.SidePanelItem
import com.github.korurg.ui.widgets.SidePanelItemModel

private val navItems = listOf(
    SettingsNavItem(ActiveSettingsMenu.GENERAL, Icons.Default.Settings, "generalSettings"),
    SettingsNavItem(ActiveSettingsMenu.AUDIO, Icons.Default.Mic, "audioSettings"),
    SettingsNavItem(ActiveSettingsMenu.AI, Icons.Default.DeveloperBoard, "aiSettings"),
    SettingsNavItem(ActiveSettingsMenu.RECOMMENDATION, Icons.Default.Speed, "recommendationSettings"),
    SettingsNavItem(ActiveSettingsMenu.JACKETT, Icons.Default.Dns, "jackettSettings"),
    SettingsNavItem(ActiveSettingsMenu.TMDB, Icons.Default.LocalMovies, "tmdbSettings"),
    SettingsNavItem(ActiveSettingsMenu.TORRSERVER, Icons.Default.CloudDownload, "torrServerSettings"),
    SettingsNavItem(ActiveSettingsMenu.VLC, Icons.Default.PlayCircle, "vlcSettings"),
    SettingsNavItem(ActiveSettingsMenu.PROXY, Icons.Default.Language, "proxySettings"),
    SettingsNavItem(ActiveSettingsMenu.UPDATES, Icons.Default.Refresh, "updatesSettings"),
)

/**
 * Navigation of the settings screen.
 *
 * [selected] is passed in, not remembered here: the screen already owns which page is
 * open, and a second copy of that fact was only kept in step by every click writing to
 * both places.
 */
@Composable
fun SettingsSidePanel(selected: ActiveSettingsMenu, onSelect: (ActiveSettingsMenu) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(200.dp)
            .background(CardColor),
    ) {
        Text(
            text = localizedText("settings"),
            modifier = Modifier.absolutePadding(16.dp, 16.dp, 16.dp, 16.dp),
            style = MaterialTheme.typography.headlineSmall,
        )
        navItems.forEach { item ->
            SidePanelItem(
                model = SidePanelItemModel(item.icon, localizedText(item.labelKey)),
                selected = selected == item.menu,
                onClick = { onSelect(item.menu) },
            )
        }
        // About sits last: it is reference material, not a setting.
        Spacer(Modifier.weight(1f))
        SidePanelItem(
            model = SidePanelItemModel(Icons.Default.Info, localizedText("aboutSettings")),
            selected = selected == ActiveSettingsMenu.ABOUT,
            onClick = { onSelect(ActiveSettingsMenu.ABOUT) },
        )
    }
}
