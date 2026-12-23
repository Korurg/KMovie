package com.github.korurg.unit.feature.library

import com.github.korurg.feature.library.domain.AudioStart
import com.github.korurg.shared.audio.AudioOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * The search screen and the title card had drifted: the card consulted the title-wide
 * preference, the search screen did not. One decision function keeps them the same.
 */
class AudioStartTest {

    private fun option(name: String, track: Int? = null) = AudioOption(
        studioId = null,
        displayName = name,
        rating = 3,
        audioTrackIndex = track,
        matchedName = name,
    )

    @Test
    fun `the file's remembered choice wins over the season and title-wide ones`() {
        val decision = AudioStart.decide(
            rememberedStudioId = 11,
            rememberedTrackIndex = 2,
            seasonStudioId = 33,
            titleStudioId = 22,
            options = listOf(option("LostFilm")),
        )

        assertEquals(AudioStart.Remembered(11, 2), decision)
    }

    @Test
    fun `a season choice wins over the title-wide one`() {
        val decision = AudioStart.decide(
            rememberedStudioId = null,
            rememberedTrackIndex = null,
            seasonStudioId = 33,
            titleStudioId = 22,
            options = listOf(option("LostFilm")),
        )

        assertEquals(AudioStart.SeasonWide(33), decision)
    }

    @Test
    fun `a title-wide choice applies when the file and season remember nothing`() {
        val decision = AudioStart.decide(
            rememberedStudioId = null,
            rememberedTrackIndex = null,
            seasonStudioId = null,
            titleStudioId = 22,
            options = listOf(option("LostFilm")),
        )

        assertEquals(AudioStart.TitleWide(22), decision)
    }

    @Test
    fun `with neither choice the options go to the picker`() {
        val options = listOf(option("A"), option("B"))
        val decision = AudioStart.decide(null, null, null, null, options)

        assertIs<AudioStart.Options>(decision)
        assertEquals(options, decision.options)
    }

    @Test
    fun `a remembered studio without a track still starts at the remembered studio`() {
        val decision = AudioStart.decide(11, null, null, null, emptyList())

        assertEquals(AudioStart.Remembered(11, null), decision)
    }
}
