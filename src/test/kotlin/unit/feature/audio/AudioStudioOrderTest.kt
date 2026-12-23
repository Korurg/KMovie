package com.github.korurg.unit.feature.audio

import com.github.korurg.feature.audio.domain.AudioAliasDetails
import com.github.korurg.feature.audio.domain.AudioSettingsSort
import com.github.korurg.feature.audio.domain.AudioStudioDetails
import com.github.korurg.feature.audio.domain.arrangeAudioStudios
import kotlin.test.Test
import kotlin.test.assertEquals

class AudioStudioOrderTest {

    private fun studio(id: Long, name: String, rating: Int, vararg aliases: String) = AudioStudioDetails(
        id = id,
        name = name,
        rating = rating,
        aliases = aliases.map { alias ->
            AudioAliasDetails(
                alias = alias,
                normalizedKey = alias.lowercase(),
                removable = alias != name,
            )
        },
    )

    private val studios = listOf(
        studio(1, "Beta", 5, "Beta"),
        studio(2, "Alpha", 2, "Alpha", "Альфа HD"),
        studio(3, "Gamma", 5, "Gamma"),
    )

    @Test
    fun `rating sort puts most wanted first then names`() {
        assertEquals(
            listOf("Beta", "Gamma", "Alpha"),
            studios.arrangeAudioStudios("", AudioSettingsSort.RATING).map { it.name },
        )
    }

    @Test
    fun `name sort is alphabetical`() {
        assertEquals(
            listOf("Alpha", "Beta", "Gamma"),
            studios.arrangeAudioStudios("", AudioSettingsSort.NAME).map { it.name },
        )
    }

    @Test
    fun `query matches studio names and aliases ignoring case`() {
        assertEquals(
            listOf("Alpha"),
            studios.arrangeAudioStudios("альфа", AudioSettingsSort.RATING).map { it.name },
        )
        assertEquals(
            listOf("Gamma"),
            studios.arrangeAudioStudios(" GAM ", AudioSettingsSort.RATING).map { it.name },
        )
        assertEquals(emptyList(), studios.arrangeAudioStudios("missing", AudioSettingsSort.RATING))
    }
}
