package com.github.korurg.database.entity.application

import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.Table

/**
 * A dubbing studio as the user knows it, for example LostFilm.
 *
 * One studio, many names: [StudioAlias] holds every spelling the tracker, the
 * release and the file used for it, so the same studio can be preferred no matter
 * which source named it. [rating] is the user's global priority of the studio —
 * higher is preferred when there is nothing remembered yet.
 */
@Entity
@Table(name = "audio_studio")
interface AudioStudio {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** The name shown in the picker: the first spelling the studio was heard as. */
    @Key
    @Column(name = "canonical_name")
    val canonicalName: String

    /** Global priority, 1 (last resort) to 5 (most wanted). */
    @Column(name = "rating")
    val rating: Int

    /** Created at. */
    @Column(name = "created_at")
    val createdAt: Long

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
