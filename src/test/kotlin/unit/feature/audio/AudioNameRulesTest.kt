package com.github.korurg.unit.feature.audio

import com.github.korurg.shared.audio.aliasFitsName
import com.github.korurg.shared.audio.isGenericAudioName
import com.github.korurg.shared.audio.namesMatch
import com.github.korurg.shared.audio.normalizeAudioName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AudioNameRulesTest {

    @Test
    fun `normalization folds case and punctuation`() {
        assertEquals("lostfilm hd", normalizeAudioName("LostFilm HD!"))
        assertEquals("yakuza", normalizeAudioName("  YAKUZA, "))
        assertEquals("кубик в кубе", normalizeAudioName("КУБИК  в   кубе"))
    }

    @Test
    fun `the same studio spelled two ways matches`() {
        assertTrue(namesMatch(normalizeAudioName("LostFilm"), normalizeAudioName("LostFilm HD")))
        assertTrue(namesMatch(normalizeAudioName("LostFilm"), normalizeAudioName("LostFilmHD")))
        assertTrue(namesMatch(normalizeAudioName("Yakuza"), normalizeAudioName("yakuza")))
    }

    @Test
    fun `two studios do not match`() {
        assertFalse(namesMatch(normalizeAudioName("LostFilm"), normalizeAudioName("Yakuza")))
        // A short tag never swallows a whole name.
        assertFalse(namesMatch(normalizeAudioName("HD"), normalizeAudioName("LostFilmHD")))
    }

    @Test
    fun `an alias matches only when it is part of the new name`() {
        assertTrue(aliasFitsName(normalizeAudioName("LostFilm"), normalizeAudioName("LostFilm MVO")))
        assertFalse(aliasFitsName(normalizeAudioName("LostFilm MVO"), normalizeAudioName("LostFilm")))
        assertFalse(aliasFitsName(normalizeAudioName("HD"), normalizeAudioName("LostFilmHD")))
    }

    @Test
    fun `generic stream labels carry no studio`() {
        assertTrue(isGenericAudioName(""))
        assertTrue(isGenericAudioName("Русский"))
        assertTrue(isGenericAudioName("russian"))
        assertTrue(isGenericAudioName("AC3"))
        assertFalse(isGenericAudioName("LostFilm Demo"))
    }
}
