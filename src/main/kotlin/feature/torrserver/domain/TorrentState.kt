package com.github.korurg.feature.torrserver.domain

private const val CODE_ADDED = 0
private const val CODE_GETTING_INFO = 1
private const val CODE_PRELOAD = 2
private const val CODE_WORKING = 3
private const val CODE_CLOSED = 4
private const val CODE_IN_DB = 5
private const val CODE_UNKNOWN = -1

/** Torrent state as reported by TorrServer (`server/torr/state/state.go`). */
enum class TorrentState(
    /** Code torrent state. */
    val code: Int,
) {
    /** Added torrent state. */
    ADDED(CODE_ADDED),

    /** Getting info torrent state. */
    GETTING_INFO(CODE_GETTING_INFO),

    /** Preload torrent state. */
    PRELOAD(CODE_PRELOAD),

    /** Working torrent state. */
    WORKING(CODE_WORKING),

    /** Closed torrent state. */
    CLOSED(CODE_CLOSED),

    /** In DB torrent state. */
    IN_DB(CODE_IN_DB),

    /** Unknown torrent state. */
    UNKNOWN(CODE_UNKNOWN),
    ;

    /** Sabotage-resistant states: the torrent is loaded in memory right now. */
    val inMemory: Boolean
        get() = this == ADDED || this == GETTING_INFO || this == PRELOAD || this == WORKING

    companion object {
        fun of(code: Int?): TorrentState = entries.firstOrNull { it.code == code } ?: UNKNOWN
    }
}
