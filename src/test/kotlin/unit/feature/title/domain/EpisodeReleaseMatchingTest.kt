package com.github.korurg.unit.feature.title.domain

import com.github.korurg.feature.title.domain.matchesEpisode
import com.github.korurg.feature.title.domain.pickEpisodeRelease
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.ranking.ReleaseEvaluation
import com.github.korurg.shared.ranking.ReleaseGrade
import com.github.korurg.shared.ranking.SeedersAssessment
import com.github.korurg.shared.ranking.SpeedAssessment
import com.github.korurg.shared.ranking.VoiceAssessment
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.video.VideoQuality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Which release can hold an episode and which one the card should start. */
class EpisodeReleaseMatchingTest {

    private fun release(
        title: String?,
        seasons: List<Int> = emptyList(),
        link: String? = title?.let { "magnet:show-$it" },
    ) = SearchResult(
        title = title,
        size = 1_000,
        quality = VideoQuality.P1080,
        categories = listOf("5000"),
        audio = emptyList(),
        seasons = seasons,
        seeders = 10,
        peers = 1,
        episodeCount = 1,
        avgEpisodeSeconds = null,
        totalSeconds = null,
        magnetUri = link,
    )

    private fun evaluation(key: String, score: Int) = ReleaseEvaluation(
        key = key,
        score = score.toDouble(),
        speed = SpeedAssessment(ReleaseGrade.UNKNOWN, null, 0, VideoQuality.UNKNOWN, false, false),
        voice = VoiceAssessment(ReleaseGrade.UNKNOWN, null, null, null),
        seeders = SeedersAssessment(ReleaseGrade.UNKNOWN, null),
        seasonMatches = null,
    )

    @Test
    fun `a release of the matching season holds its episode`() {
        val result = release("Show S02 COMPLETE", seasons = listOf(2))

        assertTrue(result.matchesEpisode(EpisodeRef(season = 2, episode = 4)))
    }

    @Test
    fun `a release of another season is rejected`() {
        val result = release("Show S01 COMPLETE", seasons = listOf(1))

        assertFalse(result.matchesEpisode(EpisodeRef(season = 2, episode = 1)))
    }

    @Test
    fun `a single episode release rejects another episode`() {
        val result = release("Show.S01E05.1080p")

        assertTrue(result.matchesEpisode(EpisodeRef(season = 1, episode = 5)))
        assertFalse(result.matchesEpisode(EpisodeRef(season = 1, episode = 4)))
    }

    @Test
    fun `an episode range contains every number in the range`() {
        val result = release("Show S01E01-E03")

        assertTrue(result.matchesEpisode(EpisodeRef(season = 1, episode = 2)))
        assertFalse(result.matchesEpisode(EpisodeRef(season = 1, episode = 4)))
    }

    @Test
    fun `a season token in the title identifies the season when metadata has none`() {
        val result = release("Show Season 2")

        assertTrue(result.matchesEpisode(EpisodeRef(season = 2, episode = 1)))
        assertFalse(result.matchesEpisode(EpisodeRef(season = 1, episode = 1)))
    }

    @Test
    fun `an unknown season stays eligible`() {
        val result = release("Show")

        assertTrue(result.matchesEpisode(EpisodeRef(season = 2, episode = 3)))
    }

    @Test
    fun `a complete series range uses tracker seasons`() {
        val result = release("Show S01-S03 Complete", seasons = listOf(1, 2, 3))

        assertTrue(result.matchesEpisode(EpisodeRef(season = 2, episode = 5)))
        assertFalse(result.matchesEpisode(EpisodeRef(season = 4, episode = 1)))
    }

    @Test
    fun `a special episode zero is matched by its own marker`() {
        val result = release("Show S02E00")

        assertTrue(result.matchesEpisode(EpisodeRef(season = 2, episode = 0)))
        assertFalse(result.matchesEpisode(EpisodeRef(season = 2, episode = 1)))
    }

    @Test
    fun `a season row matches a release of its season`() {
        val result = release("Show S02 COMPLETE", seasons = listOf(2))

        assertTrue(result.matchesEpisode(EpisodeRef(season = 2, episode = null)))
    }

    @Test
    fun `the best release follows the best key then the evaluation score`() {
        val first = release("Show S01 COMPLETE A", seasons = listOf(1))
        val second = release("Show S01 COMPLETE B", seasons = listOf(1))
        val third = release("Show S01 COMPLETE C", seasons = listOf(1))
        val items = listOf(first, second, third)
        val evaluations = mapOf(
            first.key to evaluation(first.key, 5),
            second.key to evaluation(second.key, 20),
            third.key to evaluation(third.key, 10),
        )

        assertEquals(second, pickEpisodeRelease(items, second.key, evaluations, EpisodeRef(1, 1)))
        assertEquals(second, pickEpisodeRelease(items, null, evaluations, EpisodeRef(1, 1)))
        assertEquals(second, pickEpisodeRelease(items, "absent", evaluations, EpisodeRef(1, 1)))
        assertEquals(first, pickEpisodeRelease(items, null, emptyMap(), EpisodeRef(1, 1)))
    }

    @Test
    fun `the episode picker ignores another episode and a release without a link`() {
        val otherEpisode = release("Show S01E05")
        val noLink = release("Show S01E04 no link", link = null)
        val matching = release("Show S01E04")
        val items = listOf(otherEpisode, noLink, matching)

        assertEquals(matching, pickEpisodeRelease(items, null, emptyMap(), EpisodeRef(1, 4)))
    }

    @Test
    fun `the episode picker returns nothing when no release matches`() {
        val items = listOf(release("Show S01E05"), release("Show S02 COMPLETE", seasons = listOf(2)))

        assertNull(pickEpisodeRelease(items, null, emptyMap(), EpisodeRef(1, 4)))
    }
}
