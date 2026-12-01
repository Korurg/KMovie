package com.github.korurg.feature.episodes

import com.github.korurg.feature.episodes.domain.CardPerson
import com.github.korurg.feature.episodes.domain.TitleCard
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.shared.media.MediaType
import com.github.korurg.tmdb.domain.TmdbTitleDetails

/**
 * Assembles the title card from whatever metadata answered.
 *
 * This is the class that makes TMDB optional. The screen asks it for a [TitleCard] and
 * renders fields; it never branches on whether the catalog responded, so a title that
 * is only a release name looks like the same screen with fewer blocks filled.
 *
 * The rules are:
 * - the target is the floor: it always knows a name, a type and usually a year;
 * - TMDB details override the floor field by field, never wholesale, so a partial
 *   answer (or none) still leaves a usable card;
 * - nothing is invented: an absent field stays null and the screen skips its block.
 */
object TitleCardBuilder {

    /**
     * [details] is `null` when TMDB is switched off, has no key, could not be reached
     * or simply does not know the title.
     */
    fun build(target: TitleTarget, details: TmdbTitleDetails?): TitleCard {
        val floor = floorOf(target)
        return TitleCard(
            mediaType = details?.type ?: floor.mediaType,
            title = details?.title?.takeIf { it.isNotBlank() } ?: floor.title,
            originalTitle = details?.originalTitle?.takeIf { it.isNotBlank() } ?: floor.originalTitle,
            releaseYear = details?.releaseYear ?: floor.releaseYear,
            posterPath = details?.posterPath,
            backdropPath = details?.backdropPath,
            voteAverage = details?.voteAverage?.takeIf { it > 0.0 },
            tagline = details?.tagline?.takeIf { it.isNotBlank() },
            overview = details?.overview?.takeIf { it.isNotBlank() },
            genres = details?.genres?.map { it.name }.orEmpty(),
            countries = details?.countries.orEmpty(),
            runtimeMinutes = details?.minutes,
            numberOfSeasons = details?.numberOfSeasons,
            numberOfEpisodes = details?.numberOfEpisodes,
            cast = details?.cast?.map { CardPerson(it.name, it.character, null) }.orEmpty(),
            directors = details?.directors.orEmpty(),
            imdbId = details?.imdbId?.takeIf { it.isNotBlank() },
            homepage = details?.homepage?.takeIf { it.isNotBlank() },
            hasMetadata = details != null,
            resumeFile = (target as? TitleTarget.Resume)?.let {
                TitleCard.ResumeFile(it.torrentHash, it.filePath, it.fileName, it.season, it.episode)
            },
        )
    }

    /**
     * What is known without any catalog: the name and the year, and the type when the
     * entry point knew it.
     */
    private fun floorOf(target: TitleTarget): TitleCard = when (target) {
        is TitleTarget.Tmdb -> TitleCard(
            mediaType = target.type,
            title = target.title,
            originalTitle = target.originalTitle,
            releaseYear = target.releaseYear,
            posterPath = null,
            backdropPath = null,
            voteAverage = null,
            tagline = null,
            overview = null,
            genres = emptyList(),
            countries = emptyList(),
            runtimeMinutes = null,
            numberOfSeasons = null,
            numberOfEpisodes = null,
            cast = emptyList(),
            directors = emptyList(),
            imdbId = null,
            homepage = null,
            hasMetadata = false,
        )

        is TitleTarget.Resume -> TitleCard(
            mediaType = target.type,
            title = target.name,
            originalTitle = null,
            releaseYear = target.year,
            posterPath = null,
            backdropPath = null,
            voteAverage = null,
            tagline = null,
            overview = null,
            genres = emptyList(),
            countries = emptyList(),
            runtimeMinutes = null,
            numberOfSeasons = null,
            numberOfEpisodes = null,
            cast = emptyList(),
            directors = emptyList(),
            imdbId = null,
            homepage = null,
            hasMetadata = false,
        )

        is TitleTarget.Release -> TitleCard(
            mediaType = target.type,
            title = target.name,
            originalTitle = target.originalName,
            releaseYear = target.year,
            posterPath = null,
            backdropPath = null,
            voteAverage = null,
            tagline = null,
            overview = null,
            genres = emptyList(),
            countries = emptyList(),
            runtimeMinutes = null,
            numberOfSeasons = null,
            numberOfEpisodes = null,
            cast = emptyList(),
            directors = emptyList(),
            imdbId = null,
            homepage = null,
            hasMetadata = false,
        )
    }
}

/** A media type for a release the entry point could not classify. */
val TitleTarget.mediaType: MediaType
    get() = when (this) {
        is TitleTarget.Tmdb -> type
        is TitleTarget.Release -> type
        is TitleTarget.Resume -> type
    }
