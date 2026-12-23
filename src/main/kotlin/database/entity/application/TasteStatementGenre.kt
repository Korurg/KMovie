package com.github.korurg.database.entity.application

import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.JoinColumn
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.ManyToOne
import org.babyfish.jimmer.sql.Table

/** Genre a statement is limited to; no rows means the statement is common. */
@Entity
@Table(name = "taste_statement_genre")
interface TasteStatementGenre {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Statement. */
    @Key
    @ManyToOne
    @JoinColumn(name = "statement_id")
    val statement: TasteStatement

    /** Media type. */
    @Key
    @Column(name = "media_type")
    val mediaType: MediaType

    /** TMDB genre identifier. */
    @Key
    @Column(name = "tmdb_genre_id")
    val tmdbGenreId: Int
}
