package com.github.korurg.feature.collection.domain

import com.github.korurg.shared.status.TitleStatus

/** A section of the collection screen: six stored statuses plus the separate favourite mark. */
internal enum class CollectionSection(val status: TitleStatus?) {
    WATCHING(TitleStatus.WATCHING),
    WATCHED(TitleStatus.WATCHED),
    AWAITING(TitleStatus.AWAITING),
    PLANNED(TitleStatus.PLANNED),
    DROPPED(TitleStatus.DROPPED),
    POSTPONED(TitleStatus.POSTPONED),
    FAVORITE(null),
    ;

    /** Whether [item] belongs to this section. */
    fun contains(item: CollectionItem): Boolean = when (status) {
        null -> item.favorite
        else -> item.status == status
    }
}
