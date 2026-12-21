package com.github.korurg.database

import com.github.korurg.database.domain.tmdb.TmdbSeasonRecord
import com.github.korurg.database.domain.tmdb.TmdbSeasonSaveRequest
import com.github.korurg.database.entity.tmdb.TmdbSeason
import com.github.korurg.database.entity.tmdb.TmdbSeasonTranslation
import com.github.korurg.database.entity.tmdb.id
import com.github.korurg.database.entity.tmdb.language
import com.github.korurg.database.entity.tmdb.season
import com.github.korurg.database.entity.tmdb.seasonNumber
import com.github.korurg.database.entity.tmdb.tmdbTitle
import com.github.korurg.shared.language.Language
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.asc
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/** Seasons and their localized text for a TMDB title. */
internal class TmdbTitleSeasonRepository(private val sql: KSqlClient) {

    fun saveSeasons(titleId: Long, seasons: List<TmdbSeasonSaveRequest>, now: Long) {
        val existing = sql.createQuery(TmdbSeason::class) {
            where(table.tmdbTitle.id eq titleId)
            select(table)
        }.execute().associateBy { it.seasonNumber }
        val requests = seasons.distinctBy { it.seasonNumber }
        requests.forEach { request -> upsertSeason(titleId, existing[request.seasonNumber], request, now) }
        val keep = requests.map { it.seasonNumber }.toSet()
        val dead = existing.values.filter { it.seasonNumber !in keep }.map { it.id }
        if (dead.isNotEmpty()) {
            sql.createDelete(TmdbSeason::class) {
                where(table.id valueIn dead)
            }.execute()
        }
    }

    fun seasons(titleId: Long, language: Language): List<TmdbSeasonRecord> {
        val seasons = sql.createQuery(TmdbSeason::class) {
            where(table.tmdbTitle.id eq titleId)
            orderBy(table.seasonNumber.asc())
            select(table)
        }.execute()
        if (seasons.isEmpty()) return emptyList()
        val languages = listOf(language, Language.FALLBACK).distinct()
        val translations = sql.createQuery(TmdbSeasonTranslation::class) {
            where(table.season.id valueIn seasons.map { it.id })
            where(table.language valueIn languages)
            select(table)
        }.execute().groupBy { it.season.id }.mapValues { (_, rows) ->
            rows.associateBy { it.language }
        }
        return seasons.map { season ->
            val byLanguage = translations[season.id].orEmpty()
            val text = byLanguage[language] ?: byLanguage[Language.FALLBACK]
            TmdbSeasonRecord(
                id = season.id,
                seasonNumber = season.seasonNumber,
                tmdbSeasonId = season.tmdbSeasonId,
                name = text?.name,
                overview = text?.overview,
                episodeCount = season.episodeCount,
                airDate = season.airDate,
                posterPath = season.posterPath,
            )
        }
    }

    private fun upsertSeason(titleId: Long, existing: TmdbSeason?, request: TmdbSeasonSaveRequest, now: Long) {
        val episodeCount = if (request.episodeCount > 0) request.episodeCount else existing?.episodeCount ?: 0
        val draft = TmdbSeason {
            existing?.let { id = it.id }
            tmdbTitle { id = titleId }
            seasonNumber = request.seasonNumber
            tmdbSeasonId = request.tmdbSeasonId ?: existing?.tmdbSeasonId
            this.episodeCount = episodeCount
            airDate = request.airDate ?: existing?.airDate
            posterPath = request.posterPath ?: existing?.posterPath
            createdAt = existing?.createdAt ?: now
            updatedAt = now
        }
        val stored = sql.saveOrInsert(existing, draft)
        saveTranslation(stored.id, request, now)
    }

    private fun saveTranslation(seasonId: Long, request: TmdbSeasonSaveRequest, now: Long) {
        val existing = sql.createQuery(TmdbSeasonTranslation::class) {
            where(table.season.id eq seasonId)
            where(table.language eq request.language)
            select(table)
        }.fetchOneOrNull()
        val draft = TmdbSeasonTranslation {
            existing?.let { id = it.id }
            season { id = seasonId }
            language = request.language
            name = request.name
            overview = request.overview ?: existing?.overview
            updatedAt = now
        }
        sql.saveOrInsert(existing, draft)
    }
}
