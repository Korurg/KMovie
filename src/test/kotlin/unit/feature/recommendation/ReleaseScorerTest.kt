package com.github.korurg.unit.feature.recommendation

import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.recommendation.domain.RecommendationProfile
import com.github.korurg.feature.recommendation.domain.ReleaseEvaluation
import com.github.korurg.feature.recommendation.domain.ReleaseGrade
import com.github.korurg.feature.recommendation.domain.ReleaseScorer
import com.github.korurg.feature.recommendation.domain.StudioPriority
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.shared.window.MonitorSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The scoring rules the user explicitly ordered: seeders first, then speed, season,
 * dubbing and the raw seeder tie-break. Every threshold and every criterion is checked
 * through the public scorer, so a change in weights that flips an expected order fails
 * here.
 */
class ReleaseScorerTest {

    private val scorer = ReleaseScorer()

    private fun result(
        title: String,
        bitrateMbps: Number,
        quality: VideoQuality = VideoQuality.P1080,
        audio: List<String> = emptyList(),
        seeders: Long? = 10,
    ): SearchResult {
        val sizeBytes = (bitrateMbps.toDouble() * 1_000_000.0 / 8.0 * DEFAULT_SECONDS).toLong()
        return SearchResult(
            title = title,
            size = sizeBytes,
            quality = quality,
            categories = listOf("5000"),
            audio = audio,
            seasons = emptyList(),
            seeders = seeders,
            peers = 1,
            episodeCount = 1,
            avgEpisodeSeconds = DEFAULT_SECONDS,
            totalSeconds = DEFAULT_SECONDS,
        )
    }

    private fun profile(
        studios: List<StudioPriority> = emptyList(),
        preferred: Long? = null,
        monitor: MonitorSize? = null,
        season: Int? = null,
        quality: VideoQuality? = null,
    ) = RecommendationProfile(
        downloadSpeedMbps = DEFAULT_SPEED_LIMIT,
        studios = studios,
        preferredStudioId = preferred,
        monitorSize = monitor,
        targetSeason = season,
        preferredQuality = quality,
    )

    private fun best(evaluations: List<ReleaseEvaluation>): ReleaseEvaluation =
        evaluations.maxByOrNull { it.score } ?: error("no evaluations")

    @Test
    fun `a seeded release beats a faster unseeded one`() {
        val studios = listOf(StudioPriority(1, "LostFilm", 5), StudioPriority(2, "BadVoice", 1))
        val p = profile(studios = studios)
        val fastUnseeded = scorer.evaluate(result("fast", bitrateMbps = 15, audio = listOf("BadVoice"), seeders = 0), p)
        val seededSlow = scorer.evaluate(result("slow", bitrateMbps = 90, audio = listOf("LostFilm"), seeders = 50), p)

        assertEquals(ReleaseGrade.GOOD, seededSlow.seeders.grade)
        assertEquals(ReleaseGrade.BAD, fastUnseeded.seeders.grade)
        assertTrue(seededSlow.score > fastUnseeded.score, "seeders must dominate speed and voice")
    }

    @Test
    fun `within one seeder tier the faster speed wins`() {
        val studios = listOf(StudioPriority(1, "LostFilm", 5), StudioPriority(2, "BadVoice", 1))
        val p = profile(studios = studios)
        val fast = scorer.evaluate(result("fast", bitrateMbps = 15, audio = listOf("BadVoice"), seeders = 50), p)
        val slow = scorer.evaluate(result("slow", bitrateMbps = 90, audio = listOf("LostFilm"), seeders = 50), p)

        assertTrue(fast.score > slow.score, "speed must dominate voice inside the same seeder tier")
    }

    @Test
    fun `within one speed tier the better rated voice breaks a fully seeded tie`() {
        val studios = listOf(StudioPriority(1, "LostFilm", 5), StudioPriority(2, "Yakuza", 1))
        val p = profile(studios = studios)
        val goodVoice = scorer.evaluate(result("voice5", 15, audio = listOf("LostFilm"), seeders = 50), p)
        val badVoice = scorer.evaluate(result("voice1", 15, audio = listOf("Yakuza"), seeders = 50), p)

        assertTrue(goodVoice.score > badVoice.score)
    }

    @Test
    fun `seeders break a tie and map to three grades`() {
        val p = profile()
        val many = scorer.evaluate(result("many", 15, seeders = 30), p)
        val medium = scorer.evaluate(result("medium", 15, seeders = 10), p)
        val few = scorer.evaluate(result("few", 15, seeders = 3), p)

        assertEquals(ReleaseGrade.GOOD, many.seeders.grade)
        assertEquals(ReleaseGrade.WARNING, medium.seeders.grade)
        assertEquals(ReleaseGrade.BAD, few.seeders.grade)
        assertTrue(many.score > medium.score && medium.score > few.score)
    }

    @Test
    fun `speed thresholds follow the configured limit`() {
        val p = profile().copy(downloadSpeedMbps = 100)
        val fits = scorer.evaluate(result("fits", 50), p)
        val tight = scorer.evaluate(result("tight", 75), p)
        val exceeds = scorer.evaluate(result("exceeds", 95), p)

        assertEquals(ReleaseGrade.GOOD, fits.speed.grade)
        assertEquals(ReleaseGrade.WARNING, tight.speed.grade)
        assertEquals(ReleaseGrade.BAD, exceeds.speed.grade)
        assertEquals(50, fits.speed.requiredMbps?.toInt())
    }

    @Test
    fun `voice matching is fuzzy and ignores generic stream labels`() {
        val p = profile(studios = listOf(StudioPriority(1, "LostFilm", 5), StudioPriority(2, "Yakuza", 2)))
        val fuzzy = scorer.evaluate(result("fuzzy", 15, audio = listOf("LostFilmHD")), p)
        val generic = scorer.evaluate(result("generic", 15, audio = listOf("Русский")), p)
        val multiple = scorer.evaluate(result("multiple", 15, audio = listOf("Yakuza", "LostFilm Demo")), p)

        assertEquals(ReleaseGrade.GOOD, fuzzy.voice.grade)
        assertEquals("LostFilm", fuzzy.voice.studioName)
        assertEquals(ReleaseGrade.UNKNOWN, generic.voice.grade)
        assertEquals(ReleaseGrade.GOOD, multiple.voice.grade)
        assertEquals("LostFilm", multiple.voice.studioName, "the best rated named studio wins")
    }

    @Test
    fun `the preferred studio of a title wins a voice tie`() {
        val studios = listOf(StudioPriority(1, "LostFilm", 5), StudioPriority(2, "Jaskier", 5))
        val preferred = scorer.evaluate(
            result("preferred", 15, audio = listOf("LostFilm")),
            profile(studios = studios, preferred = 1),
        )
        val other = scorer.evaluate(
            result("other", 15, audio = listOf("Jaskier")),
            profile(studios = studios, preferred = 1),
        )

        assertTrue(preferred.score > other.score)
    }

    @Test
    fun `monitor resolution changes the placement of 4K and 1080p`() {
        val fullHd = MonitorSize(widthPx = 1920, heightPx = 1080)
        val fourK = MonitorSize(widthPx = 3840, heightPx = 2160)
        val uhd = result("uhd", 15, quality = VideoQuality.P2160, audio = listOf("LostFilm"))
        val hd = result("hd", 15, quality = VideoQuality.P1080, audio = listOf("LostFilm"))
        val studios = listOf(StudioPriority(1, "LostFilm", 5))

        val onFullHd = listOf(
            scorer.evaluate(uhd, profile(studios = studios, monitor = fullHd)),
            scorer.evaluate(hd, profile(studios = studios, monitor = fullHd)),
        )
        val onFourK = listOf(
            scorer.evaluate(uhd, profile(studios = studios, monitor = fourK)),
            scorer.evaluate(hd, profile(studios = studios, monitor = fourK)),
        )

        assertTrue(onFullHd[0].speed.exceedsTarget, "4K exceeds a 1080p monitor")
        assertTrue(best(onFullHd).key == hd.key, "1080p must win on a 1080p monitor")
        assertTrue(best(onFourK).key == uhd.key, "4K must win on a 4K monitor")
    }

    @Test
    fun `preferred quality replaces the monitor as the quality target`() {
        val studios = listOf(StudioPriority(1, "LostFilm", 5))
        val uhd = result("uhd", 15, quality = VideoQuality.P2160, audio = listOf("LostFilm"))
        val hd = result("hd", 15, quality = VideoQuality.P1080, audio = listOf("LostFilm"))
        val sd = result("sd", 15, quality = VideoQuality.P720, audio = listOf("LostFilm"))
        val preferredHd = profile(
            studios = studios,
            monitor = MonitorSize(widthPx = 3840, heightPx = 2160),
            quality = VideoQuality.P1080,
        )
        val sameOnSmallMonitor = profile(
            studios = studios,
            monitor = MonitorSize(widthPx = 1280, heightPx = 720),
            quality = VideoQuality.P1080,
        )

        val evaluatedUhd = scorer.evaluate(uhd, preferredHd)
        val evaluatedHd = scorer.evaluate(hd, preferredHd)
        val evaluatedSd = scorer.evaluate(sd, preferredHd)
        val evaluatedHdSmall = scorer.evaluate(hd, sameOnSmallMonitor)

        assertTrue(evaluatedUhd.speed.exceedsTarget, "4K is above preferred 1080p even on a 4K monitor")
        assertTrue(evaluatedHd.speed.matchesTarget, "1080p matches the preferred quality")
        assertTrue(evaluatedSd.speed.belowPreferred, "720p is below preferred 1080p")
        assertTrue(evaluatedHd.score > evaluatedUhd.score)
        assertTrue(evaluatedHd.score > evaluatedSd.score)
        assertTrue(evaluatedHdSmall.speed.matchesTarget, "the monitor must not override preferred quality")
    }

    @Test
    fun `preferred 2K beats 1080p and 4K within the same tier`() {
        val studios = listOf(StudioPriority(1, "LostFilm", 5))
        val k2 = result("2k", 15, quality = VideoQuality.P1440, audio = listOf("LostFilm"))
        val hd = result("hd", 15, quality = VideoQuality.P1080, audio = listOf("LostFilm"))
        val k4 = result("4k", 15, quality = VideoQuality.P2160, audio = listOf("LostFilm"))
        val p = profile(studios = studios, quality = VideoQuality.P1440)

        val evaluatedK2 = scorer.evaluate(k2, p)
        val evaluatedHd = scorer.evaluate(hd, p)
        val evaluatedK4 = scorer.evaluate(k4, p)

        assertTrue(evaluatedK2.speed.matchesTarget)
        assertTrue(evaluatedK4.speed.exceedsTarget)
        assertTrue(evaluatedK2.score > evaluatedHd.score)
        assertTrue(evaluatedK2.score > evaluatedK4.score)
    }

    @Test
    fun `a 2K monitor matches 1440p and penalises 4K`() {
        val studios = listOf(StudioPriority(1, "LostFilm", 5))
        val monitor = MonitorSize(widthPx = 2560, heightPx = 1440)
        val k2 = result("2k", 15, quality = VideoQuality.P1440, audio = listOf("LostFilm"))
        val k4 = result("4k", 15, quality = VideoQuality.P2160, audio = listOf("LostFilm"))
        val p = profile(studios = studios, monitor = monitor)

        val evaluatedK2 = scorer.evaluate(k2, p)
        val evaluatedK4 = scorer.evaluate(k4, p)

        assertTrue(evaluatedK2.speed.matchesTarget)
        assertTrue(evaluatedK4.speed.exceedsTarget)
        assertTrue(evaluatedK2.score > evaluatedK4.score)
    }

    @Test
    fun `unknown seeders sit between bad and warning`() {
        val p = profile()
        val unknown = scorer.evaluate(result("unknown", 15, seeders = null), p)
        val bad = scorer.evaluate(result("bad", 15, seeders = 3), p)
        val warning = scorer.evaluate(result("warning", 15, seeders = 10), p)

        assertEquals(ReleaseGrade.UNKNOWN, unknown.seeders.grade)
        assertTrue(warning.score > unknown.score)
        assertTrue(unknown.score > bad.score)
    }

    @Test
    fun `more seeders win inside one seeder tier as the final tie-break`() {
        val p = profile()
        val many = scorer.evaluate(result("many", 15, seeders = 300), p)
        val fewer = scorer.evaluate(result("fewer", 15, seeders = 25), p)

        assertEquals(ReleaseGrade.GOOD, many.seeders.grade)
        assertEquals(ReleaseGrade.GOOD, fewer.seeders.grade)
        assertTrue(many.score > fewer.score)
    }

    @Test
    fun `an unknown bitrate is penalised but still above a known bad fit`() {
        val p = profile()
        val unknown = scorer.evaluate(result("unknown", 15).copy(totalSeconds = null), p)
        val bad = scorer.evaluate(result("bad", 90), p)

        assertEquals(ReleaseGrade.UNKNOWN, unknown.speed.grade)
        assertEquals(ReleaseGrade.BAD, bad.speed.grade)
        assertTrue(unknown.score < scorer.evaluate(result("good", 15), p).score)
        assertTrue(unknown.score > bad.score)
    }

    @Test
    fun `the target season wins within the same speed and voice`() {
        val p = profile(season = 2)
        val seasonTwo = scorer.evaluate(result("s2", 15).copy(seasons = listOf(2)), p)
        val seasonOne = scorer.evaluate(result("s1", 15).copy(seasons = listOf(1)), p)

        assertEquals(true, seasonTwo.seasonMatches)
        assertEquals(false, seasonOne.seasonMatches)
        assertNotNull(seasonTwo.seasonMatches)
        assertTrue(seasonTwo.score > seasonOne.score)
    }

    private companion object {
        const val DEFAULT_SECONDS = 600L
        const val DEFAULT_SPEED_LIMIT = 70
    }
}
