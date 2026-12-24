package com.github.korurg.feature.recommendation.mapper

import com.github.korurg.database.domain.application.AudioStudioRecord
import com.github.korurg.shared.ranking.StudioPriority

/** Builds a ranking studio priority from the stored audio studio. */
fun AudioStudioRecord.toStudioPriority(): StudioPriority = StudioPriority(
    id = id,
    name = canonicalName,
    rating = rating,
)

/** Studio id preferred for a title, or `null` when none was chosen. */
fun AudioStudioRecord?.studioId(): Long? = this?.id
