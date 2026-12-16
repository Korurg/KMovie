package com.github.korurg.ui

/**
 * A user-facing message, keyed and typed instead of a free string.
 *
 * A state field of `String?` accepted any text, so a typo compiled and the screen
 * showed `{key}` at run time. The enum is the single place that knows which keys are
 * legitimate; the bundle test checks they exist in both languages.
 */
enum class MessageKey(val key: String) {
    // Search
    SEARCH_CONFIGURE_JACKETT("searchConfigureJackett"),
    SEARCH_FAILED("searchFailed"),
    SEARCH_JACKETT_UNAVAILABLE("searchJackettUnavailable"),
    TMDB_UNREACHABLE("tmdbUnreachable"),
    TMDB_SEARCH_FAILED("tmdbSearchFailed"),
    TMDB_DETAILS_FAILED("tmdbDetailsFailed"),
    TMDB_POPULAR_FAILED("tmdbPopularFailed"),
    TMDB_GENRES_FAILED("tmdbGenresFailed"),

    // Library and playback
    WATCHING("watching"),
    TORRENT_ADDED("torrentAdded"),
    TORRENT_ADDED_NO_VIDEO("torrentAddedNoVideo"),
    TORRENT_ADD_IN_PROGRESS("torrServerAddInProgress"),
    TORRENT_ADD_FAILED("torrServerAddFailed"),
    TORRENT_NO_LINK("noTorrentLink"),
    TORRSERVER_UNAVAILABLE("torrServerUnavailable"),
    TORRSERVER_FILE_MISSING("torrServerFileMissing"),
    VLC_NOT_CONFIGURED("vlcNotConfigured"),
    VLC_START_FAILED("vlcStartFailed"),
    VLC_PATH_DETECTED("vlcPathDetected"),
    VLC_PATH_NOT_FOUND("vlcPathNotFound"),

    // TorrServer lifecycle
    TORRSERVER_LIST_FAILED("torrServerListFailed"),
    TORRSERVER_START_FAILED("torrServerStartFailed"),
    TORRSERVER_START_TIMEOUT("torrServerStartTimeout"),
    TORRSERVER_NOT_RUNNING("torrServerNotRunning"),
    TORRSERVER_NAME_TAKEN("torrServerNameTaken"),
    TORRSERVER_STARTING("torrServerStarting"),
    TORRSERVER_CONNECTING("torrServerConnecting"),
    TORRSERVER_RECREATING("torrServerRecreating"),
    TORRSERVER_PULLING("torrServerPulling"),
    TORRSERVER_LIVE_APPLIED("torrServerLiveApplied"),
    TORRSERVER_APPLIED("torrServerApplied"),
    TORRSERVER_APPLY_FAILED("torrServerApplyFailed"),

    // Docker
    DOCKER_UNAVAILABLE("dockerUnavailable"),
    DOCKER_CLI_MISSING("dockerCliMissing"),
    DOCKER_SOCKET_PERMISSION_DENIED("dockerSocketPermissionDenied"),

    // Posters
    TMDB_POSTER_CACHE_CLEARED("tmdbPosterCacheCleared"),
    ;

    /** i18n key of the message. */
    override fun toString(): String = key

    companion object {
        /** The enum for an i18n key, or `null` when it is not a known message. */
        fun of(key: String): MessageKey? = entries.firstOrNull { it.key == key }
    }
}
