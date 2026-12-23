package com.github.korurg.database.entity.application

import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.JoinColumn
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.ManyToOne
import org.babyfish.jimmer.sql.Table

/** Survey card state of one title; the row outlives the card window. */
@Entity
@Table(name = "taste_review")
interface TasteReview {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Reviewed title. */
    @Key
    @ManyToOne
    @JoinColumn(name = "title_id")
    val title: Title

    /** Rating from 0 to 10, or `null` when not set. */
    val rating: Int?

    /** First rating time, or `null` until the first rating. */
    @Column(name = "rated_at")
    val ratedAt: Long?

    /** When the card was last shown. */
    @Column(name = "shown_at")
    val shownAt: Long

    /** When the card stops being shown. */
    @Column(name = "expires_at")
    val expiresAt: Long

    /** Created at. */
    @Column(name = "created_at")
    val createdAt: Long

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
