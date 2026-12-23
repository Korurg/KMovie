package com.github.korurg.feature.update.domain

/** Lifecycle phase of the update check and installation. */
enum class UpdatePhase {
    /** No check or download has started. */
    IDLE,

    /** Asking GitHub for the latest stable release. */
    CHECKING,

    /** The running release is the latest stable one. */
    UP_TO_DATE,

    /** A manual check outside a release JAR found the latest stable release. */
    RELEASE_FOUND,

    /** A newer stable release can be downloaded and installed. */
    AVAILABLE,

    /** Downloading and verifying the new JAR. */
    DOWNLOADING,

    /** The new JAR is installed and the app can restart. */
    RESTART_PENDING,

    /** A dev build downloaded and verified the release into the temp directory. */
    DOWNLOADED,

    /** The last operation failed; [UpdateState.error] tells why. */
    FAILED,
}
