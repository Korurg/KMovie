package com.github.korurg.unit.shared.serialization

import com.github.korurg.configuration.model.AppConfig
import com.github.korurg.feature.torrserver.api.request.TorrentsRequest
import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.shared.serialization.AppJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The three JSON shapes must keep their format-specific settings. */
class AppJsonTest {

    @Test
    fun `the file json is pretty and writes defaults`() {
        val encoded = AppJson.file.encodeToString(AppConfig.serializer(), AppConfig())

        assertTrue(encoded.contains("\n"), "the file must be readable with line breaks")
        assertTrue(encoded.contains("\"generalConfig\""), "default sections must be present")
    }

    @Test
    fun `the file json ignores unknown fields`() {
        val decoded = AppJson.file.decodeFromString<AppConfig>("""{"futureSection":true}""")

        assertEquals(AppConfig(), decoded)
    }

    @Test
    fun `the network json is compact and omits unset fields`() {
        val encoded = AppJson.network.encodeToString(
            TorrentsRequest.serializer(),
            TorrentsRequest(action = "list"),
        )

        assertEquals("""{"action":"list"}""", encoded)
        assertFalse(encoded.contains("\n"))
    }

    @Test
    fun `the cache json is compact and ignores unknown fields`() {
        val status = AppJson.cache.decodeFromString<TorrentStatus>(
            TorrentStatus.serializer(),
            """{"hash":"abc","futureField":1}""",
        )
        val encoded = AppJson.cache.encodeToString(TorrentStatus.serializer(), TorrentStatus(hash = "abc"))

        assertEquals("abc", status.hash)
        assertFalse(encoded.contains("\n"))
    }
}
