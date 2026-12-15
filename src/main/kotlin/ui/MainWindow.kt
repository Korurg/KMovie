package com.github.korurg.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.rememberWindowState
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.home.ui.HomePage
import com.github.korurg.feature.search.ui.SearchPage
import com.github.korurg.feature.search.ui.SearchState
import com.github.korurg.feature.settings.ui.SettingsMenu
import com.github.korurg.feature.title.ui.SearchSource
import com.github.korurg.feature.title.ui.TitlePageState
import com.github.korurg.feature.title.ui.TmdbState
import com.github.korurg.feature.tmdb.TmdbGenreLoader
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.feature.torrents.ui.TorrentsPage
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.language.LanguageState
import com.github.korurg.ui.sidepanel.SidePanel
import com.github.korurg.ui.theme.AppColorScheme
import org.koin.compose.koinInject

@Composable
fun MainWindow(onCloseRequest: () -> Unit) {
    // Hoisted out of the screens so their state survives switching: query, filters,
    // loaded results, the open detail view, scroll position and popular rails.
    val configurationService: ConfigurationService = koinInject()
    // Seeded from the config: the language is a preference, not a session value.
    var language by remember { mutableStateOf(configurationService.appConfig.generalConfig.language) }
    var currentScreen by remember { mutableStateOf(Screen.HOME) }
    val searchState: SearchState = koinInject()
    val tmdbState: TmdbState = koinInject()
    val tmdbService: TmdbService = koinInject()
    val titlePage: TitlePageState = koinInject()
    val genreLoader: TmdbGenreLoader = koinInject()
    val languageState: LanguageState = koinInject()
    val torrServer: TorrServerService = koinInject()
    val torrServerState by torrServer.state.collectAsState()
    val scope = rememberCoroutineScope()
    val windowState = rememberWindowState(placement = WindowPlacement.Maximized)

    // A change is written to the config, so the next start opens in the same
    // language; the non-composable services read it from `LanguageState`.
    fun changeLanguage(next: Language) {
        language = next
        configurationService.save(
            appConfig = configurationService.appConfig.copy(
                generalConfig = configurationService.appConfig.generalConfig.copy(language = next),
            ),
        )
    }

    // Non-composable services read the language from here; TMDB needs it for every
    // request, so a language change must reach it without a restart. This also runs
    // once on start, seeding the persisted language into the services.
    LaunchedEffect(language) {
        languageState.language = language
    }

    // A fresh key needs its genre catalog; an already loaded one is kept.
    LaunchedEffect(Unit) {
        genreLoader.refreshInBackground()
    }

    CompositionLocalProvider(LocalLanguage provides language) {
        Window(
            onCloseRequest = onCloseRequest,
            title = "KMovie",
            state = windowState,
        ) {
            // The display the window sits on, in physical pixels; it follows the window
            // to another monitor and does not depend on window size.
            val monitorSize = rememberMonitorSize(window)
            MaterialTheme(colorScheme = AppColorScheme) {
                Surface {
                    Row(modifier = Modifier.fillMaxSize()) {
                        SidePanel(
                            selected = currentScreen.panelKey,
                            onSettingsClick = { currentScreen = Screen.SETTINGS },
                            onHomeClick = { currentScreen = Screen.HOME },
                            onSearchClick = { currentScreen = Screen.SEARCH },
                            onTorrentsClick = { currentScreen = Screen.TORRENTS },
                            torrServerRunning = torrServerState is TorrServerState.Running,
                        )
                        Row(Modifier.weight(1f)) {
                            when (currentScreen) {
                                Screen.HOME -> HomePage(
                                    onOpenContinue = { currentScreen = Screen.SEARCH },
                                    onOpenTmdbTitle = { title: TmdbTitle ->
                                        tmdbState.source = SearchSource.TMDB
                                        titlePage.open(
                                            TitleTarget.Tmdb(
                                                id = title.id,
                                                type = title.type,
                                                title = title.title,
                                                originalTitle = title.originalTitle,
                                                releaseYear = title.releaseYear,
                                            ),
                                        )
                                        currentScreen = Screen.SEARCH
                                    },
                                )

                                Screen.SEARCH -> SearchPage(state = searchState, monitorSize = monitorSize)
                                Screen.TORRENTS -> TorrentsPage()
                                Screen.SETTINGS -> SettingsMenu(
                                    language = language,
                                    onLanguageChange = ::changeLanguage,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
