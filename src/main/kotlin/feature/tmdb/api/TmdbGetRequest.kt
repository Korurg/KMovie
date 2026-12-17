package com.github.korurg.feature.tmdb.api

import io.ktor.client.request.HttpRequestBuilder
import kotlinx.serialization.DeserializationStrategy

/** One typed GET request of the TMDB client. */
data class TmdbGetRequest<T>(
    /** API key. */
    val apiKey: String,
    /** Path. */
    val path: String,
    /** Deserializer. */
    val deserializer: DeserializationStrategy<T>,
    /** Language. */
    val language: String? = null,
    /** Page. */
    val page: Int = 1,
    /** Callback invoked on extra. */
    val extra: (HttpRequestBuilder.() -> Unit)? = null,
)
