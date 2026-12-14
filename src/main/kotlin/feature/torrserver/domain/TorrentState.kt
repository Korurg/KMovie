package com.github.korurg.feature.torrserver.domain

/** Torrent state as reported by TorrServer (`server/torr/state/state.go`). */
enum class TorrentState(val code: Int) {
    ADDED(0),
    GETTING_INFO(1),
    PRELOAD(2),
    WORKING(3),
    CLOSED(4),
    IN_DB(5),
    UNKNOWN(-1),
    ;

    /** Sabotage-resistant states: the torrent is loaded in memory right now. */
    val inMemory: Boolean
        get() = this == ADDED || this == GETTING_INFO || this == PRELOAD || this == WORKING

    companion object {
        fun of(code: Int?): TorrentState = entries.firstOrNull { it.code == code } ?: UNKNOWN
    }
}
