package com.github.korurg.shared.episode

/**
 * Reads season and episode numbers out of a torrent file path.
 *
 * Release names are the only source a Jackett-born series has, so this parser is not
 * a helper for TMDB titles: it is the primary catalog of a series the library knows
 * nothing else about. It therefore never guesses. A number it did not see stays null
 * and the file is left unmapped, which the screen shows honestly as "no episode" —
 * better than attaching an episode to the wrong file.
 *
 * Supported shapes, in the order they are tried:
 * - `S02E03`, `s2e3`, `S02.E03`, `S02 E03`, `s01ep01` and a range `S02E01-E02`,
 *   `S02E01E02`, `S02EP01-EP02`;
 * - `2x03`, the older `show.2x03.mkv` form;
 * - `1-01. Роза.mkv`, `[1-04].mkv`: the release index some Russian packs use;
 * - `Season 2`, `Сезон 2`, `S02` as season folders or tokens in the path, and the
 *   number-first folder `1 Сезон`/`2 Season` those packs also use;
 * - a bare `03.mkv`, `Серия 5.avi` when a season was found in the same path.
 *
 * Protection against technical tokens: a season above [MAX_SEASON] and an episode
 * above [MAX_EPISODE] are dropped, and the `NxM` form rejects the resolution pair
 * `1920x1080`, which is the only place a resolution resembles a season and episode.
 */
object EpisodeNameParser {

    /**
     * Bumped when the parser learns a new shape, so stored mappings can be refreshed.
     * Version 2 added the number-first season folder and the `1-01` release index.
     * Version 3 added the `ep` spelling (`Sherlock.s01ep01`) that VLC-era packs use;
     * before it the file read as a season pack and every episode of a season pointed
     * at one row. Version 4 added an episode number before a title inside a season
     * folder (`Season_15/01. Title.mkv`).
     */
    const val VERSION: Int = 4

    private const val MAX_SEASON = 50
    private const val MAX_EPISODE = 2000

    /** A range longer than this is a pack, not an episode: `S02E01-E12` is season-level. */
    private const val MAX_RANGE = 4

    private val seasonEpisode = Regex(
        """(?iu)(?<![a-z0-9])s(\d{1,2})[\s._-]*(?:ep|e)(\d{1,4})""" +
            """(?:[\s._-]*(?:-|ep|e|\+)[\s._-]*(?:ep|e)?(\d{1,4}))?(?![0-9])""",
    )
    private val crossEpisode = Regex("""(?iu)(?<![a-z0-9])(\d{1,2})x(\d{1,3})(?![0-9])""")

    /**
     * The release index at the very start of a name: `1-01. Роза`, `[1-04]`, `2-00.`.
     *
     * It has to be anchored: a number pair in the middle of a name is as likely to be
     * a year range or a resolution as an episode, and this form is only used as a
     * prefix by the packs that use it at all.
     */
    private val releaseIndex = Regex("""(?iu)^[\[(]?(\d{1,2})[\s._-]+(\d{1,4})[\])]?(?![0-9])""")

    private val seasonToken = Regex("""(?iu)(?<![a-z0-9])(?:s|season|сезон)[\s._-]*(\d{1,2})(?![0-9])""")
    private val seasonFolder = Regex("""(?iu)^(?:s|season|сезон)[\s._-]*(\d{1,2})$""")

    /** The number-first folder of the same packs: `1 Сезон`, `2 Season`. */
    private val seasonFolderReverse = Regex("""(?iu)^(\d{1,2})[\s._-]*(?:season|сезон|сезоны)$""")
    private val bareNumber = Regex("""(?iu)^(?:ep?|e|серия|серии|сезон|s)?[\s._-]*(\d{1,4})$""")

    /**
     * An episode number at the start of a file name followed by a title:
     * `01. Назад и в будущее`, `02 - Title`. Only read when a season is already known
     * from the folder or fallback, so a film or a season-less file is not guessed.
     */
    private val leadingEpisode = Regex("""(?iu)^(?:ep?|e|серия|серии)?[\s._-]*(\d{1,4})[\s._-]+(?=[^\s\d])""")

    /**
     * Parses [path], which may include folders: `Show/Season 2/03.mkv`.
     *
     * [fallbackSeason] is used when the name has an episode number but no season; the
     * caller passes the season it already knows for the folder chain.
     */
    fun parse(path: String, fallbackSeason: Int? = null): ParsedEpisode {
        val name = path.substringAfterLast('/').substringBeforeLast('.')
        val seasonFromPath = seasonFromFolder(path)
        val seasonEpisode = parseSeasonEpisode(name, seasonFromPath, fallbackSeason)
        if (seasonEpisode != null) return seasonEpisode
        val numbered = parseNumbered(name, fallbackSeason ?: seasonFromPath)
        if (numbered != null) return numbered
        // A season with no episode number: the file (or the folder) covers the season.
        val season = seasonFromPath ?: seasonToken.find(name)?.groupValues?.get(1)?.toIntOrNull()
        return ParsedEpisode(season = season.orNullIfValidSeason(), episode = null, episodeEnd = null)
    }

    private fun parseSeasonEpisode(name: String, seasonFromPath: Int?, fallbackSeason: Int?): ParsedEpisode? {
        val match = seasonEpisode.find(name) ?: return null
        val season = match.groupValues[1].toIntOrNull().orNullIfValidSeason()
        return if (season == null) {
            // `S99E03` is a marker, but 99 is not a season: fall through to the
            // folder-derived season instead of trusting the marker.
            ParsedEpisode(seasonFromPath ?: fallbackSeason, null, null)
        } else {
            // An episode number that is out of range is not an episode: the file is
            // left unmapped instead of being folded into the season pack.
            val episode = match.groupValues[2].toIntOrNull().orNullIfValidEpisode()
            if (episode == null) {
                ParsedEpisode(null, null, null)
            } else {
                val end = match.groupValues[3].toIntOrNull().orNullIfValidEpisode()
                ParsedEpisode(
                    season = season,
                    episode = episode,
                    episodeEnd = end?.takeIf { it > episode && it - episode <= MAX_RANGE },
                )
            }
        }
    }

    private fun parseNumbered(name: String, knownSeason: Int?): ParsedEpisode? {
        // `1920x1080` cannot reach here with a valid season: the first group is
        // capped at two digits, so the resolution is filtered by the guards.
        val pair = crossEpisode.find(name)?.let(::validPair)
            ?: releaseIndex.find(name)?.let(::validPair)
        if (pair != null) {
            return ParsedEpisode(season = pair.first, episode = pair.second, episodeEnd = null)
        }
        val episode = bareNumber.matchEntire(name)?.groupValues?.get(1)?.toIntOrNull()
        if (episode != null && episode.isValidEpisode() && knownSeason != null) {
            return ParsedEpisode(season = knownSeason, episode = episode, episodeEnd = null)
        }
        val leading = if (knownSeason != null) {
            leadingEpisode.find(name)?.groupValues?.get(1)?.toIntOrNull()
                ?.takeIf { it.isValidEpisode() }
                ?.let { ParsedEpisode(season = knownSeason, episode = it, episodeEnd = null) }
        } else {
            null
        }
        return leading
    }

    private fun validPair(match: MatchResult): Pair<Int, Int>? {
        val season = match.groupValues[1].toIntOrNull()?.takeIf { it.isValidSeason() }
        val episode = match.groupValues[2].toIntOrNull()?.takeIf { it.isValidEpisode() }
        return if (season != null && episode != null) season to episode else null
    }

    /**
     * Season folder nearest to the file: `Show/Season 2/03.mkv` answers 2, and the
     * number-first `Show/1 Сезон/1-01.mkv` answers 1 as well.
     *
     * Only folders, not the file name, and the nearest one wins, so a nested
     * `Season 1/Season 2` does not mislabel the episodes inside.
     */
    fun seasonFromFolder(path: String): Int? {
        val folders = path.substringBeforeLast('/', "").split('/').filter { it.isNotBlank() }
        return folders.asReversed().firstNotNullOfOrNull { folder ->
            val trimmed = folder.trim()
            (
                seasonFolder.find(trimmed)?.groupValues?.get(1)
                    ?: seasonFolderReverse.find(trimmed)?.groupValues?.get(1)
                )
                ?.toIntOrNull()
                .orNullIfValidSeason()
        }
    }

    private fun Int.isValidSeason(): Boolean = this in 1..MAX_SEASON

    /**
     * Episode 0 is allowed on purpose: specials are numbered `2-00` and `S02E00` in
     * the packs that carry them, and dropping the number turns them into a season.
     */
    private fun Int.isValidEpisode(): Boolean = this in 0..MAX_EPISODE

    private fun Int?.orNullIfValidSeason(): Int? = this?.takeIf { it.isValidSeason() }

    private fun Int?.orNullIfValidEpisode(): Int? = this?.takeIf { it.isValidEpisode() }
}
