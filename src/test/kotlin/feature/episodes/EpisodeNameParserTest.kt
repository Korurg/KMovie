package feature.episodes

import com.github.korurg.feature.episodes.EpisodeNameParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The parser is the only catalog a Jackett-born series has, so the table below is the
 * contract: a shape it does not understand must answer `null`, never a guess.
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

    @Test
    fun `scene naming gives season and episode`() {
        assertParsed("Severance.S02E03.1080p.WEB-DL.mkv", 2, 3)
        assertParsed("Severance/s02e03.mkv", 2, 3)
        assertParsed("Severance.S02.E03.1080p.mkv", 2, 3)
        assertParsed("Severance S02 E03.mkv", 2, 3)
        assertParsed("Show.S1E12.HDTV.avi", 1, 12)
    }

    @Test
    fun `the ep spelling is an episode, not a season pack`() {
        // The `Sherlock` pack: reading only `E` left every file of a 3-episode season
        // on one season row, so the card showed one episode per season.
        assertParsed("Sherlock S1-3 BDRip 1080p [Lizard]/Sherlock.s01ep01.BDRip.1080p.lizard-SOFCJ.mkv", 1, 1)
        assertParsed("Sherlock S1-3 BDRip 1080p [Lizard]/Sherlock.s01ep02.BDRip.1080p.lizard-SOFCJ.mkv", 1, 2)
        assertParsed("Sherlock S1-3 BDRip 1080p [Lizard]/Sherlock.s03ep02.BDRip.1080p.lizard-SOFCJ.mkv", 3, 2)
        assertParsed("Sherlock.S03.EP01.mkv", 3, 1)
    }

    @Test
    fun `an ep range keeps the episodes it covers`() {
        assertParsed("Sherlock.S01EP01-EP02.mkv", 1, 1, 2)
        assertParsed("Sherlock.S01EP01EP02.mkv", 1, 1, 2)
    }

    @Test
    fun `a word after the season is not an episode of the ep form`() {
        // The `ep` branch must not read `S01.Expelled` or `S01.English` as episode
        // numbers: those tokens have letters where the number has to be.
        assertParsed("Show.S01.Expelled.1080p.mkv", 1, null)
        assertParsed("Show.S01.English.1080p.mkv", 1, null)
    }

    @Test
    fun `the cross form is understood`() {
        assertParsed("show.2x03.mkv", 2, 3)
        assertParsed("Show 1x01 Pilot.mkv", 1, 1)
    }

    @Test
    fun `a resolution is not a season and episode`() {
        assertParsed("Dune.2024.1920x1080.mkv", null, null)
        assertParsed("Movie.3840x2160.HDR.mkv", null, null)
    }

    @Test
    fun `a bare number needs a season from the folder`() {
        assertParsed("Severance/Season 2/03.mkv", 2, 3)
        assertParsed("Сериал/Сезон 1/Серия 5.avi", 1, 5)
        assertParsed("Show/S02/7.mkv", 2, 7)
        // Without a season anywhere the number is not an episode of anything.
        assertParsed("Show/03.mkv", null, null)
    }

    @Test
    fun `the nearest season folder wins`() {
        assertParsed("Show/Season 1/Season 2/Specials/03.mkv", 2, 3)
        assertParsed("Show/Season 1/Specials/03.mkv", 1, 3)
    }

    @Test
    fun `a file that holds several episodes keeps the range`() {
        assertParsed("Severance.S02E01-E02.mkv", 2, 1, 2)
        assertParsed("Severance.S02E01E02.mkv", 2, 1, 2)
        assertParsed("Severance.S02E01-E02E03.mkv", 2, 1, 2)
    }

    @Test
    fun `a season with no episode is a season pack`() {
        val parsed = EpisodeNameParser.parse("Severance.S02.1080p.WEB-DL.mkv")
        assertEquals(2, parsed.season)
        assertNull(parsed.episode)
        assertEquals(false, parsed.hasEpisode)
    }

    @Test
    fun `a film name stays unmapped`() {
        assertParsed("Dune.Part.Two.2024.2160p.mkv", null, null)
        assertParsed("The.Matrix.1999.mkv", null, null)
    }

    @Test
    fun `an implausible number is not an episode`() {
        // 99 is not a season, so the marker is dropped and no season is invented.
        assertParsed("Show.S99E03.mkv", null, null)
        // A five-digit episode is not a number at all; the season stays, the episode
        // does not, which reads as "a file of season 2 that is not one episode".
        assertParsed("Show.S02E54321.mkv", 2, null)
    }

    @Test
    fun `the fallback season is used for a bare episode`() {
        assertParsed("03.mkv", 5, 3, fallbackSeason = 5)
    }

    @Test
    fun `the number-first season folder of Russian packs is a season`() {
        assertParsed("Доктор Кто. Сериал. Все сезоны (AVC)/1 Сезон/1-01. Роза.mkv", 1, 1)
        assertParsed("Доктор Кто. Сериал. Все сезоны (AVC)/2 Сезон/2-05. Восстание киберлюдей.mkv", 2, 5)
        assertParsed("Show/3 Season/7.mkv", 3, 7)
        assertParsed("Show/12 сезон/pilot.mkv", 12, null)
        // The number-first folder is only a folder: a stray `2 сезона` in the name of
        // a film is not a season.
        assertParsed("Дюна. Часть вторая. 2024.mkv", null, null)
    }

    @Test
    fun `the release index of a pack name is season and episode`() {
        assertParsed("1-01. Роза.mkv", 1, 1)
        assertParsed("Show/1-02. Конец света.mkv", 1, 2)
        assertParsed("[1-04]. Пришельцы в Лондоне.mkv", 1, 4)
        assertParsed("2-00. Рождественское вторжение.mkv", 2, 0)
    }

    @Test
    fun `a number pair in the middle of a name is not an episode`() {
        // Only the prefix form is read: a year range or a code inside a title must
        // not become an episode.
        assertParsed("Dune.2024.2160p.WEB-DL.mkv", null, null)
        assertParsed("Movie 2019-2020.mkv", null, null)
    }

    @Test
    fun `episode zero is a special, not a dropped number`() {
        assertParsed("Show.S02E00.mkv", 2, 0)
        assertParsed("Show/1 Сезон/1-00. Special.mkv", 1, 0)
    }
}
