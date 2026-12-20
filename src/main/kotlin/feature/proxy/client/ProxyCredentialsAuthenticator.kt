package com.github.korurg.feature.proxy.client

import com.github.korurg.feature.proxy.domain.ProxyServerSpec
import com.github.korurg.feature.proxy.domain.credentials
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import java.net.InetSocketAddress
import java.net.Proxy

/**
 * Answers a proxy's `407` with the credentials of the route in use.
 *
 * OkHttp calls this after the challenge and puts the proxy into [Route], which is how the
 * right login is picked when several proxies are configured. Returning `null` means "stop":
 * a proxy without a login, or one that rejected the credentials twice, must fail fast
 * instead of retrying forever.
 */
class ProxyCredentialsAuthenticator(private val servers: () -> List<ProxyServerSpec>) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        val proxy = route?.proxy ?: return null
        if (proxy.type() == Proxy.Type.DIRECT) return null
        val address = proxy.address() as? InetSocketAddress ?: return null
        val credentials = servers().firstOrNull {
            it.port == address.port && it.host.equals(address.hostString, ignoreCase = true)
        }?.credentials() ?: return null

        // A challenge that repeats after the header was already sent means the credentials
        // are wrong; stop instead of looping until OkHttp's attempt limit.
        if (response.request.header(PROXY_AUTHORIZATION) == credentials.basicHeader) return null
        return response.request.newBuilder()
            .header(PROXY_AUTHORIZATION, credentials.basicHeader)
            .build()
    }

    private companion object {
        const val PROXY_AUTHORIZATION = "Proxy-Authorization"
    }
}
