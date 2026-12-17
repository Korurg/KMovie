package com.github.korurg.feature.playback.domain

/** The command line of one VLC launch, with the port its HTTP interface listens on. */
data class VlcLaunch(
    /** Command. */
    val command: List<String>,
    /** HTTP port. */
    val httpPort: Int,
    /** HTTP password. */
    val httpPassword: String,
) {
    fun statusUrl(): String = "http://127.0.0.1:$httpPort/requests/status.xml"

    /**
     * The command line with the HTTP password removed.
     *
     * The random password lives for one session, but a log is kept for longer than
     * that: it must never contain it. Everything else — the executable, the playback
     * URL, the port — is what makes a launch diagnosable.
     */
    fun safeCommand(): List<String> = command.map { argument ->
        when {
            argument.startsWith("--http-password=") -> "--http-password=***"
            else -> argument
        }
    }
}
