package com.github.korurg.feature.proxy

import com.github.korurg.feature.proxy.domain.DirectRule

/**
 * Decides whether a host may go through a proxy at all.
 *
 * A remote proxy resolves the name on its own side, so `localhost`, a Docker container on
 * the loopback and a machine in the home network are unreachable through it, whatever the
 * mode says. TorrServer is the reason this is not merely a preference: the app always runs
 * it on `127.0.0.1`, and proxying it can only break it.
 *
 * [excludePatterns] can only add to the local rules, never take away from them.
 */
class HostClassifier(private val excludePatterns: List<String> = emptyList()) {

    fun ruleFor(host: String): DirectRule {
        val name = host.trim().lowercase()
        if (name.isEmpty()) return DirectRule.LocalName
        if (LOCAL_NAMES.any { name == it } || name.endsWith(".localhost") || name.endsWith(".local")) {
            return DirectRule.LocalName
        }
        if (isPrivateIpv4(name)) return DirectRule.LocalNetwork
        val match = excludePatterns.firstOrNull { matches(it.trim().lowercase(), name) }
            ?: return DirectRule.NotDirect
        return DirectRule.Excluded(match)
    }

    /**
     * Only dotted IPv4 literals are parsed. A host name that resolves to a private address
     * is still proxied: resolving it here would mean a DNS lookup on every routing
     * decision, and a user whose neighbour is `192.168.1.10` types it as an address.
     */
    private fun isPrivateIpv4(name: String): Boolean {
        val parts = name.split('.').takeIf { it.size == IPV4_OCTETS } ?: return false
        val octets = parts.map { it.toIntOrNull()?.takeIf { value -> value in OCTET_MIN..OCTET_MAX } }
        val first = octets[0] ?: return false
        val second = octets[1] ?: return false
        return first == LOOPBACK_FIRST ||
            first == PRIVATE_10 ||
            (first == PRIVATE_172 && second in PRIVATE_172_MIN_SECOND..PRIVATE_172_MAX_SECOND) ||
            (first == PRIVATE_192 && second == PRIVATE_192_SECOND) ||
            (first == LINK_LOCAL_169 && second == LINK_LOCAL_SECOND)
    }

    /**
     * A pattern is a host, a host with a port, or a shell-style wildcard:
     * `tracker.org`, `tracker.org:8080`, `*.tracker.org`, `tracker.*`.
     */
    private fun matches(pattern: String, name: String): Boolean {
        if (pattern.isEmpty()) return false
        val hostOnly = name.substringBefore(':')
        // A pattern may carry a port; the router only sees the host, so the port is dropped
        // on both sides rather than making the entry silently useless.
        val patternHost = pattern.substringBefore(':')
        if ('*' !in pattern) return pattern == name || patternHost == hostOnly
        return glob(pattern, name) || glob(patternHost, hostOnly)
    }

    private fun glob(pattern: String, value: String): Boolean {
        val regex = buildString {
            append('^')
            for (char in pattern) {
                when (char) {
                    '*' -> append(".*")
                    in SPECIAL -> append('\\').append(char)
                    else -> append(char)
                }
            }
            append('$')
        }
        return Regex(regex).matches(value)
    }

    companion object {
        private val LOCAL_NAMES = setOf("localhost", "::1", "[::1]", "host.docker.internal")
        private const val SPECIAL = ".-_:+()[]{}?^$|\\/"
        private const val IPV4_OCTETS = 4
        private const val OCTET_MIN = 0
        private const val OCTET_MAX = 255
        private const val LOOPBACK_FIRST = 127
        private const val PRIVATE_10 = 10
        private const val PRIVATE_172 = 172
        private const val PRIVATE_172_MIN_SECOND = 16
        private const val PRIVATE_172_MAX_SECOND = 31
        private const val PRIVATE_192 = 192
        private const val PRIVATE_192_SECOND = 168
        private const val LINK_LOCAL_169 = 169
        private const val LINK_LOCAL_SECOND = 254
    }
}
