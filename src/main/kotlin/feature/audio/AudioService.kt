package com.github.korurg.feature.audio

import com.github.korurg.database.AudioStudioRepository
import com.github.korurg.database.TitleAudioPreferenceRepository
import com.github.korurg.database.entity.AudioStudio
import com.github.korurg.feature.audio.domain.AudioOption
import com.github.korurg.jackett.domain.SearchResult

/**
 * Dubbing studios, their aliases and what to prefer.
 *
 * Studios are learned from wherever their name was seen — the tracker's voice
 * list, a probe track title, a VLC stream description — and each new spelling
 * becomes an alias of the studio it matched. Browsing a search result never
 * writes: [optionsFor] resolves without creating, and the row appears only when
 * the user actually picks the option (or playback remembers a stream).
 *
 * All calls are blocking; callers run them on `Dispatchers.IO`.
 */
class AudioService(
    private val studios: AudioStudioRepository,
    private val preferences: TitleAudioPreferenceRepository,
) {

    /**
     * The studio a name belongs to, learning the new spelling as its alias.
     *
     * Returns null for a blank or generic name, which carries no studio.
     */
    fun ensureStudio(name: String): AudioStudio? {
        if (isGenericAudioName(name)) return null
        return resolve(name) ?: studios.createStudio(
            canonicalName = name.trim(),
            normalizedKey = normalizeAudioName(name),
        )
    }

    /** The studio a name resolves to, without creating anything. */
    fun resolve(name: String): AudioStudio? {
        val key = normalizeAudioName(name)
        if (key.isEmpty()) return null
        studios.findByNormalizedKey(key)?.let { return it }
        return studios.allAliases().firstOrNull { namesMatch(it.normalizedKey, key) }
            ?.let {
                studios.addAlias(it.studio.id, name.trim(), key)
                studios.findById(it.studio.id)
            }
    }

    /**
     * The choice from one search result, for the picker at the first watch.
     *
     * Probe tracks come first, because they carry the audio track order VLC
     * needs; the tracker's voice list only fills the gaps. The same studio under
     * two spellings collapses to one option.
     */
    fun optionsFor(result: SearchResult): List<AudioOption> {
        val byKey = LinkedHashMap<String, AudioOption>()
        result.audioTracks.forEachIndexed { index, track ->
            val raw = track.title ?: track.language ?: return@forEachIndexed
            addCandidate(byKey, raw, index)
        }
        result.audio.forEach { raw ->
            if (raw.isNotBlank()) addCandidate(byKey, raw, null)
        }
        return byKey.values.toList()
    }

    /** Remembers a bare stream name the player reported (VLC, probe). */
    fun rememberStreamTitle(title: String?): AudioStudio? =
        title?.let(::ensureStudio)

    /** The studio a bare stream name resolves to, without creating anything. */
    fun findStudioForTitle(title: String?): AudioStudio? =
        title?.let { resolve(it) }

    /** The studio preferred for a title, if any choice was ever remembered. */
    fun preferredForTitle(titleId: Long): AudioStudio? {
        val preference = preferences.find(titleId) ?: return null
        return studios.findById(preference.studio.id)
    }

    /** Stores the title-wide choice; a later release of the title inherits it. */
    fun rememberTitleChoice(titleId: Long, studioId: Long) {
        preferences.remember(titleId, studioId)
    }

    /** Every known studio, most wanted first, for the settings list. */
    fun studios(): List<AudioStudio> = studios.all()

    /** Stores the global priority of a studio, 1 (last resort) to 5 (most wanted). */
    fun setRating(studioId: Long, rating: Int): AudioStudio? = studios.setRating(studioId, rating)

    private fun addCandidate(byKey: MutableMap<String, AudioOption>, raw: String, audioTrackIndex: Int?) {
        val studio = resolve(raw)
        val key = studio?.id?.let { "id:$it" } ?: "key:${normalizeAudioName(raw)}"
        val existing = byKey[key]
        if (existing != null) {
            // The same studio under a second spelling: keep the track order,
            // which only the probe spelling carries.
            if (existing.audioTrackIndex == null && audioTrackIndex != null) {
                byKey[key] = existing.copy(audioTrackIndex = audioTrackIndex)
            }
            return
        }
        byKey[key] = AudioOption(
            studioId = studio?.id,
            displayName = studio?.canonicalName ?: raw.trim(),
            rating = studio?.rating ?: AudioStudioRepository.DEFAULT_RATING,
            audioTrackIndex = audioTrackIndex,
            matchedName = raw.trim(),
        )
    }
}
