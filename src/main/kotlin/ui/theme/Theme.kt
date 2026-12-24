package com.github.korurg.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Colours of the app, in one place.
 *
 * The dark scheme and the handful of semantic colours that are not in the Material
 * scheme (a card's fill, the "download" green, the rating yellow) used to be literals
 * copied into a dozen files: a theme change meant editing each copy, and the copies
 * had already drifted. `Color(0x…)` belongs in this package.
 */
val AppColorScheme = darkColorScheme(
    primary = Color(0xFFF39C12),
    onPrimary = Color(0xFF1C2833),

    secondary = Color(0xFFBDC3C7),
    onSecondary = Color(0xFF1C2833),

    tertiary = Color(0xFFF39C12),
    onTertiary = Color(0xFF1C2833),

    background = Color(0xFF1C2833),
    onBackground = Color(0xFFECF0F1),

    surface = Color(0xFF2C3E50),
    onSurface = Color(0xFFECF0F1),

    surfaceVariant = Color(0xFF34495E),
    onSurfaceVariant = Color(0xFFBDC3C7),

    outline = Color(0xFF566573),
    outlineVariant = Color(0xFF34495E),
)

/** Fill of a card, a list row and a settings block. */
val CardColor = Color(0xFF243342)

/** A healthy state: TorrServer running, seeding, a finished download. */
val SuccessColor = Color(0xFF81C784)

/** Green of "watched", matching the mockup's tick on an episode row. */
val WatchedColor = Color(0xFF7FD1A0)

/** A warning state: on the edge of the channel or an average studio rating. */
val WarningColor = Color(0xFFF5C15C)

/** A bad state: won't play, low-rated voice or too few seeders. */
val DangerColor = Color(0xFFE57373)

/** Missing data: the criterion could not be evaluated. */
val MutedColor = Color(0xFF8FA1B3)

/** The rating and award accent; identical to [AppColorScheme.primary] on purpose. */
val RatingColor = Color(0xFFF39C12)

/** Poster placeholder gradient for cards without a cached image. */
val PosterPlaceholderStart = Color(0xFF33536A)

/** Poster placeholder end. */
val PosterPlaceholderEnd = Color(0xFF1E3040)

/** Base fill of loading skeleton placeholders. */
val SkeletonBaseColor = Color(0xFF2B3D4F)

/** Moving highlight of loading skeleton placeholders. */
val SkeletonHighlightColor = Color(0xFF3E5468)

/** Selected chip whose value is not offered by the current result set. */
val UnavailableChipContainer = Color(0xFF756C4C)

/** Unavailable chip label. */
val UnavailableChipLabel = Color(0xFFF1E4BE)

/** TMDB source badge in the search field and media badges. */
val TmdbBadgeBackground = Color(0x2264B5F6)

/** TMDB badge foreground. */
val TmdbBadgeForeground = Color(0xFF64B5F6)

/** TMDB badge text color. */
val TmdbBadgeTextColor = Color(0xFF90CAF9)

/** Star colour of a TMDB rating badge. */
val RatingStarColor = Color(0xFFF1C40F)

/** Torrent state badge colours. */
val StateDownloadingColor = Color(0xFF64B5F6)

/** State preparing color. */
val StatePreparingColor = Color(0xFFF1C40F)

/** Avatar circle colours and initials, stable per person name. */
val PersonAvatarColors = listOf(
    Color(0xFF8FB3D9),
    Color(0xFFC9A27A),
    Color(0xFF9D8FC4),
    Color(0xFF7FB3A3),
    Color(0xFFC48F8F),
    Color(0xFFB3C9A2),
)

/** Person avatar initial color. */
val PersonAvatarInitialColor = Color(0xFF16212A)

/** Placeholder gradients of episode stills without a poster path. */
val EpisodeStillGradients = listOf(
    Color(0xFF3B5A72) to Color(0xFF16232E),
    Color(0xFF4A3C5E) to Color(0xFF1D1626),
    Color(0xFF5A4A32) to Color(0xFF221A10),
    Color(0xFF2E5A52) to Color(0xFF101F1C),
    Color(0xFF5A3A3A) to Color(0xFF221010),
    Color(0xFF354A6B) to Color(0xFF121A26),
)
