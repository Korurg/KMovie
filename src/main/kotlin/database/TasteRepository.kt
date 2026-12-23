package com.github.korurg.database

import com.github.korurg.database.domain.application.TasteCandidateRecord
import com.github.korurg.database.domain.application.TastePreferenceRecord
import com.github.korurg.database.domain.application.TasteReviewRecord
import com.github.korurg.database.domain.application.TasteReviewStatementRecord
import com.github.korurg.database.domain.application.TasteStatementRecord
import com.github.korurg.database.entity.application.TastePreference
import com.github.korurg.database.entity.application.TasteProperty
import com.github.korurg.database.entity.application.TasteReview
import com.github.korurg.database.entity.application.TasteReviewStatement
import com.github.korurg.database.entity.application.TasteStatement
import com.github.korurg.database.entity.application.TasteStatementGenre
import com.github.korurg.database.entity.application.TasteStatementTranslation
import com.github.korurg.database.entity.application.Title
import com.github.korurg.database.entity.application.TitleStatusEntity
import com.github.korurg.database.entity.application.expiresAt
import com.github.korurg.database.entity.application.fetchBy
import com.github.korurg.database.entity.application.id
import com.github.korurg.database.entity.application.language
import com.github.korurg.database.entity.application.propertyId
import com.github.korurg.database.entity.application.review
import com.github.korurg.database.entity.application.shownAt
import com.github.korurg.database.entity.application.slot
import com.github.korurg.database.entity.application.statement
import com.github.korurg.database.entity.application.tmdbTitle
import com.github.korurg.database.entity.tmdb.TmdbGenre
import com.github.korurg.database.entity.tmdb.TmdbTitleGenre
import com.github.korurg.database.entity.tmdb.TmdbTitleTranslation
import com.github.korurg.database.mapper.toCandidateRecord
import com.github.korurg.database.mapper.toRecord
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.status.TitleStatus
import io.github.oshai.kotlinlogging.KotlinLogging
import org.babyfish.jimmer.sql.exception.ExecutionException
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.asc
import org.babyfish.jimmer.sql.kt.ast.expression.desc
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.gt
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn
import java.sql.SQLException
import com.github.korurg.database.entity.tmdb.id as tmdbId
import com.github.korurg.database.entity.tmdb.language as tmdbLanguage
import com.github.korurg.database.entity.tmdb.tmdbTitle as tmdbTitleRef

private val logger = KotlinLogging.logger {}

/** Read side of the taste survey: card state, candidates, statements and preferences. */
class TasteRepository(private val sql: KSqlClient) {

    /** Active card review at [now], or `null` when no card is inside its window. */
    fun currentReview(now: Long): TasteReviewRecord? = logged("currentReview") {
        sql.createQuery(TasteReview::class) {
            where(table.expiresAt gt now)
            orderBy(table.shownAt.desc())
            select(table)
        }.limit(1).fetchOneOrNull()?.toRecord()
    }

    /** Statements offered on [reviewId] ordered by slot, with text in [language]. */
    fun reviewStatements(reviewId: Long, language: Language): List<TasteReviewStatementRecord> =
        logged("reviewStatements") {
            val rows = sql.createQuery(TasteReviewStatement::class) {
                where(table.review.id eq reviewId)
                orderBy(table.slot.asc())
                select(table)
            }.execute()
            if (rows.isEmpty()) return@logged emptyList()
            val statements = sql.createQuery(TasteStatement::class) {
                where(table.id valueIn rows.map { it.statement.id }.distinct())
                select(table)
            }.execute().associateBy { it.id }
            val texts = statementTexts(rows.map { it.statement.id }, language)
            rows.mapNotNull { row ->
                val statement = statements[row.statement.id] ?: return@mapNotNull null
                TasteReviewStatementRecord(
                    slot = row.slot,
                    statementId = statement.id,
                    propertyId = statement.property.id,
                    delta = statement.delta,
                    text = texts[statement.id].orEmpty(),
                    selected = row.selected,
                )
            }
        }

    /** Eligible unrated titles with local names, posters and genres in [language]. */
    fun candidates(language: Language): List<TasteCandidateRecord> = logged("candidates") {
        val statuses = sql.createQuery(TitleStatusEntity::class) { select(table) }.execute()
            .mapNotNull { row ->
                row.status?.takeIf { it == TitleStatus.WATCHED || it == TitleStatus.DROPPED }
                    ?.let { row.titleId to it }
            }
            .toMap()
        if (statuses.isEmpty()) return@logged emptyList()
        val ratedTitleIds = sql.createQuery(TasteReview::class) { select(table) }.execute()
            .filter { it.rating != null }
            .map { it.title.id }
            .toSet()
        val titleIds = statuses.keys - ratedTitleIds
        if (titleIds.isEmpty()) return@logged emptyList()
        val titles = sql.createQuery(Title::class) {
            where(table.id valueIn titleIds)
            orderBy(table.id.asc())
            select(
                table.fetchBy {
                    allScalarFields()
                    tmdbTitle { allScalarFields() }
                },
            )
        }.execute()
        val tmdbIds = titles.mapNotNull { it.tmdbTitle?.id }.distinct()
        val translations = if (tmdbIds.isEmpty()) {
            emptyMap()
        } else {
            sql.createQuery(TmdbTitleTranslation::class) {
                where(table.tmdbTitleRef.tmdbId valueIn tmdbIds)
                where(table.tmdbLanguage valueIn listOf(language, Language.FALLBACK).distinct())
                select(table)
            }.execute().groupBy({ it.tmdbTitle.id }, { it.language to it.title })
                .mapValues { (_, rows) -> pickTranslation(rows.toMap(), language) }
        }
        val genres = tmdbGenres(titles)
        titles.map { title ->
            val tmdbTitle = title.tmdbTitle
            title.toCandidateRecord(
                name = tmdbTitle?.id?.let { translations[it] } ?: title.fallbackName ?: title.nameKey.orEmpty(),
                status = statuses.getValue(title.id),
                posterPath = tmdbTitle?.posterPath,
                genres = tmdbTitle?.id?.let { genres[it] }.orEmpty(),
            )
        }
    }

    /** All survey statements with text in [language] and their genre links. */
    fun statements(language: Language): List<TasteStatementRecord> = logged("statements") {
        val rows = sql.createQuery(TasteStatement::class) {
            orderBy(table.id.asc())
            select(table)
        }.execute()
        if (rows.isEmpty()) return@logged emptyList()
        val texts = statementTexts(rows.map { it.id }, language)
        val links = sql.createQuery(TasteStatementGenre::class) {
            where(table.statement.id valueIn rows.map { it.id })
            select(table)
        }.execute()
        val genres = links.groupBy({ it.statement.id }) { it.mediaType to it.tmdbGenreId }
            .mapValues { (_, pairs) ->
                pairs.groupBy({ it.first }, { it.second }).mapValues { (_, ids) -> ids.toSet() }
            }
        rows.map { row ->
            TasteStatementRecord(
                statementId = row.id,
                propertyId = row.property.id,
                delta = row.delta,
                text = texts[row.id].orEmpty(),
                genres = genres[row.id].orEmpty(),
            )
        }
    }

    /** Raw preferences of every property, ordered by property id. */
    fun preferences(): List<TastePreferenceRecord> = logged("preferences") {
        val preferences = sql.createQuery(TastePreference::class) {
            orderBy(table.propertyId.asc())
            select(table)
        }.execute()
        val properties = sql.createQuery(TasteProperty::class) { select(table) }.execute().associateBy { it.id }
        preferences.mapNotNull { preference ->
            properties[preference.propertyId]?.let { property -> preference.toRecord(property.code) }
        }
    }

    private fun statementTexts(statementIds: Collection<Long>, language: Language): Map<Long, String> {
        if (statementIds.isEmpty()) return emptyMap()
        val rows = sql.createQuery(TasteStatementTranslation::class) {
            where(table.statement.id valueIn statementIds)
            where(table.language valueIn listOf(language, Language.FALLBACK).distinct())
            select(table)
        }.execute()
        return rows.groupBy({ it.statement.id }, { it.language to it.text })
            .mapValues { (_, translations) -> pickTranslation(translations.toMap(), language).orEmpty() }
    }

    private fun tmdbGenres(titles: List<Title>): Map<Long, Set<Int>> {
        val mediaByTmdbId = titles.mapNotNull { title ->
            title.tmdbTitle?.let { it.id to it.mediaType }
        }.toMap()
        if (mediaByTmdbId.isEmpty()) return emptyMap()
        val links = sql.createQuery(TmdbTitleGenre::class) {
            where(table.tmdbTitleRef.tmdbId valueIn mediaByTmdbId.keys)
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyMap()
        val genres = sql.createQuery(TmdbGenre::class) { select(table) }.execute().associateBy { it.id }
        return links.mapNotNull { link ->
            val genre = genres[link.genre.id] ?: return@mapNotNull null
            if (genre.media != mediaByTmdbId[link.tmdbTitle.id]) return@mapNotNull null
            link.tmdbTitle.id to genre.genreId
        }.groupBy({ it.first }, { it.second }).mapValues { (_, ids) -> ids.toSet() }
    }

    private inline fun <T> logged(operation: String, block: () -> T): T = try {
        block()
    } catch (error: SQLException) {
        throw logFailure(operation, error)
    } catch (error: ExecutionException) {
        throw logFailure(operation, error)
    }

    private fun logFailure(operation: String, error: Exception): Exception {
        logger.error(error) { "database: taste $operation failed" }
        return error
    }
}
