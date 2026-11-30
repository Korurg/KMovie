package com.github.korurg.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.localizedText


@Composable
fun SidePanel(
    onGeneralSettingsClick: () -> Unit,
    onAiSettingsClick: () -> Unit,
    onJacketSettingsClick: () -> Unit,
    onTmdbSettingsClick: () -> Unit,
    onTorrServerSettingsClick: () -> Unit,
    onVlcSettingsClick: () -> Unit,
    onProxySettingsClick: () -> Unit,
    onAboutClick: () -> Unit,
) {
    var selectedButton by remember { mutableStateOf("generalSettings") }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(200.dp)
            .background(Color(0xFF243342))
    ) {

        Text(
            text = localizedText("settings"),
            modifier = Modifier.absolutePadding(16.dp, 16.dp, 16.dp, 16.dp),
            style = MaterialTheme.typography.headlineSmall
        )

        SidePanelButton(
            imageVector = Icons.Default.Settings,
            contentDescription = localizedText("generalSettings"),
            selected = selectedButton == "generalSettings",
            onClick = {
                selectedButton = "generalSettings"
                onGeneralSettingsClick()
            }
        )
        SidePanelButton(
            imageVector = Icons.Default.DeveloperBoard,
            contentDescription = localizedText("aiSettings"),
            selected = selectedButton == "aiSettings",
            onClick = {
                selectedButton = "aiSettings"
                onAiSettingsClick()
            }
        )
        SidePanelButton(
            imageVector = Icons.Default.Dns,
            contentDescription = localizedText("jackettSettings"),
            selected = selectedButton == "jackettSettings",
            onClick = {
                selectedButton = "jackettSettings"
                onJacketSettingsClick()
            }
        )
        SidePanelButton(
            imageVector = Icons.Default.LocalMovies,
            contentDescription = localizedText("tmdbSettings"),
            selected = selectedButton == "tmdbSettings",
            onClick = {
                selectedButton = "tmdbSettings"
                onTmdbSettingsClick()
            }
        )
        SidePanelButton(
            imageVector = Icons.Default.CloudDownload,
            contentDescription = localizedText("torrServerSettings"),
            selected = selectedButton == "torrServerSettings",
            onClick = {
                selectedButton = "torrServerSettings"
                onTorrServerSettingsClick()
            }
        )
        SidePanelButton(
            imageVector = Icons.Default.PlayCircle,
            contentDescription = localizedText("vlcSettings"),
            selected = selectedButton == "vlcSettings",
            onClick = {
                selectedButton = "vlcSettings"
                onVlcSettingsClick()
            }
        )

        SidePanelButton(
            imageVector = Icons.Default.Language,
            contentDescription = localizedText("proxySettings"),
            selected = selectedButton == "proxySettings",
            onClick = {
                selectedButton = "proxySettings"
                onProxySettingsClick()
            }
        )

        // About sits last: it is reference material, not a setting.
        Spacer(Modifier.weight(1f))

        SidePanelButton(
            imageVector = Icons.Default.Info,
            contentDescription = localizedText("aboutSettings"),
            selected = selectedButton == "aboutSettings",
            onClick = {
                selectedButton = "aboutSettings"
                onAboutClick()
            }
        )
    }

}
