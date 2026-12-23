package com.github.korurg.database.mapper

import com.github.korurg.database.domain.application.TasteCandidateRecord
import com.github.korurg.database.domain.application.TastePreferenceRecord
import com.github.korurg.database.domain.application.TasteReviewRecord
import com.github.korurg.database.entity.application.TastePreference
import com.github.korurg.database.entity.application.TasteReview
import com.github.korurg.database.entity.application.Title
import com.github.korurg.shared.status.TitleStatus

internal fun TasteReview.toRecord(): TasteReviewRecord = TasteReviewRecord(
    id = id,
    titleId = title.id,
    rating = rating,
    ratedAt = ratedAt,
    shownAt = shownAt,
    expiresAt = expiresAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

internal fun TastePreference.toRecord(code: String): TastePreferenceRecord = TastePreferenceRecord(
    propertyId = propertyId,
    code = code,
    score = score,
    answersCount = answersCount,
    updatedAt = updatedAt,
)

internal fun Title.toCandidateRecord(
    name: String,
    status: TitleStatus?,
    posterPath: String?,
    genres: Set<Int>,
): TasteCandidateRecord = TasteCandidateRecord(
    titleId = id,
    name = name,
    posterPath = posterPath,
    mediaType = mediaType,
    status = status,
    genres = genres,
)
