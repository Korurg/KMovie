package com.github.korurg.database

import com.github.korurg.database.domain.tmdb.TmdbTitleGenreRecord
import com.github.korurg.database.domain.tmdb.TmdbTitleRecord
import com.github.korurg.database.domain.tmdb.TmdbTitleSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbTitleTranslationRecord
import com.github.korurg.database.entity.tmdb.TmdbGenre
import com.github.korurg.database.entity.tmdb.TmdbGenreTranslation
import com.github.korurg.database.entity.tmdb.TmdbTitle
import com.github.korurg.database.entity.tmdb.TmdbTitleGenre
import com.github.korurg.database.entity.tmdb.TmdbTitleTranslation
import com.github.korurg.database.entity.tmdb.genre
import com.github.korurg.database.entity.tmdb.genreId
import com.github.korurg.database.entity.tmdb.id
import com.github.korurg.database.entity.tmdb.language
import com.github.korurg.database.entity.tmdb.media
import com.github.korurg.database.entity.tmdb.mediaType
import com.github.korurg.database.entity.tmdb.tmdbId
import com.github.korurg.database.entity.tmdb.tmdbTitle
import com.github.korurg.database.mapper.toRecord
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn
import com.github.korurg.database.domain.tmdb.TmdbTitleTranslation as TmdbTitleTranslationInput

/** Internal queries and writes of [TmdbTitleRepository] for titles, text and genres. */
internal class TmdbTitleCoreRepository(private val sql: KSqlClient) {

    fun titleEntity(mediaType: MediaType, tmdbId: Long): TmdbTitle? = sql.createQuery(TmdbTitle::class) {
        where(table.mediaType eq mediaType)
        where(table.tmdbId eq tmdbId)
        select(table)
    }.fetchOneOrNull()

    fun titleEntityById(id: Long): TmdbTitle? = sql.createQuery(TmdbTitle::class) {
        where(table.id eq id)
        select(table)
    }.fetchOneOrNull()

    fun ensureTitle(mediaType: MediaType, tmdbId: Long, now: Long): TmdbTitle =
        titleEntity(mediaType, tmdbId) ?: sql.saveOrInsert(
            null,
            TmdbTitle {
                this.tmdbId = tmdbId
                this.mediaType = mediaType
                createdAt = now
                updatedAt = now
            },
        )

    fun saveTitle(request: TmdbTitleSaveRequest, now: Long): TmdbTitleRecord {
        val existing = titleEntity(request.mediaType, request.tmdbId)
        val draft = TmdbTitle {
            existing?.let { id = it.id }
            this.tmdbId = request.tmdbId
            mediaType = request.mediaType
            originalLanguage = pick(request.originalLanguage, existing?.originalLanguage)
            posterPath = pick(request.posterPath, existing?.posterPath)
            backdropPath = pick(request.backdropPath, existing?.backdropPath)
            releaseDate = pick(request.releaseDate, existing?.releaseDate)
            firstAirDate = pick(request.firstAirDate, existing?.firstAirDate)
            lastAirDate = pick(request.lastAirDate, existing?.lastAirDate)
            status = pick(request.status, existing?.status)
            runtimeMinutes = pick(request.runtimeMinutes, existing?.runtimeMinutes)
            episodeRunTimeMinutes = pick(request.episodeRunTimeMinutes, existing?.episodeRunTimeMinutes)
            numberOfSeasons = pick(request.numberOfSeasons, existing?.numberOfSeasons)
            numberOfEpisodes = pick(request.numberOfEpisodes, existing?.numberOfEpisodes)
            homepage = pick(request.homepage, existing?.homepage)
            imdbId = pick(request.imdbId, existing?.imdbId)
            tvdbId = pick(request.tvdbId, existing?.tvdbId)
            budget = pick(request.budget, existing?.budget)
            revenue = pick(request.revenue, existing?.revenue)
            voteAverage = pick(request.voteAverage, existing?.voteAverage)
            voteCount = pick(request.voteCount, existing?.voteCount)
            popularity = pick(request.popularity, existing?.popularity)
            adult = pick(request.adult, existing?.adult)
            detailsFetchedAt = request.detailsFetchedAt ?: existing?.detailsFetchedAt
            createdAt = existing?.createdAt ?: now
            updatedAt = now
        }
        val saved = sql.saveOrInsert(existing, draft)
        saveTranslation(saved.id, request.translation, now)
        request.genreIds?.let { replaceGenres(saved.id, request.mediaType, it) }
        return checkNotNull(titleEntityById(saved.id)).toRecord()
    }

    fun saveTranslation(titleId: Long, translation: TmdbTitleTranslationInput, now: Long): TmdbTitleTranslationRecord {
        val existing = translationEntity(titleId, translation.language)
        val draft = TmdbTitleTranslation {
            existing?.let { id = it.id }
            tmdbTitle { id = titleId }
            language = translation.language
            title = translation.title
            originalTitle = translation.originalTitle ?: existing?.originalTitle
            overview = translation.overview ?: existing?.overview
            tagline = translation.tagline ?: existing?.tagline
            updatedAt = now
        }
        val saved = sql.saveOrInsert(existing, draft)
        return saved.toRecord()
    }

    fun translation(titleId: Long, language: Language): TmdbTitleTranslation? {
        val rows = sql.createQuery(TmdbTitleTranslation::class) {
            where(table.tmdbTitle.id eq titleId)
            where(table.language valueIn listOf(language, Language.FALLBACK).distinct())
            select(table)
        }.execute()
        return pickTranslation(rows.associateBy { it.language }, language)
    }

    fun translations(titleId: Long): List<TmdbTitleTranslation> = sql.createQuery(TmdbTitleTranslation::class) {
        where(table.tmdbTitle.id eq titleId)
        select(table)
    }.execute()

    fun replaceGenres(titleId: Long, mediaType: MediaType, genreIds: Collection<Int>) {
        val ids = genreIds.distinct()
        sql.createDelete(TmdbTitleGenre::class) {
            where(table.tmdbTitle.id eq titleId)
        }.execute()
        if (ids.isEmpty()) return
        val existing = sql.createQuery(TmdbGenre::class) {
            where(table.media eq mediaType)
            where(table.genreId valueIn ids)
            select(table)
        }.execute().associateBy { it.genreId }
        ids.forEach { genreId ->
            val storedGenre = existing[genreId] ?: sql.saveOrInsert(
                null,
                TmdbGenre {
                    media = mediaType
                    this.genreId = genreId
                },
            )
            sql.save(
                TmdbTitleGenre {
                    tmdbTitle { id = titleId }
                    genre { id = storedGenre.id }
                },
            )
        }
    }

    fun genres(titleId: Long, language: Language): List<TmdbTitleGenreRecord> {
        val links = sql.createQuery(TmdbTitleGenre::class) {
            where(table.tmdbTitle.id eq titleId)
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyList()
        val genreIds = links.map { it.genre.id }.distinct()
        val genres = sql.createQuery(TmdbGenre::class) {
            where(table.id valueIn genreIds)
            select(table)
        }.execute().associateBy { it.id }
        val languages = listOf(language, Language.FALLBACK).distinct()
        val names = sql.createQuery(TmdbGenreTranslation::class) {
            where(table.language valueIn languages)
            where(table.genre.id valueIn genreIds)
            select(table)
        }.execute().groupBy { it.genre.id }.mapValues { (_, rows) ->
            rows.associate { it.language to it.name }
        }
        return links.mapNotNull { link ->
            val genre = genres[link.genre.id] ?: return@mapNotNull null
            val byLanguage = names[genre.id].orEmpty()
            TmdbTitleGenreRecord(
                genreId = genre.genreId,
                name = pickTranslation(byLanguage, language),
            )
        }.distinctBy { it.genreId }.sortedBy { it.genreId }
    }

    private fun translationEntity(titleId: Long, language: Language): TmdbTitleTranslation? =
        sql.createQuery(TmdbTitleTranslation::class) {
            where(table.tmdbTitle.id eq titleId)
            where(table.language eq language)
            select(table)
        }.fetchOneOrNull()

    private fun <T> pick(incoming: T?, existing: T?): T? = if (incoming != null) incoming else existing
}
