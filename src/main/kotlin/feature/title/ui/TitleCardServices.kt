package com.github.korurg.feature.title.ui

import com.github.korurg.feature.episodes.EpisodeCatalog
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.title.TitleService
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.torrserver.client.TorrServerClient

/** Services that load and refresh the title card. */
data class TitleCardServices(
    /** Title service. */
    val titleService: TitleService,
    /** Episode catalog. */
    val episodeCatalog: EpisodeCatalog,
    /** TMDB service. */
    val tmdbService: TmdbService,
    /** Search service. */
    val searchService: SearchService,
    /** Torr server. */
    val torrServer: TorrServerClient,
)
