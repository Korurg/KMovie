package com.github.korurg.feature.audio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.audio.domain.AudioSettingsSort
import com.github.korurg.feature.audio.ui.components.AudioSettingsSearchBar
import com.github.korurg.feature.audio.ui.components.AudioStudioAccordion
import com.github.korurg.feature.audio.ui.components.AudioStudioAddRow
import com.github.korurg.feature.audio.ui.components.AudioStudioDeleteDialog
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.settings.SettingsDivider
import com.github.korurg.ui.widgets.settings.SettingsErrorMessage
import com.github.korurg.ui.widgets.settings.SettingsPage
import com.github.korurg.ui.widgets.settings.SettingsSection
import org.koin.compose.koinInject

/** Entry point of the audio settings screen. */
@Composable
fun AudioSettingsMenu() {
    val stateHolder: AudioSettingsStateHolder = koinInject()
    val state by stateHolder.state.collectAsState()
    LaunchedEffect(stateHolder) {
        stateHolder.onScreenEntered()
    }
    var deleting by remember { mutableStateOf<AudioStudioSettingsItem?>(null) }
    val actions = remember(stateHolder) { audioSettingsActions(stateHolder) }
    val pageMessage = state.messageKey.takeIf { state.messageStudioId == null }
    SettingsPage(
        title = localizedText("audioSettings"),
        description = localizedText("audioSettingsDescription"),
    ) {
        SettingsErrorMessage(pageMessage)
        SettingsSection(title = localizedText("audioSettingsList")) {
            AudioStudioList(state, actions, onDeleteRequested = { deleting = it })
        }
    }
    deleting?.let { studio ->
        AudioStudioDeleteDialog(
            studio = studio,
            onConfirm = {
                actions.onStudioDeleted(studio.id)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun AudioStudioList(
    state: AudioSettingsUiState,
    actions: AudioSettingsActions,
    onDeleteRequested: (AudioStudioSettingsItem) -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), shape)
            .padding(12.dp),
    ) {
        AudioSettingsSearchBar(
            query = state.query,
            sort = state.sort,
            onQueryChanged = actions::onQueryChanged,
            onSortChanged = actions::onSortChanged,
        )
        SettingsDivider()
        if (state.studios.isEmpty()) {
            Text(
                text = localizedText("audioSettingsNoStudios"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        Column {
            state.studios.forEachIndexed { index, studio ->
                if (index > 0) SettingsDivider()
                key(studio.id) {
                    AudioStudioAccordion(
                        studio = studio,
                        messageKey = if (state.messageStudioId == studio.id) state.messageKey else null,
                        actions = actions,
                        onDeleteRequested = { onDeleteRequested(studio) },
                    )
                }
            }
        }
        SettingsDivider()
        Box {
            AudioStudioAddRow(onStudioAdded = actions::onStudioAdded)
        }
    }
}

private fun audioSettingsActions(stateHolder: AudioSettingsStateHolder): AudioSettingsActions =
    object : AudioSettingsActions {
        override fun onQueryChanged(query: String) = stateHolder.onQueryChanged(query)

        override fun onSortChanged(sort: AudioSettingsSort) = stateHolder.onSortChanged(sort)

        override fun onStudioAdded(name: String): Boolean = stateHolder.onStudioAdded(name)

        override fun onStudioRenamed(studioId: Long, name: String): Boolean =
            stateHolder.onStudioRenamed(studioId, name)

        override fun onRatingChanged(studioId: Long, rating: Int) = stateHolder.onRatingChanged(studioId, rating)

        override fun onAliasAdded(studioId: Long, alias: String): Boolean = stateHolder.onAliasAdded(studioId, alias)

        override fun onAliasRemoved(studioId: Long, normalizedKey: String): Boolean =
            stateHolder.onAliasRemoved(studioId, normalizedKey)

        override fun onStudioDeleted(studioId: Long): Boolean = stateHolder.onStudioDeleted(studioId)
    }
