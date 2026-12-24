package com.github.korurg.feature.playback.mapper

import com.github.korurg.database.domain.application.AudioStudioRecord
import com.github.korurg.feature.playback.domain.VlcAudioStream
import com.github.korurg.shared.audio.AUDIO_RATING_DEFAULT
import com.github.korurg.shared.audio.AudioOption

/** Name carried by a VLC audio stream, taken from its title or language. */
fun VlcAudioStream.audioName(): String? = title?.takeIf { it.isNotBlank() } ?: language?.takeIf { it.isNotBlank() }

/** Builds the dubbing option for a VLC stream, falling back when the name is unknown. */
fun VlcAudioStream.toAudioOption(index: Int, resolved: AudioOption?): AudioOption {
    val name = audioName()
    return resolved ?: AudioOption(
        studioId = null,
        displayName = name ?: "Track ${index + 1}",
        rating = AUDIO_RATING_DEFAULT,
        audioTrackIndex = index,
        matchedName = name.orEmpty(),
    )
}

/** Studio id of a stored studio record, or `null` when no studio was resolved. */
fun AudioStudioRecord?.studioId(): Long? = this?.id
