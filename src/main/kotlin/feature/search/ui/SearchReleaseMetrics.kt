package com.github.korurg.feature.search.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.search.domain.SearchReleaseEvaluation
import com.github.korurg.feature.search.domain.SearchReleaseGrade
import com.github.korurg.feature.search.domain.SearchSeedersAssessment
import com.github.korurg.feature.search.domain.SearchSpeedAssessment
import com.github.korurg.feature.search.domain.SearchVoiceAssessment
import com.github.korurg.shared.speed.formatMegabitsPerSecond
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.DangerColor
import com.github.korurg.ui.theme.MutedColor
import com.github.korurg.ui.theme.SuccessColor
import com.github.korurg.ui.theme.WarningColor
import com.github.korurg.ui.widgets.Tooltip

/** The three traffic lights of one release: seeders, speed and dubbing. */
@Composable
fun SearchReleaseMetrics(evaluation: SearchReleaseEvaluation, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MetricCircle(
            icon = Icons.Default.ArrowUpward,
            grade = evaluation.seeders.grade,
            tooltip = seedersTooltip(evaluation.seeders),
        )
        MetricCircle(
            icon = Icons.Default.Speed,
            grade = evaluation.speed.grade,
            tooltip = speedTooltip(evaluation.speed),
        )
        MetricCircle(
            icon = Icons.Default.Mic,
            grade = evaluation.voice.grade,
            tooltip = voiceTooltip(evaluation.voice),
        )
    }
}

@Composable
private fun MetricCircle(icon: ImageVector, grade: SearchReleaseGrade, tooltip: String) {
    val color = gradeColor(grade)
    Tooltip(tooltip) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .background(color.copy(alpha = 0.18f), CircleShape)
                .border(
                    1.dp,
                    color.copy(alpha = if (grade == SearchReleaseGrade.UNKNOWN) 0.40f else 0.65f),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = tooltip,
                tint = color,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

private fun gradeColor(grade: SearchReleaseGrade): Color = when (grade) {
    SearchReleaseGrade.GOOD -> SuccessColor
    SearchReleaseGrade.WARNING -> WarningColor
    SearchReleaseGrade.BAD -> DangerColor
    SearchReleaseGrade.UNKNOWN -> MutedColor
}

@Composable
private fun speedTooltip(speed: SearchSpeedAssessment): String {
    val base = when (speed.grade) {
        SearchReleaseGrade.GOOD -> localizedText(
            "releaseSpeedFits",
            "speed" to formatMegabitsPerSecond(speed.requiredMbps ?: 0.0),
            "limit" to speed.limitMbps,
        )

        SearchReleaseGrade.WARNING -> localizedText(
            "releaseSpeedTight",
            "speed" to formatMegabitsPerSecond(speed.requiredMbps ?: 0.0),
            "limit" to speed.limitMbps,
        )

        SearchReleaseGrade.BAD -> localizedText(
            "releaseSpeedExceeds",
            "speed" to formatMegabitsPerSecond(speed.requiredMbps ?: 0.0),
            "limit" to speed.limitMbps,
        )

        SearchReleaseGrade.UNKNOWN -> localizedText("releaseSpeedUnknown")
    }
    val note = qualityNote(speed)
    return if (note != null) base + "\n" + note else base
}

@Composable
private fun qualityNote(speed: SearchSpeedAssessment): String? {
    val preferred = speed.preferredQuality
    return when {
        preferred != null && speed.exceedsTarget -> localizedText(
            "releaseQualityAbovePreferred",
            "quality" to speed.quality.shortLabel(),
            "preferred" to preferred.shortLabel(),
        )

        preferred != null && speed.belowPreferred -> localizedText(
            "releaseQualityBelowPreferred",
            "quality" to speed.quality.shortLabel(),
            "preferred" to preferred.shortLabel(),
        )

        preferred == null && speed.exceedsTarget -> localizedText(
            "releaseSpeedAboveScreen",
            "quality" to speed.quality.shortLabel(),
        )

        else -> null
    }
}

@Composable
private fun voiceTooltip(voice: SearchVoiceAssessment): String {
    val studio = voice.studioName
    val rating = voice.rating
    return if (studio != null && rating != null) {
        localizedText("releaseVoiceKnown", "studio" to studio, "rating" to rating)
    } else {
        localizedText("releaseVoiceUnknown")
    }
}

@Composable
private fun seedersTooltip(seeders: SearchSeedersAssessment): String = when (val count = seeders.seeders) {
    null -> localizedText("releaseSeedersUnknown")
    else -> localizedText("releaseSeedersKnown", "count" to count)
}

private fun VideoQuality.shortLabel(): String = when (this) {
    VideoQuality.P720 -> "720p"
    VideoQuality.P1080 -> "1080p"
    VideoQuality.P1440 -> "2K"
    VideoQuality.P2160 -> "4K"
    VideoQuality.UNKNOWN -> "?"
}
