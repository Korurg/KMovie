package com.github.korurg.feature.title.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.title.domain.TitleEpisodeProgress
import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.TitleEpisodesModel
import com.github.korurg.feature.title.domain.TitleSeasonRow
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.CardColor
import com.github.korurg.ui.theme.EpisodeStillGradients
import com.github.korurg.ui.theme.WatchedColor
import com.github.korurg.ui.widgets.Poster

private const val PERCENT = 100

/**
 * The series block: season chips over the rows of the selected season.
 *
 * The block works for a series whose episodes came from a catalog and for one whose
 * episodes were parsed out of file names: [TitleSeasonRow.knownEpisodes] and
 * [TitleSeasonRow.availableEpisodes] carry the difference, and an episode with no file is
 * still listed, so the user sees what is missing rather than nothing.
 *
 * The card is the mockup's: one titled card, season chips inside it, rows with a
 * thumbnail, a name, a runtime and an air date, and one trailing control — an active
 * play control for a downloaded episode or one with a suitable release, a muted
 * non-clickable one with the reason when no release can start it.
 */
@Composable
fun SeasonEpisodes(
    episodes: TitleEpisodesModel,
    selectedSeason: Int?,
    playActions: Map<EpisodeRef, EpisodePlayAction>,
    actions: TitleDetailsActions,
    modifier: Modifier = Modifier,
) {
    if (episodes.seasons.isEmpty()) return
    val season = episodes.seasons.firstOrNull { it.season == selectedSeason } ?: episodes.seasons.first()
    CardSurface(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                localizedText("seasonsTitle"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = localizedText(
                    "seasonsSummary",
                    "seasons" to episodes.seasons.size,
                    "episodes" to episodes.totalEpisodes,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 10.dp),
        ) {
            episodes.seasons.forEach { row ->
                SeasonChip(row, row.season == season.season, actions.onSeasonSelected)
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 12.dp),
        ) {
            Text(
                text = season.name ?: localizedText("seasonNumber", "number" to season.season),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = localizedText(
                    "seasonEpisodesCount",
                    "available" to season.availableEpisodes,
                    "total" to season.knownEpisodes,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val continueRef = episodes.continueWatching?.ref
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 10.dp)) {
            season.episodes.forEach { row ->
                val playAction = playActions[row.ref]
                    ?: EpisodePlayAction.Unavailable(EpisodePlayBlock.NO_RELEASE)
                EpisodeLine(row, playAction, actions.onPlayEpisode, isCurrent = row.ref == continueRef)
            }
        }
    }
}

/**
 * One season chip: the number and how much of it is downloaded.
 *
 * Unlike a Material chip it is a plain rounded button, because the selected state is a
 * filled amber pill in the mockup, not an outlined one.
 */
@Composable
private fun SeasonChip(season: TitleSeasonRow, selected: Boolean, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (selected) colors.primary else Color.Transparent,
        shape = RoundedCornerShape(8.dp),
        border = if (selected) null else BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier.clickable { onSelect(season.season) },
    ) {
        Text(
            text = localizedText(
                "seasonChip",
                "number" to season.season,
                "available" to season.availableEpisodes,
                "total" to season.knownEpisodes,
            ),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

/**
 * One episode: number, still, name, runtime with air date, and its state.
 *
 * The state has three shapes and they are exclusive: watched (green tick), in
 * progress (percent and a bar), or not started. A row without a file or a suitable
 * release shows why it cannot start. [isCurrent] is the episode the card resumes
 * from: its name turns primary so the row the hero names is obvious in the list.
 */
@Composable
fun EpisodeLine(
    row: TitleEpisodeRow,
    playAction: EpisodePlayAction,
    onPlay: (TitleEpisodeRow) -> Unit,
    isCurrent: Boolean = false,
) {
    val progress = row.progress
    val watched = progress?.watchedToEnd == true
    Surface(
        color = CardColor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EpisodeNumber(row, watched)
            EpisodeThumb(row)
            // The text column takes the rest of the row (`weight(1f)`), so every row's
            // column is the same width and the play buttons line up in one column at the
            // right edge. Sized by its content instead, the column widened with the
            // length of the name and the button drifted from row to row.
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                EpisodeName(row, watched, isCurrent)
                // The file name is what the user sees in TorrServer and on disk, so it sits
                // under the episode name: the two are not always the same title.
                row.fileName?.takeIf { it.isNotBlank() }?.let { name ->
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                EpisodeMetaRow(row, watched, progress, playAction)
                if (!watched && progress?.started == true) {
                    ProgressFraction(progress.fraction)
                }
            }
            EpisodeTrailing(row, watched, playAction, onPlay)
        }
    }
}

@Composable
private fun EpisodeNumber(row: TitleEpisodeRow, watched: Boolean) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = row.ref.episode?.toString() ?: localizedText("seasonPackLabel"),
        style = MaterialTheme.typography.labelMedium,
        color = if (watched) colors.onSurfaceVariant else colors.outline,
        modifier = Modifier.width(18.dp),
    )
}

@Composable
private fun EpisodeName(row: TitleEpisodeRow, watched: Boolean, isCurrent: Boolean) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = row.name ?: localizedText("episodeUnnamed", "number" to row.ref.episode?.toString().orEmpty()),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
        color = when {
            isCurrent -> colors.primary
            watched -> colors.onSurfaceVariant
            else -> colors.onSurface
        },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun EpisodeMetaRow(
    row: TitleEpisodeRow,
    watched: Boolean,
    progress: TitleEpisodeProgress?,
    playAction: EpisodePlayAction,
) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        row.runtimeMinutes?.let {
            Text(
                "$it ${localizedText("minutesShort")}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
        row.airDate?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        when {
            !row.available && playAction is EpisodePlayAction.Unavailable -> Text(
                localizedText(playAction.reason.toMessageKey()),
                style = MaterialTheme.typography.labelSmall,
                color = colors.outline,
            )

            !row.available -> Text(
                localizedText("episodeNotDownloaded"),
                style = MaterialTheme.typography.labelSmall,
                color = colors.outline,
            )

            watched -> Text(
                localizedText("episodeWatched"),
                style = MaterialTheme.typography.labelSmall,
                color = WatchedColor,
            )

            progress?.started == true -> Text(
                localizedText("episodeInProgress", "percent" to ((progress.fraction * PERCENT).toInt()).toString()),
                style = MaterialTheme.typography.labelSmall,
                color = colors.primary,
            )
        }
    }
}

/** A square-ish still; the mockup's gradient stands in when TMDB has none. */
@Composable
private fun EpisodeThumb(row: TitleEpisodeRow) {
    val shape = RoundedCornerShape(6.dp)
    if (row.stillPath != null) {
        Poster(
            posterPath = row.stillPath,
            fallbackText = null,
            modifier = Modifier.size(width = 58.dp, height = 34.dp).clip(shape),
            size = "w300",
        )
    } else {
        Box(
            Modifier
                .size(width = 58.dp, height = 34.dp)
                .clip(shape)
                .background(stillGradient(row.ref.episode ?: 0)),
        )
    }
}

/**
 * The trailing control: an active play circle for a downloaded episode or one with
 * a suitable release (including a watched one, which can be replayed after scrubbing
 * to the end by mistake), and a muted, non-clickable circle when nothing can start.
 */
@Composable
private fun EpisodeTrailing(
    row: TitleEpisodeRow,
    watched: Boolean,
    playAction: EpisodePlayAction,
    onPlay: (TitleEpisodeRow) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val canPlay = playAction !is EpisodePlayAction.Unavailable
    val background = when {
        !canPlay -> colors.surfaceVariant
        watched -> WatchedColor
        else -> colors.primary
    }
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(background)
            .then(if (canPlay) Modifier.clickable { onPlay(row) } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Default.PlayArrow,
            contentDescription = if (canPlay) localizedText("watch") else null,
            tint = if (canPlay) colors.onPrimary else colors.outline,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** The watched fraction as a thin bar: no numbers, the label above has the percent. */
@Composable
private fun ProgressFraction(fraction: Float) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(colors.surfaceVariant, RoundedCornerShape(2.dp)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(3.dp)
                .background(colors.primary, RoundedCornerShape(2.dp)),
        )
    }
}

/**
 * Placeholder still of an episode without one: a muted gradient picked by number, so
 * the rows look like a film strip instead of a column of empty boxes.
 */
private fun stillGradient(episode: Int): Brush {
    val (start, end) = EpisodeStillGradients[(episode - 1).coerceAtLeast(0) % EpisodeStillGradients.size]
    return Brush.linearGradient(listOf(start, end))
}

/** The card wrapper all blocks share: rounded surface with a hairline border. */
@Composable
fun CardSurface(
    modifier: Modifier = Modifier,
    maxWidth: Dp = CardMaxWidth,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().widthIn(max = maxWidth),
    ) {
        Column(Modifier.padding(14.dp)) { content() }
    }
}
