package com.github.korurg.unit.feature.proxy

import com.github.korurg.feature.proxy.domain.DirectRule
import com.github.korurg.feature.proxy.domain.HostClassifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Local addresses never go through a proxy, whatever the user configured.
 *
 * TorrServer is the hard case: the app runs it on the loopback, and a remote proxy cannot
 * reach it. The rest are the patterns users actually type.
 */
class HostClassifierTest {

    @Test
    fun `loopback and docker host names stay direct`() {
        val classifier = HostClassifier()

        listOf("localhost", "127.0.0.1", "::1", "host.docker.internal", "kmovie.local")
            .forEach { host ->
                assertTrue(classifier.ruleFor(host).isDirect, "expected $host to stay direct")
            }
    }

    @Test
    fun `private networks stay direct`() {
        val classifier = HostClassifier()

        listOf("10.1.2.3", "172.16.0.1", "172.31.255.255", "192.168.1.10", "169.254.1.1")
            .forEach { host ->
                assertTrue(classifier.ruleFor(host).isDirect, "expected $host to stay direct")
            }
    }

    @Test
    fun `a public address is proxied`() {
        assertFalse(HostClassifier().ruleFor("api.themoviedb.org").isDirect)
    }

    @Test
    fun `explicit exclusions and wildcards match`() {
        val classifier = HostClassifier(listOf("tracker.org", "*.example.com", "10.*"))

        assertEquals(DirectRule.Excluded("tracker.org"), classifier.ruleFor("tracker.org"))
        assertTrue(classifier.ruleFor("sub.example.com").isDirect)
        // A literal private address is caught by the local rule before the wildcard; either
        // way it is direct, which is what matters.
        assertTrue(classifier.ruleFor("10.0.0.5").isDirect)
        assertFalse(classifier.ruleFor("example.org").isDirect)
    }

    @Test
    fun `a port in the pattern does not break a host match`() {
        val classifier = HostClassifier(listOf("tracker.org:8080"))

        assertEquals(DirectRule.Excluded("tracker.org:8080"), classifier.ruleFor("tracker.org"))
        assertTrue(classifier.ruleFor("tracker.org").isDirect)
    }

    @Test
    fun `a blank host never gets a proxy`() {
        assertTrue(HostClassifier().ruleFor("   ").isDirect)
    }
}
