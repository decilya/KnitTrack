# KnitTrac

> Учёт времени для тех, кто вяжет, плетёт и занимается рукоделием.

KnitTrac — Android-приложение для учёта времени, потраченного на вязание спицами, крючком, бисероплетение и макраме. Оно сделано для тех, кто работает над одной вещью неделями или месяцами и хочет понимать, куда уходит время — без таблиц и блокнотов.

Таймер работает в фоне, сессии сохраняются локально, а статистика по дням показывает, как продвигается проект. Когда появится синхронизация, проекты будут доступны на всех устройствах.

[English version](README.md)

## Возможности

**Таймер, который не сбивают переводы часов.**
Таймер основан на монотонном времени (elapsedRealtime), а не на настенных часах. Корректировка по NTP, ручная смена времени и переход на летнее время не искажают прошедшее время. Время считается от сохранённого старта, поэтому не сбивается, когда приложение свёрнуто или остановлено системой; фоновый сервис не нужен.

**Проекты с категориями.**
У каждого проекта есть название, категория (спицы, крючок, бисер, макраме) и глобальный счётчик рядов. Счётчик привязан к проекту, а не к сессии: можно закрыть приложение и на следующий день продолжить с того же ряда.

**Сессии и статистика по дням.**
Каждый запуск таймера создаёт сессию с временем начала, длительностью и заметками. Сессии агрегируются в статистику по дням с графиком — видно, сколько времени ушло на этой неделе.

**Local-first.**
Все данные лежат в Room (SQLite) на устройстве. Приложение полностью работает офлайн. Экспорт и импорт используют потоковый JSON (JsonWriter / JsonReader), поэтому даже большие бэкапы не приводят к OOM.

**Локализация.**
Русский и английский из коробки. Добавить новый язык — значит отредактировать arrays.xml и один файл строк, без правок Kotlin.

**Синхронизация (в разработке).**
Двусторонняя синхронизация между устройствами одного пользователя запланирована на v1.0. У проектов и сессий уже есть `updated_at` и `sync_status`, у схем — устойчивый `uuid`.

## Стек технологий

| Слой | Выбор | Почему |
|---|---|---|
| Язык | Kotlin 2.4.21 | Современный Android; корутины встроены. |
| UI | Jetpack Compose (BOM 2026.12.00) | Декларативный UI; меньше boilerplate, чем XML. |
| Локальная БД | Room 2.8.5 | Типобезопасный SQL поверх SQLite. |
| Настройки | DataStore Preferences 1.3.0 | Замена SharedPreferences; на Flow, без ANR. |
| DI | Hilt 2.61 | Единый контейнер; проверка на этапе компиляции через KSP. |
| JSON | Gson 2.15.0 | Зрелая библиотека; DTO версионируются через SerializedName. |
| Логи | Timber 5.0.1 | Tree-based; подмена дерева по типу сборки. |
| Линтер | Detekt 1.23.8 | Проверки на уровне AST; regex-подхода оказалось недостаточно. |
| Сборка | AGP 9.5.3, Gradle 9.6.0, JDK 17 | Зафиксировано осознанно; демон работает на JDK 17. |

Версии объявлены инлайн в build.gradle.kts. Файла gradle/libs.versions.toml нет.

## Сборка

Требования:

- JDK 17 в Android Studio, Settings, Build, Execution, Deployment, Build Tools, Gradle, Gradle JDK.
- Android SDK 37.2 (Gradle скачает сам, если лицензия принята).
- Сборка из терминала Android Studio (PowerShell), не из WSL.

Команды:

    cd C:\Users\decilya\projects\KnitTrac
    .\gradlew.bat clean test
    .\gradlew.bat assembleDebug
    .\gradlew.bat detekt

adb не в PATH. Эмулятор запускать через Android Studio, Device Manager.

## Архитектура

Слои и направление зависимостей:

    Presentation (Compose, MVI)
        вниз
    ViewModel (Action / State / Effect)
        вниз
    Domain (сценарии, объекты-значения, порты репозиториев)
        вверх
    Data (репозитории, Room, DataStore, бэкап) и Platform (таймер, уведомление)

    от Core зависят все
    Core (Result, AppError, Dispatchers, TimeProvider)

Соглашения:

- DIP. Интерфейсы репозиториев в domain/repository, реализации в data/repository. Домен не импортирует Android; границы всех слоёв проверяет LayerBoundariesTest.
- Value Objects. Duration, ProjectName, ThemeMode — неизменяемые, с приватным конструктором и безопасными фабриками (create, createOrNull, createOrDefault).
- MVI. Однонаправленный поток. Эффекты идут через Channel, экран их собирает.
- Обработка ошибок. Каждый try ловит CancellationException первым и пробрасывает её. Отмена корутины — сигнал, не ошибка.

Подробный стандарт (Clean Architecture, DDD, SOLID, Symfony-подобная структура, Clean Code) — в файле docs/architecture/PHILOSOPHY.md; проверяемые правила — в docs/architecture/STANDARDS.md.

## Тесты

549 unit-тестов (JUnit 4, MockK, Robolectric), включая миграции Room, DAO и экраны Compose.

    .\gradlew.bat clean test

XML-отчёт: app/build/test-results/testDebugUnitTest/.

Один инструментальный тест (миграция 2→3) — в app/src/androidTest, требует запущенного эмулятора:

    .\gradlew.bat connectedDebugAndroidTest

## Линтер

Detekt 1.23.8.

    .\gradlew.bat detekt

Конфиг: config/detekt/detekt.yml. Baseline пуст: любое нарушение валит сборку.

## Pre-commit hook

Файл .githooks/pre-commit запускает gradlew.bat test detekt перед каждым коммитом. Активация один раз:

    git config core.hooksPath .githooks

Hook WSL-safe: вызывает Windows gradlew.bat через cmd.exe, а не bash ./gradlew. Причина — Gradle пишет в .gradle/ на /mnt/c через drvfs, Windows-антивирус блокирует файлы → Input/output error.

## Документация

- ROADMAP.md — план v1.0: scope, sync, вехи.
- HANDOVER.md — контекст проекта для передачи между сессиями.
- docs/architecture/PHILOSOPHY.md, STANDARDS.md — стандарт кода.
- docs/architecture/TECHDEBT.md — технический долг.

## Участие

Проект пока соло. Issues и pull requests приветствуются, но сначала заводите issue, чтобы согласовать объём до написания кода.

## Лицензия

TBD.
