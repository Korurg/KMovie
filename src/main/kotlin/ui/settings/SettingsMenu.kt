package com.github.korurg.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*

private enum class ActiveSettingsMenu {
    GENERAL,
    AI,
    JACKET,
    TMDB,
    TORSERVE,
    VLC,
    ABOUT,
    PROXY,
}

@Composable
fun SettingsMenu(
    language: com.github.korurg.shared.language.Language,
    onLanguageChange: (com.github.korurg.shared.language.Language) -> Unit
) {
    var activeSettingsMenu by remember { mutableStateOf(ActiveSettingsMenu.GENERAL) }

    Row(
        modifier = androidx.compose.ui.Modifier
            .fillMaxHeight()
            .fillMaxWidth()
    ) {
        SidePanel(
            onGeneralSettingsClick = { activeSettingsMenu = ActiveSettingsMenu.GENERAL },
            onAiSettingsClick = { activeSettingsMenu = ActiveSettingsMenu.AI },
            onJacketSettingsClick = { activeSettingsMenu = ActiveSettingsMenu.JACKET },
            onTmdbSettingsClick = { activeSettingsMenu = ActiveSettingsMenu.TMDB },
            onTorrServerSettingsClick = { activeSettingsMenu = ActiveSettingsMenu.TORSERVE },
            onVlcSettingsClick = { activeSettingsMenu = ActiveSettingsMenu.VLC },
            onProxySettingsClick = { activeSettingsMenu = ActiveSettingsMenu.PROXY },
            onAboutClick = { activeSettingsMenu = ActiveSettingsMenu.ABOUT },
        )
        Column(
            modifier = androidx.compose.ui.Modifier
                .fillMaxHeight()
                .weight(1f)
        ) {
            when (activeSettingsMenu) {
                ActiveSettingsMenu.GENERAL -> GeneralSettingsMenu(language, onLanguageChange)
                ActiveSettingsMenu.AI -> TODO()
                ActiveSettingsMenu.JACKET -> JacketSettingsMenu()
                ActiveSettingsMenu.TMDB -> TmdbSettingsMenu()
                ActiveSettingsMenu.TORSERVE -> TorrServerSettingsMenu()
                ActiveSettingsMenu.VLC -> VlcSettingsMenu()
                ActiveSettingsMenu.ABOUT -> AboutSettingsMenu()
                ActiveSettingsMenu.PROXY -> ProxySettingsMenu()
            }
        }
    }
}
