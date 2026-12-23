package com.github.korurg.database.entity.application

import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.JoinColumn
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.ManyToOne
import org.babyfish.jimmer.sql.Table

/** A statement offered on a [TasteReview] card in one of its five slots. */
@Entity
@Table(name = "taste_review_statement")
interface TasteReviewStatement {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Review. */
    @Key
    @ManyToOne
    @JoinColumn(name = "review_id")
    val review: TasteReview

    /** Slot from 1 to 5. */
    @Key
    val slot: Int

    /** Offered statement. */
    @Key
    @ManyToOne
    @JoinColumn(name = "statement_id")
    val statement: TasteStatement

    /** Whether the user selected the statement. */
    val selected: Boolean
}
