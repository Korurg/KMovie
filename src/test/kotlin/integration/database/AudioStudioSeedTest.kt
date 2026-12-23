package com.github.korurg.integration.database

import com.github.korurg.shared.audio.normalizeAudioName
import liquibase.Contexts
import liquibase.LabelExpression
import liquibase.Liquibase
import liquibase.database.DatabaseFactory
import liquibase.database.jvm.JdbcConnection
import liquibase.resource.ClassLoaderResourceAccessor
import java.nio.file.Files
import java.sql.DriverManager
import java.sql.SQLException
import java.sql.Statement
import kotlin.io.path.absolutePathString
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Seeded dubbing studios and the season audio preference schema. */
class AudioStudioSeedTest {

    private val directory = Files.createTempDirectory("kmovie-audio-seed")
    private val databasePath = directory.resolve("kmovie.db")

    private val expectedStudios = mapOf(
        "Дубляж" to 5,
        "Red Head Sound" to 5,
        "Amedia" to 5,
        "Студийная Банда" to 5,
        "Flarrow Films" to 5,
        "Dragon Money Studio" to 5,
        "LostFilm" to 4,
        "NewStudio" to 4,
        "AniLibria" to 4,
        "AlexFilm" to 3,
        "BaibaKo" to 3,
        "HDrezka Studio" to 1,
        "Jaskier" to 1,
        "IdeaFilm" to 1,
        "Кубик в Кубе" to 1,
        "Goblin" to 1,
        "Кириллица" to 1,
        "Plushkin" to 1,
        "Pazl Voice" to 1,
        "TVShows" to 1,
    )

    private val expectedAliases = mapOf(
        "Дубляж" to listOf("Дубляж", "Мосфильм", "Mosfilm", "Дубляж Мосфильм"),
        "Red Head Sound" to listOf("Red Head Sound", "RHS", "RedHeadSound", "Ред Хед Саунд"),
        "Amedia" to listOf("Amedia", "Амедиа", "Amedia TV"),
        "Студийная Банда" to listOf("Студийная Банда", "Studio Band"),
        "Flarrow Films" to listOf("Flarrow Films", "Flarrow", "FlarrowFilms", "Фларроу Фильмс"),
        "Dragon Money Studio" to listOf(
            "Dragon Money Studio",
            "Dragon Money",
            "DragonMoney",
            "Дубляж от Dragon Money Studio",
        ),
        "LostFilm" to listOf("LostFilm", "LostFilm.TV", "LostFilm HD", "LostFilmHD", "LostFilm MVO"),
        "NewStudio" to listOf("NewStudio", "New Studio", "NewStudio.TV"),
        "AniLibria" to listOf("AniLibria", "AniLibria.TV"),
        "AlexFilm" to listOf("AlexFilm", "Alex Film"),
        "BaibaKo" to listOf("BaibaKo", "Baiba Ko"),
        "HDrezka Studio" to listOf("HDrezka Studio", "HDrezka", "Rezka", "HDrezka MVO"),
        "Jaskier" to listOf("Jaskier", "Jaskier MVO"),
        "IdeaFilm" to listOf("IdeaFilm", "Idea Film", "IdeaFilm MVO"),
        "Кубик в Кубе" to listOf("Кубик в Кубе", "Kubik v Kube", "Kubikvkube"),
        "Goblin" to listOf("Goblin", "Гоблин", "Пучков"),
        "Кириллица" to listOf("Кириллица", "Kirillica"),
        "Plushkin" to listOf("Plushkin", "Плюшкин"),
        "Pazl Voice" to listOf("Pazl Voice", "Pazl", "Пазл Войс"),
        "TVShows" to listOf("TVShows", "TVShows MVO"),
    )

    @AfterTest
    fun cleanUp() {
        directory.toFile().deleteRecursively()
    }

    private fun migrate() {
        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            val database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(JdbcConnection(connection))
            Liquibase("db/changelog/db.changelog-master.yaml", ClassLoaderResourceAccessor(), database)
                .use { it.update(Contexts(), LabelExpression()) }
        }
    }

    private fun <T> withStatement(block: (Statement) -> T): T =
        DriverManager.getConnection("jdbc:sqlite:${databasePath.absolutePathString()}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate("PRAGMA foreign_keys = ON")
                block(statement)
            }
        }

    @Test
    fun `seed loads default studios with ratings and aliases`() {
        migrate()

        withStatement { statement ->
            val ratings = mutableMapOf<String, Int>()
            statement.executeQuery("SELECT canonical_name, rating FROM audio_studio").use { rows ->
                while (rows.next()) ratings[rows.getString(1)] = rows.getInt(2)
            }
            assertEquals(expectedStudios, ratings)

            val aliases = mutableMapOf<String, MutableMap<String, String>>()
            statement.executeQuery(
                "SELECT s.canonical_name, a.alias, a.normalized_key " +
                    "FROM studio_alias a JOIN audio_studio s ON s.id = a.studio_id",
            ).use { rows ->
                while (rows.next()) {
                    val studio = rows.getString(1)
                    val alias = rows.getString(2)
                    val key = rows.getString(3)
                    assertEquals(normalizeAudioName(alias), key, "key of $alias")
                    aliases.getOrPut(studio) { mutableMapOf() }[alias] = key
                }
            }
            assertEquals(expectedAliases.mapValues { it.value.toSet() }, aliases.mapValues { it.value.keys })
            assertEquals(expectedAliases.values.sumOf { it.size }, aliases.values.sumOf { it.size })
        }
    }

    @Test
    fun `season audio preference keeps one studio per season and cascades deletes`() {
        migrate()

        withStatement { statement ->
            statement.executeUpdate(
                "INSERT INTO title (id, media_type, origin, created_at, updated_at) " +
                    "VALUES (1, 'TV', 'TMDB', 1, 1)",
            )
            val studioId = statement.executeQuery(
                "SELECT id FROM audio_studio WHERE canonical_name = 'LostFilm'",
            ).use { rows ->
                rows.next()
                rows.getLong(1)
            }
            statement.executeUpdate(
                "INSERT INTO season_audio_preference (title_id, season_number, studio_id, updated_at) " +
                    "VALUES (1, 2, $studioId, 1)",
            )

            assertFailsWith<SQLException> {
                statement.executeUpdate(
                    "INSERT INTO season_audio_preference (title_id, season_number, studio_id, updated_at) " +
                        "VALUES (1, 2, $studioId, 2)",
                )
            }

            statement.executeUpdate("DELETE FROM audio_studio WHERE id = $studioId")
            statement.executeQuery("SELECT COUNT(*) FROM season_audio_preference").use { rows ->
                rows.next()
                assertEquals(0, rows.getInt(1))
            }
        }

        withStatement { statement ->
            statement.executeUpdate(
                "INSERT INTO title (id, media_type, origin, created_at, updated_at) " +
                    "VALUES (2, 'TV', 'TMDB', 1, 1)",
            )
            val studioId = statement.executeQuery(
                "SELECT id FROM audio_studio WHERE canonical_name = 'NewStudio'",
            ).use { rows ->
                rows.next()
                rows.getLong(1)
            }
            statement.executeUpdate(
                "INSERT INTO season_audio_preference (title_id, season_number, studio_id, updated_at) " +
                    "VALUES (2, 1, $studioId, 1)",
            )
            statement.executeUpdate("DELETE FROM title WHERE id = 2")
            statement.executeQuery("SELECT COUNT(*) FROM season_audio_preference").use { rows ->
                rows.next()
                assertEquals(0, rows.getInt(1))
            }
        }
    }

    @Test
    fun `dragon money alias learned by another studio moves to its own studio`() {
        migrate()

        withStatement { statement ->
            statement.executeUpdate("DELETE FROM audio_studio WHERE canonical_name = 'Dragon Money Studio'")
            val dublageshId = statement.executeQuery(
                "SELECT id FROM audio_studio WHERE canonical_name = 'Дубляж'",
            ).use { rows ->
                rows.next()
                rows.getLong(1)
            }
            statement.executeUpdate(
                "INSERT INTO studio_alias (studio_id, alias, normalized_key) " +
                    "VALUES ($dublageshId, 'Дубляж от Dragon Money Studio', 'дубляж от dragon money studio')",
            )

            val script = requireNotNull(
                javaClass.classLoader.getResourceAsStream("db/changelog/audio_seed_dragon_money_studio.sql"),
            ).bufferedReader().use { it.readText() }
            script.split(";").map { it.trim() }.filter { it.isNotEmpty() }.forEach { sql ->
                statement.executeUpdate(sql)
            }

            val (studioId, rating) = statement.executeQuery(
                "SELECT id, rating FROM audio_studio WHERE canonical_name = 'Dragon Money Studio'",
            ).use { rows ->
                rows.next()
                rows.getLong(1) to rows.getInt(2)
            }
            assertEquals(5, rating)

            val owners = statement.executeQuery(
                "SELECT studio_id FROM studio_alias " +
                    "WHERE normalized_key = 'дубляж от dragon money studio'",
            ).use { rows ->
                buildList { while (rows.next()) add(rows.getLong(1)) }
            }
            assertEquals(listOf(studioId), owners)
        }
    }

    @Test
    fun `season audio preference foreign keys cascade`() {
        migrate()

        val foreignKeys = withStatement { statement ->
            statement.executeQuery("PRAGMA foreign_key_list(season_audio_preference)").use { rows ->
                buildList {
                    while (rows.next()) {
                        add(
                            listOf(
                                rows.getString("table"),
                                rows.getString("from"),
                                rows.getString("to"),
                                rows.getString("on_delete"),
                            ),
                        )
                    }
                }
            }
        }

        assertEquals(
            setOf(
                listOf("title", "title_id", "id", "CASCADE"),
                listOf("audio_studio", "studio_id", "id", "CASCADE"),
            ),
            foreignKeys.toSet(),
        )
    }
}
