package com.github.korurg.database.entity.application

import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.JoinColumn
import org.babyfish.jimmer.sql.ManyToOne
import org.babyfish.jimmer.sql.Table

/** A survey statement about one property; [delta] changes its score when selected. */
@Entity
@Table(name = "taste_statement")
interface TasteStatement {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Measured property. */
    @ManyToOne
    @JoinColumn(name = "property_id")
    val property: TasteProperty

    /** Score change when selected. */
    val delta: Int
}
