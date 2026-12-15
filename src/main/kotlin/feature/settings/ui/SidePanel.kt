package com.github.korurg.feature.settings.ui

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
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.common.SidePanelItem
import com.github.korurg.ui.localizedText
import com.github.korurg.ui.theme.CardColor

/**
 * Navigation of the settings screen.
 *
 * [selected] is passed in, not remembered here: the screen already owns which page is
 * open, and a second copy of that fact was only kept in step by every click writing to
 * both places.
 */
@Composable
fun SidePanel(
    selected: ActiveSettingsMenu,
    onGeneralSettingsClick: () -> Unit,
    onAiSettingsClick: () -> Unit,
    onRecommendationSettingsClick: () -> Unit,
    onJackettSettingsClick: () -> Unit,
    onTmdbSettingsClick: () -> Unit,
    onTorrServerSettingsClick: () -> Unit,
    onVlcSettingsClick: () -> Unit,
    onProxySettingsClick: () -> Unit,
    onAboutClick: () -> Unit,
) {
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

        SidePanelItem(
            imageVector = Icons.Default.Settings,
            contentDescription = localizedText("generalSettings"),
            selected = selected == ActiveSettingsMenu.GENERAL,
            onClick = onGeneralSettingsClick,
        )
        SidePanelItem(
            imageVector = Icons.Default.DeveloperBoard,
            contentDescription = localizedText("aiSettings"),
            selected = selected == ActiveSettingsMenu.AI,
            onClick = onAiSettingsClick,
        )
        SidePanelItem(
            imageVector = Icons.Default.Speed,
            contentDescription = localizedText("recommendationSettings"),
            selected = selected == ActiveSettingsMenu.RECOMMENDATION,
            onClick = onRecommendationSettingsClick,
        )
        SidePanelItem(
            imageVector = Icons.Default.Dns,
            contentDescription = localizedText("jackettSettings"),
            selected = selected == ActiveSettingsMenu.JACKETT,
            onClick = onJackettSettingsClick,
        )
        SidePanelItem(
            imageVector = Icons.Default.LocalMovies,
            contentDescription = localizedText("tmdbSettings"),
            selected = selected == ActiveSettingsMenu.TMDB,
            onClick = onTmdbSettingsClick,
        )
        SidePanelItem(
            imageVector = Icons.Default.CloudDownload,
            contentDescription = localizedText("torrServerSettings"),
            selected = selected == ActiveSettingsMenu.TORRSERVER,
            onClick = onTorrServerSettingsClick,
        )
        SidePanelItem(
            imageVector = Icons.Default.PlayCircle,
            contentDescription = localizedText("vlcSettings"),
            selected = selected == ActiveSettingsMenu.VLC,
            onClick = onVlcSettingsClick,
        )

        SidePanelItem(
            imageVector = Icons.Default.Language,
            contentDescription = localizedText("proxySettings"),
            selected = selected == ActiveSettingsMenu.PROXY,
            onClick = onProxySettingsClick,
        )

        // About sits last: it is reference material, not a setting.
        Spacer(Modifier.weight(1f))

        SidePanelItem(
            imageVector = Icons.Default.Info,
            contentDescription = localizedText("aboutSettings"),
            selected = selected == ActiveSettingsMenu.ABOUT,
            onClick = onAboutClick,
        )
    }
}
