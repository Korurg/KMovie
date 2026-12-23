package com.github.korurg.database.mapper

import com.github.korurg.database.domain.application.SeasonAudioPreferenceRecord
import com.github.korurg.database.entity.application.SeasonAudioPreference

internal fun SeasonAudioPreference.toRecord(): SeasonAudioPreferenceRecord = SeasonAudioPreferenceRecord(
    id = id,
    titleId = title.id,
    seasonNumber = seasonNumber,
    studioId = studio.id,
    updatedAt = updatedAt,
)
