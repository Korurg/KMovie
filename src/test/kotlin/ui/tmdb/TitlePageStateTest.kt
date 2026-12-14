package com.github.korurg.feature.title.ui

import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.shared.media.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The card is closed and reopened for another title; anything that belonged to the
 * previous one must not survive, or the new card opens with the old resume file and
 * the old notice.
 */
class TitlePageStateTest {

    private fun target(name: String) = TitleTarget.Release(
        name = name,
        originalName = null,
        year = 2021,
        type = MediaType.MOVIE,
    )

    @Test
    fun `reset clears the stored id, the resume file and the notice`() {
        val state = TitlePageState()
        state.target = target("Dune")
        state.storedTitleId = 42
        state.resumeFileIndex = 7
        state.notice = com.github.korurg.ui.MessageKey.WATCHING

        state.reset()

        assertNull(state.target)
        assertNull(state.storedTitleId)
        assertEquals(0, state.resumeFileIndex)
        assertNull(state.notice)
    }

    @Test
    fun `reset keeps the user's filters`() {
        val state = TitlePageState()
        state.target = target("Dune")
        state.category = "2000"
        state.quality = com.github.korurg.shared.video.VideoQuality.P1080

        state.reset()

        assertEquals("2000", state.category)
        assertEquals(com.github.korurg.shared.video.VideoQuality.P1080, state.quality)
    }

    @Test
    fun `opening another title starts from a clean card`() {
        val state = TitlePageState()
        state.target = target("Dune")
        state.storedTitleId = 1
        state.resumeFileIndex = 3
        state.notice = com.github.korurg.ui.MessageKey.WATCHING

        state.open(target("Arrival"))

        assertEquals("Arrival", (state.target as TitleTarget.Release).name)
        assertNull(state.storedTitleId)
        assertEquals(0, state.resumeFileIndex)
        assertNull(state.notice)
    }
}
