package com.github.korurg.feature.collection.catalog

import com.github.korurg.database.domain.application.TitleEpisodeRecord
import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.TitleStatusRecord
import com.github.korurg.database.domain.application.TitleTextRecord
import com.github.korurg.database.domain.application.TitleTmdbInfoRecord
import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.shared.language.Language

/** One database snapshot used to assemble the collection screen without repeated batch reads. */
internal data class CollectionSnapshot(
    val titleRecords: Map<Long, TitleRecord>,
    val history: Map<Long, List<WatchProgressRecord>>,
    val statuses: Map<Long, TitleStatusRecord>,
    val episodesByTitle: Map<Long, List<TitleEpisodeRecord>>,
    val tmdbByTitle: Map<Long, TitleTmdbInfoRecord>,
    val translations: Map<Long, Map<Language, TitleTextRecord>>,
)
