# KnitTrac

> Time tracking for knitters, crocheters, and other fiber crafters.

KnitTrac is an Android app for counting rows and tracking the time you spend on knitting, crochet, cross-stitch, beadwork, and macrame. It is built for people who work on a project over weeks or months and want to know where their time goes - without juggling a spreadsheet.

The timer keeps running in the background, sessions are stored locally, and daily statistics show how a project progresses. You can move your projects to another device with a backup file.

[Русская версия](README.ru.md)

## Features

**A timer that survives everything.**
The timer is based on monotonic time (`elapsedRealtime`), not wall clock. NTP adjustments, manual clock changes, and daylight-saving transitions do not distort the elapsed time. It is counted from the saved start, so it stays correct when you leave the app or the system stops it; no background service is needed.

**Projects with categories.**
Every project has a name, a category (knitting, crochet, cross-stitch, beading, macrame), and a global row counter. The counter is on the project level, not the session level: you can pick up the same scarf tomorrow and continue where you left off.

**Charts.**
Start from a ready-made chart or draw your own in the editor. A chart can be attached to a project: it follows the row counter and opens full screen. Export to PDF and SVG.

**Project card.**
Tools, materials, gauge, and measurements are kept with the project. Every field is optional.

**Sessions and daily statistics.**
Each timer run creates a session with a start time, duration, and row count. Sessions aggregate into per-day statistics with a chart, so you can see how much time you actually spent this week.

**Local-first.**
All data lives in Room (SQLite) on the device. The app works fully offline. Export and import use streaming JSON (`JsonWriter` / `JsonReader`) so even large backups do not blow up memory.

**Localization.**
English and Russian. The app starts in English; the language is switched on the first screen. Adding a new language means editing `arrays.xml` and one strings file - no Kotlin changes.

**Desktop and sync (planned for v1.0).**
Today projects are moved with a backup file. A desktop app comes next, then free synchronization through the user's own Google Drive; projects, sessions, and patterns already have a stable `uuid` for it.

## Screenshots

Screenshots will be added before the public release.

## Tech stack

| Layer | Choice | Why |
|---|---|---|
| Language | Kotlin 2.4.21 | Modern Android; coroutines built in. |
| UI | Jetpack Compose (BOM 2026.12.00) | Declarative UI; less boilerplate than XML. |
| Local DB | Room 2.8.5 | Type-safe SQL over SQLite. |
| Preferences | DataStore Preferences 1.3.0 | Replaces SharedPreferences; Flow-based, no ANRs. |
| DI | Hilt 2.61 | Single container; compile-time checked via KSP. |
| JSON | Gson 2.15.0 | Mature; DTOs are versioned with @SerializedName. |
| Logging | Timber 5.0.1 | Tree-based; swap trees per build type. |
| Lint | Detekt 1.23.8 | AST-based rules; regex-only checks were not enough. |
| Build | AGP 9.5.3, Gradle 9.6.0, JDK 17 | Pinned deliberately; the daemon toolchain is JDK 17. |

Versions are declared inline in `build.gradle.kts`. There is no `gradle/libs.versions.toml`.

## Building

Requirements:

- JDK 17 as the Gradle JDK in Android Studio (Settings, Build, Execution, Deployment, Build Tools, Gradle).
- Android SDK 37.2 (Gradle downloads it if the licence is accepted).
- Build from Android Studio Terminal (PowerShell), not from a WSL shell.

Commands:

    cd C:\Users\decilya\projects\KnitTrac
    .\gradlew.bat clean test
    .\gradlew.bat assembleDebug
    .\gradlew.bat detekt

`adb` is not on PATH. Launch emulators via Android Studio, Device Manager.

## Architecture

Layers and dependency direction:

    Presentation (Compose, MVI)
        down
    ViewModel (Action / State / Effect)
        down
    Domain (use cases, value objects, repository ports)
        up
    Data (repositories, Room, DataStore, backup) and Platform (timer, notification)

    everything depends on
    Core (Result, AppError, Dispatchers, TimeProvider)

Conventions:

- DIP. Repository interfaces in `domain/repository`, implementations in `data/repository`. The domain layer does not import Android; `LayerBoundariesTest` checks every layer.
- Value objects. `Duration`, `ProjectName`, `ThemeMode` are immutable with private constructors and safe factories (`create`, `createOrNull`, `createOrDefault`).
- MVI. One-way flow. Effects go through a `Channel` and are collected in the screen.
- Error handling. Every `try` block catches `CancellationException` first and rethrows it. Cancelling a coroutine is a signal, not an error.

A detailed standard (Clean Architecture, DDD, SOLID, Symfony-inspired layout, Clean Code) is in `docs/architecture/PHILOSOPHY.md`; the enforced rules are in `docs/architecture/STANDARDS.md`.

## Testing

515 unit tests (JUnit 4, MockK, Robolectric), including DAOs, database constraints and Compose screens.

    .\gradlew.bat clean test

XML report: `app/build/test-results/testDebugUnitTest/`.

## Lint

Detekt 1.23.8.

    .\gradlew.bat detekt

Config: `config/detekt/detekt.yml`. The baseline is empty: any violation fails the build.

## Pre-commit hook

`.githooks/pre-commit` runs `gradlew.bat test detekt` before each commit. Enable once:

    git config core.hooksPath .githooks

The hook is WSL-safe: it invokes Windows `gradlew.bat` through `cmd.exe`, not bash `./gradlew`. Reason: Gradle writes into `.gradle/` on `/mnt/c` through drvfs, and a Windows antivirus scanner intermittently blocks files mid-write, producing `Input/output error`.

## Documentation

- `ROADMAP.md` - the v1.0 plan: scope, sync, milestones.
- `HANDOVER.md` - project context passed between sessions.

## Contributing

The project is a solo effort at the moment. Issues and pull requests are welcome, but please open an issue first so we can agree on scope before you write code.

## License

TBD.


## Документация
- [Философия проекта](docs/architecture/PHILOSOPHY.md)
- [Стандарты](docs/architecture/STANDARDS.md)
- [Техдолг](docs/architecture/TECHDEBT.md)
- [Процесс разработки](docs/architecture/CONTRIBUTING.md)
- [План разработки](ROADMAP.md)
