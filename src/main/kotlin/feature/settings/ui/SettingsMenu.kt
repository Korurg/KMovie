package com.github.korurg.feature.settings.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.github.korurg.feature.jackett.ui.JackettSettingsMenu
import com.github.korurg.feature.playback.ui.VlcSettingsMenu
import com.github.korurg.feature.proxy.ui.ProxySettingsMenu
import com.github.korurg.feature.tmdb.ui.TmdbSettingsMenu
import com.github.korurg.feature.torrserver.ui.TorrServerSettingsMenu
import com.github.korurg.shared.language.Language

/** Settings pages; the side panel highlights the selected one. */
enum class ActiveSettingsMenu {
    GENERAL,
    AI,
    RECOMMENDATION,
    JACKETT,
    TMDB,
    TORRSERVER,
    VLC,
    ABOUT,
    PROXY,
}

@Composable
fun SettingsMenu(
    language: Language,
    onLanguageChange: (Language) -> Unit,
) {
    var activeSettingsMenu by remember { mutableStateOf(ActiveSettingsMenu.GENERAL) }

    Row(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(),
    ) {
        SidePanel(
            selected = activeSettingsMenu,
            onGeneralSettingsClick = { activeSettingsMenu = ActiveSettingsMenu.GENERAL },
            onAiSettingsClick = { activeSettingsMenu = ActiveSettingsMenu.AI },
            onRecommendationSettingsClick = { activeSettingsMenu = ActiveSettingsMenu.RECOMMENDATION },
            onJackettSettingsClick = { activeSettingsMenu = ActiveSettingsMenu.JACKETT },
            onTmdbSettingsClick = { activeSettingsMenu = ActiveSettingsMenu.TMDB },
            onTorrServerSettingsClick = { activeSettingsMenu = ActiveSettingsMenu.TORRSERVER },
            onVlcSettingsClick = { activeSettingsMenu = ActiveSettingsMenu.VLC },
            onProxySettingsClick = { activeSettingsMenu = ActiveSettingsMenu.PROXY },
            onAboutClick = { activeSettingsMenu = ActiveSettingsMenu.ABOUT },
        )
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .weight(1f),
        ) {
            when (activeSettingsMenu) {
                ActiveSettingsMenu.GENERAL -> GeneralSettingsMenu(language, onLanguageChange)
                ActiveSettingsMenu.AI -> GeneralSettingsMenu(language, onLanguageChange)
                ActiveSettingsMenu.RECOMMENDATION -> RecommendationSettingsMenu()
                ActiveSettingsMenu.JACKETT -> JackettSettingsMenu()
                ActiveSettingsMenu.TMDB -> TmdbSettingsMenu()
                ActiveSettingsMenu.TORRSERVER -> TorrServerSettingsMenu()
                ActiveSettingsMenu.VLC -> VlcSettingsMenu()
                ActiveSettingsMenu.ABOUT -> AboutSettingsMenu()
                ActiveSettingsMenu.PROXY -> ProxySettingsMenu()
            }
        }
    }
}
