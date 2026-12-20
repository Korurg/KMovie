package com.github.korurg.feature.proxy.domain

import java.util.Base64

/** A proxy's login, kept out of request headers until the proxy actually asks for it. */
data class ProxyCredentials(
    /** Username. */
    val username: String,
    /** Password. */
    val password: String,
) {
    /** Basic header. */
    val basicHeader: String
        get() = "Basic " + Base64.getEncoder()
            .encodeToString("$username:$password".toByteArray(Charsets.UTF_8))
}
