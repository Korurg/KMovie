package com.github.korurg.feature.audio.ui

import com.github.korurg.feature.audio.AudioStudioSettingsService
import com.github.korurg.feature.audio.AudioStudioSettingsService.Outcome
import com.github.korurg.feature.audio.domain.AudioSettingsSort
import com.github.korurg.feature.audio.domain.AudioStudioDetails
import com.github.korurg.feature.audio.domain.arrangeAudioStudios
import com.github.korurg.shared.i18n.MessageKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Hoisted state and actions of the audio settings screen. */
class AudioSettingsStateHolder(private val settings: AudioStudioSettingsService) {

    private var allStudios: List<AudioStudioDetails> = emptyList()

    private val _state = MutableStateFlow(AudioSettingsUiState())

    /** Current state. */
    val state: StateFlow<AudioSettingsUiState> = _state.asStateFlow()

    /** Loads the studios each time the page opens. */
    fun onScreenEntered() {
        reload()
    }

    /** Filters the list by studio names and aliases. */
    fun onQueryChanged(query: String) {
        _state.update { current ->
            current.copy(
                query = query,
                studios = allStudios.arrangeAudioStudios(query, current.sort).map { it.toItem() },
            )
        }
    }

    /** Reorders the list. */
    fun onSortChanged(sort: AudioSettingsSort) {
        _state.update { current ->
            current.copy(
                sort = sort,
                studios = allStudios.arrangeAudioStudios(current.query, sort).map { it.toItem() },
            )
        }
    }

    /** Stores the priority of a studio. */
    fun onRatingChanged(studioId: Long, rating: Int) {
        if (settings.setRating(studioId, rating) == null) {
            _state.update {
                it.copy(
                    messageKey = MessageKey.AUDIO_SETTINGS_NOT_FOUND,
                    messageStudioId = studioId,
                )
            }
            return
        }
        reload()
    }

    /** Creates a studio by hand; returns whether the edit succeeded. */
    fun onStudioAdded(name: String): Boolean = applyOutcome(settings.createStudio(name), studioId = null)

    /** Renames a studio; returns whether the edit succeeded. */
    fun onStudioRenamed(studioId: Long, name: String): Boolean =
        applyOutcome(settings.renameStudio(studioId, name), studioId)

    /** Adds a spelling to a studio; returns whether the edit succeeded. */
    fun onAliasAdded(studioId: Long, alias: String): Boolean =
        applyOutcome(settings.addAlias(studioId, alias), studioId)

    /** Removes a spelling from a studio; returns whether the edit succeeded. */
    fun onAliasRemoved(studioId: Long, normalizedKey: String): Boolean =
        applyOutcome(settings.removeAlias(studioId, normalizedKey), studioId)

    /** Deletes a studio with its aliases and preferences; returns whether the edit succeeded. */
    fun onStudioDeleted(studioId: Long): Boolean = applyOutcome(settings.deleteStudio(studioId), studioId)

    private fun applyOutcome(outcome: Outcome, studioId: Long?): Boolean {
        val message: MessageKey? = when (outcome) {
            is Outcome.Updated, is Outcome.Deleted -> null
            is Outcome.InvalidName -> MessageKey.AUDIO_SETTINGS_INVALID_NAME
            is Outcome.NameTaken -> MessageKey.AUDIO_SETTINGS_NAME_TAKEN
            is Outcome.StudioNotFound, is Outcome.AliasNotFound -> MessageKey.AUDIO_SETTINGS_NOT_FOUND
            is Outcome.ProtectedAlias -> MessageKey.AUDIO_SETTINGS_PROTECTED_ALIAS
        }
        if (message == null) {
            reload()
            return true
        }
        _state.update { it.copy(messageKey = message, messageStudioId = studioId) }
        return false
    }

    private fun reload() {
        allStudios = settings.studioSettings()
        _state.update { current ->
            current.copy(
                studios = allStudios.arrangeAudioStudios(current.query, current.sort).map { it.toItem() },
                messageKey = null,
                messageStudioId = null,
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
