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
import com.github.korurg.database.entity.application.title
import com.github.korurg.database.entity.application.titleId
import com.github.korurg.database.entity.application.tmdbTitle
import com.github.korurg.database.entity.application.updatedAt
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
private const val MAX_STATEMENTS = 5
private const val MIN_RATING = 0
private const val MAX_RATING = 10

/** Read side of the taste survey: card state, candidates, statements and preferences. */
class TasteRepository(private val sql: KSqlClient) {

    /** Card title data by title id, even when the title is not an eligible candidate. */
    fun candidate(titleId: Long, language: Language): TasteCandidateRecord? = logged("candidate") {
        val title = sql.createQuery(Title::class) {
            where(table.id eq titleId)
            select(
                table.fetchBy {
                    allScalarFields()
                    tmdbTitle { allScalarFields() }
                },
            )
        }.fetchOneOrNull() ?: return@logged null
        val status = sql.createQuery(TitleStatusEntity::class) {
            where(table.titleId eq titleId)
            select(table)
        }.fetchOneOrNull()?.status
        val tmdbTitle = title.tmdbTitle
        val name = titleNames(sql, listOf(title), language)[title.id]
            ?: title.fallbackName
            ?: title.nameKey.orEmpty()
        title.toCandidateRecord(
            name = name,
            status = status,
            posterPath = tmdbTitle?.posterPath,
            genres = tmdbTitle?.id?.let { tmdbGenres(sql, listOf(title))[it] }.orEmpty(),
        )
    }

    /** Review row of [titleId], or `null` when the title has never been shown. */
    fun reviewByTitle(titleId: Long): TasteReviewRecord? = logged("reviewByTitle") {
        sql.createQuery(TasteReview::class) {
            where(table.title.id eq titleId)
            select(table)
        }.fetchOneOrNull()?.toRecord()
    }

    /** Creates the title's card and its offered statements atomically. */
    fun startReview(titleId: Long, statementIds: List<Long>, shownAt: Long, expiresAt: Long): TasteReviewRecord =
        logged("startReview") {
            require(statementIds.size <= MAX_STATEMENTS) {
                "a card offers at most $MAX_STATEMENTS statements, got ${statementIds.size}"
            }
            require(statementIds.distinct().size == statementIds.size) { "offered statements must be distinct" }
            sql.transaction {
                val saved = sql.save(
                    TasteReview {
                        title { id = titleId }
                        rating = null
                        ratedAt = null
                        this.shownAt = shownAt
                        this.expiresAt = expiresAt
                        createdAt = shownAt
                        updatedAt = shownAt
                    },
                ).modifiedEntity
                statementIds.forEachIndexed { index, statementId ->
                    sql.save(
                        TasteReviewStatement {
                            review { id = saved.id }
                            slot = index + 1
                            statement { id = statementId }
                            selected = false
                        },
                    )
                }
                checkNotNull(reviewEntity(sql, saved.id)).toRecord()
            }
        }

    /** Shows an existing review again, keeping its statements, selections and rating. */
    fun reshowReview(reviewId: Long, shownAt: Long, expiresAt: Long): TasteReviewRecord = logged("reshowReview") {
        sql.transaction {
            val existing = checkNotNull(reviewEntity(sql, reviewId)) { "taste review $reviewId not found" }
            val draft = TasteReview {
                id = existing.id
                title { id = existing.title.id }
                rating = existing.rating
                ratedAt = existing.ratedAt
                this.shownAt = shownAt
                this.expiresAt = expiresAt
                createdAt = existing.createdAt
                updatedAt = shownAt
            }
            sql.saveOrInsert(existing, draft)
            checkNotNull(reviewEntity(sql, reviewId)).toRecord()
        }
    }

    /** Saves the rating; [firstRatingExpiresAt] applies only when this is the first rating. */
    fun saveRating(reviewId: Long, rating: Int, now: Long, firstRatingExpiresAt: Long): TasteReviewRecord =
        logged("saveRating") {
            require(rating in MIN_RATING..MAX_RATING) { "taste rating $rating is outside $MIN_RATING..$MAX_RATING" }
            sql.transaction {
                val existing = checkNotNull(reviewEntity(sql, reviewId)) { "taste review $reviewId not found" }
                val firstRating = existing.ratedAt == null
                val draft = TasteReview {
                    id = existing.id
                    title { id = existing.title.id }
                    this.rating = rating
                    ratedAt = existing.ratedAt ?: now
                    shownAt = existing.shownAt
                    expiresAt = if (firstRating) firstRatingExpiresAt else existing.expiresAt
                    createdAt = existing.createdAt
                    updatedAt = now
                }
                sql.saveOrInsert(existing, draft)
                checkNotNull(reviewEntity(sql, reviewId)).toRecord()
            }
        }

    /** Toggles an offered statement and updates its property preference atomically. */
    fun toggleStatement(reviewId: Long, statementId: Long, language: Language, now: Long): TasteReviewStatementRecord =
        logged("toggleStatement") {
            sql.transaction {
                val row = sql.createQuery(TasteReviewStatement::class) {
                    where(table.review.id eq reviewId)
                    where(table.statement.id eq statementId)
                    select(table)
                }.fetchOneOrNull() ?: error("taste review $reviewId has no statement $statementId")
                val statement = sql.createQuery(TasteStatement::class) {
                    where(table.id eq statementId)
                    select(table)
                }.fetchOneOrNull() ?: error("taste statement $statementId not found")
                val propertyId = statement.property.id
                val preference = sql.createQuery(TastePreference::class) {
                    where(table.propertyId eq propertyId)
                    select(table)
                }.fetchOneOrNull()
                val selected = !row.selected
                val score = (preference?.score ?: 0) + if (selected) statement.delta else -statement.delta
                val answersCount = (preference?.answersCount ?: 0) + if (selected) 1 else -1
                check(answersCount >= 0) { "taste preference $propertyId count would go negative" }
                sql.saveOrInsert(
                    preference,
                    TastePreference {
                        this.propertyId = propertyId
                        this.score = score
                        this.answersCount = answersCount
                        updatedAt = now
                    },
                )
                sql.saveOrInsert(
                    row,
                    TasteReviewStatement {
                        id = row.id
                        review { id = reviewId }
                        slot = row.slot
                        statement { id = statementId }
                        this.selected = selected
                    },
                )
                sql.createUpdate(TasteReview::class) {
                    where(table.id eq reviewId)
                    set(table.updatedAt, now)
                }.execute()
                TasteReviewStatementRecord(
                    slot = row.slot,
                    statementId = statementId,
                    propertyId = propertyId,
                    delta = statement.delta,
                    text = statementTexts(sql, listOf(statementId), language)[statementId].orEmpty(),
                    selected = selected,
                )
            }
        }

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
            val texts = statementTexts(sql, rows.map { it.statement.id }, language)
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
        val translations = titleNames(sql, titles, language)
        val genres = tmdbGenres(sql, titles)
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
        val texts = statementTexts(sql, rows.map { it.id }, language)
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
}

private fun reviewEntity(sql: KSqlClient, reviewId: Long): TasteReview? = sql.createQuery(TasteReview::class) {
    where(table.id eq reviewId)
    select(table)
}.fetchOneOrNull()

private fun statementTexts(sql: KSqlClient, statementIds: Collection<Long>, language: Language): Map<Long, String> {
    if (statementIds.isEmpty()) return emptyMap()
    val rows = sql.createQuery(TasteStatementTranslation::class) {
        where(table.statement.id valueIn statementIds)
        where(table.language valueIn listOf(language, Language.FALLBACK).distinct())
        select(table)
    }.execute()
    return rows.groupBy({ it.statement.id }, { it.language to it.text })
        .mapValues { (_, translations) -> pickTranslation(translations.toMap(), language).orEmpty() }
}

private fun titleNames(sql: KSqlClient, titles: List<Title>, language: Language): Map<Long, String> {
    val tmdbIds = titles.mapNotNull { it.tmdbTitle?.id }.distinct()
    if (tmdbIds.isEmpty()) return emptyMap()
    val translations = sql.createQuery(TmdbTitleTranslation::class) {
        where(table.tmdbTitleRef.tmdbId valueIn tmdbIds)
        where(table.tmdbLanguage valueIn listOf(language, Language.FALLBACK).distinct())
        select(table)
    }.execute().groupBy({ it.tmdbTitle.id }, { it.language to it.title })
        .mapValues { (_, rows) -> pickTranslation(rows.toMap(), language) }
    return titles.mapNotNull { title ->
        val tmdbId = title.tmdbTitle?.id ?: return@mapNotNull null
        val name = translations[tmdbId] ?: return@mapNotNull null
        title.id to name
    }.toMap()
}

private fun tmdbGenres(sql: KSqlClient, titles: List<Title>): Map<Long, Set<Int>> {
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
