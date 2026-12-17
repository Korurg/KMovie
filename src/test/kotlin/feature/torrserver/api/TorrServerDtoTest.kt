package com.github.korurg.feature.torrserver.api

import com.github.korurg.feature.torrserver.api.request.SettingsRequest
import com.github.korurg.feature.torrserver.api.request.TorrentsRequest
import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Pins the wire shape of the TorrServer DTOs.
 *
 * These fields are `@SerialName` strings that the server reads verbatim; a typo in one
 * compiles and silently sends `null`/`0`/`""`. Serializing the object in a test is the
 * only place the bug can be caught without a live server.
 */
class TorrServerDtoTest {
    private val json = Json {
        encodeDefaults = false
        explicitNulls = false
    }

    @Test
    fun `a torrent add request carries the server field names`() {
        val request = TorrentsRequest(
            action = "add",
            link = "magnet:?xt=urn:btih:abc",
            title = "Dune",
            saveToDb = true,
        )

        val body = json.encodeToString(TorrentsRequest.serializer(), request)

        assertTrue("${'"'}save_to_db${'"'}:true" in body, body)
        assertTrue("${'"'}action${'"'}:${'"'}add${'"'}" in body, body)
    }

    @Test
    fun `a settings set request wraps the patch object`() {
        val patch = json.parseToJsonElement("""{"CacheSize":123}""").jsonObject
        val request = SettingsRequest(action = "set", sets = patch)

        val body = json.parseToJsonElement(json.encodeToString(SettingsRequest.serializer(), request)).jsonObject

        assertEquals("set", body.getValue("action").jsonPrimitive.content)
        assertEquals(123, body.getValue("sets").jsonObject.getValue("CacheSize").jsonPrimitive.content.toInt())
    }

    @Test
    fun `the status response reads the names the server sends`() {
        val wire = """
            {
              "hash": "08ada5a7",
              "stat": 4,
              "stat_string": "Torrent working",
              "torrent_size": 1000,
              "loaded_size": 500,
              "preloaded_bytes": 250,
              "download_speed": 1.5,
              "upload_speed": 2.5,
              "total_peers": 7,
              "active_peers": 3,
              "connected_seeders": 2,
              "bytes_written_data": 11,
              "bytes_read_data": 12,
              "file_stats": [{"id": 1, "path": "Film.mkv", "length": 99}]
            }
        """.trimIndent()

        val status = json.decodeFromString(TorrentStatus.serializer(), wire)

        assertEquals("Torrent working", status.statString)
        assertEquals(1000, status.torrentSize)
        assertEquals(500, status.loadedSize)
        assertEquals(250, status.preloadedBytes)
        assertEquals(1.5, status.downloadSpeed)
        assertEquals(2.5, status.uploadSpeed)
        assertEquals(7, status.totalPeers)
        assertEquals(3, status.activePeers)
        assertEquals(2, status.connectedSeeders)
        assertEquals(11, status.bytesWrittenData)
        assertEquals(12, status.bytesReadData)
        assertEquals("Film.mkv", status.files.single().path)
        assertEquals(99, status.files.single().length)
    }

    @Test
    fun `an unload keeps the files in the data field and reads them`() {
        val wire = """
            {
              "hash": "abc",
              "stat": 5,
              "data": "{\"TorrServer\":{\"Files\":[{\"id\": 3, \"path\": \"S01E01.mkv\", \"length\": 42}]}}"
            }
        """.trimIndent()

        val status = json.decodeFromString(TorrentStatus.serializer(), wire)

        assertEquals("S01E01.mkv", status.allFiles.single().path)
        assertEquals(42, status.allFiles.single().length)
    }

    @Test
    fun `a missing optional field does not fail the whole status`() {
        val status = json.decodeFromString(TorrentStatus.serializer(), """{"hash":"abc"}""")

        assertEquals("", status.statString)
        assertEquals(0, status.torrentSize)
        assertTrue(status.files.isEmpty())
    }
}
