package com.github.korurg.feature.taste.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.github.korurg.ui.i18n.LocalLanguage
import org.koin.compose.koinInject

/**
 * Entry point of the taste survey card on the home screen.
 *
 * The host wires the holder to the stateless card and reloads statement texts when
 * the application language changes.
 */
@Composable
fun TasteSurveyHost(stateHolder: TasteSurveyStateHolder = koinInject()) {
    val state by stateHolder.state.collectAsState()
    val language = LocalLanguage.current
    var firstLanguage by remember(stateHolder) { mutableStateOf(true) }
    DisposableEffect(stateHolder) {
        stateHolder.onScreenEntered()
        onDispose { stateHolder.onScreenExited() }
    }
    LaunchedEffect(language) {
        if (firstLanguage) {
            firstLanguage = false
        } else {
            stateHolder.onLanguageChanged()
        }
    }
    TasteSurveyCard(
        state = state,
        onStatementClick = stateHolder::onStatementToggled,
        onRatingSelected = stateHolder::onRatingSelected,
    )
}
