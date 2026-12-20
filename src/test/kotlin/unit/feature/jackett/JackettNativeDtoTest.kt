package com.github.korurg.unit.feature.jackett

import com.github.korurg.feature.jackett.api.native.NativeSearchResponse
import com.github.korurg.shared.serialization.AppJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Pins the wire format of Jackett's `/api/v2.0/indexers/all/results` response.
 *
 * A typo in one of the `@SerialName` keys compiles and leaves the field null, which
 * would only show up as missing data in the search UI.
 */
class JackettNativeDtoTest {
    private val json = AppJson.network

    private val searchResponse = """
        {
          "Results": [
            {
              "Tracker": "1337x",
              "Details": "https://1337x.to/torrent/123",
              "Title": "Dune Part Two 2024 1080p",
              "Size": 15000000000,
              "PublishDate": "2024-03-01T12:00:00.0000000+03:00",
              "Category": [2000, 2040],
              "CategoryDesc": "Movies/HD",
              "Seeders": 120,
              "Peers": 30,
              "MagnetUri": "magnet:?xt=urn:btih:abc",
              "Link": "https://1337x.to/download/123",
              "Guid": "https://1337x.to/torrent/123",
              "Languages": ["ru", "en"],
              "ffprobe": [
                {
                  "index": 0,
                  "codec_name": "hevc",
                  "codec_type": "video",
                  "width": 1920,
                  "height": 1080,
                  "coded_width": 1920,
                  "coded_height": 1080,
                  "tags": {"language": "rus", "DURATION": "00:46:00.000000000", "title": "Main Video"}
                },
                {
                  "index": 1,
                  "codec_name": "aac",
                  "codec_type": "audio",
                  "channels": 2,
                  "tags": {"language": "rus", "title": "LostFilm"}
                }
              ],
              "info": {
                "quality": 1,
                "videotype": "mkv",
                "voices": ["LostFilm"],
                "types": ["movie"],
                "name": "Dune: Part Two",
                "originalname": "Dune: Part Two",
                "relased": 2024,
                "sizeName": "1080p",
                "seasons": [1, 2]
              }
            }
          ],
          "Indexers": [
            {"Name": "1337x", "Status": "ok"},
            {"Name": "rutracker", "Status": "failed", "Error": "timed out"},
            {"Name": "rutor", "Status": "2", "Error": null}
          ],
          "jacred": true
        }
    """.trimIndent()

    @Test
    fun `a search response reads releases with info and ffprobe streams`() {
        val response = json.decodeFromString(NativeSearchResponse.serializer(), searchResponse)
        val release = response.results.single()

        assertEquals("1337x", release.tracker)
        assertEquals("https://1337x.to/torrent/123", release.details)
        assertEquals("Dune Part Two 2024 1080p", release.title)
        assertEquals(15000000000L, release.size)
        assertEquals("2024-03-01T12:00:00.0000000+03:00", release.publishDate)
        assertEquals(listOf(2000, 2040), release.category)
        assertEquals("Movies/HD", release.categoryDesc)
        assertEquals(120, release.seeders)
        assertEquals(30, release.peers)
        assertEquals("magnet:?xt=urn:btih:abc", release.magnetUri)
        assertEquals("https://1337x.to/download/123", release.link)
        assertEquals("https://1337x.to/torrent/123", release.guid)
        assertEquals(listOf("ru", "en"), release.languages)
        val streams = assertNotNull(release.ffprobe)
        assertEquals(2, streams.size)
        val video = streams[0]
        assertEquals(0, video.index)
        assertEquals("hevc", video.codecName)
        assertEquals("video", video.codecType)
        assertEquals(1920, video.width)
        assertEquals(1080, video.height)
        assertEquals(1920, video.codedWidth)
        assertEquals(1080, video.codedHeight)
        assertEquals("rus", video.tags?.language)
        assertEquals("00:46:00.000000000", video.tags?.duration)
        assertEquals("Main Video", video.tags?.title)
        val audio = streams[1]
        assertEquals(1, audio.index)
        assertEquals("aac", audio.codecName)
        assertEquals("audio", audio.codecType)
        assertEquals(2, audio.channels)
        assertEquals("LostFilm", audio.tags?.title)
        val info = release.info
        assertEquals(1, info?.quality)
        assertEquals("mkv", info?.videotype)
        assertEquals(listOf("LostFilm"), info?.voices)
        assertEquals(listOf("movie"), info?.types)
        assertEquals("Dune: Part Two", info?.name)
        assertEquals("Dune: Part Two", info?.originalname)
        assertEquals(2024, info?.relased)
        assertEquals("1080p", info?.sizeName)
        assertEquals(listOf(1, 2), info?.seasons)
        assertEquals(true, response.jacred)
        assertEquals(3, response.indexers?.size)
        assertEquals("1337x", response.indexers?.get(0)?.name)
        assertEquals("ok", response.indexers?.get(0)?.status)
        assertNull(response.indexers?.get(0)?.error)
        assertEquals("rutracker", response.indexers?.get(1)?.name)
        assertEquals("failed", response.indexers?.get(1)?.status)
        assertEquals("timed out", response.indexers?.get(1)?.error)
        assertEquals("2", response.indexers?.get(2)?.status)
        assertNull(response.indexers?.get(2)?.error)
    }

    @Test
    fun `a single ffprobe object is read as one stream`() {
        val wire = """
            {
              "Results": [
                {
                  "Title": "Solo release",
                  "ffprobe": {
                    "index": 0,
                    "codec_name": "h264",
                    "codec_type": "video",
                    "width": 1280,
                    "height": 720
                  }
                }
              ]
            }
        """.trimIndent()

        val response = json.decodeFromString(NativeSearchResponse.serializer(), wire)
        val stream = assertNotNull(response.results.single().ffprobe?.single())

        assertEquals("h264", stream.codecName)
        assertEquals("video", stream.codecType)
        assertEquals(1280, stream.width)
        assertEquals(720, stream.height)
        assertNull(response.indexers)
        assertNull(response.jacred)
    }
}
