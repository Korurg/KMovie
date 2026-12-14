package com.github.korurg.feature.torrserver.domain

/**
 * Progress at which a working torrent counts as fully downloaded.
 *
 * TorrServer reports the last byte a fraction late, so exact `1.0` almost never shows
 * up; the card, the state badge and the filter must agree on where "complete" starts,
 * which is why the number lives here once.
 */
const val TORRENT_PROGRESS_COMPLETE: Float = 0.999f
