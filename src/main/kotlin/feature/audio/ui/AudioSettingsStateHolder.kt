package com.github.korurg.feature.audio.ui

import com.github.korurg.feature.audio.AudioStudioSettingsService
import com.github.korurg.feature.audio.AudioStudioSettingsService.Outcome
import com.github.korurg.feature.audio.domain.AudioStudioDetails
import com.github.korurg.shared.i18n.MessageKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Hoisted state and actions of the audio settings screen. */
class AudioSettingsStateHolder(private val settings: AudioStudioSettingsService) {

    private var allStudios: List<AudioStudioSettingsItem> = emptyList()

    private val _state = MutableStateFlow(AudioSettingsUiState())

    /** Current state. */
    val state: StateFlow<AudioSettingsUiState> = _state.asStateFlow()

    /** Loads the studios each time the page opens. */
    fun onScreenEntered() {
        reload(messageKey = null)
    }

    /** Filters the list by studio names and aliases. */
    fun onQueryChanged(query: String) {
        _state.update { current ->
            current.copy(
                query = query,
                studios = allStudios.arranged(query, current.sort),
            )
        }
    }

    /** Reorders the list. */
    fun onSortChanged(sort: AudioSettingsSort) {
        _state.update { current ->
            current.copy(
                sort = sort,
                studios = allStudios.arranged(current.query, sort),
            )
        }
    }

    /** Stores the priority of a studio. */
    fun onRatingChanged(studioId: Long, rating: Int) {
        if (settings.setRating(studioId, rating) == null) {
            _state.update { it.copy(messageKey = MessageKey.AUDIO_SETTINGS_NOT_FOUND) }
            return
        }
        reload(messageKey = null)
    }

    /** Creates a studio by hand. */
    fun onStudioAdded(name: String) = applyOutcome(settings.createStudio(name))

    /** Renames a studio. */
    fun onStudioRenamed(studioId: Long, name: String) = applyOutcome(settings.renameStudio(studioId, name))

    /** Adds a spelling to a studio. */
    fun onAliasAdded(studioId: Long, alias: String) = applyOutcome(settings.addAlias(studioId, alias))

    /** Removes a spelling from a studio. */
    fun onAliasRemoved(studioId: Long, normalizedKey: String) =
        applyOutcome(settings.removeAlias(studioId, normalizedKey))

    /** Deletes a studio with its aliases and preferences. */
    fun onStudioDeleted(studioId: Long) = applyOutcome(settings.deleteStudio(studioId))

    private fun applyOutcome(outcome: Outcome) {
        val message: MessageKey? = when (outcome) {
            is Outcome.Updated, is Outcome.Deleted -> null
            is Outcome.InvalidName -> MessageKey.AUDIO_SETTINGS_INVALID_NAME
            is Outcome.NameTaken -> MessageKey.AUDIO_SETTINGS_NAME_TAKEN
            is Outcome.StudioNotFound, is Outcome.AliasNotFound -> MessageKey.AUDIO_SETTINGS_NOT_FOUND
            is Outcome.ProtectedAlias -> MessageKey.AUDIO_SETTINGS_PROTECTED_ALIAS
        }
        if (message == null) {
            reload(messageKey = null)
        } else {
            _state.update { it.copy(messageKey = message) }
        }
    }

    private fun reload(messageKey: MessageKey?) {
        allStudios = settings.studioSettings().map { it.toItem() }
        _state.update { current ->
            current.copy(
                studios = allStudios.arranged(current.query, current.sort),
                messageKey = messageKey,
            )
        }
    }
}

private fun AudioStudioDetails.toItem(): AudioStudioSettingsItem = AudioStudioSettingsItem(
    id = id,
    name = name,
    rating = rating,
    aliases = aliases.map { alias ->
        AudioStudioAliasItem(
            alias = alias.alias,
            normalizedKey = alias.normalizedKey,
            removable = alias.removable,
        )
    },
)

private fun List<AudioStudioSettingsItem>.arranged(
    query: String,
    sort: AudioSettingsSort,
): List<AudioStudioSettingsItem> {
    val needle = query.trim().lowercase()
    val filtered = if (needle.isEmpty()) {
        this
    } else {
        filter { item ->
            item.name.lowercase().contains(needle) ||
                item.aliases.any { it.alias.lowercase().contains(needle) }
        }
    }
    return when (sort) {
        AudioSettingsSort.RATING -> filtered.sortedWith(
            compareByDescending<AudioStudioSettingsItem> { it.rating }.thenBy { it.name.lowercase() },
        )

        AudioSettingsSort.NAME -> filtered.sortedWith(
            compareBy<AudioStudioSettingsItem> { it.name.lowercase() }.thenByDescending { it.rating },
        )
    }
}
