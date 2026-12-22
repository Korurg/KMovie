package com.github.korurg.feature.title

import com.github.korurg.feature.episodes.EpisodeCatalogService
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.tmdb.TmdbCatalogService
import com.github.korurg.feature.torrserver.TorrServerApiService

/** Own and integration services the title card scenarios talk to. */
class TitleScenarioSourcesService(
    /** Title data layer. */
    val titleService: TitleService,
    /** Episode catalog. */
    val episodes: EpisodeCatalogService,
    /** Cached TMDB title details. */
    val catalog: TmdbCatalogService,
    /** Jackett search. */
    val search: SearchService,
    /** TorrServer API. */
    val torrServer: TorrServerApiService,
    /** Collection status and favourite marks of titles. */
    val status: TitleStatusService,
)
