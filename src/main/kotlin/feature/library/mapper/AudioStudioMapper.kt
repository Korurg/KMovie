package com.github.korurg.feature.library.mapper

import com.github.korurg.database.domain.application.AudioStudioRecord

/** Studio id used by the playback request; `null` when no studio was resolved. */
fun AudioStudioRecord?.studioId(): Long? = this?.id
