package com.github.korurg.database

import com.github.korurg.database.domain.application.TitleSaveRequest
import com.github.korurg.database.entity.tmdb.TmdbTitle
import com.github.korurg.database.mapper.toTmdbSaveRequest
import com.github.korurg.database.mapper.toTmdbTranslation
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.kt.KSqlClient

/**
 * Writes application title metadata into the normalized TMDB tables.
 *
 * An unchanged card save only refreshes the translation, so opening a title does not
 * move the TMDB details timestamp that the daily refresh policy reads.
 */
internal class TitleTmdbWriter(sql: KSqlClient) {
    private val tmdbTitles = TmdbTitleCoreRepository(sql)

    fun saveTitle(request: TitleSaveRequest, now: Long): Long {
        val existing = tmdbTitles.titleEntity(request.mediaType, request.tmdbId)
        if (existing == null) return saveMetadata(request, existing = null, now)
        if (!hasChangedMetadata(request, existing)) {
            tmdbTitles.saveTranslation(existing.id, request.translation.toTmdbTranslation(), now)
            return existing.id
        }
        return saveMetadata(request, existing, now)
    }

    private fun saveMetadata(request: TitleSaveRequest, existing: TmdbTitle?, now: Long): Long {
        val year = request.releaseYear?.toString()
        val releaseDate = if (request.mediaType == MediaType.MOVIE) existing?.releaseDate ?: year else null
        val firstAirDate = if (request.mediaType == MediaType.TV) existing?.firstAirDate ?: year else null
        return tmdbTitles.saveTitle(
            request.toTmdbSaveRequest(releaseDate = releaseDate, firstAirDate = firstAirDate),
            now,
        ).id
    }

    private fun hasChangedMetadata(request: TitleSaveRequest, existing: TmdbTitle): Boolean {
        val existingDate = if (request.mediaType == MediaType.MOVIE) existing.releaseDate else existing.firstAirDate
        return (request.posterPath != null && request.posterPath != existing.posterPath) ||
            (request.backdropPath != null && request.backdropPath != existing.backdropPath) ||
            (request.voteAverage != null && request.voteAverage != existing.voteAverage) ||
            (request.releaseYear != null && existingDate == null)
    }
}
