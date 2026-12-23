package com.github.korurg.feature.audio

import com.github.korurg.database.AudioStudioRepository
import com.github.korurg.database.domain.application.AudioStudioAliasesRecord
import com.github.korurg.database.domain.application.AudioStudioRecord
import com.github.korurg.feature.audio.domain.AudioAliasDetails
import com.github.korurg.feature.audio.domain.AudioStudioDetails
import com.github.korurg.shared.audio.isGenericAudioName
import com.github.korurg.shared.audio.normalizeAudioName
import io.github.oshai.kotlinlogging.KotlinLogging

private val logger = KotlinLogging.logger {}

/**
 * Manual edits of dubbing studios from the settings page.
 *
 * The service keeps the name rules of the picker: names normalize the same way
 * and one normalized key belongs to one studio at most, so a manual alias never
 * steals a spelling another studio owns.
 */
class AudioStudioSettingsService(private val studios: AudioStudioRepository) {

    /** Outcome of an edit on the studio settings page. */
    sealed interface Outcome {
        /** Studio with its aliases after the edit. */
        data class Updated(
            /** Studio and every spelling it now has. */
            val studio: AudioStudioDetails,
        ) : Outcome

        /** Studio was removed with its aliases and preferences. */
        data class Deleted(
            /** Identifier of the removed studio. */
            val studioId: Long,
        ) : Outcome

        /** The name is blank or carries no studio. */
        data object InvalidName : Outcome

        /** Another alias (or another studio) already owns the normalized name. */
        data object NameTaken : Outcome

        /** The studio is gone by the time the edit runs. */
        data object StudioNotFound : Outcome

        /** The alias is not on this studio. */
        data object AliasNotFound : Outcome

        /** The canonical name alias cannot be removed. */
        data object ProtectedAlias : Outcome
    }

    /** Every studio with its aliases, most wanted first. */
    fun studioSettings(): List<AudioStudioDetails> = studios.allWithAliases().map { it.toDetails() }

    /** Every known studio, most wanted first. */
    fun studios(): List<AudioStudioRecord> = studios.all()

    /** Creates a studio by hand. */
    fun createStudio(name: String): Outcome {
        val trimmed = name.trim()
        if (isGenericAudioName(trimmed)) return Outcome.InvalidName
        val key = normalizeAudioName(trimmed)
        if (studios.findByNormalizedKey(key) != null) return Outcome.NameTaken
        val created = studios.createStudio(canonicalName = trimmed, normalizedKey = key)
        logger.debug { "audio: created studio \"$trimmed\"" }
        return Outcome.Updated(requireStudio(created.id))
    }

    /** Renames a studio; the new name becomes its alias and old spellings stay. */
    fun renameStudio(studioId: Long, name: String): Outcome {
        val trimmed = name.trim()
        if (isGenericAudioName(trimmed)) return Outcome.InvalidName
        studios.findById(studioId) ?: return Outcome.StudioNotFound
        val key = normalizeAudioName(trimmed)
        val owner = studios.findByNormalizedKey(key)
        if (owner != null && owner.id != studioId) return Outcome.NameTaken
        studios.renameStudio(studioId, trimmed) ?: return Outcome.StudioNotFound
        studios.addAlias(studioId, trimmed, key)
        logger.debug { "audio: renamed studio $studioId to \"$trimmed\"" }
        return Outcome.Updated(requireStudio(studioId))
    }

    /** Adds a spelling to a studio, refusing a key another studio owns. */
    fun addAlias(studioId: Long, alias: String): Outcome {
        val trimmed = alias.trim()
        if (isGenericAudioName(trimmed)) return Outcome.InvalidName
        studios.findById(studioId) ?: return Outcome.StudioNotFound
        val key = normalizeAudioName(trimmed)
        if (studios.findByNormalizedKey(key) != null) return Outcome.NameTaken
        studios.addAlias(studioId, trimmed, key)
        logger.debug { "audio: added alias \"$trimmed\" to studio $studioId" }
        return Outcome.Updated(requireStudio(studioId))
    }

    /** Removes one alias; the canonical spelling stays. */
    fun removeAlias(studioId: Long, normalizedKey: String): Outcome {
        val studio = studios.findById(studioId) ?: return Outcome.StudioNotFound
        val owner = studios.findByNormalizedKey(normalizedKey) ?: return Outcome.AliasNotFound
        if (owner.id != studioId) return Outcome.AliasNotFound
        if (normalizedKey == normalizeAudioName(studio.canonicalName)) return Outcome.ProtectedAlias
        if (!studios.deleteAlias(studioId, normalizedKey)) return Outcome.AliasNotFound
        logger.debug { "audio: removed alias \"$normalizedKey\" from studio $studioId" }
        return Outcome.Updated(requireStudio(studioId))
    }

    /** Deletes a studio with its aliases and remembered preferences. */
    fun deleteStudio(studioId: Long): Outcome {
        studios.findById(studioId) ?: return Outcome.StudioNotFound
        studios.deleteStudio(studioId)
        logger.debug { "audio: deleted studio $studioId" }
        return Outcome.Deleted(studioId)
    }

    /** Stores the global priority of a studio, 1 (last resort) to 5 (most wanted). */
    fun setRating(studioId: Long, rating: Int): AudioStudioRecord? = studios.setRating(studioId, rating)

    private fun requireStudio(studioId: Long): AudioStudioDetails {
        val studio = checkNotNull(studios.findById(studioId))
        val aliases = studios.allAliases()
            .filter { it.studioId == studioId }
            .sortedBy { it.alias.lowercase() }
        return AudioStudioAliasesRecord(studio, aliases).toDetails()
    }

    private fun AudioStudioAliasesRecord.toDetails(): AudioStudioDetails {
        val canonicalKey = normalizeAudioName(studio.canonicalName)
        return AudioStudioDetails(
            id = studio.id,
            name = studio.canonicalName,
            rating = studio.rating,
            aliases = aliases.map { alias ->
                AudioAliasDetails(
                    alias = alias.alias,
                    normalizedKey = alias.normalizedKey,
                    removable = alias.normalizedKey != canonicalKey,
                )
            },
        )
    }
}
