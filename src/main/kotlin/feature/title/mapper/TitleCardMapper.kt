package com.github.korurg.feature.title.mapper

import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.feature.title.domain.TitlePerson
import com.github.korurg.feature.episodes.domain.TitleCard as EpisodeTitleCard

/** Maps the card assembled by the episodes feature to the title card UI model. */
fun EpisodeTitleCard.toModel(): TitleCardModel = TitleCardModel(
    mediaType = mediaType,
    title = title,
    originalTitle = originalTitle,
    releaseYear = releaseYear,
    posterPath = posterPath,
    backdropPath = backdropPath,
    voteAverage = voteAverage,
    tagline = tagline,
    overview = overview,
    genres = genres,
    countries = countries,
    runtimeMinutes = runtimeMinutes,
    numberOfSeasons = numberOfSeasons,
    numberOfEpisodes = numberOfEpisodes,
    cast = cast.map { TitlePerson(it.name, it.role) },
    directors = directors,
    imdbId = imdbId,
    homepage = homepage,
    hasMetadata = hasMetadata,
    resumeFile = resumeFile?.let { resume ->
        TitleCardModel.ResumeFile(
            torrentHash = resume.torrentHash,
            filePath = resume.filePath,
            fileName = resume.fileName,
            season = resume.season,
            episode = resume.episode,
        )
    },
)

/** Maps the UI resume note back to the episodes feature model. */
fun TitleCardModel.ResumeFile.toEpisodeResumeFile(): EpisodeTitleCard.ResumeFile = EpisodeTitleCard.ResumeFile(
    torrentHash = torrentHash,
    filePath = filePath,
    fileName = fileName,
    season = season,
    episode = episode,
)
