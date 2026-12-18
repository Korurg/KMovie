package com.github.korurg.feature.search.ui

import androidx.compose.runtime.Composable
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.audio.ui.AudioPicker
import com.github.korurg.feature.audio.ui.AudioPickerDialogHost
import com.github.korurg.feature.recommendation.domain.MonitorSize
import com.github.korurg.feature.title.ui.TitlePageHost
import com.github.korurg.feature.title.ui.TitlePageState
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

private val logger = KotlinLogging.logger {}

@Composable
internal fun SearchTitleOverlay(titlePage: TitlePageState, monitorSize: MonitorSize?) {
    TitlePageHost(
        state = titlePage,
        monitorSize = monitorSize,
        onBack = {
            // Back is one step: the card closes and the search screen itself
            // appears with its query, filters and scroll intact. Which screen the
            // card was opened from does not matter — it lives on search.
            titlePage.reset()
        },
    )
}

@Composable
internal fun SearchAudioPicker(
    audioPicker: AudioPicker,
    actions: SearchPageActions,
    state: SearchState,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    val audioService: AudioService = koinInject()
    AudioPickerDialogHost(
        picker = audioPicker,
        onRatingChange = { option, rating ->
            val updated = withContext(ioDispatcher) {
                runCatching { audioService.rate(option, rating) }
                    .onFailure { logger.error(it) { "audio: cannot save the audio rating" } }
                val result = actions.currentAudioResult ?: return@withContext emptyList()
                runCatching { audioService.optionsFor(result) }
                    .onFailure { logger.error(it) { "audio: cannot read the audio options" } }
                    .getOrDefault(emptyList())
            }
            state.rankingRevision++
            updated
        },
    )
}
