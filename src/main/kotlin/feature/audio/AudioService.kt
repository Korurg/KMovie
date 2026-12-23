package com.github.korurg.feature.audio

import com.github.korurg.database.AudioStudioRepository
import com.github.korurg.database.SeasonAudioPreferenceRepository
import com.github.korurg.database.TitleAudioPreferenceRepository
import com.github.korurg.database.domain.application.AudioStudioRecord
import com.github.korurg.database.domain.application.DEFAULT_AUDIO_STUDIO_RATING
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.audio.aliasFitsName
import com.github.korurg.shared.audio.isGenericAudioName
import com.github.korurg.shared.audio.normalizeAudioName
import com.github.korurg.shared.release.SearchResult
import io.github.oshai.kotlinlogging.KotlinLogging

private val logger = KotlinLogging.logger {}

/** One tracker voice to stand in for an unidentified single probe track. */
private fun bestJackettOption(
    voices: List<String>,
    audioTrackIndex: Int,
    resolve: (String) -> AudioStudioRecord?,
): AudioOption? {
    val candidates = voices.filter { it.isNotBlank() }.map { raw ->
        val studio = resolve(raw)
        AudioOption(
            studioId = studio?.id,
            displayName = studio?.canonicalName ?: raw.trim(),
            rating = studio?.rating ?: DEFAULT_AUDIO_STUDIO_RATING,
            audioTrackIndex = audioTrackIndex,
            matchedName = raw.trim(),
        )
    }
    return candidates.maxByOrNull { it.rating }
}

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
    private val seasons: SeasonAudioPreferenceRepository,
) {

    /**
     * The studio a name belongs to, learning the new spelling as its alias.
     *
     * Returns null for a blank or generic name, which carries no studio.
     */
    fun ensureStudio(name: String): AudioStudioRecord? {
        if (isGenericAudioName(name)) return null
        resolve(name)?.let { return it }
        logger.debug { "audio: learned a new studio \"${name.trim()}\"" }
        return studios.createStudio(
            canonicalName = name.trim(),
            normalizedKey = normalizeAudioName(name),
        )
    }

    /** The studio a name resolves to, without creating anything. */
    fun resolve(name: String): AudioStudioRecord? {
        val key = normalizeAudioName(name)
        if (key.isEmpty() || isGenericAudioName(name)) return null
        studios.findByNormalizedKey(key)?.let { return it }
        val matched = studios.allAliases()
            .filter { aliasFitsName(it.normalizedKey, key) }
            .maxByOrNull { it.normalizedKey.length }
            ?: return null
        studios.addAlias(matched.studioId, name.trim(), key)
        logger.debug { "audio: learned alias \"${name.trim()}\" for studio ${matched.studioId}" }
        return studios.findById(matched.studioId)
    }

    /**
     * The choice from one search result, for the picker at the first watch.
     *
     * Probe tracks are the real tracks of the file, so when the probe labels them
     * only those are offered and the tracker's voice list is ignored. A single probe
     * track that names no known studio (a generic `Track 1` or `Russian`) still gets
     * the tracker's best voice when it has one, because the file is that voice's
     * release. With no probe tracks the tracker's voice list is the only source of
     * options. The same studio under two spellings collapses to one option.
     */
    fun optionsFor(result: SearchResult): List<AudioOption> {
        val probeTracks = result.audioTracks.mapIndexedNotNull { index, track ->
            val raw = track.title?.takeIf { it.isNotBlank() }
                ?: track.language?.takeIf { it.isNotBlank() }
            raw?.let { index to it }
        }
        if (probeTracks.isNotEmpty()) {
            val byKey = LinkedHashMap<String, AudioOption>()
            probeTracks.forEach { (index, raw) -> addCandidate(byKey, raw, index, ::resolve) }
            val options = byKey.values.toList()
            val single = options.singleOrNull()
            if (probeTracks.size == 1 && single != null && single.studioId == null) {
                bestJackettOption(result.audio, probeTracks.single().first, ::resolve)?.let { return listOf(it) }
            }
            return options
        }
        val byKey = LinkedHashMap<String, AudioOption>()
        result.audio.forEach { raw ->
            if (raw.isNotBlank()) addCandidate(byKey, raw, null, ::resolve)
        }
        return byKey.values.toList()
    }

    /** One picker option for a bare stream name or probe title, without creating a studio. */
    fun optionForName(name: String?, audioTrackIndex: Int?): AudioOption? {
        val raw = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return resolvedOption(raw, audioTrackIndex, ::resolve)
    }

    /** Remembers a bare stream name the player reported (VLC, probe). */
    fun rememberStreamTitle(title: String?): AudioStudioRecord? = title?.let(::ensureStudio)

    /** The studio a bare stream name resolves to, without creating anything. */
    fun findStudioForTitle(title: String?): AudioStudioRecord? = title?.let { resolve(it) }

    /** The studio preferred for a title, if any choice was ever remembered. */
    fun preferredForTitle(titleId: Long): AudioStudioRecord? {
        val preference = preferences.find(titleId) ?: return null
        return studios.findById(preference.studioId)
    }

    /** Stores the title-wide choice; a later release of the title inherits it. */
    fun rememberTitleChoice(titleId: Long, studioId: Long) {
        preferences.remember(titleId, studioId)
    }

    /** The studio preferred for one season of a series, if any choice was remembered. */
    fun preferredForSeason(titleId: Long, seasonNumber: Int): AudioStudioRecord? {
        val preference = seasons.find(titleId, seasonNumber) ?: return null
        return studios.findById(preference.studioId)
    }

    /** Stores the season-wide choice; every episode of the season inherits it. */
    fun rememberSeasonChoice(titleId: Long, seasonNumber: Int, studioId: Long) {
        seasons.remember(titleId, seasonNumber, studioId)
    }

    /**
     * Rates the studio behind a picker option, learning the studio when it is new.
     *
     * An option can come from a name no studio row owns yet (`studioId == null`); rating
     * it is the first commit to that studio, so it is created through the same [ensureStudio]
     * the picker uses. Both screens called this sequence by hand and could drift.
     */
    fun rate(option: AudioOption, rating: Int): AudioStudioRecord? {
        val studio = option.studioId?.let { studios.findById(it) } ?: ensureStudio(option.matchedName)
            ?: return null
        return studios.setRating(studio.id, rating)
    }
}

private fun resolvedOption(raw: String, audioTrackIndex: Int?, resolve: (String) -> AudioStudioRecord?): AudioOption {
    val studio = resolve(raw)
    return AudioOption(
        studioId = studio?.id,
        displayName = studio?.canonicalName ?: raw.trim(),
        rating = studio?.rating ?: DEFAULT_AUDIO_STUDIO_RATING,
        audioTrackIndex = audioTrackIndex,
        matchedName = raw.trim(),
    )
}

private fun addCandidate(
    byKey: MutableMap<String, AudioOption>,
    raw: String,
    audioTrackIndex: Int?,
    resolve: (String) -> AudioStudioRecord?,
) {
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
    byKey[key] = resolvedOption(raw, audioTrackIndex, resolve)
}
