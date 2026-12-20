package com.github.korurg.feature.title.domain

/** Query for Jackett built from what is known about the open title. */
fun TitleOpenTarget.releaseQuery(): TitleReleaseQuery = when (this) {
    is TitleOpenTarget.Tmdb -> TitleReleaseQuery(title, releaseYear)
    is TitleOpenTarget.Release -> TitleReleaseQuery(name, year)
    is TitleOpenTarget.Resume -> TitleReleaseQuery(name, year)
}

/** Query for Jackett built from the card, which already carries the catalog name when known. */
fun TitleCardModel.releaseQuery(): TitleReleaseQuery = TitleReleaseQuery(title, releaseYear)
