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

Put `kmovie.jar` and the matching `kmovie-X.Y.Z.jar` into one folder and run the
launcher with Java 25:

```bash
java -jar kmovie.jar
```

`kmovie.jar` is a small stable launcher. On every start it picks the numerically
newest `kmovie-X.Y.Z.jar` in that folder and runs it with the same Java. The
versioned JAR can also be run directly with `java -jar kmovie-X.Y.Z.jar`. When the
app updates itself, the new versioned JAR is installed next to the old one and
`kmovie.jar` stays unchanged, so a shortcut to it keeps starting the latest version.

The same files run on Linux, macOS and Windows. Double-clicking `kmovie.jar` works
only where `.jar` files are associated with Java (usually Windows); on Linux and
macOS, use the command above or a launcher/shortcut that runs it.

## Development

Requires JDK 25.

```bash
./gradlew run
./gradlew check
```

`./gradlew run` and IDE runs use the `dev` profile with separate data in
`~/.kmovie-dev` (config, database, caches and logs). A versioned release JAR
uses the `main` profile in `~/.kmovie`. Override the profile with
`--profile=dev` or `--profile=main`:

```bash
./gradlew run --args="--profile=main"
java -jar kmovie.jar --profile=dev
```

Releases are built from `vX.Y.Z` tags on `master` by GitHub Actions. Run the
`Release` workflow manually with a version for a dry run without publishing.

## О приложении

kmovie — desktop-приложение для поиска раздач через Jackett, работы с
метаданными TMDB и просмотра через TorrServer и VLC. Написано на Kotlin и
Compose Desktop.

## Запуск релиза

Положи `kmovie.jar` и подходящий `kmovie-X.Y.Z.jar` в одну папку и запусти
лаунчер через Java 25:

```bash
java -jar kmovie.jar
```

`kmovie.jar` — небольшой постоянный лаунчер. При каждом запуске он выбирает в этой
папке самый новый по номеру `kmovie-X.Y.Z.jar` и запускает его тем же Java.
Версионный JAR можно запускать и напрямую: `java -jar kmovie-X.Y.Z.jar`. При
обновлении новый версионный JAR ставится рядом со старым, а `kmovie.jar` не
меняется, поэтому ярлык на него всегда запускает последнюю версию.

Одни и те же файлы работают на Linux, macOS и Windows. Двойной клик по
`kmovie.jar` работает только там, где `.jar` связан с Java (обычно на Windows); на
Linux и macOS используй команду выше или ярлык/скрипт, который её запускает.

## Разработка

Нужен JDK 25.

```bash
./gradlew run
./gradlew check
```

`./gradlew run` и запуск из IDE используют профиль `dev` с отдельными данными в
`~/.kmovie-dev` (конфиг, БД, кэши и логи). Версионный релизный JAR использует
профиль `main` в `~/.kmovie`. Профиль можно переопределить аргументом
`--profile=dev` или `--profile=main`:

```bash
./gradlew run --args="--profile=main"
java -jar kmovie.jar --profile=dev
```

Релизы собираются из тегов `vX.Y.Z` на `master` через GitHub Actions. Ручной
запуск workflow `Release` с версией делает сухой прогон без публикации.
