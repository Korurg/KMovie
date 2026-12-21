package com.github.korurg.database

import com.github.korurg.database.domain.tmdb.TmdbEpisodeRecord
import com.github.korurg.database.domain.tmdb.TmdbEpisodeSaveRequest
import com.github.korurg.database.entity.tmdb.TmdbEpisode
import com.github.korurg.database.entity.tmdb.TmdbEpisodeTranslation
import com.github.korurg.database.entity.tmdb.TmdbSeason
import com.github.korurg.database.entity.tmdb.episode
import com.github.korurg.database.entity.tmdb.episodeNumber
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

/** Episodes and their localized text for one TMDB season. */
internal class TmdbTitleEpisodeRepository(private val sql: KSqlClient) {

    fun saveEpisodes(titleId: Long, seasonNumber: Int, episodes: List<TmdbEpisodeSaveRequest>, now: Long) {
        val seasonId = ensureSeason(titleId, seasonNumber, episodes.size, now)
        val existing = sql.createQuery(TmdbEpisode::class) {
            where(table.season.id eq seasonId)
            select(table)
        }.execute().associateBy { it.episodeNumber }
        val requests = episodes.distinctBy { it.episodeNumber }
        requests.forEach { request -> upsertEpisode(seasonId, existing[request.episodeNumber], request, now) }
        val keep = requests.map { it.episodeNumber }.toSet()
        val dead = existing.values.filter { it.episodeNumber !in keep }.map { it.id }
        if (dead.isNotEmpty()) {
            sql.createDelete(TmdbEpisode::class) {
                where(table.id valueIn dead)
            }.execute()
        }
    }

    fun episodes(titleId: Long, seasonNumber: Int, language: Language): List<TmdbEpisodeRecord> {
        val season = seasonEntity(titleId, seasonNumber) ?: return emptyList()
        val episodes = sql.createQuery(TmdbEpisode::class) {
            where(table.season.id eq season.id)
            orderBy(table.episodeNumber.asc())
            select(table)
        }.execute()
        if (episodes.isEmpty()) return emptyList()
        val languages = listOf(language, Language.FALLBACK).distinct()
        val translations = sql.createQuery(TmdbEpisodeTranslation::class) {
            where(table.episode.id valueIn episodes.map { it.id })
            where(table.language valueIn languages)
            select(table)
        }.execute().groupBy { it.episode.id }.mapValues { (_, rows) ->
            rows.associateBy { it.language }
        }
        return episodes.map { episode ->
            val byLanguage = translations[episode.id].orEmpty()
            val exact = byLanguage[language]
            val text = exact ?: byLanguage[Language.FALLBACK]
            TmdbEpisodeRecord(
                seasonNumber = season.seasonNumber,
                episodeNumber = episode.episodeNumber,
                tmdbEpisodeId = episode.tmdbEpisodeId,
                name = text?.name,
                overview = text?.overview,
                airDate = episode.airDate,
                runtimeMinutes = episode.runtimeMinutes,
                stillPath = episode.stillPath,
                translated = exact != null,
                updatedAt = episode.updatedAt,
            )
        }
    }

    private fun seasonEntity(titleId: Long, seasonNumber: Int): TmdbSeason? = sql.createQuery(TmdbSeason::class) {
        where(table.tmdbTitle.id eq titleId)
        where(table.seasonNumber eq seasonNumber)
        select(table)
    }.fetchOneOrNull()

    private fun ensureSeason(titleId: Long, seasonNumber: Int, episodeCount: Int, now: Long): Long {
        val existing = seasonEntity(titleId, seasonNumber)
        val stored = sql.saveOrInsert(
            existing,
            TmdbSeason {
                existing?.let { id = it.id }
                tmdbTitle { id = titleId }
                this.seasonNumber = seasonNumber
                tmdbSeasonId = existing?.tmdbSeasonId
                this.episodeCount = episodeCount
                airDate = existing?.airDate
                posterPath = existing?.posterPath
                createdAt = existing?.createdAt ?: now
                updatedAt = now
            },
        )
        return stored.id
    }

    private fun upsertEpisode(seasonId: Long, existing: TmdbEpisode?, request: TmdbEpisodeSaveRequest, now: Long) {
        val draft = TmdbEpisode {
            existing?.let { id = it.id }
            season { id = seasonId }
            episodeNumber = request.episodeNumber
            tmdbEpisodeId = request.tmdbEpisodeId ?: existing?.tmdbEpisodeId
            airDate = request.airDate ?: existing?.airDate
            runtimeMinutes = request.runtimeMinutes ?: existing?.runtimeMinutes
            stillPath = request.stillPath ?: existing?.stillPath
            createdAt = existing?.createdAt ?: now
            updatedAt = now
        }
        val stored = sql.saveOrInsert(existing, draft)
        saveTranslation(stored.id, request, now)
    }

    private fun saveTranslation(episodeId: Long, request: TmdbEpisodeSaveRequest, now: Long) {
        val existing = sql.createQuery(TmdbEpisodeTranslation::class) {
            where(table.episode.id eq episodeId)
            where(table.language eq request.language)
            select(table)
        }.fetchOneOrNull()
        val draft = TmdbEpisodeTranslation {
            existing?.let { id = it.id }
            episode { id = episodeId }
            language = request.language
            name = request.name ?: existing?.name
            overview = request.overview ?: existing?.overview
            updatedAt = now
        }
        sql.saveOrInsert(existing, draft)
    }
}
