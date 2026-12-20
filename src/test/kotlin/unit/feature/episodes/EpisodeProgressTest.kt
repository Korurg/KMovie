package com.github.korurg.unit.feature.episodes

import com.github.korurg.feature.episodes.domain.EpisodeProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * An episode counted as watched keeps its playhead.
 *
 * "Watched" is decided from a share of the length, which is a guess — the credits, a
 * stop a second early — so the last minutes stay a resume point instead of being
 * thrown away with the flag.
 */
class EpisodeProgressTest {

    @Test
    fun `a finished episode keeps the fraction it actually reached`() {
        val progress = EpisodeProgress(
            positionSeconds = 1_140,
            durationSeconds = 1_200,
            watchedToEnd = true,
            lastWatchedAt = 0,
        )

        assertEquals(0.95f, progress.fraction, 0.001f)
    }

    @Test
    fun `a finished episode with no playhead still counts as fully watched`() {
        val progress = EpisodeProgress(0, 1_200, watchedToEnd = true, lastWatchedAt = 0)

        assertEquals(1f, progress.fraction)
    }

    @Test
    fun `a finished episode is also started`() {
        val progress = EpisodeProgress(1_140, 1_200, watchedToEnd = true, lastWatchedAt = 0)

        assertTrue(progress.started)
    }
}
