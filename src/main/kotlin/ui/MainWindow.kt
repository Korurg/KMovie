package com.github.korurg.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.rememberWindowState
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.shared.language.Language
import com.github.korurg.tmdb.TmdbGenreLoader
import com.github.korurg.tmdb.TmdbService
import com.github.korurg.tmdb.domain.TmdbTitle
import com.github.korurg.torrserver.TorrServerService
import com.github.korurg.torrserver.domain.TorrServerState
import com.github.korurg.ui.home.HomePage
import com.github.korurg.ui.search.SearchPage
import com.github.korurg.ui.search.SearchState
import com.github.korurg.ui.settings.SettingsMenu
import com.github.korurg.ui.sidepanel.HOME_KEY
import com.github.korurg.ui.sidepanel.SEARCH_KEY
import com.github.korurg.ui.sidepanel.SETTINGS_KEY
import com.github.korurg.ui.sidepanel.SidePanel
import com.github.korurg.ui.sidepanel.TORRENTS_KEY
import com.github.korurg.ui.tmdb.SearchSource
import com.github.korurg.ui.tmdb.TmdbState
import com.github.korurg.ui.tmdb.TitlePageState
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.ui.torrents.TorrentsPage
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

val AppColorScheme = darkColorScheme(
    primary = Color(0xFFF39C12),
    onPrimary = Color(0xFF1C2833),

    secondary = Color(0xFFBDC3C7),
    onSecondary = Color(0xFF1C2833),

    tertiary = Color(0xFFF39C12),
    onTertiary = Color(0xFF1C2833),

    background = Color(0xFF1C2833),
    onBackground = Color(0xFFECF0F1),

    surface = Color(0xFF2C3E50),
    onSurface = Color(0xFFECF0F1),

    surfaceVariant = Color(0xFF34495E),
    onSurfaceVariant = Color(0xFFBDC3C7),

    outline = Color(0xFF566573),
    outlineVariant = Color(0xFF34495E),
)

/**
 * Screens of the window. The key doubles as the side panel's selection, so a screen
 * opened from anywhere (a popular poster, for example) also moves the highlight.
 */
private enum class Screen(val panelKey: String) {
    HOME(HOME_KEY),
    SEARCH(SEARCH_KEY),
    TORRENTS(TORRENTS_KEY),
    SETTINGS(SETTINGS_KEY)
}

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

    // A change is written to the config, so the next start opens in the same
    // language; the non-composable services read it from `LanguageState`.
    fun changeLanguage(next: Language) {
        language = next
        configurationService.save(
            appConfig = configurationService.appConfig.copy(
                generalConfig = configurationService.appConfig.generalConfig.copy(language = next),
            )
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
            state = rememberWindowState(placement = WindowPlacement.Maximized)
        ) {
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

                                Screen.SEARCH -> SearchPage(state = searchState)
                                Screen.TORRENTS -> TorrentsPage()
                                Screen.SETTINGS -> SettingsMenu(
                                    language = language,
                                    onLanguageChange = ::changeLanguage)
                            }
                        }
                    }
                }
            }
        }
    }
}
