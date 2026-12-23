package com.github.korurg.feature.taste.mapper

import com.github.korurg.database.domain.application.TasteCandidateRecord
import com.github.korurg.database.domain.application.TastePreferenceRecord
import com.github.korurg.database.domain.application.TasteReviewRecord
import com.github.korurg.database.domain.application.TasteReviewStatementRecord
import com.github.korurg.database.domain.application.TasteStatementRecord
import com.github.korurg.feature.taste.domain.TasteCandidate
import com.github.korurg.feature.taste.domain.TasteGenreKey
import com.github.korurg.feature.taste.domain.TastePreferenceRules
import com.github.korurg.feature.taste.domain.TastePreferenceSnapshot
import com.github.korurg.feature.taste.domain.TasteStatementOption
import com.github.korurg.feature.taste.domain.TasteSurveyCard
import com.github.korurg.feature.taste.domain.TasteSurveyStatement

internal fun TasteCandidateRecord.toDomainCandidate(): TasteCandidate = TasteCandidate(
    titleId = titleId,
    name = name,
    posterPath = posterPath,
    mediaType = mediaType,
    status = status,
    rating = null,
    genres = genres,
)

internal fun TasteStatementRecord.toOption(): TasteStatementOption = TasteStatementOption(
    statementId = statementId,
    propertyId = propertyId,
    genreKeys = buildSet {
        genres.forEach { (mediaType, ids) ->
            ids.forEach { add(TasteGenreKey(mediaType, it)) }
        }
    },
)

internal fun TastePreferenceRecord.toSnapshot(): TastePreferenceSnapshot = TastePreferenceSnapshot(
    propertyId = propertyId,
    code = code,
    score = score,
    answersCount = answersCount,
    preference = TastePreferenceRules.normalize(score, answersCount),
)

internal fun buildSurveyCard(
    review: TasteReviewRecord,
    candidate: TasteCandidateRecord,
    statements: List<TasteReviewStatementRecord>,
): TasteSurveyCard = TasteSurveyCard(
    titleId = review.titleId,
    name = candidate.name,
    posterPath = candidate.posterPath,
    rating = review.rating,
    expiresAt = review.expiresAt,
    statements = statements.map { TasteSurveyStatement(it.slot, it.statementId, it.text, it.selected) },
)
