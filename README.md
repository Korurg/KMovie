# kmovie

## Table of Contents

- [About](#about)
- [Running a release](#running-a-release)
- [Development](#development)
- [О приложении](#о-приложении)
- [Запуск релиза](#запуск-релиза)
- [Разработка](#разработка)

## About

kmovie is a desktop app for searching releases with Jackett, browsing TMDB
metadata, and playing titles through TorrServer and VLC. It is built with Kotlin
and Compose Desktop.

## Running a release

Download `kmovie-X.Y.Z.jar` and run it with Java 25:

```bash
java -jar kmovie-X.Y.Z.jar
```

The same JAR runs on Linux, macOS and Windows. Double-clicking the JAR works only
where `.jar` files are associated with Java (usually Windows); on Linux and macOS,
use the command above or a launcher/shortcut that runs it.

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

## Запуск релиза

Скачай `kmovie-X.Y.Z.jar` и запусти его через Java 25:

```bash
java -jar kmovie-X.Y.Z.jar
```

Один и тот же JAR работает на Linux, macOS и Windows. Двойной клик по JAR
работает только там, где `.jar` связан с Java (обычно на Windows); на Linux и
macOS используй команду выше или ярлык/скрипт, который её запускает.

## Разработка

Нужен JDK 25.

```bash
./gradlew run
./gradlew check
```

Релизы собираются из тегов `vX.Y.Z` на `master` через GitHub Actions. Ручной
запуск workflow `Release` с версией делает сухой прогон без публикации.
