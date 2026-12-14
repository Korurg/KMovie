package com.github.korurg.feature.proxy

/**
 * Where the speed check downloads from.
 *
 * A real, stable TMDB poster at `original` size (about 1.7 MB): a bare
 * `image.tmdb.org/t/p/w500` answers `404` because the CDN has no directory listing, and a
 * small `w92` file finishes in a few milliseconds, which measures the client rather than
 * the route. The size is what makes the number mean something.
 */
object SpeedTarget {
    const val URL = "https://image.tmdb.org/t/p/original/8cdWjvZQUExUUTzyp4t6EDMubfO.jpg"
}
