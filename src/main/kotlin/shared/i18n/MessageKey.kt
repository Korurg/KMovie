package com.github.korurg.shared.i18n

/**
 * A user-facing message, keyed and typed instead of a free string.
 *
 * A state field of `String?` accepted any text, so a typo compiled and the screen
 * showed `{key}` at run time. The enum is the single place that knows which keys are
 * legitimate; the bundle test checks they exist in both languages.
 */
enum class MessageKey(
    /** Stable key. */
    val key: String,
) {
    // Search
    /** Search configure jackett. */
    SEARCH_CONFIGURE_JACKETT("searchConfigureJackett"),

    /** Search failed. */
    SEARCH_FAILED("searchFailed"),

    /** Search jackett unavailable. */
    SEARCH_JACKETT_UNAVAILABLE("searchJackettUnavailable"),

    /** TMDB unreachable. */
    TMDB_UNREACHABLE("tmdbUnreachable"),

    /** TMDB search failed. */
    TMDB_SEARCH_FAILED("tmdbSearchFailed"),

    /** TMDB details failed. */
    TMDB_DETAILS_FAILED("tmdbDetailsFailed"),

    /** TMDB popular failed. */
    TMDB_POPULAR_FAILED("tmdbPopularFailed"),

    /** TMDB genres failed. */
    TMDB_GENRES_FAILED("tmdbGenresFailed"),

    // Library and playback

    /** Watching. */
    WATCHING("watching"),

    /** Torrent added. */
    TORRENT_ADDED("torrentAdded"),

    /** Torrent added no video. */
    TORRENT_ADDED_NO_VIDEO("torrentAddedNoVideo"),

    /** The torrent was added but it does not hold the selected episode. */
    EPISODE_NOT_IN_RELEASE("episodeNotInRelease"),

    /** Releases are still being searched to start an episode. */
    EPISODE_PLAY_LOADING("episodePlayLoading"),

    /** The release search for an episode failed. */
    EPISODE_PLAY_SEARCH_FAILED("episodePlaySearchFailed"),

    /** The release season filter hides the episode's season. */
    EPISODE_PLAY_SEASON_FILTERED("episodePlaySeasonFiltered"),

    /** No suitable release can start the episode. */
    EPISODE_PLAY_NO_RELEASE("episodePlayNoRelease"),

    /** The row has no episode number to start. */
    EPISODE_PLAY_NO_EPISODE("episodePlayNoEpisode"),

    /** Torrent add in progress. */
    TORRENT_ADD_IN_PROGRESS("torrServerAddInProgress"),

    /** Torrent add failed. */
    TORRENT_ADD_FAILED("torrServerAddFailed"),

    /** Torrent no link. */
    TORRENT_NO_LINK("noTorrentLink"),

    /** Torrserver unavailable. */
    TORRSERVER_UNAVAILABLE("torrServerUnavailable"),

    /** Torrserver file missing. */
    TORRSERVER_FILE_MISSING("torrServerFileMissing"),

    /** VLC not configured. */
    VLC_NOT_CONFIGURED("vlcNotConfigured"),

    /** VLC start failed. */
    VLC_START_FAILED("vlcStartFailed"),

    /** VLC path is not executable. */
    VLC_PATH_INVALID("vlcPathInvalid"),

    /** VLC path found. */
    VLC_PATH_DETECTED("vlcPathDetected"),

    /** VLC path not found. */
    VLC_PATH_NOT_FOUND("vlcPathNotFound"),

    /** Settings could not be saved. */
    CONFIG_SAVE_FAILED("configSaveFailed"),

    // TorrServer lifecycle

    /** Torrserver list failed. */
    TORRSERVER_LIST_FAILED("torrServerListFailed"),

    /** Torrserver start failed. */
    TORRSERVER_START_FAILED("torrServerStartFailed"),

    /** Torrserver start timeout. */
    TORRSERVER_START_TIMEOUT("torrServerStartTimeout"),

    /** Torrserver not running. */
    TORRSERVER_NOT_RUNNING("torrServerNotRunning"),

    /** Torrserver name taken. */
    TORRSERVER_NAME_TAKEN("torrServerNameTaken"),

    /** Torrserver starting. */
    TORRSERVER_STARTING("torrServerStarting"),

    /** Torrserver connecting. */
    TORRSERVER_CONNECTING("torrServerConnecting"),

    /** Torrserver recreating. */
    TORRSERVER_RECREATING("torrServerRecreating"),

    /** Torrserver pulling. */
    TORRSERVER_PULLING("torrServerPulling"),

    /** Torrserver live applied. */
    TORRSERVER_LIVE_APPLIED("torrServerLiveApplied"),

    /** Torrserver applied. */
    TORRSERVER_APPLIED("torrServerApplied"),

    /** Torrserver apply failed. */
    TORRSERVER_APPLY_FAILED("torrServerApplyFailed"),

    // Docker

    /** Docker unavailable. */
    DOCKER_UNAVAILABLE("dockerUnavailable"),

    /** Docker cli missing. */
    DOCKER_CLI_MISSING("dockerCliMissing"),

    /** Docker socket permission denied. */
    DOCKER_SOCKET_PERMISSION_DENIED("dockerSocketPermissionDenied"),

    // Posters

    /** TMDB poster cache cleared. */
    TMDB_POSTER_CACHE_CLEARED("tmdbPosterCacheCleared"),

    // Collection

    /** Collection status save failed. */
    COLLECTION_STATUS_SAVE_FAILED("collectionStatusSaveFailed"),

    /** Favorite mark save failed. */
    COLLECTION_FAVORITE_SAVE_FAILED("collectionFavoriteSaveFailed"),

    /** Collection load failed. */
    COLLECTION_LOAD_FAILED("collectionLoadFailed"),

    /** Collection playback failed. */
    COLLECTION_PLAYBACK_FAILED("collectionPlaybackFailed"),

    /** Collection playback has no history. */
    COLLECTION_PLAYBACK_NO_HISTORY("collectionPlaybackNoHistory"),

    /** Collection history deleted. */
    COLLECTION_HISTORY_DELETED("collectionHistoryDeleted"),

    /** Collection history delete failed. */
    COLLECTION_HISTORY_DELETE_FAILED("collectionHistoryDeleteFailed"),

    // Updates

    /** Update check failed. */
    UPDATE_CHECK_FAILED("updateCheckFailed"),

    /** Update download failed. */
    UPDATE_DOWNLOAD_FAILED("updateDownloadFailed"),

    /** Downloaded JAR failed SHA-256 verification. */
    UPDATE_CHECKSUM_MISMATCH("updateChecksumMismatch"),

    /** Update installation failed. */
    UPDATE_INSTALL_FAILED("updateInstallFailed"),

    /** Installation is unavailable outside a release JAR. */
    UPDATE_NOT_SUPPORTED("updateNotSupported"),

    /** The JAR directory is not writable. */
    UPDATE_NOT_WRITABLE("updateNotWritable"),

    // Audio settings

    /** The studio or alias name is blank or generic. */
    AUDIO_SETTINGS_INVALID_NAME("audioSettingsInvalidName"),

    /** Another alias or studio already owns the name. */
    AUDIO_SETTINGS_NAME_TAKEN("audioSettingsNameTaken"),

    /** The studio or alias no longer exists. */
    AUDIO_SETTINGS_NOT_FOUND("audioSettingsNotFound"),

    /** The canonical studio name cannot be removed. */
    AUDIO_SETTINGS_PROTECTED_ALIAS("audioSettingsProtectedAlias"),
    ;

    /** i18n key of the message. */
    override fun toString(): String = key

    companion object {
        /** The enum for an i18n key, or `null` when it is not a known message. */
        fun of(key: String): MessageKey? = entries.firstOrNull { it.key == key }
    }
}
