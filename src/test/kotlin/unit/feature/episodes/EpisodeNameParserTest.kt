package com.github.korurg.unit.feature.episodes

import com.github.korurg.shared.episode.EpisodeNameParser
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The parser is the only catalog a Jackett-born series has, so these tables are the
 * contract: a shape it does not understand must answer `null`, never a guess.
 *
 * The cases are parameterised rather than a chain of asserts inside one test, so a
 * failure names the exact path that broke instead of an anonymous line.
 */
class EpisodeNameParserTest {

    private fun assertParsed(
        path: String,
        season: Int?,
        episode: Int?,
        episodeEnd: Int? = null,
        fallbackSeason: Int? = null,
    ) {
        val parsed = EpisodeNameParser.parse(path, fallbackSeason)
        assertEquals(season, parsed.season, "season of $path")
        assertEquals(episode, parsed.episode, "episode of $path")
        assertEquals(episodeEnd, parsed.episodeEnd, "episode range of $path")
    }

    @ParameterizedTest(name = "scene naming: {0}")
    @CsvSource(
        delimiterString = "|",
        value = [
            "Severance.S02E03.1080p.WEB-DL.mkv|2|3",
            "Severance/s02e03.mkv|2|3",
            "Severance.S02.E03.1080p.mkv|2|3",
            "Severance S02 E03.mkv|2|3",
            "Show.S1E12.HDTV.avi|1|12",
        ],
    )
    fun `scene naming gives season and episode`(path: String, season: Int, episode: Int) {
        assertParsed(path, season, episode)
    }

    @ParameterizedTest(name = "ep spelling: {0}")
    @CsvSource(
        delimiterString = "|",
        value = [
            // The `Sherlock` pack: reading only `E` left every file of a 3-episode
            // season on one season row, so the card showed one episode per season.
            "Sherlock S1-3 BDRip 1080p [Lizard]/Sherlock.s01ep01.BDRip.1080p.lizard-SOFCJ.mkv|1|1",
            "Sherlock S1-3 BDRip 1080p [Lizard]/Sherlock.s01ep02.BDRip.1080p.lizard-SOFCJ.mkv|1|2",
            "Sherlock S1-3 BDRip 1080p [Lizard]/Sherlock.s03ep02.BDRip.1080p.lizard-SOFCJ.mkv|3|2",
            "Sherlock.S03.EP01.mkv|3|1",
        ],
    )
    fun `the ep spelling is an episode, not a season pack`(path: String, season: Int, episode: Int) {
        assertParsed(path, season, episode)
    }

    @ParameterizedTest(name = "ep range: {0}")
    @CsvSource(
        delimiterString = "|",
        value = [
            "Sherlock.S01EP01-EP02.mkv|1|1|2",
            "Sherlock.S01EP01EP02.mkv|1|1|2",
        ],
    )
    fun `an ep range keeps the episodes it covers`(path: String, season: Int, episode: Int, end: Int) {
        assertParsed(path, season, episode, end)
    }

    @ParameterizedTest(name = "a word after the season: {0}")
    @CsvSource(
        delimiterString = "|",
        value = [
            // The `ep` branch must not read `S01.Expelled` or `S01.English` as episode
            // numbers: those tokens have letters where the number has to be.
            "Show.S01.Expelled.1080p.mkv|1",
            "Show.S01.English.1080p.mkv|1",
        ],
    )
    fun `a word after the season is not an episode of the ep form`(path: String, season: Int) {
        assertParsed(path, season, null)
    }

    @ParameterizedTest(name = "cross form: {0}")
    @CsvSource(
        delimiterString = "|",
        value = [
            "show.2x03.mkv|2|3",
            "Show 1x01 Pilot.mkv|1|1",
        ],
    )
    fun `the cross form is understood`(path: String, season: Int, episode: Int) {
        assertParsed(path, season, episode)
    }

    @ParameterizedTest(name = "resolution: {0}")
    @CsvSource(
        delimiterString = "|",
        value = [
            "Dune.2024.1920x1080.mkv",
            "Movie.3840x2160.HDR.mkv",
        ],
    )
    fun `a resolution is not a season and episode`(path: String) {
        assertParsed(path, null, null)
    }

    @ParameterizedTest(name = "bare number: {0}")
    @CsvSource(
        delimiterString = "|",
        value = [
            "Severance/Season 2/03.mkv|2|3",
            "Сериал/Сезон 1/Серия 5.avi|1|5",
            "Show/S02/7.mkv|2|7",
            // Without a season anywhere the number is not an episode of anything.
            "Show/03.mkv||",
        ],
    )
    fun `a bare number needs a season from the folder`(path: String, season: String?, episode: String?) {
        assertParsed(path, season?.toIntOrNull(), episode?.toIntOrNull())
    }

    @ParameterizedTest(name = "episode before a title: {0}")
    @CsvSource(
        delimiterString = "|",
        value = [
            "Supernatural/Season_15/01. Назад и в будущее.mkv|15|1",
            "Show/Season 2/03 - Title.mkv|2|3",
            "Show/Season 2/00. Special.mkv|2|0",
            // Without a season the leading number is still not an episode.
            "01. Title.mkv||",
        ],
    )
    fun `an episode number before a title uses the folder season`(path: String, season: String?, episode: String?) {
        assertParsed(path, season?.toIntOrNull(), episode?.toIntOrNull())
    }

    @ParameterizedTest(name = "nearest season folder: {0}")
    @CsvSource(
        delimiterString = "|",
        value = [
            "Show/Season 1/Season 2/Specials/03.mkv|2|3",
            "Show/Season 1/Specials/03.mkv|1|3",
        ],
    )
    fun `the nearest season folder wins`(path: String, season: Int, episode: Int) {
        assertParsed(path, season, episode)
    }

    @ParameterizedTest(name = "several episodes in one file: {0}")
    @CsvSource(
        delimiterString = "|",
        value = [
            "Severance.S02E01-E02.mkv|2|1|2",
            "Severance.S02E01E02.mkv|2|1|2",
            "Severance.S02E01-E02E03.mkv|2|1|2",
        ],
    )
    fun `a file that holds several episodes keeps the range`(path: String, season: Int, episode: Int, end: Int) {
        assertParsed(path, season, episode, end)
    }

    @Test
    fun `a season with no episode is a season pack`() {
        val parsed = EpisodeNameParser.parse("Severance.S02.1080p.WEB-DL.mkv")
        assertEquals(2, parsed.season)
        assertNull(parsed.episode)
        assertEquals(false, parsed.hasEpisode)
    }

    @ParameterizedTest(name = "film: {0}")
    @CsvSource("Dune.Part.Two.2024.2160p.mkv", "The.Matrix.1999.mkv")
    fun `a film name stays unmapped`(path: String) {
        assertParsed(path, null, null)
    }

    @ParameterizedTest(name = "implausible: {0}")
    @CsvSource(
        delimiterString = "|",
        value = [
            // 99 is not a season, so the marker is dropped and no season is invented.
            "Show.S99E03.mkv||",
            // A five-digit episode is not a number at all; the season stays, the
            // episode does not, which reads as "a file of season 2 that is not one
            // episode".
            "Show.S02E54321.mkv|2|",
        ],
    )
    fun `an implausible number is not an episode`(path: String, season: String?, episode: String?) {
        assertParsed(path, season?.toIntOrNull(), episode?.toIntOrNull())
    }

    @Test
    fun `the fallback season is used for a bare episode`() {
        assertParsed("03.mkv", 5, 3, fallbackSeason = 5)
    }

    @ParameterizedTest(name = "number-first season folder: {0}")
    @CsvSource(
        delimiterString = "|",
        value = [
            "Доктор Кто. Сериал. Все сезоны (AVC)/1 Сезон/1-01. Роза.mkv|1|1",
            "Доктор Кто. Сериал. Все сезоны (AVC)/2 Сезон/2-05. Восстание киберлюдей.mkv|2|5",
            "Show/3 Season/7.mkv|3|7",
            "Show/12 сезон/pilot.mkv|12|",
            // The number-first folder is only a folder: a stray `2 сезона` in the
            // name of a film is not a season.
            "Дюна. Часть вторая. 2024.mkv||",
        ],
    )
    fun `the number-first season folder of Russian packs is a season`(
        path: String,
        season: String?,
        episode: String?,
    ) {
        assertParsed(path, season?.toIntOrNull(), episode?.toIntOrNull())
    }

    @ParameterizedTest(name = "release index: {0}")
    @CsvSource(
        delimiterString = "|",
        value = [
            "1-01. Роза.mkv|1|1",
            "Show/1-02. Конец света.mkv|1|2",
            "[1-04]. Пришельцы в Лондоне.mkv|1|4",
            "2-00. Рождественское вторжение.mkv|2|0",
        ],
    )
    fun `the release index of a pack name is season and episode`(path: String, season: Int, episode: Int) {
        assertParsed(path, season, episode)
    }

    @ParameterizedTest(name = "number pair in the middle: {0}")
    @CsvSource(
        delimiterString = "|",
        value = [
            // Only the prefix form is read: a year range or a code inside a title must
            // not become an episode.
            "Dune.2024.2160p.WEB-DL.mkv||",
            "Movie 2019-2020.mkv||",
        ],
    )
    fun `a number pair in the middle of a name is not an episode`(path: String) {
        assertParsed(path, null, null)
    }

    @ParameterizedTest(name = "episode zero: {0}")
    @CsvSource(
        delimiterString = "|",
        value = [
            "Show.S02E00.mkv|2|0",
            "Show/1 Сезон/1-00. Special.mkv|1|0",
        ],
    )
    fun `episode zero is a special, not a dropped number`(path: String, season: Int, episode: Int) {
        assertParsed(path, season, episode)
    }
}
