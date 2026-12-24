package com.github.korurg.unit.feature.title.ui

import com.github.korurg.feature.title.ui.EpisodePlayBlock
import com.github.korurg.feature.title.ui.toMessageKey
import com.github.korurg.shared.i18n.MessageKey
import kotlin.test.Test
import kotlin.test.assertEquals

/** Every disabled episode reason has its own short message key. */
class EpisodePlayBlockMessageTest {

    @Test
    fun `every play block maps to its message key`() {
        assertEquals(MessageKey.EPISODE_PLAY_LOADING, EpisodePlayBlock.LOADING.toMessageKey())
        assertEquals(MessageKey.EPISODE_PLAY_SEARCH_FAILED, EpisodePlayBlock.SEARCH_FAILED.toMessageKey())
        assertEquals(MessageKey.EPISODE_PLAY_SEASON_FILTERED, EpisodePlayBlock.SEASON_FILTERED.toMessageKey())
        assertEquals(MessageKey.EPISODE_PLAY_NO_RELEASE, EpisodePlayBlock.NO_RELEASE.toMessageKey())
        assertEquals(MessageKey.EPISODE_PLAY_NO_EPISODE, EpisodePlayBlock.NO_EPISODE.toMessageKey())
    }
}
