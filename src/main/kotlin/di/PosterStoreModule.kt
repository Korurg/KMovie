package com.github.korurg.di

import com.github.korurg.feature.tmdb.TmdbPosterService
import com.github.korurg.ui.widgets.PosterImageStore
import org.koin.dsl.module

/** Connects the shell's poster widget to the TMDB poster cache. */
fun posterStoreModule() = module {
    single<PosterImageStore> {
        val cache = get<TmdbPosterService>()
        object : PosterImageStore {
            override suspend fun cachedFile(posterPath: String, size: String) = cache.file(posterPath, size)
        }
    }
}
