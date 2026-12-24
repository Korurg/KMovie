package com.github.korurg.ui.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.github.korurg.feature.ai.ui.AiSettingsMenu
import com.github.korurg.feature.audio.ui.AudioSettingsMenu
import com.github.korurg.feature.jackett.ui.JackettSettingsMenu
import com.github.korurg.feature.playback.ui.VlcSettingsMenu
import com.github.korurg.feature.proxy.ui.ProxySettingsMenu
import com.github.korurg.feature.recommendation.ui.RecommendationSettingsMenu
import com.github.korurg.feature.settings.ui.AboutSettingsMenu
import com.github.korurg.feature.settings.ui.GeneralSettingsMenu
import com.github.korurg.feature.tmdb.ui.TmdbSettingsMenu
import com.github.korurg.feature.torrserver.ui.TorrServerSettingsMenu
import com.github.korurg.feature.update.ui.UpdatesSettingsMenu

/** Settings section of the shell: navigation between the settings pages. */
@Composable
fun SettingsMenu(active: ActiveSettingsMenu, currentVersion: String, onSelect: (ActiveSettingsMenu) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(),
    ) {
        SettingsSidePanel(
            selected = active,
            onSelect = onSelect,
        )
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .weight(1f),
        ) {
            when (active) {
                ActiveSettingsMenu.GENERAL -> GeneralSettingsMenu()
                ActiveSettingsMenu.AI -> AiSettingsMenu()
                ActiveSettingsMenu.AUDIO -> AudioSettingsMenu()
                ActiveSettingsMenu.RECOMMENDATION -> RecommendationSettingsMenu()
                ActiveSettingsMenu.JACKETT -> JackettSettingsMenu()
                ActiveSettingsMenu.TMDB -> TmdbSettingsMenu()
                ActiveSettingsMenu.TORRSERVER -> TorrServerSettingsMenu()
                ActiveSettingsMenu.VLC -> VlcSettingsMenu()
                ActiveSettingsMenu.ABOUT -> AboutSettingsMenu(currentVersion)
                ActiveSettingsMenu.PROXY -> ProxySettingsMenu()
                ActiveSettingsMenu.UPDATES -> UpdatesSettingsMenu()
            }
        }
    }
}
