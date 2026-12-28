# HANDOVER — KnitTrac

**Состояние:** актуальный HEAD и рабочее дерево — в git (`git log --oneline -1`, `git status --short`); в документе их не фиксируем.
**Метрики:** 512 тестов (по XML-отчёту debug), 0 failures; Detekt: 0, baseline пуст; Room v14; формат бэкапа 1.6.
**История:** закрытые сессии, P0-блокеры и 7-дневный план — в [docs/architecture/HANDOVER-ARCHIVE.md](docs/architecture/HANDOVER-ARCHIVE.md). Долг — в [docs/architecture/TECHDEBT.md](docs/architecture/TECHDEBT.md).

---

## 0. КАК ИСПОЛЬЗОВАТЬ

Полный контекст проекта KnitTrac. Прочитай разделы 0–3 целиком, остальное — по мере надобности.

**В первом ответе ИИ:**
1. Подтвердить понимание.
2. Спросить, какую задачу из §3 брать.
3. Не начинать с комплиментов. Не писать «ты абсолютно прав».
4. Верифицировать факты через grep/cat/git перед действиями (документ может отставать от кода).

**Перед работой — узнать актуальное состояние:**

    cd C:\Users\decilya\projects\KnitTrac
    git log --oneline -5
    git status --short

---

## 1. ПРОЕКТ И ОКРУЖЕНИЕ

**KnitTrac** — Android-приложение для учёта времени вязания. Таймер и сессии, проекты, глобальный счётчик рядов и петель, редактор схем (Pattern Editor), статистика, бэкап/импорт, экспорт схем (SVG/PDF).

**GitHub:** https://github.com/decilya/KnitTrack (origin, SSH). **Ветка:** только main, feature-веток нет.
**applicationId:** `com.decilya.knittrack` — выбор владельца 27.12.2026, после публикации не меняется.
**Пакет кода:** `com.knittrack.app` (переименован из `com.knittrac.app` 15.11.2026).

**Стек (по `build.gradle.kts` / `app/build.gradle.kts`):** Kotlin 2.4.21, Compose BOM 2026.12.00 (Material 3), Room 2.8.5, DataStore Preferences 1.3.0, Hilt 2.61, KSP 2.3.16, Gson 2.15.0, Timber 5.0.1, reorderable 3.1.0, Firebase BoM 35.3.0 (Crashlytics), Detekt 1.23.8. Тесты: JUnit 4.13.2, MockK 1.14.13, coroutines-test 1.11.0, Robolectric 4.18.1, room-testing.
**Сборка:** AGP 9.5.3, Gradle 9.6.0, daemon JVM toolchain 17. compileSdk 37.2, targetSdk 37, minSdk 26. `gradle/libs.versions.toml` нет — версии инлайн.

**Окружение:** Windows 10 + PowerShell/WSL2, JDK 17. Pre-commit хук (`.githooks/pre-commit`) использует `wslpath`, поэтому коммитить нужно из WSL, например `wsl.exe -e bash -lc 'cd /mnt/c/Users/decilya/projects/KnitTrac && git commit -F <файл>'`. Если в окружении выставлено `NoDefaultCurrentDirectoryInExePath=1`, `cmd.exe` не ищет `gradlew.bat` в текущей папке — поэтому в хуке и в `AGENTS.md` стоит `.\gradlew.bat`. Полная сборка с тестами занимает 1–5 минут (первая после чистки — до 20).

---

## 2. ЦЕЛЬ v1.0

Релиз в Google Play через 2.5–3 месяца от октября 2026 (ориентир — январь 2027). Scope: таймер, проекты, сессии, статистика, настройки, счётчик рядов, редактор схем, перенос данных бэкапом. v1.0 выходит без синхронизации, без своего сервера и без платных сервисов.

Sync после v1.0: сначала бесплатно, через Google Drive пользователя; свой сервер на Symfony — позже. Сравнение вариантов — [ROADMAP.md](ROADMAP.md#sync).

Firebase используется только для Crashlytics. Data Safety Declaration в Play.

---

## 3. ТЕКУЩЕЕ СОСТОЯНИЕ И ПЛАН

### 3.1. Что закрыто 25.12.2026

- **Схема БД v11:** удалена мёртвая `project_progress`, `CHECK` на `pattern_repeats`, NULL-safe условие триггера раппорта, устойчивый `uuid` у схем, проектов и сессий. Полный путь миграций v5→v11 под тестом.
- **Бэкап 1.4:** uuid — ключ сопоставления схем, проектов и сессий при импорте; импорт 1.2 и 1.3 работает. В бэкап входят настройки пользователя (тема, вибрация, язык, кнопка легенды); снимок таймера и флаг туториала остаются на устройстве (`BackupPreferences`).
- **Агрегаты разделены:** `Project` = `metadata` + `progress` + `totals`; `Pattern` = `reading` + `background` + `content` + `uuid`. Схема БД и формат бэкапа от этого не менялись.
- **Редактор схем:** отмена и повтор операций и переноса рядов (`EditHistory`, `EditHistoryCommands`), перенос ряда протяжкой за ручку или действиями TalkBack «Выше» и «Ниже» (`PatternRowStrip`), список рядов и операций в toolbar, меню «Ещё», туториал один раз с повтором из меню.
- **Таймер:** незавершённая сессия хранит свой проект и ряды (`SessionDraft`), поэтому открытие таймера другого проекта сохраняет её в прежний, а ряды не теряются при уходе с экрана; ряды можно считать и без запуска таймера; прогресс цели учитывает ряды прошлых сессий; счётчик петель берётся из проекта; вибрация только на прибавлении счётчика и отключается в настройках. Таймер в шторке — обычное уведомление без foreground-сервиса.
- **Качество:** KDoc везде, `config/detekt/baseline.xml` пуст, Compose-тесты основных экранов и sheet-ов.

#### Решения владельца 18–25 (26.12.2026)

Что из них уже сделано, показывает план в §3.3.

| № | Решение |
|---|---|
| 18 | Двойная вибрация на раппорте отложена: раппорт нельзя создать в приложении. Остаётся одиночный tick на +1. |
| 19 | Ряды без времени разрешены. Сессия пуста, только если `duration == 0` **и** `rowCount == 0`. Отдельного счётчика на проект нет. При смене проекта сессия с рядами закрывается, даже если время нулевое. |
| 20 | Переключатель «Уведомления» убирается из настроек и из бэкапа: разрешение запрашивается при старте таймера. |
| 21 | UUID проектов и сессий — раньше Sync, в той же v11; бэкап 1.4 несёт все три uuid и сопоставляет по ним. Тег: `[Owner-approved: migration v11 - drop project_progress, CHECK pattern_repeats, trigger repeat_code guard, patterns.uuid, projects.uuid, sessions.uuid]`. |
| 22 | Переключатель вибрации — один boolean в DataStore, по умолчанию включён, входит в бэкап. |
| 23 | Сервер Sync — свой Symfony, без Firestore; Crashlytics остаётся. Сначала контракт OpenAPI, клиент по нему. Релиз v1.0 сервер не ждёт. **Дополнено 28.12.2026:** до своего сервера — бесплатная синхронизация через Google Drive пользователя. |
| 24 | Рекламы в v1.0 нет. Подписку рассматривать после релиза, если понадобится. |
| 25 | State редактора остаётся разбитым на `data` / `ui` / `selection`. |

**Критерии приёмки перетаскивания рядов:** ручка видна и не требует долгого тапа; порядок сохраняется
(`row_number` обновлён, UNIQUE держится); undo откатывает перемещение; при коллизии позиций импорт
откатывается с `IMPORT_ROW_CONFLICT`, без тихой потери; TalkBack получает действия «выше» и «ниже».

### 3.2. Принятые решения (не пересматривать без причины)

- UPDATE-then-INSERT вместо REPLACE при импорте (сохраняет FK-каскады): upsert = `insertOrThrow` + `@Update` в `@Transaction`.
- Импорт идемпотентен. «Та же схема» определяется по `uuid`; у бэкапов до 1.4 — по id, имени, технике и направлению. Проект без uuid узнаётся по времени создания и имени, сессия — по проекту и началу. При коллизии id схема вставляется с новым id, ссылки переписываются (`RemappingImportVisitor`).
- Конфликт позиций рядов при импорте откатывает импорт целиком: `ImportRowConflictException` → `ErrorCode.IMPORT_ROW_CONFLICT` → Snackbar.
- Таймер переживает смерть процесса через `TimerSnapshot` в DataStore (`TimerSnapshotRepository`); неизвестное состояние — `fromStringOrNull`, не fallback на IDLE.
- Одинаковые названия схем разрешены. Стек undo/redo после смерти процесса не сохраняется.
- `state` и `effect` редактора пишет только `PatternEditorViewModel`; выделенные классы возвращают результат.
- Compose-тесты наследуют `ComposeUiTestBase`, тексты берут из `stringResource` внутри `setContent`: соседние тесты могут оставить в JVM другую локаль. `ui-test-manifest` не используется: активность тестов регистрирует `ComposeUiTestBase`.
- Один коммит на задачу, формат `тип(scope): описание`; коммиты только на русском.

### 3.3. План

Перед каждым пунктом — разведка целевых файлов, TDD (красный тест → реализация), ревью диффа перед коммитом. Статус пунктов в `TECHDEBT.md` сверять с кодом.

Сделано: uuid и бэкап 1.4 (21), настройки (20, 22), ряды без времени (19), перетаскивание рядов по критериям §3.1, контракт Sync — [sync-openapi.yaml](docs/api/sync-openapi.yaml) (23), статистика по местным дням, понятные ошибки импорта, чистка неиспользуемого кода.

1. **ТЗ до запуска v1.0** — [release-spec-v1.0.md](docs/product/release-spec-v1.0.md); основания: [анализ по шести ролям](docs/product/analysis-six-roles.md) и [обзор рынка](docs/product/market-2026-12.md). Код пунктов C-1–C-16 готов; остались шаги владельца и закрытый тест.
   Из [внешнего ревью](docs/architecture/TECHDEBT.md) остался пункт 3 (`DataStoreModule.kt`): нужно разрешение владельца.
2. **Sync** — после v1.0: сначала через Google Drive, свой сервер на Symfony позже ([ROADMAP.md](ROADMAP.md#sync)). В редакторе до релиза только исправления ошибок.
3. **Проверка на устройстве** (владелец) — ни одно изменение 25–27.12.2026 на реальном устройстве не проверялось: старт таймера, жесты, PDF.
4. **Замер скорости Canvas** — от него зависит, нужна ли отложенная загрузка операций.

**Ждёт решения владельца:** [OPEN-QUESTIONS.md](docs/architecture/OPEN-QUESTIONS.md).

**Не в плане (продуктовые идеи, §13):** библиотека символов 100+, colorwork UI, `ChartLayout` (radial/offset), бисероплетение, импорт .knt2/.PAT/.OXS.

---

## 4. АРХИТЕКТУРА

### 4.1. Слои

Presentation — Domain (сценарии и порты) — Repository — Provider — DAO/DataStore/Cache.
Gateway — рядом с Repository, для внешних систем (сервер Sync), используется SyncService.

### 4.2. Три понятия (НЕ ПУТАТЬ)

ServiceProvider = DI-регистрация (Hilt @Module), аналог services.yaml.
Provider = источник данных НИЖЕ Repository, аналог EntityManagerInterface.
Gateway = обёртка над внешней системой, аналог HTTP Client.

### 4.3. Provider

Ниже Repository, не между Service и Repository. RepositoryImpl делегирует Provider-у. При одном источнике Provider не вводится.

### 4.4. Gateway

Обёртка над внешней системой. Живёт рядом с Repository. Используется SyncService. Не вводить сейчас. Появится на Фазе 3.

### 4.5. Архитектурные принципы

#### Пять источников истины (приоритет при конфликте)

1. Clean Architecture
2. DDD
3. SOLID
4. Symfony-подобность
5. Clean Code

#### 4.5.1. Clean Architecture

1. Зависимости направлены внутрь.
2. Domain не знает про Android. В domain/ запрещены import android.*, androidx.*, com.google.gson.*, androidx.room.*. Проверяется `LayerBoundariesTest`.
3. Границы через интерфейсы (domain — интерфейс, data/platform — реализация, Hilt @Binds).
4. Сущности пересекают границы, DTO — нет.
5. Use case = один сценарий.

#### 4.5.2. DDD

Агрегаты — Project, Pattern (владеет рядами, операциями, легендой, раппортами), Session (ссылается на Project по `ProjectId`, FK CASCADE).
Value Object — Duration, ProjectName, RowCount, PatternUuid и другие; составные — KnittingProgress, ProjectTotals, RecordMetadata, PatternReading, PatternBackground, PatternContent. Полный список — `PROJECT_MAP.md` §3.
Repository — ProjectRepository, SessionRepository, PatternRepository.
Domain Service — AddProjectService, SaveSessionService.

1. VO только в Domain. Приватный конструктор, три фабрики: create (throws), createOrNull, createOrDefault.
2. Persistence Ignorance. Entity не знает про VO. ProjectEntity.totalTimeSeconds: Long, не Duration.
3. Пример: SessionEntity.durationSeconds: Long — OK. SessionEntity.duration: Duration — нет, Room не умеет.
4. Инварианты в VO.
5. ProjectName (VO) vs String name в Entity — подтверждающий пример.

#### 4.5.3. SOLID

S — одна причина изменения. ProjectRepositoryImpl меняется только при изменении хранения проектов.
O — новый AppError приводит к ошибке компиляции в when.
L — ProjectRepositoryImpl полностью заменяет ProjectRepository. Пример нарушения: updateTotalTime возвращал Success при rows == 0, исправлено в спринте 2c.
I — дробить интерфейс, если уже видно, что клиенты используют часть.
D — Service инжектит интерфейс, не impl. В конструкторе @Inject только интерфейсы и VO.

#### 4.5.4. DI

Hilt — единственный контейнер.

1. Всё через @Inject constructor.
2. Scope на @Binds. Не на impl.
3. @Provides для внешних (Gson, DataStore, AppDatabase).
4. Квалификаторы для одинаковых типов (@IoDispatcher, @DefaultDispatcher).
5. @ApplicationContext только где реально нужен.
6. DataStore delegate один. Дубликат = рантайм-краш.

#### 4.5.5. Clean Code

Имена: спецификация, произносимо, без типов. Глагол для метода, существительное для класса.
Функции: максимум 30 строк, один уровень абстракции, максимум 5 параметров, ранний возврат.
Комментарии: только WHY. KDoc на русском. TODO только с issue.
Формат: 4 пробела, без trailing whitespace.

#### 4.5.6. Symfony-подобность

Совпадает: Controller — ViewModel+Screen. Service — *Service. Repository. EntityManager — *Dao. Entity — *Entity. DTO — *Dto. services.yaml — Hilt @Module. Form — VO + ValidationError. EventDispatcher — _effect.emit.

Отличается (Android-специфика): Compose, MVI, Flow, Room.

При конфликте Android-идиома побеждает.

Запреты:
- Нет Manager.
- Нет Helper, Utils, Handler.
- Нет ServiceProvider в коде приложения.
- Нет Provider между Service и Repository.

#### 4.5.7. Что проверяется автоматически

Clean Architecture — LayerBoundariesTest: направление импортов всех слоёв.
SOLID (SRP) — Detekt LongMethod, LargeClass.
SOLID (DIP) — LayerBoundariesTest и ручное ревью.
Clean Code (имена) — Detekt, группа naming.
Clean Code (функции) — Detekt LongParameterList, ReturnCount.
Clean Code (комментарии) — Detekt ForbiddenComment (отключено).

Не проверяется автоматически: @Singleton на impl, суффиксы классов, VO vs примитив, границы агрегатов DDD, уровень абстракции.

#### 4.5.8. Приоритеты при конфликте

1. VO vs примитив в Entity: Persistence Ignorance.
2. Дробить класс: SOLID.
3. Symfony-паттерн vs Android-идиома: Symfony-запрет, если идиома не улучшает читаемость.
4. Функция более 30 строк: лимит с оговоркой.
5. Ручной код vs инструмент: инструмент.

### 4.6. Маппинг Symfony — KnitTrac

services.yaml — Hilt @Module.
Service — *Service.
Doctrine Repository — *Repository.
EntityManager — *Dao.
Entity — *Entity.
DTO — *Dto.
EventDispatcher — _effect.emit.

### 4.7. Пакеты

core — Result, AppError, TimeProvider, LocaleService, SyncStatus, logging, localization, common.
data — dto, local, mapper, repository, di.
domain — entity, repository, service.
platform — timer, service, notification, di.
presentation — feature_*, common.

---

## 5. ЖЁСТКИЕ ПРАВИЛА КОДА

1. KDoc на русском к классу и публичному методу.
2. Имена — английский camelCase. Не backtick-русские.
3. Комментарии внутри методов — русский.
4. Без markdown в KDoc.
5. В commit не упоминать KDoc, не упоминать BUILD SUCCESSFUL.
6. KDoc-парность через grep -o: количество /** должно равняться */.
7. Никаких file-level @Singleton на impl — только на @Binds.

Правила для ИИ-агента с жёсткими запретами (`!!`, `?: ""`, `?: 0`, пустые `catch`, `@Suppress` для Detekt, пакетный коммит `git add .`) и форматом сборки лежат в `AGENTS.md` в корне. При расхождении с этим документом приоритет у `AGENTS.md`.
Файлы `AppDatabase.kt`, `AppErrorMapper.kt`, `di/*Module.kt`, `Result.kt` меняются только с тегом `[Owner-approved: <файл>]` в коммите.

---

## 6. GIT И ПРОЦЕСС РАЗРАБОТКИ

### 6.1. Git workflow

Все коммиты в main. Feature branches не создаются.
git push origin main без --dry-run.
Force-push только --force-with-lease.
Никаких merge commits.
git status --short до git add.
git add явный список, не git add .
Один коммит = одна логическая операция.

Commit:
type(scope): краткое

Проблема:
- ...

Решение:
- ...

Результат: N тестов, 0 failures.

Types: feat, fix, refactor, test, chore, docs.

### 6.2. Ветки

Все коммиты в main. Feature branches не создаются.

1. Соло-проект, нет PR-ревью.
2. Нет параллельной работы, merge commits запрещены.
3. Pre-commit hook работает одинаково.
4. Откат на main — git revert или git reset --hard HEAD~1.
5. Крупная экспериментальная переработка — git stash или отдельный коммит.

Правило пересматривается при появлении второго разработчика.

### 6.3. Коммит через pre-commit хук

Хук запускает `gradlew.bat test detekt`; без зелёной сборки коммит не создаётся, `--no-verify` запрещён. Хук использует `wslpath`, поэтому коммит делается из WSL. Сообщение с кириллицей — через файл, чтобы избежать mojibake:

    wsl.exe -e bash -lc 'cd /mnt/c/Users/decilya/projects/KnitTrac && git commit -F <путь к файлу сообщения>'

Файлы в индекс добавляются явным списком (`git add <файл> ...`), никогда `git add .` и `git add -u`. Пуш — `git push origin main` после зелёного коммита.

---

## 7. САМОПРОВЕРКА И ЧЕК-ЛИСТЫ

### 7.1. Самопроверка после патча

Уровень 1. Файл не испорчен. KDoc-парность, нет маркеров heredoc.
Уровень 2. Изменения соответствуют. grep новой и старой сигнатуры.
Уровень 3. Git status корректен. Ровно N файлов M/A.
Уровень 4. Кодировка. file = UTF-8, не UTF-16.

Если хоть один не прошёл — git checkout -- файл.

### 7.2. Чек-листы перед push

#### 7.2.1. До коммита (5 пунктов)

1. Сборка зелёная, число тестов сверено с XML-отчётом.
2. git status --short — ровно N файлов.
3. KDoc-парность не сломана.
4. Нет маркеров heredoc в .kt.
5. Ручной прогон grep-проверок из 7.1.

XML-отчёт: app/build/test-results/testDebugUnitTest/*.xml.

#### 7.2.2. До релиза / важного коммита (11 пунктов)

1. Нет бизнес-логики в Presentation.
2. Нет DAO в Presentation/Service.
3. Цепочка слоёв соблюдена.
4. Ошибки типизированы через AppError.
5. CancellationException первым catch.
6. Timber.e с cause во всех catch.
7. UPDATE проверяет rows affected: 0 приводит к NotFoundError (ручная).
8. DELETE идемпотентен для UI, для auditable приводит к Result с Int, 0 равно NotFoundError.
9. Имена тестов — английский camelCase без backtick-кириллицы.
10. KDoc парный, русский, без markdown.
11. PDF-экспорт открывается в Chrome/Adobe Reader (не только `%PDF-` сигнатура).

#### 7.2.3. Код-ревью фичи (структурное)

Архитектура: границы слоёв, зависимости обоснованы, нет god-классов, нет методов более 30 строк.
DI: всё через конструктор, нет @Singleton на impl, scope на @Binds, один DataStore delegate.
Ошибки: все catch логируют, CancellationException пробрасывается, нет голых catch без тела.
Тесты: покрытие, camelCase-имена, без Thread.sleep, диспетчеры через Dispatchers.setMain.
Git: один коммит = одна операция, сообщение по стандарту, число тестов указано.

#### 7.2.4. Общее ревью проекта

Триггер: перед коммитом в domain, data/repository, di, перед релизным тэгом.

Скрипт в WSL проверяет: файлы более 400 строк, известный техдолг (P1), блокеры (TODO без issue, FIXME, HACK, XXX, println, double-bang, UTF-8, KDoc-парность, DataStore delegate), git status, git log.

#### 7.2.5. Порядок перед push

1. Сборка: `gradlew.bat test detekt` (то же запускает pre-commit хук, см. §6.3).
2. Сверить число тестов с XML.
3. Чек-лист 7.2.1 (5).
4. Скрипт 7.2.4 (если триггер).
5. git status --short.
6. git add явно, не git add .
7. git commit по стандарту.
8. git log --oneline -3.
9. git push origin main.

Запрещено: push без сборки, git add ., коммит без числа тестов, force-push без --force-with-lease.

### 7.3. Самопроверка после push

git log --oneline -3.

Проверить визуально, что HEAD совпадает с ожидаемым коммитом. При соло-разработке достаточно — push через SSH подтверждается выводом git push.

Если push не прошёл (rejected, error) — разбираться по выводу git push, без дополнительных git fetch.

### 7.4. Definition of Done

Фича готова, если:

1. Проходит .\gradlew.bat clean test, число сверено с XML.
2. Новые ветви логики покрыты тестами.
3. Пройден чек-лист 7.2.2.
4. Пройден чек-лист 7.2.1.
5. В commit message указано, какие принципы из 4.5.8 конфликтовали и почему выбран приоритет. Если конфликтов не было — явно написать «конфликтов не было».

---

## 8. WORKFLOW НОВОЙ ФИЧИ

ИИ не пишет код новой фичи, пока не пройдены фазы 1–3 и пользователь не подтвердил план.

Триггер: новая функциональность.

Не триггер: KDoc, форматирование, переименование локальной переменной, опечатка, правка одного теста. Для сжатого workflow — одна строка плана и «делаю, ок?».

Фаза 1. Разведка. Прочитать HANDOVER.md. grep по сущностям. Прочитать все файлы, которых фича коснётся. Проверить похожие фичи, техдолг, ROADMAP, TECHDEBT. Критерий выхода: ИИ назвал ВСЕ файлы и обосновал полноту. Если фича триггерит изменение в domain, data/repository, di, AndroidManifest.xml, схеме БД или public API — минимум один из названных файлов в этих пакетах.

Фаза 2. Проектирование. Влияние. Архитектура по слоям. SOLID. DDD. Идемпотентность. Безопасность. Надёжность. Экономия батареи. Для UI-only фичи часть пунктов N/A с обоснованием.

Фаза 3. План и схема (STOP). Схема потоков данных (ASCII или mermaid). Последовательность шагов. Оценка объёма. Риски. STOP.

Фаза 4. Реализация. Точно по плану. Патч через python3 и patch(expected=N). Самопроверка после каждого патча.

Фаза 5. Self-review (до сборки). SOLID. DDD. Безопасность (grep новых Timber, double-bang, System.currentTimeMillis, catch). Идемпотентность. Надёжность. Экономия батареи. Соответствие плану. Чек-листы 7.2.1 п. 3, 4, 5 и 7.2.2 п. 1, 2, 3, 4, 5, 6, 10.

Фаза 6. Сборка, тесты, коммит. PowerShell .\gradlew.bat clean test. Чек-листы 7.2.1 п. 1, 2 и 7.2.2 п. 7, 8, 9. Коммит через python (heredoc с кириллицей запрещён). Push.

### 8.1. Итоговый flow

разведка, проектирование, план плюс схема, STOP, реализация, self-review, СБОРКА, commit, push. Если фейл — обратно в реализацию.

### 8.2. Что запрещено

Начинать код без фаз 1–3. Пропускать STOP. Коммитить без зелёной сборки. Коммитить без self-review. Расширять scope за пределы плана. «Потом починим». Писать код до подтверждения плана. Heredoc для commit message с кириллицей.

---

## 9. САМОПРОВЕРКА ДОКУМЕНТАЦИИ (docs)

Docs-коммиты проверяются так же строго, как код. Файл — markdown, но класс
дефектов тот же: self-reference, расхождения описания и содержимого,
непроверенные утверждения.

Правила:

П1. Документ не описывает своё состояние. Никаких HEAD-хэшей, «последнего
коммита», «(этот)». Только диапазоны и отсылка к git log.

П2. Диапазон A..B записывается только после git log --oneline A..B. Каждый
коммит из вывода либо в списке, либо явно сгруппирован с другими в один
пункт. Пропускать коммиты из описания нельзя. Объединение мелких fix'ов
в одну строку допустимо (пример: «Документация: fix placeholder, fix 21.5»
— три коммита, один пункт).

П3. Перед git commit для docs — обязательные проверки:
- grep на self-reference (HEAD:, «этот», «последний коммит»);
- git log --oneline A..B для каждого диапазона в патче;
- парность двойных звёздочек (markdown emphasis) в тексте;
- отсутствие маркеров завершения heredoc внутри документа
  (само-референция правила);
- git status --short совпадает с ожидаемым списком файлов.

П4. Один fix-коммит на всё найденное. Не по одному на каждый дефект.

П5. amend и force-with-lease — только по явному согласию в обе стороны.
Никаких standing authorizations, никакого молчаливого согласия «по умолчанию».
Каждый раз отдельно, каждый раз вслух.

П6. Docs-синхронизация сессии — один коммит в конце. Исключение: добавление
новой документации (новый раздел, новый файл) — отдельный коммит, в
fix-очередь не накапливается.

П7. Fix-очередь. Дефект docs найден, но на работу не влияет — записать в
очередь, закрыть одним коммитом в конце сессии. Не чинить по ходу.

Метрика успеха: за сессию docs-коммитов не больше одного (без учёта
добавления нового содержания).

---

## 10. ИИ, ПРОФИЛЬ ПОЛЬЗОВАТЕЛЯ, ПРИЁМЫ РАБОТЫ

### 10.1. Правила работы с ИИ

1. Не доверять памяти — верифицировать grep или файлом.
2. Сборка до коммита.
3. Python плюс patch с expected. cat с heredoc — только без кириллицы.
4. Heredoc-маркеры проверять.
5. Кириллица — только UTF-8 через python.
6. git status --short до git add.
7. Коммит — одна операция.
8. Проверка после патча — KDoc, сигнатуры, git status.

Процессные уроки (сессия 19.10.2026):
1. `git add .` и `git add -u` запрещены (`AGENTS.md` §4). Только явный список файлов.
2. `--amend` + `--force-with-lease` — только для локальных (не запушенных) коммитов.
   Если запушен — новый коммит (линейная история).
3. `grep` — до патча, не по памяти. `PatternRow(1L, ...)` — позиционный аргумент,
   `grep "PatternRow(id"` его не находит. Правильно: `grep "PatternRow("` + `sed -n`.
4. VO — приоритет 1 (HANDOVER §4.5.8). SOLID выше YAGNI. STANDARDS §11 п.6:
   VO обязателен при инварианте или cross-aggregate reference.
5. Не менять решение 5 раз. Зафиксировать принцип-победитель в начале обсуждения.
6. Docs — в том же коммите, что код. Никаких `docs(handover)` отдельно.
   Если забыл — `HANDOVER.md` в рабочей копии до следующего кода (не amend, не отдельный коммит).
7. `git commit` без `-m` — открывает редактор. Если редактор закрыт аварийно
   (Ctrl+Z, crash) — `.git/index.lock` остаётся. Git блокирует операции.
   Удалить `rm -f .git/index.lock`. Впредь — `git commit -m "..."` (без редактора).

8. **Кириллица в терминале WSL.** Если `git commit -m "русский текст"` превращается в mojibake (крякозябры) — выполнить `export LANG=C.UTF-8` **перед** коммитом. Или писать сообщение в файл через `python3` и использовать `git commit -F <file>`.
Правила для ИИ:

Строгий review, без комплиментов.
Полные файлы, не diff.
Обоснование решений.
Реальное состояние (cat, grep, git status) перед правками.
Не «ты абсолютно прав» без обоснования.
Не соглашаться со спорным — аргументировать.
Не давать код без разведки фактов.
Не путать ServiceProvider, Provider, Gateway.
Не начинать без факт-блока.

---


#### Post-commit sanity: `git ls-tree -r HEAD -- <new_file>`

Pre-commit (`gradlew test detekt`) валидирует **working tree**, не коммит. Если новый файл не добавлен в индекс (файл untracked), сборка пройдёт, коммит запушен, но в remote файла нет — build broken для всех, кто клонирует.

**Правило (post-commit, обязательно для каждого нового файла):**
1. До коммита: `git status --short` — проверить, что в `??` нет файлов, которые должны быть в коммите.
2. Явный `git add <path>` для каждого файла, в том числе нового.
3. `git ls-files --stage <new_file>` — файл в индексе.
4. После push: `git ls-tree -r HEAD -- <new_file>` и `git ls-tree -r origin/main -- <new_file>` — оба **не пустые**.

**Симптом нарушения:** pre-commit 3s (incremental, всё UP-TO-DATE), коммит запушен, `git ls-tree origin/main -- <new_file>` пуст. Пример: P1-D, `7e75b24` без `SessionId.kt` → `2d7b0fc` fix-forward.

### 10.2. Профиль пользователя

decilya — backend-разработчик (Symfony, Laravel), пишет Android впервые, думает как архитектор. Стремится к подобию Symfony/Laravel. Работает в WSL и PowerShell. Проект соло, цель — читаемость через год и защита от ИИ-дрейфа.

Ценит: конкретику, критику без комплиментов, обоснование, честное «не знаю», аргументированный спор.

Не любит: «ты абсолютно прав» без обоснования, код без разведки, обещания «за 5 минут», игнорирование PII и Security.

### 10.3. Правка файлов: cat/heredoc и python-patch

Когда cat с heredoc: только для файлов без кириллицы. Порог по строкам не важен.

Проблема: heredoc портит многострочные вставки с русским. История: EmptyStateView.kt, TimerForegroundService.kt, TimerManagerImplTest.kt.

Когда python3 + patch(): всегда для файлов с кириллицей.

def patch(path, old, new, expected, label): читает файл, считает old, если не равно expected — падает, иначе заменяет и пишет.

def write_new(path, content, label): если файл существует — падает, иначе создаёт.

Свойства: expected падает до записи. write_new падает, если файл существует. Кириллица корректно в UTF-8.

Проверка после записи (для созданного или изменённого .kt-файла): head/tail, KDoc-парность через grep -o, отсутствие маркера завершения heredoc внутри файла.

### 10.4. Сохранение HANDOVER в репозиторий

Этот документ — HANDOVER.md в корне репозитория. Обновляется в конце каждой сессии.

Workflow:

1. Начало сессии: открыть HANDOVER.md из репозитория.
2. Работа по плану.
3. Конец: обновить HANDOVER.md — тесты, что закрыто, что перенесено, новые P0/P1, фокус следующей сессии.
4. Если в сессии был код — обновить HANDOVER.md в том же коммите,
   что и код (шапка: метрики; раздел 3; при необходимости раздел 14).
   Если сессия — только верификация без правок кода (прогон тестов,
   migration-тест) — отдельный коммит docs(handover). Push.
5. Передача: скопировать актуальный HANDOVER.md из репозитория.

Почему: восстановление из истории чата ненадёжно. HANDOVER.md — единственный источник истины.

---

## 11. СТРУКТУРА ФАЙЛОВ

Корень репозитория:

README.md — описание (UTF-8).
ROADMAP.md — план v1.0.
HANDOVER.md — этот документ.
AGENTS.md — правила для ИИ-агента.
.gitattributes — LF/CRLF.
.gitignore.
.githooks/pre-commit — `gradlew.bat test detekt` (запускается из WSL, см. §6.3).

docs/architecture:

PHILOSOPHY.md, STANDARDS.md, TECHDEBT.md, CONTRIBUTING.md — справочник, enforcement, долг, процесс.
PROJECT_MAP.md — карта слоев и архитектурных фактов.
OPEN-QUESTIONS.md — решения владельца и вопросы к нему.
HANDOVER-ARCHIVE.md — закрытые сессии.
pattern-tracker-v8.0.md — исходное ТЗ на схемы (исторический документ).
vo-pattern.md — паттерн VO.
rows-and-patterns.md — семантика рядов и схем, инварианты trg_progress_check.
pattern-editor-design.md — дизайн Pattern Editor (7f-B).

config/detekt:

detekt.yml — правила Detekt 1.23.8.
baseline.xml — пуст; новые нарушения исправлять, а не добавлять сюда.

scripts:

_archive/check_standards_legacy.py — архив regex-валидатора (заменён на detekt).

app/src/main/java/com/knittrack/app:

KnitTracApplication.kt.
MainActivity.kt.
core — base (BaseUseCase, BaseFlowUseCase), common (AppError, Result, SyncStatus, AppErrorMapper, TimeProvider), preferences (SettingsKeys), di (DataStoreModule, DispatchersModule), localization (LocaleService), logging (FileLoggingTree).
data — dto, local (entity, dao, AppDatabase, DatabaseSchema, DatabaseCallback), mapper, parser, renderer, repository, di.
domain — entity, model, repository, service.
platform — timer (TimerServiceImpl, SystemTimeProvider), notification (TimerNotifier), di.
presentation — feature_add_project, feature_card, feature_pattern_editor, feature_projects, feature_settings, feature_stats, feature_timer, navigation, common. ui — theme.

app/src/test — 512 тестов (только debug: с AGP 9 release-прогона тестов нет, release проверяется сборкой с R8).

app/proguard-rules.pro — имена полей DTO бэкапа; остальные правила приносят библиотеки.

app/build.gradle.kts.
build.gradle.kts — root, detekt plugin.
settings.gradle.kts.

gradle/libs.versions.toml — НЕ существует.

---

## 12. ЧТО НЕ ДЕЛАТЬ И ОТКРЫТЫЕ ВОПРОСЫ

### 12.1. Что не делать

Клиент Sync не начинать до согласованного контракта (Фаза 3). Crashlytics уже подключён.
Gateway не вводить (даже тонкий).
Provider в код не вводить — источников пока один.
Feature flags, Security, Performance — после релиза.

### 12.2. Открытые вопросы

1. Ключ загрузки и секреты CI — владелец, по [release-checklist.md](docs/product/release-checklist.md); конфигурация подписи готова.
2. Play Console account — проверить до Фазы 5.
3. ktlint не подключён (форматирование); Detekt — единственный статический анализ.
4. Расширение Detekt (отдельный коммит на правило, с анализом нарушений): `ForbiddenComment` (TODO без issue), `TooGenericExceptionCaught`, `SwallowedException`.

---

## 13. СТРАТЕГИЧЕСКОЕ ВИДЕНИЕ (Product Vision, ноябрь 2026)

**Цель:** KnitTrack — «тихий убийца» на рынке приложений для вязания. Мы не просто копируем флагманов, мы решаем их системные проблемы. Наш девиз: **«Самый удобный, надежный, эффективный по батарее и честный»**.

### 13.1. Анализ конкурентов и их «болей»

| Приложение | Лучшее (забираем) | Боль (решаем) |
|---|---|---|
| **KnitCompanion** | Magic Markers (умная подсветка), режим фокуса | Устаревший дизайн, «неуклюжий» интерфейс, сложный порог входа |
| **Pattern Keeper** | Учет завершенных стежков (Tally) | Страх потерять прогресс (регулярные жалобы), ломается импорт PDF |
| **Knitting Buddy** | Удобный подсчет петель | Навязчивая реклама, сбор данных, жалобы на разряд батареи |
| **Stitchart / My Row Counter** | Простота, ряд-за-рядом | Отсутствие глубокой аналитики, слабая защита от случайных нажатий |

### 13.2. Наши конкурентные преимущества (The "Killer Features")

1. **Абсолютная надежность (Local-first).** Room + явные миграции + Undo-стек (уже есть). Данные пользователя не теряются никогда. Мы не зависим от облака для базовой работы.
2. **Честная статистика (D-инвариант).** Мы запрещаем считать петли в отрыве от ряда. Это фундамент для будущей аналитики, которой нет у конкурентов (кто сколько реально провязал).
3. **Идеальный UX (Material 3).** Никакой перегрузки. Все критически важные действия (добавить петлю, сменить ряд) — в один тап. Нулевая задержка тач-скрина.
4. **Энергоэффективность.** Никаких фоновых процессов при погашенном экране. Отрисовка Canvas только измененных ячеек (минимум перерисовок).
5. **Приватность и монетизация.** Ноль рекламы, ноль трекеров. Платные функции рассматриваются после релиза, если понадобятся.

### 13.3. Roadmap (ближайшие шаги после 7f-D)

1. **7f-D (закрыто):** Редактирование схем (update operation, delete row, legend editor) + **D-инвариант (миграция v7→v8)**.
2. **7f-E (Умный холст):** Режим фокуса (подсветка только текущего ряда, затемнение остальных). Визуальная навигация.
3. **7f-F (Импорт):** Умный импорт PDF/картинок с распознаванием сетки.
4. **7f-G (Заметки):** «Карманы» — быстрые заметки, привязанные к конкретному ряду/петле.
5. **7f-H (Синхронизация):** Опциональный облачный бэкап (для тех, кто боится потерять устройство).

---

## 14. УРОКИ КОДА (сессия 01.11.2026 и далее)

### Урок 26. Много параметров / много возвращаемых → DTO

>3 параметров или много возвращаемых → data class с именованными аргументами. `Pair`/`Triple` в публичных сигнатурах запрещены.

**Примеры (7f-D-6):**
- `PatternEditorUseCases(getPatternById = ..., getAllPatternSummaries = ..., ...)` — 8 полей в data class, именованные аргументы в тесте.
- `PendingCell(rowId, column)` — вместо `Pair<PatternRowId, ColumnStart>`.
- `PatternEditorCallbacks(onIntent, onCellTap, onCellLongPress)` — вместо 3 позиционных в Composable.
- `UpdateContext(patternId, params)`, `AddContext(patternId, params)` — DTO для промежуточных результатов.

**Правило:**
- >3 параметров → data class + именованные аргументы при вызове (включая тесты).
- «Много возвращаемых» (2+) → data class-result.
- `Pair`/`Triple` в публичных сигнатурах — запрещены (только локально, если тривиально).
- Именованные аргументы — обязательны при >3 параметрах.

### Урок 27. Настройки — DataStore, не Room

Если настройка — про UI/поведение (тема, язык, видимость элементов), храни в **DataStore Preferences**, не в Room. Причины:
- Нет миграции БД (Room version не растёт).
- Нет `@Entity` + `@Dao` + `@Query` + таблица.
- Flow<Boolean>/Flow<String> — идиоматично для UI.
- SettingsScreen уже использует DataStore (паттерн проекта).

**Пример (7f-D-7):** `LEGEND_ADD_BUTTON_VISIBLE` в `SettingsKeys` (booleanPreferencesKey) + `SettingsRepository.legendAddButtonVisibleFlow` + `setLegendAddButtonVisible(enabled)`. `PatternEditorViewModel` подписывается на Flow в `init`, State обновляется автоматически при смене настройки в SettingsScreen. Room не тронут — миграции не нужны.

**Правило:** UI-настройка → DataStore. Бизнес-данные (проекты, схемы, сессии) → Room.

### Урок 28. Android `<string>`: кавычки требуют escape

В Android `strings.xml` апостроф `'` **нельзя** писать без escape:
- ✅ `'` — корректно.
- ✅ `"..."` — корректно (двойные кавычки работают как escape в Android XML).
- ❌ `'` (сырой) или `'` — aapt2 упадёт с `Invalid unicode escape sequence`.
- ❌ `&apos;` — работает нестабильно (зависит от версии aapt2, может падать на flatten).

**Пример (7f-D-7):**
- Плохо: `<string name="settings_legend_add_button">Always show 'Add symbol' button</string>`
- Хорошо: `<string name="settings_legend_add_button">Always show Add button in legend</string>` (переформулировали без кавычек — самый безопасный вариант)

**Правило:** если строка содержит `'`, либо переформулировать без него, либо `'`. `&apos;` — не использовать.

### Урок 29. Идемпотентность патча — точный синтаксис, не голое имя

При проверке `if marker in text` для SKIP — использовать **полный синтаксис**, не голое имя:
- ❌ `if "OpenLegendEditor" in text` — сработает ложно, если имя упомянуто в KDoc/комментарии.
- ✅ `if "object OpenLegendEditor : Intent()" in text` — точный синтаксис.
- ✅ `if "data class AddSymbol(" in text` — для data class.

**Пример (7f-D-7):** `if "OpenLegendEditor" in text` → `SKIP` (ложно: имя было в KDoc строки 53). `if "object OpenLegendEditor : Intent()" in text` → правильно.

**Правило:** для SKIP-проверок — совпадение по **полному объявлению** (object + тип + имя + инициализация), не по имени.

### Урок 30. Test-helpers imports при добавлении теста в существующий файл

При добавлении нового теста в **существующий** тест-файл — проверять импорты test-helpers:
- `kotlinx.coroutines.test.advanceUntilIdle` — нужен для `runTest` + `viewModelScope.launch` (если тест проверяет эффекты после `onAction`).
- `kotlinx.coroutines.test.UnconfinedTestDispatcher` — если нет `StandardTestDispatcher`.
- `io.mockk.coVerify` — если проверяем вызов suspend-метода.
- `kotlinx.coroutines.async` — если нужен параллельный запуск.
- `kotlinx.coroutines.flow.flowOf` — для стабов Flow.

**Пример (7f-D-7):** новый тест `toggleLegendAddButton success` использовал `advanceUntilIdle`, но импорт отсутствовал (старые тесты писались синхронно без него). Сборка упала на `Unresolved reference: advanceUntilIdle`.

**Правило:** перед `write_file` для тест-файла — `grep` по используемым helper'ам. Если нет — добавить импорт.

### Урок 31. DTO — про связность, не про «свалку всего»

DTO (Parameter Object, Урок 26) — это **не** «положить все зависимости в один data class». Если в DTO **>5 полей** и они **разнородны** (разные сценарии) — это **God Bag**, а не Parameter Object.

**Признак God Bag:**
- Одна причина изменения покрывает несколько **разных** сценариев (чтение + запись + удаление + спец-операции).
- Каждый новый метод → +1 поле. Через 2–3 фичи — 15–20 полей.
- VM зависит от **всех** полей, даже если использует 2–3.

**Как отличить от правильного DTO:**
- Правильный DTO: все поля **одного** сценария (например, `UpdatePatternOperationParams` — все поля для update одной операции).
- God Bag: поля из **разных** сценариев (например, `PatternEditorUseCases` — read + operation + row + symbol).

**Решение:** разбить по **причине изменения** (SRP):
- `PatternEditorPatternUseCases` — get/list/create (жизненный цикл Pattern).
- `PatternEditorOperationUseCases` — add/update/delete operation.
- `PatternEditorRowUseCases` — updateRowNumber/deleteRow.
- `PatternEditorSymbolUseCases` — addSymbol/deleteSymbol.

Платформенные зависимости — тоже в отдельный DTO (`PatternEditorPlatformDeps`: `settingsRepository`, `savedStateHandle`). Это позволяет держать конструктор VM 5 параметров — **без** `@Suppress("LongParameterList")`.

**Пример (P1-A, 02.11.2026):** `PatternEditorUseCases` (10 полей) → 4 группы + PlatformDeps. VM: 5 параметров (было 3 + God Bag 10 полей = косвенно 12 зависимостей → 5 прямых). God Bag устранён, `@Suppress` **не понадобился**.

**Правило:** DTO > 5 полей → проверить связность. Разные сценарии → разбить.

### Урок 32. Domain Service — 1 публичный метод на ответственность

Domain Service должен иметь **один публичный метод** (или один сценарий), если это возможно. 9 методов в одном классе (как было в `ProgressService`) — это **God Object** в Domain.

**Признак God Object в Domain Service:**
- Несколько **независимых** сценариев (`markRow`, `markNextRow` — разные бизнес-процессы).
- Приватные helpers, которые относятся к **разным** публичным методам (addRow/validateMembership/updateProgress vs selectNextRow/pickNextRow/findAndAdvance).
- Правка одного сценария рискует сломать другой.

**Решение (P1-B, 02.11.2026):**
- `RowMarkService` — 1 public (`markRow`) + 3 private (helpers для отметки).
- `NextRowService` — 1 public (`markNextRow`) + 5 private (helpers для выбора следующего).

**Композиция вместо дублирования:** `NextRowService.markSelectedRow` делегирует в `RowMarkService.markRow` (DRY: addRow + validateMembership + updateProgress — уже там). Domain Service может инжектить другой Domain Service (DDD: композиция Domain Services — норма для сложных процессов).

**С 26.12.2026** обоих сервисов нет: ряд двигает один `MoveChartRowUseCase`, правило выбора ряда — в `KnittingProgress.rowAfterMove`.

**Правило:** если в Domain Service >2 public метода — проверить, это 1 причина изменения или 2+? Если 2+ — разбить на 2 сервиса, композиция через inject.

### Урок 33. Координатор vs God ViewModel: 2–3 deps на координатора

ViewModel с >4 зависимостями — кандидат на декомпозицию через **Presentation Coordinators** (не путать с Domain Services, Урок 32).

**Признак God ViewModel:**
- 5+ причин изменения (таймер + сессия + проекты + прогресс + savedState).
- combine + N обработчиков Intent'ов + state-update'ы в одном классе.
- Каждый новый сценарий → +1 dep в конструкторе.

**Решение (P1-C, 02.11.2026):** декомпозиция `TimerViewModel` (5 deps → 3):
- `TimerSessionCoordinator` (2 deps: `TimerService`, `SaveSessionService`) — start/pause/reset/saveSession + elapsedTime/state/sessionStartTime.
- `ProjectProgressCoordinator` — проекты, схема и очередь изменений прогресса (`MoveChartRowUseCase`, `UpdateStitchUseCase`).
- `TimerViewModel` (3 deps: 2 координатора + `savedStateHandle`) — оркестратор: combine, Intent dispatch, guards.

**Правила:**
1. Координатор — в `presentation/feature_X/`, не в `domain/`. Domain Services — отдельно.
2. Координатор — **не** содержит State. Только Flows и Result'ы. State собирает VM (combine).
3. VM — оркестратор: combine + Intent dispatch + guards (`isSaving`). Не содержит бизнес-логики.
4. Тривиальные state-операции (`IncrementRow` → `rowCount + 1`) остаются в VM. Выделять координатор под «+1 к числу» — overengineering.
5. Координатор имеет 2–3 deps. VM имеет 2–3 координатора + `savedStateHandle`.

**Правило:** если ViewModel >4 deps — разбить на координаторы по причине изменения. VM остаётся оркестратором. State — в VM, координаторы — тонкие прокси.

### Урок 34. VO на границе Repository: разворачивать в `.value` перед DAO

Если Domain-сущность использует VO (например, `Session.id: SessionId`), а Room — примитивы (`SessionEntity.id: Long`), граница конвертации — **`RepositoryImpl`** (Data → DAO), не DAO и не Domain.

**Правило:**
1. `RepositoryImpl.method(...)` принимает/возвращает **VO** (симметрично Domain).
2. Перед вызовом DAO — развернуть: `id.value`, `projectId.value`, `rowCount.value`.
3. После получения Entity — обернуть: `SessionId.createOrNull(id) ?: SessionId.ZERO`.
4. DAO и Entity — **только примитивы** (Room не умеет `@JvmInline value class` в `@Entity`/`@Query` без `@TypeConverter`).
5. Мапперы (`EntityMappers`, `DtoMappers`) — тоже **на границе**, разворачивать/оборачивать.

**Пример (P1-D, 02.11.2026):**
- `SessionRepository.addSessionAtomically(session: Session): Result<SessionId>` — на границе Repository.
- `SessionRepositoryImpl` — `session.toEntity()` (маппер разворачивает `id.value`, `projectId.value`, `rowCount.value`), затем `sessionDao.insertSessionAndIncrementProjectTotals(entity, ...)`, затем `SessionId.create(newRowId)`.
- `SessionDao.insertSession(...): Long`, `SessionEntity.id: Long` — не тронуты (примитивы).

**Почему не `@TypeConverter`:** конвертеры нужны для Room-типов, но VO в Domain и так `@JvmInline` (без boxing). Конвертер добавил бы сложность без пользы. Разворачивать явно в `RepositoryImpl` — читаемо и тестируемо.

**Почему не в Domain:** Domain не знает про Room (Clean Arch), значит и про `.value` на границе DAO — тоже.


### Урок 35. `add_import`: anchor должен включать `\n` в конце

**Симптом:** KSP «Expecting a top level declaration» + «imports are only allowed in the beginning of file» на одной и той же строке (`import Ximport Y`).

**Причина:** `add_import`-helper вставлял импорт по anchor без завершающего `\n`, склеивая строку с предыдущим импортом.

**Пример (P1-D, 02.11.2026):** anchor = `"import com.knittrackk.app.core.common.Result"` (без `\n`) → при вставке `SessionId` получилось `...Resultimport com.knittrackk.app.domain.entity.SessionId`. Фикс: anchor = `"...Result\n"`, insert после него с `imp + "\n"`.

**Правило:**
- Anchor всегда с `\n` в конце: `"import X\n"`, не `"import X"`.
- После вставки: `grep -c "import.*import " file.kt` = 0 (иначе FAIL).
- Idempotency-marker: `if "import X\n" in text: SKIP`.

### Урок 36. Line-based replacement: `.strip()` + сохранение indentation/trailing

**Симптом:** `old`-блок не совпадает дважды подряд, `changed=0`, хотя визуально блок идентичен. `cat -A` показывает trailing space (`id = 1L, `).

**Причина:** trailing spaces в исходнике не совпадают с `old`-строкой без trailing. Indentation внутри callback/lambda-вложенности глубже предполагаемого.

**Пример (P1-D, 02.11.2026):** `DataExporterImplTest.kt` — `val session = Session(...)` имел trailing space в `id = 1L, ` / `projectId = 1L, ` / `rowCount = 10, `. Полные old-строки без trailing не совпали дважды (Script 4b + Script 4b-fix с угаданными отступами). Третий фикс — через `.strip()` + сохранение `leading`/`trailing` — сработал.

**Правило:**
- Сравнение по `line.strip()`, не по полной строке.
- При записи: сохранять `leading` (indentation) и `trailing` (хвостовые пробелы) из оригинала.
- `changed != N` → FAIL, вывести `repr()` всех target-строк для диагностики, **не портить файл**.
- Pre-check: `sed -n 'A,Bp' file | cat -A` для trailing-символов.

### Урок 37. Regex-replace assert'ов в shared test-файлах: фильтр по enclosing `fun`

**Симптом:** build компилируется, но падают 2+ unrelated теста в **другом** domain-type после миграции одного типа (`Session.id: SessionId`, `Project.id: Long`).

**Причина:** regex `assertEquals\((\d+)L, domain\.id\)` матчит и `Project.id` (`Long`), и `Session.id` (`SessionId`). `assertEquals(Object, Object)` компилируется, но runtime ловит несовпадение типов.

**Пример (P1-D, 02.11.2026):** `fix_assertions` в Script 4b заменил `assertEquals(2L, domain.id)` → `assertEquals(SessionId.create(2L), domain.id)` в `fun projectDtoToDomain_mapsAllFields`. Build зелёный, но `DtoMappersTest.projectDtoToDomain_...` и `EntityMappersTest.projectEntityToDomain_...` падали. Fix: line-scan up до `fun `, `startswith("fun project")` → revert.

**Правило:**
- Line-scan вверх до ближайшего `fun `, определить enclosing test-функцию.
- Regex-replace **только** для строк в `fun session*` (или `fun project*` — по scope миграции).
- Проверка: `grep -n "SessionId.create(NL), domain.id"` → только в session-fun, не в project-fun.


### Урок 38. `git add -u` не добавляет новые файлы — pre-commit проверяет working tree, не коммит

**Симптом:** коммит запушен, pre-commit BUILD SUCCESSFUL, но `git status --short` показывает новый файл в Untracked. Remote-коммит сломан (нет файла), локально всё работает.

**Причина:** `git add -u` добавляет **только tracked**-файлы. Новые (созданные в этой сессии) — остаются untracked. Pre-commit хук (`gradlew test detekt`) работает с working tree, где файл есть, поэтому проходит зелёным. Коммит без файла → remote broken.

**Пример (P1-D, 02.11.2026):** Script 1 создал `SessionId.kt`. `git add -u` не добавил его. Pre-commit 3s (incremental), коммит `7e75b24` запушен без SessionId.kt. `git ls-tree origin/main -- SessionId.kt` → пусто. Fix: отдельный commit `fix(domain): add missing SessionId.kt` с явным `git add <path>`.

**Правило:**
- Перед коммитом: `git status --short` — проверить, что в `??` (untracked) **нет** файлов, которые должны быть в коммите.
- §6.1 п.1: `git add -u` **+ явный `git add <path>` для каждого нового файла**.
- Pre-commit не гарантирует корректность коммита — он валидирует working tree.
- Post-commit sanity: `git ls-tree -r HEAD -- <new_file_path>` не пустой (для каждого нового файла).


### Урок 39. VO-миграция `X.id`: `grep` не только по сигнатурам, но и по use-sites

**Симптом:** после `X.id: Long → VO` main-компиляция падает только на `.id == <primitive>` в Presentation (`it.id == state.projectId`), не на mapper/UseCase. Первые шаги — зелёные, Presentation — последний.

**Причина:** `grep` перед патчем шёл по сигнатурам (`id: Long`, `projectId: Long`), но **не по use-sites сравнений**: `it.id == currentState.projectId`, `it.id != intent.projectId`, `rows.find { it.id == rowId }`, `when (x.id)`. Kotlin ловит `ProjectId == Long` на compile (не runtime), но только для затронутых файлов — если тесты/Presentation не покрыты в этой итерации, падает в самом конце.

**Пример (P1-E, 02.11.2026):** P1-E-1 patch прошёл, `Project.id: ProjectId`, но compile fail: `TimerViewModel:89,140` и `TimerScreen:90` — `it.id == currentState.projectId` (`ProjectId == Long?`). Fix: `grep -rnE '\.id ==|\.id !='` **до** патча; после VO-миграции — `.id.value ==` на всех cross-boundary use-sites.

**Правило:**
- Перед VO-миграцией поля: `grep -rnE '\.id ==|\.id !=|\.id in |find \{ it\.id'` по main+test.
- Классифицировать: cross-boundary (Domain Project.id vs UI state Long) → `.id.value`; внутри Domain (row.id == rowId) → обе стороны VO.
- Если патч проходит compile — **прогнать полную сборку `test detekt`**, не только `compileDebugKotlin`: тесты используют `assertEquals(Object, Object)` и падают в runtime.
- SKIP-marker — по точной строке, не по подстроке (см. Урок 29).


### Урок 40. Recon → patch: сверять полный список файлов, не глазами

**Симптом:** recon `grep -rnE 'Project\($'` даёт N файлов; patch покрывает M < N. Пропущенные файлы падают на compile, но не все — часть компилируется (если `id = NL` матчится только в `Project(...)` с другим контекстом).

**Причина:** список `targets` в скрипте составлен вручную (по памяти/по инерции), а не через **сверку** с recon. Дополнительно: `fix_*`-helper молча `return 0`, не принтив `SKIP`/`FAIL` — «тихий пропуск».

**Пример (P1-E, 02.11.2026):** recon показал 10 файлов с `Project(id = NL)`; patch P1-E-2 покрыл 4 → 6 остались: ProjectTest, GetAllProjectsServiceTest, NextRowServiceTest, RowMarkServiceTest, ProjectsListViewModelTest, TimerViewModelTest. Плюс DeleteProjectServiceTest — импорт `ProjectId` не добавлен (файл без `import ...entity.Project`, fallback не сработал).

**Правило:**
- Recon и patch — **сверка**: `grep -c` в recon == `len(targets)` в скрипте. Не равно — FAIL до запуска.
- `fix_*`-helper принт `SKIP`/`FAIL`, никогда `return 0` без сигнала.
- `add_import` fallback: перебрать список anchors (`Project`, `ProjectName`, `Result`, `repository.X`), не полагаться на один.


### Урок 41. Timber `%d` + VO в `catch` — runtime crash, маскируется тестами

**Симптом:** после VO-миграции (`X.id: Long → VO`) `Timber.e(e, "...%d...", x.id)` в `catch`-блоке. Тесты проходят (Timber мокнут/Robolectric), но в production `String.format("%d", ProjectId)` бросает `IllegalFormatConversionException` — **двойной сбой**: ошибка обработки ошибки. Detekt не видит, компилятор не видит.

**Пример (P1-E follow-up, 02.11.2026):** `ProjectRepositoryImpl` — 6 мест: `getProjectById:77`, `updateProject:124`, `deleteProject:151`, `updateProjectTotals:182`, `updateSyncStatus:208`, `updateProjectProgress:232`. Все `%d` + `ProjectId` — фикс на `projectId.value`.

**Правило:**
- В `Timber.e/d/w(throwable, "message %d", x)` — `%d` требует `Number`. `value class` **не** `Number`. Всегда `.value`.
- Grep после VO-миграции: `grep -rnE 'Timber\.e\(e, "[^"]*%d[^"]*", [a-z.]+'` по main — проверить каждый use-site.
- То же для `String.format`, `printf`.
- Аналогично `"...$x.id..."` в message: `ProjectId(value=1)` вместо `1`. Всегда `.value`.


### Урок 42. Magic number → верхняя граница: проверить UNIQUE, CHECK, арифметику

**Симптом:** замена `TEMP_ROW_NUMBER = 999_999` на `Int.MAX_VALUE` в сервисе переупорядочивания рядов.

**Правило (4 проверки перед заменой):**
1. **DB UNIQUE / CHECK** — если `UNIQUE(pattern_id, row_number)` есть, `Int.MAX_VALUE` может совпасть с существующим row. Grep `row_number` по `schemas/*.json` + миграции.
2. **Промежуточное состояние** — shift-запросы (`shiftRowNumbersDown/Up`) должны **исключать** TEMP: условие `row_number <= :new` / `row_number < :old` — TEMP=`MAX` не попадает ни в один, если new/old < MAX.
3. **Арифметика на `.value`** — overflow при `+1` если `Int.MAX_VALUE`. Grep `rowNumber.value [+*]` — но `[+\-*]` не работает в Python-regex (Unicode range). Использовать `[+*]` или `[+\-]` отдельно.
4. **Где константа** — grep по обоим путям: `domain/service/` и `data/repository/` (старый HANDOVER §24 (см. архив) может указывать не на тот файл).

**Пример (P2-5, 02.11.2026):** старый HANDOVER §24 (см. архив) указывал `UpdatePatternRowNumberService`, реально — `PatternRepositoryImpl.kt:398` (companion). UNIQUE/CHECK отсутствуют, арифметики нет, shift-запросы корректно исключают TEMP. Fix — 1 строка + KDoc.


### Урок 43. Unused-import: проверять `grep "^import X$"`, не `"X." in text`

**Симптом:** скрипт удаления `import androidx.room.Room` падает по `if "Room." not in text`, хотя импорт больше нигде не используется.

**Причина:** `"Room."` матчит KDoc-строку `* Главная конфигурация базы данных приложения Room.` — конец предложения, не импорт. Detekt `UnusedImports` на реальный импорт сработал бы, а скрипт — нет.

**Пример (P2 #17, 05.11.2026):** в `AppDatabase.kt` после удаления `getDatabase` проверка `if "Room." not in text` дала ложный FAIL — `Room.` в KDoc строки 19. Fix: `grep "^import androidx.room.Room$"`, отдельно от текста.

**Правило:**
- Для unused-import: `text.count("import X\n")` или `line == "import X"`, не `"X." in text`.
- Detekt `UnusedImports` — финальная проверка; но до неё — точечный grep по `^import`.
- `KDoc`, `SQL`, `String.format` могут содержать паттерн, ломающий `in`-проверку.


### Урок 44. `generateSequence<Throwable>` для цепочки `cause`

**Симптом:** `val rootCause = generateSequence(e) { it.cause }.last()` не компилируется: `Type mismatch: inferred type is Throwable? but kotlin.Exception? was expected`.

**Причина:** лямбда `{ it.cause }` возвращает `Throwable?`, а `e: Exception` даёт `T = Exception`. `Throwable?` не подтип `Exception?`.

**Пример (07.11.2026):** `DataImporterImpl` при маппинге `SQLiteConstraintException` в `ValidationError`. Фикс — явный тип: `generateSequence<Throwable>(e) { it.cause }.last()`.

**Правило:** при работе с `Throwable`-цепочкой — `generateSequence<Throwable>(...)`, не `generateSequence(...)`.


### Урок 45. Тест на `SQLiteConstraintException` требует Robolectric

**Симптом:** юнит-тест `DataImporterImplTest.importFromReturnsValidationErrorOnOrphanRepeatCode` падает на `AssertionError` (приходит `DatabaseError`, не `ValidationError`).

**Причина:** `SQLiteConstraintException` — Android-класс. В обычном JUnit-тесте его конструктор `throw RuntimeException("Stub!")`. `try/catch` не ловит `SQLiteConstraintException`, код идёт в `catch (e: Exception)` → `DatabaseError`.

**Пример (07.11.2026):** добавили `@RunWith(RobolectricTestRunner::class)` — зелёный.

**Правило:** если тест создаёт исключение из `android.database.sqlite.*` или другого Android SDK-класса — `@RunWith(RobolectricTestRunner::class)`.


### Урок 46. Вставка поля в data class / список параметров — проверять запятую у предыдущего

**Симптом:** после патча — `Expecting comma or ')'` на `kspDebugKotlin` / `compileDebugKotlin`.

**Причина:** line-based `strip() == "..."` вставляет новое поле после предыдущего, но не знает, что тот последний — запятой в конце нет.

**Пример (15.11.2026):** `PatternEditorPatternUseCases` — вставили `exportPdf` после `exportSvg`, но у `exportSvg` не было запятой (последнее поле). KSP упал на `23:43`.

**Правило:** при вставке элемента после «последнего» — либо явно проверять `line.rstrip().endswith(",")` и добавлять запятую, либо брать anchor из двух строк (`prev + line`).

### Урок 47. Новое поле в `@Inject` data class — обновить все тестовые фикстуры

**Симптом:** `No value passed for parameter '<newField>'` в `compileDebugUnitTestKotlin`, хотя main-код компилируется.

**Причина:** `PatternEditorViewModelTestBase` собирает `PatternEditorPatternUseCases(...)` вручную — новый параметр обязателен.

**Пример (15.11.2026):** добавили `val exportPdf` — упал `compileDebugUnitTestKotlin` до тех пор, пока в TestBase не добавили mockk.

**Правило:** при добавлении параметра в `@Inject` data class (`*UseCases`, `*Params`, `*Deps`) — сразу `grep -rn "<ClassName>(" app/src/test/`. Делать в том же патче, что и main-код.

### Урок 48. Тест на entity — только после `cat -n` её файла в этом же чате

**Симптом:** 3 ошибки компиляции в новом тесте: `Unresolved reference: Direction`, `Map<...> vs Set<Symbol>`, `Unresolved reference: create`.

**Причина:** сигнатуры entity эволюционируют. Помнил по прошлой сессии: `Direction`, `legend: Map`, `Symbol.create` — а в проекте: `PatternDirection`, `legend: Set<Symbol>`, конструктор `Symbol(...)` без `create`.

**Пример (15.11.2026):** `PdfPatternRendererTest` — три фейла из-за устаревших представлений.

**Правило:** перед `write_text` теста на entity — `cat -n` файла этой entity в **этом же чате**. Один `cat` (1 сек) дешевле одного BUILD FAILED (1 мин) и регрессии в угадывание.

### Урок 49. Robolectric не реализует `PdfDocument.writeTo`

**Симптом:** тесты на `PdfPatternRenderer` (Robolectric) падают на `assertTrue(result is Result.Success)` — `PdfDocument`/`Canvas` shadow бросает исключение, `Result.Error` уходит в тест.

**Причина:** `android.graphics.pdf.PdfDocument` рисует через нативный Skia, которого в Robolectric нет. Shadow реализует только метаданные (`pageCount`, `pageInfo`), **не** рендер. Даже если `Result.Success` пройдёт — байты будут мусор, `%PDF-` не совпадёт.

**Пример (15.11.2026):** `exportToPdf_singleOperation_writesPdfSignature` и `exportToPdf_invalidColorHex_fallsBackToWhite` — 2 фейла из 488.

**Правило:** `PdfPatternRenderer` (Data) — integration-код. JVM-тест покрывает **только** ветку валидации (пустая схема → `Result.Error` **до** `PdfDocument()`). Рендер — instrumented-test или ручная проверка в APK (TECHDEBT P3).

### Урок 50. Консилиум-эвристика: Android SDK-фейл в unit-тесте — менять слой, не изобретать shadow

**Симптом:** JVM-тест падает на Android SDK-классе (`PdfDocument`, `SQLiteDatabase`, `Canvas`, `Bitmap`).

**Антипаттерн:** пытаться подкрутить `@Config(sdk=...)`, вводить shadow-адаптер, заворачивать в `ReflectiveOperationException`, «поиграть версией Robolectric». Это трата времени — shadow-API неполный по определению.

**Правильный ход (консилиум из 5 ролей, 15.11.2026):**
- **Тимлид:** тест не на то — Data-адаптер к SDK не юнит-тестируется.
- **Android-тестировщик:** shadow неполный, единственный честный вариант — instrumented.
- **DDD:** границы слоёв — UseCase (Domain) тестируется через мок, Renderer (Data) — integration.
- **Прагматик:** 80 строк кода / ~45 минут тестов — ROI минимальный.
- **Контр-голос:** smoke-only — самообман, лучше честная дыра в TECHDEBT.

**Решение:**
1. Smoke на ветку валидации (до SDK-вызова).
2. Unit на UseCase через mockk (проверяет оркестрацию и `Result`-контракт).
3. Integration (Data) — `TECHDEBT P3`, ручная проверка в APK перед релизом.
4. Не имитировать покрытие ради зелёного CI.


### Урок 51. Глобальная замена пакета (regex/sed) ломает `include(":app")` и пути в тестах

**Симптом:** `Cannot locate tasks that match ':app:clean' as project 'app' not found` или `Domain directory not found` в архитектурных тестах.
**Причина:** скрипт `text.replace("com.knittrac", "com.knittrack")` заменяет подстроки в неожиданных местах. В `settings.gradle.kts` `include(":app")` не содержал `com.knittrac`, но из-за неверного regex или повторной замены он превратился в `include(":com.knittrack.app")`. В тестах `Paths.get("...", "com", "knittrack", "app")` стал `Paths.get("...", "com", "knittrack", "com.knittrack.app")`.
**Пример (15.11.2026):** Переименование `com.knittrac.app` -> `com.knittrack.app`.
**Правило:** при глобальной замене пакета **никогда** не используй просто `text.replace(...)`. Используй регулярные выражения с границами: `re.sub(r'\bcom\.knittrac\b', 'com.knittrack', text)`. После замены **обязательно** проверь `settings.gradle.kts` (там должен быть `include(":app")`), `build.gradle.kts` (`namespace`, `applicationId`) и архитектурные тесты (пути `Paths.get`).


### Урок 52. Декомпозиция God-класса: State — это данные, ViewModel — это поведение

**Симптом:** Detekt ругается на `LargeClass` (302/300), после того как мы «разбили» State на подсостояния. Методы всё ещё весят много.
**Причина:** Разбиение `State` — это только первый шаг (данные). Второй шаг — вынести *поведение* (логику резолва контекста, экспорт, общую обертку с `try/finally`) в отдельные классы-хелперы.
**Пример (15.11.2026):** В `PatternEditorViewModel` вынесли `resolveAddContext`/`resolveUpdateContext` в `PatternEditorContextResolver.kt`, а методы `exportSvg/exportPdf` — в `PatternEditorExporter.kt`. Также заменили дублирование `try/finally` на обобщенный метод `executeWithSaving`.
**Правило:** Если ViewModel > 300 строк, не пытайся спасти её удалением пустых строк. Выноси *логику* в отдельные файлы (top-level функции или делегаты). Данные (State) и Поведение (ViewModel) — это разные причины изменения (SRP).


### Урок 53. `use { }` + асинхронная корутина = закрытый поток до записи

**Симптом:** экспорт файла всегда завершается ошибкой (IOException / "Export failed"), хотя код выглядит корректно.
**Причина:** `openOutputStream(uri)?.use { stream -> viewModel.onIntent(Export(stream)) }`. Функция `use` закрывает `Closeable` сразу после возврата из лямбды. Но `onIntent` запускает асинхронную корутину, и к моменту записи поток уже закрыт.
**Пример (16.11.2026):** экспорт SVG/PDF в `PatternEditorScreen` не работал, пока не убрали `use` и не перенесли закрытие в `finally` внутри корутины (в `PatternEditorExporter`).
**Правило:** никогда не оборачивай в `use` передачу `Closeable` в асинхронную функцию. Владение потоком (закрытие) должно быть у той стороны, которая знает о завершении записи (внутри корутины). В UI — только `openOutputStream` и передача ссылки.

### Урок 54. Два `collect` в одном `launch` — второй недостижим

**Симптом:** флаг, читаемый из DataStore, не обновляется в UI (например, туториал показывается каждый раз).
**Причина:** `viewModelScope.launch { flow1.collect { ... }; flow2.collect { ... } }`. `flow1` (DataStore) бесконечен, поэтому код после него (`flow2`) никогда не выполняется.
**Пример (16.11.2026):** туториал в `PatternEditorViewModel` не читал флаг `editTutorialShownFlow`, потому что он был во втором `collect` после бесконечного `legendAddButtonVisibleFlow`.
**Правило:** каждый независимый `collect` — в отдельный `launch`. Один `launch` = один бесконечный поток.
