package com.github.korurg.database.entity

import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.Table

/**
 * A TMDB genre, stored once per language and media type.
 *
 * Both films and series genres live in one table: TMDB uses the same ids in both
 * namespaces for what the UI shows, and a title's `genre_ids` does not say which list
 * it came from. The triple ([language], [media], [genreId]) is the business key, so a
 * refresh updates names in place instead of duplicating them.
 */
@Entity
@Table(name = "tmdb_genre")
interface TmdbGenre {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    @Key
    val language: Language

    @Key
    val media: MediaType

    @Key
    @Column(name = "genre_id")
    val genreId: Int

    /** Name. */
    val name: String
}
