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
