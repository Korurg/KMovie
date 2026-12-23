package com.github.korurg.feature.audio.domain

/** Filters and orders studios for the audio settings list. */
fun List<AudioStudioDetails>.arrangeAudioStudios(query: String, sort: AudioSettingsSort): List<AudioStudioDetails> {
    val needle = query.trim().lowercase()
    val filtered = if (needle.isEmpty()) {
        this
    } else {
        filter { studio ->
            studio.name.lowercase().contains(needle) ||
                studio.aliases.any { it.alias.lowercase().contains(needle) }
        }
    }
    return when (sort) {
        AudioSettingsSort.RATING -> filtered.sortedWith(
            compareByDescending<AudioStudioDetails> { it.rating }.thenBy { it.name.lowercase() },
        )

        AudioSettingsSort.NAME -> filtered.sortedWith(
            compareBy<AudioStudioDetails> { it.name.lowercase() }.thenByDescending { it.rating },
        )
    }
}
