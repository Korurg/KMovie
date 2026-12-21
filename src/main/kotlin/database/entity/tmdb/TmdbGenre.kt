package com.github.korurg.database.entity.tmdb

import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.Table

/**
 * A TMDB genre, stored once per media type and independent of the language.
 *
 * Names live in [TmdbGenreTranslation], so a language refresh replaces only names and
 * keeps the genre row that [TmdbTitleGenre] and titles link to.
 */
@Entity
@Table(name = "tmdb_genre")
interface TmdbGenre {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** TMDB genre identifier. */
    @Key
    @Column(name = "tmdb_genre_id")
    val genreId: Int

    /** Media type. */
    @Key
    val media: MediaType
}
