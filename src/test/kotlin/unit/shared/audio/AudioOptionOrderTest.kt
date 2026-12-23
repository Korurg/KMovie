package com.github.korurg.unit.shared.audio

import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.audio.orderedAudioOptions
import kotlin.test.Test
import kotlin.test.assertEquals

class AudioOptionOrderTest {

    private fun option(name: String, rating: Int) = AudioOption(
        studioId = null,
        displayName = name,
        rating = rating,
        audioTrackIndex = null,
        matchedName = name,
    )

    @Test
    fun `options are ordered by rating and keep release order for ties`() {
        val options = listOf(
            option("Low", 1),
            option("FirstHigh", 5),
            option("Middle", 3),
            option("SecondHigh", 5),
        )

        assertEquals(
            listOf("FirstHigh", "SecondHigh", "Middle", "Low"),
            orderedAudioOptions(options).map { it.displayName },
        )
    }

    @Test
    fun `ratings outside the star bounds do not break the order`() {
        val options = listOf(option("TooHigh", 99), option("TooLow", -5), option("Top", 5))

        assertEquals(
            listOf("TooHigh", "Top", "TooLow"),
            orderedAudioOptions(options).map { it.displayName },
        )
    }
}
