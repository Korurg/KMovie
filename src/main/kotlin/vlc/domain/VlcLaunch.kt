package com.github.korurg.vlc.domain


/** The command line of one VLC launch, with the port its HTTP interface listens on. */
data class VlcLaunch(
    val command: List<String>,
    val httpPort: Int,
    val httpPassword: String,
) {
    fun statusUrl(): String = "http://127.0.0.1:$httpPort/requests/status.xml"
}
