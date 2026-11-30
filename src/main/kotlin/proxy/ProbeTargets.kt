package com.github.korurg.proxy

import com.github.korurg.configuration.data.TmdbConfig
import com.github.korurg.tmdb.api.TmdbClient

/**
 * Builds the target list from the current config: TMDB (only when it is switched on), every
 * Jackett instance, and the TorrServer container.
 */
object ProbeTargets {

    fun from(
        tmdb: TmdbConfig,
        jackettUrls: List<String>,
        torrServerPort: Int,
    ): List<ProbeTarget> {
        val targets = linkedSetOf<ProbeTarget>()

        if (tmdb.enabled) {
            targets += ProbeTarget(
                label = HOST_TMDB_API,
                host = HOST_TMDB_API,
                url = "${TmdbClient.DEFAULT_BASE_URL}/configuration",
                local = false,
            )
            targets += ProbeTarget(
                label = HOST_TMDB_IMAGE,
                host = HOST_TMDB_IMAGE,
                url = "${TmdbClient.IMAGE_BASE_URL}/w92",
                local = false,
            )
        }

        jackettUrls
            .map { it.trim().trimEnd('/') }
            .filter { it.isNotBlank() }
            .forEach { url ->
                val host = runCatching { java.net.URI(url).host }.getOrNull()
                    ?: return@forEach
                targets += ProbeTarget(
                    label = "Jackett $host",
                    host = host,
                    url = "$url/api/v2.0/indexers/all/results",
                    local = false,
                )
            }

        targets += ProbeTarget(
            label = "TorrServer",
            host = LOOPBACK,
            url = "http://$LOOPBACK:$torrServerPort/echo",
            local = true,
        )

        return targets.toList()
    }

    private const val HOST_TMDB_API = "api.themoviedb.org"
    private const val HOST_TMDB_IMAGE = "image.tmdb.org"
    private const val LOOPBACK = "127.0.0.1"
}
