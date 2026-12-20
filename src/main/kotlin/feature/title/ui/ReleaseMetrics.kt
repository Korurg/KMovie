package com.github.korurg.feature.title.ui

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
import com.github.korurg.feature.title.domain.TitleReleaseEvaluation
import com.github.korurg.feature.title.domain.TitleReleaseGrade
import com.github.korurg.feature.title.domain.TitleSeedersAssessment
import com.github.korurg.feature.title.domain.TitleSpeedAssessment
import com.github.korurg.feature.title.domain.TitleVoiceAssessment
import com.github.korurg.shared.speed.formatMegabitsPerSecond
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.DangerColor
import com.github.korurg.ui.theme.MutedColor
import com.github.korurg.ui.theme.SuccessColor
import com.github.korurg.ui.theme.WarningColor
import com.github.korurg.ui.widgets.Tooltip

/**
 * The three traffic lights of one release: seeders, speed and dubbing, in priority
 * order.
 *
 * Variant B of the mockup: circles carry the colour and the icon, exact numbers and
 * the reason are in the hover tooltip. The icon shape differs per criterion, so the
 * row is still readable without colour.
 */
@Composable
fun ReleaseMetrics(evaluation: TitleReleaseEvaluation, modifier: Modifier = Modifier) {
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
private fun MetricCircle(icon: ImageVector, grade: TitleReleaseGrade, tooltip: String) {
    val color = gradeColor(grade)
    Tooltip(tooltip) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .background(color.copy(alpha = 0.18f), CircleShape)
                .border(
                    1.dp,
                    color.copy(alpha = if (grade == TitleReleaseGrade.UNKNOWN) 0.40f else 0.65f),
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

private fun gradeColor(grade: TitleReleaseGrade): Color = when (grade) {
    TitleReleaseGrade.GOOD -> SuccessColor
    TitleReleaseGrade.WARNING -> WarningColor
    TitleReleaseGrade.BAD -> DangerColor
    TitleReleaseGrade.UNKNOWN -> MutedColor
}

@Composable
private fun speedTooltip(speed: TitleSpeedAssessment): String {
    val base = when (speed.grade) {
        TitleReleaseGrade.GOOD -> localizedText(
            "releaseSpeedFits",
            "speed" to formatMegabitsPerSecond(speed.requiredMbps ?: 0.0),
            "limit" to speed.limitMbps,
        )

        TitleReleaseGrade.WARNING -> localizedText(
            "releaseSpeedTight",
            "speed" to formatMegabitsPerSecond(speed.requiredMbps ?: 0.0),
            "limit" to speed.limitMbps,
        )

        TitleReleaseGrade.BAD -> localizedText(
            "releaseSpeedExceeds",
            "speed" to formatMegabitsPerSecond(speed.requiredMbps ?: 0.0),
            "limit" to speed.limitMbps,
        )

        TitleReleaseGrade.UNKNOWN -> localizedText("releaseSpeedUnknown")
    }
    val note = qualityNote(speed)
    return if (note != null) base + "\n" + note else base
}

@Composable
private fun qualityNote(speed: TitleSpeedAssessment): String? {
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
private fun voiceTooltip(voice: TitleVoiceAssessment): String {
    val studio = voice.studioName
    val rating = voice.rating
    return if (studio != null && rating != null) {
        localizedText("releaseVoiceKnown", "studio" to studio, "rating" to rating)
    } else {
        localizedText("releaseVoiceUnknown")
    }
}

@Composable
private fun seedersTooltip(seeders: TitleSeedersAssessment): String = when (val count = seeders.seeders) {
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
