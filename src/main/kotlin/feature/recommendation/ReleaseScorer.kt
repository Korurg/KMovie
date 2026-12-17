package com.github.korurg.feature.recommendation

import com.github.korurg.feature.audio.isGenericAudioName
import com.github.korurg.feature.audio.namesMatch
import com.github.korurg.feature.audio.normalizeAudioName
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.recommendation.domain.RecommendationProfile
import com.github.korurg.feature.recommendation.domain.ReleaseEvaluation
import com.github.korurg.feature.recommendation.domain.ReleaseGrade
import com.github.korurg.feature.recommendation.domain.SeedersAssessment
import com.github.korurg.feature.recommendation.domain.SpeedAssessment
import com.github.korurg.feature.recommendation.domain.VoiceAssessment
import com.github.korurg.shared.speed.SpeedUnits
import com.github.korurg.shared.video.VideoQuality
import kotlin.math.min

/**
 * Pure scoring of one release.
 *
 * The user's order is explicit: seeders first (what is the point of a fast release
 * nobody seeds?), then speed/quality, season, dubbing rating, and finally the raw
 * seeder count as a tie-break inside one seeder tier. The score is therefore
 * lexicographic in practice — a whole seeder tier dominates every possible speed,
 * quality, season and voice difference, and a whole speed tier dominates voice.
 *
 * The three grades are what the UI shows as circles; the score only orders the list.
 */
class ReleaseScorer {

    fun evaluate(result: SearchResult, profile: RecommendationProfile): ReleaseEvaluation {
        val speed = speedAssessment(result, profile)
        val voice = voiceAssessment(result, profile)
        val seeders = seedersAssessment(result.seeders)
        val seasonMatches = profile.targetSeason?.let { season ->
            if (result.seasons.isEmpty()) null else season in result.seasons
        }
        val seederTieBreak = min(seeders.seeders ?: 0L, 1_000L) / 1_000.0
        return ReleaseEvaluation(
            key = result.key,
            score = seedersTier(seeders.grade) * 1_000_000_000.0 +
                speedPoints(speed) * 100_000.0 +
                seasonPoints(seasonMatches) +
                voicePoints(voice, profile.preferredStudioId) +
                seederTieBreak,
            speed = speed,
            voice = voice,
            seeders = seeders,
            seasonMatches = seasonMatches,
        )
    }

    private fun seedersTier(grade: ReleaseGrade): Double = when (grade) {
        ReleaseGrade.GOOD -> SEEDERS_TIER_GOOD
        ReleaseGrade.WARNING -> SEEDERS_TIER_WARNING
        ReleaseGrade.UNKNOWN -> SEEDERS_TIER_UNKNOWN
        ReleaseGrade.BAD -> SEEDERS_TIER_BAD
    }

    private fun speedPoints(speed: SpeedAssessment): Double {
        val base = when (speed.grade) {
            ReleaseGrade.GOOD -> 100.0
            ReleaseGrade.WARNING -> 60.0
            ReleaseGrade.UNKNOWN -> 40.0
            ReleaseGrade.BAD -> 10.0
        }
        return base + when {
            speed.exceedsTarget -> SPEED_PENALTY_EXCEEDS
            speed.matchesTarget -> SPEED_BONUS_MATCH
            else -> 0.0
        }
    }

    private fun voicePoints(voice: VoiceAssessment, preferredStudioId: Long?): Double {
        val base = (voice.rating ?: NEUTRAL_VOICE_RATING) * 10.0
        return if (voice.studioId != null && voice.studioId == preferredStudioId) base + 2.0 else base
    }

    private fun seasonPoints(seasonMatches: Boolean?): Double = if (seasonMatches == true) SEASON_BONUS else 0.0

    private fun speedAssessment(result: SearchResult, profile: RecommendationProfile): SpeedAssessment {
        val bitrateMbps = requiredBitrateMbps(result)
        val limit = profile.downloadSpeedMbps.coerceAtLeast(1)
        val grade = when {
            bitrateMbps == null -> ReleaseGrade.UNKNOWN
            bitrateMbps <= limit * FITS_RATIO -> ReleaseGrade.GOOD
            bitrateMbps <= limit * TIGHT_RATIO -> ReleaseGrade.WARNING
            else -> ReleaseGrade.BAD
        }
        val preferred = profile.preferredQuality?.takeIf { it != VideoQuality.UNKNOWN }
        val qualityRank = result.quality.nominalRank()
        val preferredRank = preferred?.nominalRank()
        val monitorHeight = profile.monitorSize?.heightPx?.takeIf { it > 0 }
        val qualityHeight = result.quality.nominalHeight()
        val exceedsTarget: Boolean
        val matchesTarget: Boolean
        val belowPreferred: Boolean
        if (preferred != null && preferredRank != null) {
            // A chosen quality replaces the monitor completely: the user does not want
            // the display resolution to override an explicit preference.
            exceedsTarget = qualityRank > preferredRank
            matchesTarget = qualityRank == preferredRank
            belowPreferred = qualityRank in 1 until preferredRank
        } else {
            exceedsTarget = qualityHeight != null &&
                monitorHeight != null &&
                qualityHeight > monitorHeight * SCREEN_TOLERANCE
            matchesTarget = qualityHeight != null &&
                monitorHeight != null &&
                !exceedsTarget &&
                qualityHeight >= monitorHeight * MATCH_RATIO
            belowPreferred = false
        }
        return SpeedAssessment(
            grade = grade,
            requiredMbps = bitrateMbps,
            limitMbps = limit,
            quality = result.quality,
            exceedsTarget = exceedsTarget,
            matchesTarget = matchesTarget,
            preferredQuality = preferred,
            belowPreferred = belowPreferred,
        )
    }

    private fun voiceAssessment(result: SearchResult, profile: RecommendationProfile): VoiceAssessment {
        val names = buildList {
            result.audioTracks.forEach { track ->
                track.title?.takeIf { it.isNotBlank() }?.let(::add)
                track.language?.takeIf { it.isNotBlank() }?.let(::add)
            }
            addAll(result.audio.filter { it.isNotBlank() })
        }.filter { !isGenericAudioName(it) }
        val normalizedNames = names.map(::normalizeAudioName)
        val best = profile.studios
            .filter { it.rating > 0 }
            .mapNotNull { studio ->
                val studioKey = normalizeAudioName(studio.name)
                if (normalizedNames.any { namesMatch(it, studioKey) }) studio else null
            }
            .maxByOrNull { it.rating }
            ?: return VoiceAssessment(ReleaseGrade.UNKNOWN, studioId = null, studioName = null, rating = null)

        val grade = when {
            best.rating >= 4 -> ReleaseGrade.GOOD
            best.rating == 3 -> ReleaseGrade.WARNING
            else -> ReleaseGrade.BAD
        }
        return VoiceAssessment(grade, best.id, best.name, best.rating)
    }

    private fun seedersAssessment(seeders: Long?): SeedersAssessment {
        val grade = when {
            seeders == null -> ReleaseGrade.UNKNOWN
            seeders >= SEEDERS_GOOD -> ReleaseGrade.GOOD
            seeders >= SEEDERS_WARNING -> ReleaseGrade.WARNING
            else -> ReleaseGrade.BAD
        }
        return SeedersAssessment(grade, seeders)
    }

    private fun requiredBitrateMbps(result: SearchResult): Double? {
        val size = result.size?.takeIf { it > 0 } ?: return null
        val seconds = result.totalSeconds?.takeIf { it > 0 } ?: return null
        return SpeedUnits.bitrateMegabitsPerSecond(size, seconds)
    }

    private fun VideoQuality.nominalHeight(): Int? = when (this) {
        VideoQuality.P720 -> HEIGHT_720
        VideoQuality.P1080 -> HEIGHT_1080
        VideoQuality.P1440 -> HEIGHT_1440
        VideoQuality.P2160 -> HEIGHT_2160
        VideoQuality.UNKNOWN -> null
    }

    private fun VideoQuality.nominalRank(): Int = when (this) {
        VideoQuality.UNKNOWN -> 0
        VideoQuality.P720 -> 1
        VideoQuality.P1080 -> 2
        VideoQuality.P1440 -> RANK_1440
        VideoQuality.P2160 -> RANK_2160
    }

    companion object {
        private const val SEEDERS_TIER_GOOD = 4.0
        private const val SEEDERS_TIER_WARNING = 3.0
        private const val SEEDERS_TIER_UNKNOWN = 2.0
        private const val SEEDERS_TIER_BAD = 1.0
        private const val SPEED_PENALTY_EXCEEDS = -12.0
        private const val SPEED_BONUS_MATCH = 4.0
        private const val SEASON_BONUS = 1_000.0
        private const val HEIGHT_720 = 720
        private const val HEIGHT_1080 = 1080
        private const val HEIGHT_1440 = 1440
        private const val HEIGHT_2160 = 2160
        private const val RANK_1440 = 3
        private const val RANK_2160 = 4

        /** Below 60% of the channel a release plays comfortably. */
        const val FITS_RATIO = 0.60

        /** Up to 85% is playable but leaves little headroom. */
        const val TIGHT_RATIO = 0.85

        /** A window within 20% of the nominal height is treated as a match. */
        const val SCREEN_TOLERANCE = 1.20

        /** Match ratio. */
        const val MATCH_RATIO = 0.80

        /** Seeders good. */
        const val SEEDERS_GOOD = 20L

        /** Seeders warning. */
        const val SEEDERS_WARNING = 6L

        /** Neutral voice rating. */
        const val NEUTRAL_VOICE_RATING = 3
    }
}
