# kmovie

## Table of Contents

- [About](#about)
- [Development](#development)
- [О приложении](#о-приложении)
- [Разработка](#разработка)

## About

kmovie is a desktop app for searching releases with Jackett, browsing TMDB
metadata, and playing titles through TorrServer and VLC. It is built with Kotlin
and Compose Desktop.

## Development

Requires JDK 25.

```bash
./gradlew run
./gradlew check
```

Releases are built from `vX.Y.Z` tags on `master` by GitHub Actions. Run the
`Release` workflow manually with a version for a dry run without publishing.

## О приложении

kmovie — desktop-приложение для поиска раздач через Jackett, работы с
метаданными TMDB и просмотра через TorrServer и VLC. Написано на Kotlin и
Compose Desktop.

## Разработка

Нужен JDK 25.

```bash
./gradlew run
./gradlew check
```

Релизы собираются из тегов `vX.Y.Z` на `master` через GitHub Actions. Ручной
запуск workflow `Release` с версией делает сухой прогон без публикации.
