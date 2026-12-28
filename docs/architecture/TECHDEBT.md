# KnitTrac — Технический долг (TECHDEBT)

## Текущий техдолг

### Большое ревью 27.12.2026: что осталось

- [x] **P3 (ISP):** снимок таймера вынесен из `SettingsRepository` в `TimerSnapshotRepository`. **Закрыто 27.12.2026.**
- [x] **P2 (DB):** у новой установки `craft_cards` и `card_measurements` создавались без `CHECK`: проверки были только в миграции 12→13. **Закрыто 27.12.2026** (`DatabaseSchema.kt`, `DatabaseCallbackTest`).
- [ ] **P3 (SRP):** `PatternDao` превышает две оси из трёх. Разделить после релиза — вопрос 30 в [OPEN-QUESTIONS.md](OPEN-QUESTIONS.md).
- [ ] **P3:** `TimerViewModel` и `PatternEditorViewModel` длиннее 300 строк. Это одна ось из трёх, роль у каждого одна; делить при следующей крупной правке.

### Внешнее ревью 27.12.2026: к исправлению

Все 20 пунктов сверены с кодом на `2345ee9`. Здесь то, что подтвердилось. Все шесть пунктов закрыты.

- [x] **1. P1 (данные): сброс счётчика при сбое базы.** Сначала возвращается схема; при ошибке время и ряды остаются. Введённое число рядов и ряд схемы пишутся одной транзакцией. **Закрыто 28.12.2026.**
- [x] **2. P2 (таймер): «Старт» до восстановления сессии.** Действия на экране таймера ждут восстановления и продолжают прежнюю сессию. **Закрыто 28.12.2026.**
- [x] **3. P2 (настройки): испорченный файл DataStore.** Файл создаётся заново: настройки и незаконченная сессия сбрасываются, проекты в базе целы. **Закрыто 28.12.2026** (`DataStoreModuleTest`).
- [x] **4. P3 (таймер): лишние пробуждения `TimerNotifier.follow`.** Уведомление следит за состоянием и началом сессии, а не за секундами. **Закрыто 28.12.2026.**
- [x] **5. P2 (Sync): `uuid` создаётся в мапперах.** Ключ выдаёт `UuidGenerator` там, где появляется запись; маппер без ключа отказывает. **Закрыто 28.12.2026.**
- [x] **6. Документы.** Оба README, TD-PT-14, §12 `pattern-tracker-v8.0.md` и план синхронизации приведены к коду и решениям владельца. **Закрыто 28.12.2026.**

### Принятые риски

| Файл / Место | Проблема | Почему так | План исправления |
|---|---|---|---|
| SettingsScreen.kt (348 строк) | Слишком длинный файл | Много UI-состояний | Разбить на подкомпоненты |
| ProjectDto | Добавлены поля totalRows/targetRowCount | Обратная совместимость | Версионирование DTO при синхронизации с бэкендом |



## Ревью 05.11.2026 (Строгий код-ревью, все линзы)

- [x] **P2 (LIN/BIZ):** Санитизация `repeatCode` в Data-слое. **Закрыт 05.11.2026**. `BackupRepositoryImpl` очищен от бизнес-логики, ошибка БД маппится в `ValidationError` в `DataImporterImpl`.
- [x] **P2 (LIN/KOT):** Оркестрация в `PatternEditorViewModel.retry()` — **закрыт 05.11.2026**. Убран блокирующий `first()` из VM. Автозагрузка первой схемы перенесена в реактивный `observePatternSummaries`.
- [x] **P2 (BIZ/UX):** Молчаливое удаление данных при импорте. **Закрыт 05.11.2026**. Теперь при orphan `repeatCode` импорт прерывается с `ValidationError` (данные не теряются молча).
- [x] **P2 (AND/QA):** `PatternEditorViewModelTest` — LargeClass — **закрыт 05.11.2026**. Разбит на `PatternEditorViewModelTestBase` (общие моки + хелперы) + `PatternEditorViewModelTest` (12 lifecycle-тестов) + `PatternEditorViewModelEditingTest` (17 editing-тестов). Все `@Test` получили KDoc. `@Suppress("LargeClass")` снят.
- [x] **P3:** SQL триггеров раппорта — общие константы для миграции и callback. **Проверено/закрыто 25.12.2026.**
- [x] **P3 (refactor):** Вынести `CELL_SIZE` и `PADDING` из `SvgPatternRenderer` и `PdfPatternRenderer` в общий `RendererConfig`. **(Закрыто 16.11.2026)** (сейчас дублируются в двух местах).
- [ ] **P3 (test):** `PdfPatternRenderer` (Data) — integration-код, требует instrumented-теста (Robolectric shadow не реализует `PdfDocument.writeTo`). До релиза — ручная проверка в APK (PDF открывается в Chrome/Adobe Reader). См. §4.6 чек-лист.
- [x] **P3 (LIN/DBA):** Оптимизация UPDATE-триггера — **закрыт 07.11.2026**. Добавлен `WHEN OLD.repeat_code IS NOT NEW.repeat_code` (`IS NOT` — NULL-safe; `!=` в SQLite вернул бы NULL для `NULL → NULL`, и WHEN пропустил бы). Тело триггера пропускается, если `repeat_code` не изменился. Касается fresh installs и новых v8→v9 миграций; уже-мигрированные v9 сохраняют старый триггер до v10 (P4, не актуально для pre-release).
- [x] **P3 (UX):** Логика показа туториала. Сейчас он показывается при первом входе в `PatternEditorScreen` без учета контекста (видел ли пользователь другие экраны). **Закрыто 25.12.2026.**
- [x] **P3 (QA):** Отсутствие тестов на `Channel` события. Не проверено, что `Channel` не теряет события (снекбары/навигацию) при быстрых кликах. **Закрыто 08.11.2026** (`SettingsViewModelTest`).
- [x] **P3:** забытые миграции. **Снято 27.12.2026:** миграций нет, история схемы начинается с v14. Тест вернётся вместе с v15 — [STANDARDS](STANDARDS.md), раздел 3.

- [ ] **P3 (бэкап):** бэкап 1.4 в старом клиенте (< 1.4) деградирует: при `version != 1.3` он сбрасывает привязки проектов к схемам. До релиза допустимо (решение владельца, 25.12.2026).

## Уроки 31.10.2026 (сессия 7c-2 + 7f-B)

- **SQLite не поддерживает `INSERT OR UPDATE` в одном `CREATE TRIGGER`.** Нужны два триггера. Проверять grammar до написания миграции.
- **При фиксе кода — сразу фиксить §X документа в том же коммите.** Иначе docs↔code рассинхрон.
- **`Owner-approved: <файл>` — обязателен при правке §1.1.** Ретроактивно не исправить.
- **`getOperationsForRow` требует `patternId`, не только `rowId`.** `pattern_operations.symbol_code` → FK на `symbols.code`.
- **`mapNotNull` скрывает баги.** При маппинге «много → много» — `Result.Error` при потере.
- **`StandardTestDispatcher` требует `advanceUntilIdle()`.** `viewModelScope.launch` не выполняется немедленно.
- **Fresh install не проходит через `MIGRATION_X_Y`.** Триггер/CHECK создаётся только в миграции. Для `onCreate` — `RoomDatabase.Callback`. Регресс P0-1.
- **`Float.toInt()` — усечение к нулю, не floor.** `(-16f/32f).toInt() = 0`, не `-1`. Для координат Canvas после pan — guard `if (coord < 0f) return`, не полагаться на `toInt()`.
- **Тест на `coerceAtLeast`/`coerceIn` — входные данные выше порога.** `maxColumnsOf(5+3) = 10` — это coerce, не формула. `maxColumnsOf(8+3) = 11` — формула.

### Открыто после code review 31.10.2026

- [x] **P1 (bug):** Экспорт SVG/PDF (поток закрывался через use до записи). **[Закрыто 16.11.2026]**
- [x] **P1 (bug):** Туториал редактора показывался каждый раз (два collect в одном launch). **[Закрыто 16.11.2026]**
- [x] **P1-5**: `TimerScreen` permission flow покрыт Compose-тестом. **Закрыт 19.12.2026** (`TimerScreenPermissionTest`: запрос POST_NOTIFICATIONS без разрешения, без запроса при выданном, таймер и сервис стартуют в обоих случаях; проверено мутацией условия).
- [x] **P2-4**: `PatternEditorViewModel.retry()` — **закрыт 05.11.2026**. Добавлен `summariesJob`, `retry()` перезапускает подписку на summaries и сбрасывает `errorRes`. Fallback: savedStateHandle → firstAvailable.
- [x] **P2 (i18n):** Синхронизация EN/RU (152 строки), хардкод заменен на stringResource. **(Закрыто 16.11.2026)**
- [x] **P2-5**: `Migration5To6Test` создаёт настоящую v5-схему (`LegacySchemaHelper`). **Проверено 25.12.2026.**
- [x] **P2-1:** `getOperationsForRow` удалён как неиспользуемый (25.12.2026).


## Аудит 31.10.2026 (Grok, полный)

Файла `AUDIT-2026-10-31.md` в репозитории нет. Открытые пункты перечислены здесь.

### Закрыто в этом коммите

- [x] **P1 #3**: fresh install без CHECK. `DATABASE_CALLBACK.onCreate` пересоздаёт пустые `projects` и `sessions` с CHECK (тот же SQL, что `MIGRATION_4_5`). `project_progress` не дропается: `PRAGMA foreign_keys = OFF` на время DROP, `ON` до триггеров.
- [x] **P1 #4**: `AddProjectViewModel` — `isSaving` до `launch`, сброс в `finally`.
- [x] **P1 #6**: `Screen.Settings`, маршрут в `AppNavHost`, иконка в TopBar списка проектов.
- [x] **P1 #7**: статистика с карточки своего проекта, не с `projects.first()`.
- [x] **P1 #8**: KDoc `TimerViewModel` — разрешение в `PermissionViewModel`.

### Открыто (P1)

- [x] **P1 #1**: Timber убран из `SaveSessionService`. Лог остаётся в `SessionRepositoryImpl`. Закрыто в этом коммите.
- [x] **P1 #2**: `AppErrorMapper` — `android.database.SQLException` → `DatabaseError`. `Owner-approved`. Закрыто в этом коммите.
- [x] **P1 #5**: `TimerForegroundService` стартует из `TimerScreen.onClick(Start)` через `ContextCompat.startForegroundService` + `ACTION_START`. `Reset` / `SessionSaved` → `ACTION_STOP`. `ServiceCompat.startForeground` с `FOREGROUND_SERVICE_TYPE_SPECIAL_USE` (API 34+). Manifest: +`FOREGROUND_SERVICE_SPECIAL_USE`. Закрыто в этом коммите.
- [x] **P2**: unit-тесты `TimerForegroundService`. **Закрыто 25.12.2026.** Тесты нашли P0: `serviceScope` читал `@Inject`-поле в конструкторе, сервис падал при каждом создании. Исправлено (`by lazy`).
- [x] **P2 (7g-D2)**: foreground-старт. **Закрыто 25.12.2026** без отдельного класса: `TimerScreen` поднимает сервис по эффекту `TimerStarted`, то есть только когда таймер действительно пошёл; останавливает себя сервис сам.
- [x] **R-4**: `TimerForegroundService` удалён, уведомление показывает `TimerNotifier`. **Закрыто 26.12.2026.** Три пункта выше остаются историей.

### Открыто (P2/P3)

- [x] **P2**: Compose-тест `ProjectsListScreen`. **Закрыто 25.12.2026** (`ProjectsListScreenTest`, 5 сценариев).
- [x] **P2 #24**: `deleteProject` при 0 строк возвращает `NotFoundError`. Контракт изменён осознанно: удаление больше не идемпотентно. Закрыто в этом коммите.
- [x] **P2 #25**: `addSessionAtomically` — нет проекта → `NotFoundError` (`ProjectNotFoundException`). Строки 161 и 169 `SessionDao` по-прежнему `IllegalStateException` → `DatabaseError`. Закрыто в этом коммите.
- [x] **P2 #27**: `ProjectsListViewModel.retry` отменяет предыдущий `collect`. `StatsViewModel.retry` отменяет предыдущий `launch` (`getDailyStats` — не Flow). Закрыто в этом коммите.
- [x] **P2 #28**: `TimerViewModel` на `Result.Error` от `getAllProjects` шлёт `ShowError(error_load_projects)`. Закрыто в этом коммите.
- [x] **P2 #34**: повторный `ACTION_START` отменяет предыдущий `collect` уведомления. `handleStop` тоже отменяет его. Закрыто в этом коммите.
- [x] **P2**: `PatternEditorScreenTest`. **Закрыто 25.12.2026** (7 сценариев). Тесты нашли дефект: `Effect.ShowError` и `errorRes` не показывались пользователю — исправлено. Zoom/pan/tap на устройстве не проверялись.
- [x] **P2-A**: `PatternCanvas` рисует номера рядов в header через `TextMeasurer.measure` + `DrawScope.drawText`. Закрыто в этом коммите.
- [x] **P2-B**: `PatternCanvas` guard `localY < 0f` в `detectTapGestures` — тап «выше первой строки» после pan не попадает в row 0. Закрыто в этом коммите.
- [x] **P2 #30**: backup `1.2` пишет patterns, patternRows, symbols, patternRepeats, patternOperations. Импорт `1.0`/`1.1` обнуляет patternId, currentPatternRowId и currentRowNumber. Закрыто в этом коммите.
- [x] **P3-A**: лишний `startService(ACTION_STOP)` — заменён на `stopService`, `ACTION_STOP` удалён. **Закрыто 25.12.2026.**
- [x] **P3-B**: `00:00:00` при перезапуске системой. **Закрыто 25.12.2026:** до восстановления таймера время в уведомлении не показывается.
- [x] **P3**: `project_progress` в бэкап не входит. В коде нет INSERT в эту таблицу. **Закрыто 25.12.2026 (миграция v11).**
- [x] **P2 #9, #10** — закрыты попутно: `Session` VO (P1-D), `Project` VO (P1-E).
- [x] **P2 #12** — `StatsViewModel` через `GetProjectStatisticsService` (не `SessionRepository`). Коммит `bb963c1`.
- [x] **P2 #14** — `SaveSessionService : BaseUseCase<SaveSessionParams, SessionId>` + `@param:IoDispatcher`. Коммит `bb963c1`.
- [x] **P2 #16** — `SettingsViewModel`: `MutableSharedFlow(DROP_OLDEST)` → `Channel(BUFFERED)` + `receiveAsFlow`, `emit`→`send`. Коммит `6643f09`.
- [x] **P2 #17** — `AppDatabase`: `INSTANCE`/`getDatabase`/`@Volatile` удалены; `DatabaseModule.provideAppDatabase` строит `Room.databaseBuilder` напрямую. `[Owner-approved]`. Коммит `54fa33d`.
- [x] **P2 #23** — `collectAsState()` → `collectAsStateWithLifecycle()` на 5 экранах (AddProject, ProjectsList, Settings, Stats, Timer). Коммит `6643f09`.
- [x] **P2 #26** — `SettingsViewModel`: guard `isExporting`/`isImporting` до `launch`, `try/finally`. Коммит `6643f09`.
- [x] **P2 #11:** `when` по направлению заменён полиморфизмом. **Проверено/закрыто 25.12.2026.**
- [x] **P2 #13** — уже валидируется: `ProjectName.createOrNull` + `RowCount.create` (throws → catch → ValidationError).
- [x] **P2 #19** — `repeat_code` без FK. **Закрыт 05.11.2026** через 2 триггера (`trg_repeat_code_check_insert`/`_update`) в `MIGRATION_8_9` + `DATABASE_CALLBACK.onCreate`. FK невозможен: PK `pattern_repeats` composite `(pattern_id, code)`, `code` глобально не уникален. 3-way JOIN через `pattern_rows.pattern_id`. **DELETE не покрыт** (`deleteRepeat` в app нет); при появлении — 3-й триггер `BEFORE DELETE ON pattern_repeats`. **Факт:** `feat(data): repeat_code defense-in-depth — MIGRATION_8_9 (P2 #19)`.
- [x] **P2 #29** — не применимо: тика, перезаписывающего State, нет. Guard `isMarkingRow`/`isSaving` на месте (P1-C).
- [ ] **P2 #31–#33** — backup edge cases. Детали в handover v5 §5 отсутствуют; `grep TODO/FIXME/HACK/XXX` по backup-файлам = 0. Переклассифицировать в P3.
- [x] **P2 #35–#40** — косметика: `grep TODO/FIXME/HACK/XXX` по main = 0. Закрыто.
- [ ] **P3 #41–#48** — из аудита 31.10.2026, в P3-секции `TECHDEBT`.



## Открытые P3 после 7f-B/7f-C (ноябрь 2026)

### Pattern Editor

- [ ] **P3**: `getPatternById` грузит operations всех рядов. Отложенная загрузка видимых рядов — P3.
- [x] **P3:** ряды в `getPatternById` мапятся один раз. **Закрыто 25.12.2026.**
- [x] **P3**: подписи техники, направления и категории (диалог схемы, создание проекта) локализованы (`EnumLabels.kt`), в EN-ресурсах убраны русские строки. **Закрыто 25.12.2026.**
- [x] **P3**: `CreatePatternDialog` без compose-теста. **Закрыт 19.12.2026** (`CreatePatternDialogTest`, 3 теста).
- [x] **P3**: одинаковые `PatternName` разрешены. **Решено 25.12.2026:** разрешены; при импорте схемы различает `uuid`.
- [x] **P3:** маршрут `pattern_editor_new` остаётся, но id схемы восстанавливается из `SavedStateHandle` — переделывать не нужно. **Проверено 25.12.2026.**
- [x] **P3**: undo — стек 25. Redo и сохранение стека через process death позже: `SavedStateHandle` не хранит `PatternOperation`. **Redo сделан 25.12.2026;** сохранение стека после смерти процесса — решено не делать.
- [x] **P3**: compose-тесты sheet-ов. **Закрыто 25.12.2026** (`PatternEditorSheetsTest`).
- [ ] **P3**: номера рядов масштабируются с zoom/pan (MVP). Фиксированный размер шрифта — отдельный `Canvas` в `Row`, синхронизация `offset`/`scale` вручную.

---

## Pattern Tracker v8.0 (утверждено 19.10.2026)

Полная спецификация: [docs/architecture/pattern-tracker-v8.0.md](./pattern-tracker-v8.0.md)
Семантика рядов и схем: [docs/architecture/rows-and-patterns.md](./rows-and-patterns.md)
Дизайн Pattern Editor: [docs/architecture/pattern-editor-design.md](./pattern-editor-design.md)

### Выполнено (Pre-v7)
- [x] Шаг 5: Добавлены таблицы symbols, pattern_operations, pattern_repeats и PatternDao.
- [x] Backup DTO 1.1 (добавлены новые поля и списки, обновлены тесты).
- [x] Миграция БД v4->v5 (схемы, прогресс, внешние ключи).
- [x] Исправлен баг потери данных (totalRows/targetRowCount) в мапперах Entity и DTO.
- [x] Шаг 6: Внедрены Value Objects RowCount и StitchCount (устранен Primitive Obsession).

### Шаг 7a — открытые P2 (Domain-модель схем)
- [x] `BackgroundImage` VO: 4 поля `Pattern.backgroundImageUri: String?`, **Закрыто 25.12.2026** (`PatternBackground`).
  `imageOffsetX: Float`, `imageOffsetY: Float`, `imageScale: Float` — кандидаты
  на единый VO, если появится калибровка с инвариантами (сейчас YAGNI).
- [x] `Symbol.displayName` системных символов — переводится по коду через
  `systemSymbolNameRes`. **Закрыто 26.12.2026.**
- [x] `PatternRepeat` — закрыто в 7b-prep: `.value` заменено на сравнение с
  `StitchCount.ZERO` / `RowCount.ZERO`.
- [x] `TechniqueTest`, `PatternDirectionTest` — закрыто в 7b-prep.

### Шаг 7b-prep — открытые P2 (после fix(domain))
- [x] `PatternRow.id: Long` -> `PatternRowId`, `PatternOperation.patternRowId: Long`
  -> `PatternRowId` — закрыто в de1d4b0 (7b-prep, P1-3). SOLID приоритет 1
  (STANDARDS §11 п.6).
- [x] `Project.patternId: Long?` -> `PatternId?` — закрыто в 4f9baab (7c-prep).
- [x] `Project.currentPatternRowId: Long?` -> `PatternRowId?` — закрыто в 4f9baab (7c-prep).

### Fix-очередь 7b-prep (закрыто в 99336af)
- [x] `PatternTest.kt`: `create_withInfiniteOffsetY_throws` -> `create_withNaNOffsetY_throws`.
- [x] `PatternTest.kt`: добавлен `create_withPositiveInfiniteOffsetX_throws`.
- [x] `PatternIdTest.kt`: добавлен `create_withMaxLong_returnsValue`.
- [x] `PatternRowIdTest` — включён в коммит 0188029 (не 7d).

### Шаг 7b — открытые P2 (из ревью adb730b)
- [x] `Symbol.ownerPatternId: Long?` -> `PatternId?` (LIN, Primitive Obsession). **Закрыт 02.11.2026** (P2-1).
- [x] `Project.patternId: Long?` -> `PatternId?` (LIN, 7c) — закрыто в 4f9baab (7c-prep).
- [x] `Project.currentPatternRowId: Long?` -> `PatternRowId?` — закрыто в 4f9baab (7c-prep).
- [x] **Снято 27.12.2026** (сравнение с `ZERO` читается не хуже): `RowCount.isPositive()` / `StitchCount.isPositive()` (BIZ, 7e+):
  убрать прямые сравнения с `ZERO` в `init` блоках.
- [ ] Pre-commit hook: проверка `.git/index.lock` (PROC).
- [x] `Pattern` — God Class (SOLID, 7e+): разделение `PatternMetadata`, **Закрыто 25.12.2026.**
  `PatternCalibration`, `PatternContent`.
- [x] `PatternDirection` / `getDirectionForRow` (OCP): поведение в константах enum. **Закрыто 25.12.2026.**

### Шаг 7f-A (UI) — открытые P2

- [x] `TimerViewModelTest`: `MarkNextPatternRow` покрыт 4 кейсами (success,
  error->ShowError, double-tap guard, no-project guard). Закрыто в 7g-B.
  God Object ViewModel: закрыто в 7g-D (PermissionViewModel, TimerViewModel - 5 зависимостей, @Suppress снят).
- [x] Hilt-граф `MarkNextRowUseCase` → `ProgressService` → `PatternRepository`
  → `PatternDao`/`SymbolDao`/`PatternRepeatDao` теперь reachable из
  `TimerViewModel`. Runtime-проверка — `@HiltAndroidTest` (7g-A, `HiltGraphTest`).

### Шаг 7f-A — открытые P2

- [x] Тройная загрузка схемы на клик: `RowMarkService.markRow` принимает загруженный `Pattern`. **Закрыто 25.12.2026.**

### Шаг 7e — открытые P2

- [x] Двойная загрузка схемы в `MarkRowUseCase`. **Закрыто 25.12.2026.** (Сам UseCase из UI не вызывается — вопрос в OPEN-QUESTIONS.)

### Шаг 7d — открытые P2

- [x] `AddPatternOperationService.validateOverlap` использовал
  `params.symbol.defaultColumnSpan` вместо `legendSymbol.defaultColumnSpan` —
  overlap мог быть пропущен при stale span из UI-кеша. Закрыто в 7g-C (D8).
- [x] `AddPatternOperationService` сохраняет символ из легенды, а не копию из UI. **Закрыто 25.12.2026.**

- [x] `rowSpanOverride` сохраняется (round-trip тест в Room). **Проверено/закрыто 25.12.2026.**

### Шаг 7d-prep — открытые P2

- [ ] `PatternRepositoryImpl.getPatternById` выполняет 5 запросов
  (`pattern` + `rows` + `operations` + `symbols` + `repeats`). Операции — один SQL, не N+1.
  Для единичного вызова — ок; при загрузке списка patterns потребуется batch/projection.
- [x] `pattern_repeats` без CHECK-констрейнта на `stitch_count > 0` и **Закрыто 25.12.2026 (миграция v11).**
  `row_count > 0` (в `PatternRepeat.init` — `require`, но БД не защищает).
  При повреждённых данных маппинг упадёт в init. Добавить CHECK в миграции v5->v6.

### Шаг 7c-2 — закрыто (trg_progress_check)

- [x] Триггеры `trg_progress_check_insert` / `trg_progress_check_update`
  (`BEFORE INSERT` / `BEFORE UPDATE OF current_pattern_row_id, current_row_number,
  current_stitch, pattern_id ON projects`): A (row ∈ pattern), B (number =
  row_number), C (row IS NULL → number = 0). Миграция 5→6 с санитизацией
  (A+B → B-fix → C). `Migration5To6Test` — 8 кейсов. Семантика —
  `rows-and-patterns.md`.
- [x] D-инвариант (`stitch > 0 → row IS NOT NULL`) — закрыт в 7f-D-5 (MIGRATION_7_8).
  Включить с per-stitch tracking (7f-D). Сейчас `current_stitch` в БД всегда 0
  (`ProgressService.updateProgress` → `StitchCount.ZERO`).

### Шаг 7c — открытые P2

- [x] `AppErrorMapper.map(android.database.SQLException)` -> `DatabaseError` (P1 #2, `e13e255`).
  Suspend-репозитории явно создают `AppError.DatabaseError(ex)` в catch-блоках.
- [x] Timber убран из `SaveSessionService` (P1 #1, `e13e255`). `Timber` в
  `SessionRepositoryImpl` (Data).

### Шаг 7b — открытые P2 (SOLID)
- [x] `Pattern` — God Class (13 полей + 1 метод). Кандидат на разделение (7e+): **Закрыто 25.12.2026.**
  `PatternMetadata` (id, name, technique, direction, isReversible),
  `PatternCalibration` (backgroundImageUri, imageOffsetX/Y/Scale),
  `PatternContent` (legend, rows, repeats). Сейчас — ТЗ §3.4 требует
  метод агрегата (`getDirectionForRow`), поэтому не разделяем.
- [x] (дубль) `PatternDirection` OCP — закрыт.

### Запланированный техдолг (Post-v8.0)

| ID | Раздел ТЗ | Срок | Описание |
|---|---|---|---|
| TD-PT-1 | [§3.2](./pattern-tracker-v8.0.md#32-immutability) | v7.2 | UI для таблицы `project_overrides` |
| TD-PT-2 | [§3.2](./pattern-tracker-v8.0.md#32-immutability) | v8 | Синхронизация `pattern_sync_metadata` |
| TD-PT-3 | [§7](./pattern-tracker-v8.0.md#7-presentation) | После v8.0 | Счётчик петель (`current_stitch`) для спиц в UI |
| TD-PT-4 | [§3.8](./pattern-tracker-v8.0.md#38-бисероплетение) | v9.0 | Векторная семантика крючка |
| TD-PT-5 | [§6](./pattern-tracker-v8.0.md#6-infrastructure-room-v5) | v7.2 | Overlap операций на уровне триггера БД |
| TD-PT-6 | [§9](./pattern-tracker-v8.0.md#9-миграция-4--5--rollback) | v7.2 | Zip-бэкап с изображениями |
| TD-PT-7 | [§6](./pattern-tracker-v8.0.md#6-infrastructure-room-v5) | v7.2 | Иконки-файлы для кастомных символов |
| TD-PT-8 | [§6](./pattern-tracker-v8.0.md#6-infrastructure-room-v5) | v8 | JIS-контент-пак (Nihon Vogue) |
| TD-PT-9 | [§3.8](./pattern-tracker-v8.0.md#38-бисероплетение) | v9.0 | Семантика бисероплетения (peyote, brick, RAW и др.) |
| TD-PT-10 | [§8](./pattern-tracker-v8.0.md#8-accessibility) | v8 | Интеграция с Ravelry |
| TD-PT-11 | [§8](./pattern-tracker-v8.0.md#8-accessibility) | v9 | Wear OS и голосовое управление |
| TD-PT-12 | [§10](./pattern-tracker-v8.0.md#10-монетизация) | После v8.0 | Аналитика premium-конверсии |
| TD-PT-13 | [§10](./pattern-tracker-v8.0.md#10-монетизация) | TBD | RU-платежи (вне GP Billing) |
| TD-PT-15 | [§10](./pattern-tracker-v8.0.md#10-монетизация) | Закрыт | Рекламы не будет: решение владельца 24 от 26.12.2026 |
| TD-PT-16 | [HANDOVER §3.1](../../HANDOVER.md) | Заблокировано редактором раппортов | Двойная вибрация на завершении раппорта (решение 18) |

## Техдолг по ревью сессии 18.10.2026

### P1

| Место | Проблема | План |
|---|---|---|
| ProjectDao / SessionDao | `incrementProjectTotals` продублирован в двух DAO | Свести к одному (делегирование или единственное место) |
| TimerContract | ~~`ShowError(0)`~~ | **Закрыто 25.12.2026:** `require` в эффекте. |
| AddProjectViewModel | ~~generic/захардкоженные ошибки~~ | **Закрыто 25.12.2026:** строки в ресурсах, `ShowError` показывается (раньше экран его игнорировал). |

### P3

Пусто после сессии 31.10.2026. Открытые P3 — в секции «Открытые P3 после 7f-B/7f-C (ноябрь 2026)».

### P2

| Место | Проблема | План |
|---|---|---|
| TimerScreen.kt | ~~«Нет проектов» без действия~~ | **Закрыто 25.12.2026:** кнопка «К списку проектов». |
| TimerScreen.kt | `formatTime` использует `Locale.US` — неочевидно для RU-локали | `Locale.ROOT` или комментарий, почему US |

- [x] **P1 (Pattern Editor, rowSpan):** Поддержка вертикальных спанов — **Закрыто 15.11.2026.** `PatternOperation` разделен на `columnSpanOverride` и `rowSpanOverride`. Обновлены мапперы, SQL (`PatternDao.updateOperation`), UI (`EditOperationDialog`). Canvas использует двухпроходный рендер (Z-index). Тест: `PatternOperationMappersTest` (round-trip DTO) + фикстура `aran_with_bobbles.json`.
- [ ] **P3**: Перемещение ряда использует временный номер `Int.MAX_VALUE` (`TEMP_ROW_NUMBER`) для обхода `UNIQUE(pattern_id, row_number)` при сдвиге. Альтернатива: `MAX(row_number) + 1` или удаление+вставка. Текущий вариант быстрый и работает, но магическое число.

- [x] **P3**: `ownerPatternId` в `Symbol` — это `Long?`, а не `PatternId?`. Символы нельзя проверить на принадлежность схеме через VO. Нужно будет отрефакторить при внедрении `PatternId` во все места. **Закрыт 02.11.2026** (P2-1).

- [ ] **P3**: Правило D (`stitch > 0 → row IS NOT NULL`) дублируется в двух SQL-константах (`CREATE_TRIGGER_PROGRESS_INSERT_V8`, `CREATE_TRIGGER_PROGRESS_UPDATE_V8`). При изменении правила нужно править оба. Причина — SQLite не поддерживает `INSERT OR UPDATE` в одном триггере.
- [x] **P2:** D-инвариант проверяется в `Project.markRow`. **Проверено/закрыто 25.12.2026.**

- [x] **P3**: Альтернативный вход для accessibility — иконка `List` в `TopAppBar` PatternEditorScreen (список всех операций для пользователей, которым недоступен long-press). Нужна для WCAG 2.1 (2.5.1 Pointer Gestures). Отложено до 7f-D-6+. **Закрыто 25.12.2026.**

- [x] **P2**: `PatternEditorViewModelTest` — LargeClass (338 строк, >300). Разбить на `PatternEditorViewModelTest` (базовые) + `PatternEditorViewModelEditingTest` (6 новых кейсов 7f-D-6). После 7f-D-8. **Закрыт 05.11.2026** (разбит на 3 файла).

- [x] **P3:** `Pair`/`Triple` в сигнатурах `app/src/main` нет. **Проверено 25.12.2026.**

- [x] **P3**: Настройки DataStore (`THEME_MODE`, `NOTIFICATIONS_ENABLED`, `LEGEND_ADD_BUTTON_VISIBLE`) не попадают в `ExportDataDto` (backup v1.2). При импорте на новом устройстве пользователь получает defaults. Решение: включить SettingsKeys в backup v1.3 (или отдельный файл). Не блокер — defaults разумны. **Закрыто 25.12.2026** (бэкап 1.4, `BackupPreferences`).

## Открытые P1 после 7f-D (ревью 02.11.2026)

По результатам глубокого код-ревью серии 7f-D (11 коммитов, `90172d6..ab76eb6`). P0 — нет. Новые P1-нумерация — буквы (чтобы не путать с закрытыми `P1 #1..#8`).

### P1-A. `PatternEditorUseCases` — God Bag (10 полей) — **закрыт 02.11.2026**

**Файл:** `presentation/feature_pattern_editor/PatternEditorUseCases.kt` (удалён)
**Факт:** в 7f-D-6 → 8 полей, в 7f-D-7 → **10 полей** (`getPatternById`, `getAllPatternSummaries`, `addPatternOperation`, `deleteOperation`, `createPattern`, `updatePatternOperation`, `updatePatternRowNumber`, `deletePatternRow`, `addSymbol`, `deleteSymbol`).

**Проблема:**
- **SRP:** группа отвечает за **всё** — чтение, операции, ряды, символы. Одна причина изменения → любая фича Pattern Editor.
- **ISP:** `PatternEditorViewModel` зависит от **всех 10**, даже если использует 2–3.
- **Рост:** каждый новый UseCase → +1 поле. Через 2 фичи → 15–20 полей. God Bag.

**Решение (закрыто 02.11.2026):** разбито на 4 группы + PlatformDeps:
- `PatternEditorPatternUseCases` — `getPatternById`, `getAllPatternSummaries`, `createPattern` (жизненный цикл Pattern).
- `PatternEditorOperationUseCases` — `addPatternOperation`, `updatePatternOperation`, `deleteOperation` (операции в рядах).
- `PatternEditorRowUseCases` — `updatePatternRowNumber`, `deletePatternRow` (ряды).
- `PatternEditorSymbolUseCases` — `addSymbol`, `deleteSymbol` (легенда).
- `PatternEditorPlatformDeps` — `settingsRepository`, `savedStateHandle` (платформенные).

VM: 4 группы + PlatformDeps = **5 параметров** (порог 6, `@Suppress("LongParameterList")` **не нужен**). God Bag устранён.

**Факт:** коммит `refactor(presentation): split PatternEditorUseCases into 4 groups (P1-A)`.

### P1-B. `ProgressService` — 9 методов, 2 ответственности — **закрыт 02.11.2026**

**Файл:** `domain/service/ProgressService.kt`
**Факт:** `markRow`, `markNextRow`, `addRow`, `validateMembership`, `updateProgress`, `selectNextRow`, `pickNextRow`, `findAndAdvance`, `markSelectedRow` — **9 методов**, 2 сценария.
**Проблема:** SRP нарушен. Правка «отметить ряд» рискует сломать «следующий ряд».
**Решение (закрыто 02.11.2026):** `RowMarkService` (markRow + addRow + validateMembership + updateProgress) + `NextRowService` (markNextRow + selectNextRow + pickNextRow + pickFromNonEmpty + findAndAdvance + markSelectedRow). Композиция: `NextRowService` инжектит `RowMarkService` (DRY, markSelectedRow делегирует).
**Факт:** `refactor(domain): split ProgressService into RowMarkService + NextRowService (P1-B)`.

### P1-C. `TimerViewModel` — 6 deps + `@Suppress` — **закрыт 02.11.2026**

**Файл:** `presentation/feature_timer/TimerViewModel.kt`
**Факт:** `timerManager`, `saveSessionService`, `getAllProjectsService`, `markNextRowUseCase`, `permissionChecker`, `savedStateHandle` — **6 параметров** (равенство threshold=6 → detekt валит без `@Suppress`).
**Проблема:** God Object. `@Suppress` — маркер долга.
**Решение:** `RowProgressCoordinator` (markNext + state), `TimerSessionCoordinator` (start/pause/reset/save). VM → 3 deps.
**Оценка:** ~2 ч. Коммит `refactor(presentation): decompose TimerViewModel`.

### P1-D. `Session` VO не мигрированы — **закрыт 02.11.2026**

**Файл:** `domain/entity/Session.kt`
**Факт:** `id: Long`, `projectId: Long`, `rowCount: Int` — примитивы. VO (`SessionId`, `ProjectId`, `RowCount`) **существуют**, но не используются в `Session`.
**Проблема:** primitive obsession, P2 аудита Grok #9.
**Решение (закрыто 02.11.2026):** `SessionId` VO создан. `Session.id: SessionId`, `projectId: ProjectId`, `rowCount: RowCount`. `SaveSessionParams` — VO. `SessionRepository` на границе VO, `SessionRepositoryImpl` разворачивает в примитивы (`.value`). `DtoMappers` обновлён (`Owner-approved §1.1`). Миграции не нужны.
**Факт:** `refactor(domain): Session — VO migration (P1-D)`.

### P1-E. `Project.id: Long` — не VO — **закрыт 02.11.2026**

**Факт:** `refactor(domain): Project — VO migration (P1-E)`.

**Файл:** `domain/entity/Project.kt`
**Факт:** `id: Long = 0L` при существующем `ProjectId` VO. `GetProjectByIdService` / `DeleteProjectService` принимают `Long`.
**Проблема:** P2 аудита Grok #10. Асимметрия: `Pattern.id: PatternId`, `Project.id: Long`.
**Решение:** `Project.id: ProjectId`, `ProjectRepository.getProjectById(id: ProjectId)`, `DeleteProjectService(ProjectId)`. Миграции **не нужны**.
**Оценка:** ~1 ч. Коммит `refactor(domain): Project.id — ProjectId VO`.

### P2 после 7f-D

- [x] **P2-1:** `Symbol.ownerPatternId: Long?` → `PatternId?` — **закрыт 02.11.2026**. **Факт:** `refactor(domain): Symbol.ownerPatternId — VO migration (P2-1)`.
- [x] **P2-4:** D-инвариант (`stitch > 0 → row IS NOT NULL`) — **закрыт 04.11.2026**. Domain-проверка в `Project.markRow` (`RowMarkService` не тронут — пишет `ZERO`, проверка там недостижима, §11.7). Defense-in-depth к триггеру v8. **Факт:** `refactor(domain): D-инвариант в Project.markRow (P2-4)`.
- [x] **P2-5:** `PatternRepositoryImpl.TEMP_ROW_NUMBER = 999_999` → `Int.MAX_VALUE` — **закрыт 02.11.2026**. Файл — `PatternRepositoryImpl.kt:398`, не `UpdatePatternRowNumberService` (неточность §24). **Факт:** `refactor(data): TEMP_ROW_NUMBER = Int.MAX_VALUE (P2-5)`.
- **P2-7:** Большие коммиты (`84b3b65` 969 additions, `158add4` 672, `ab76eb6` 736) — нарушение атомарности. Правило: ≤300 строк. Процессный урок.

**Итого P1-долг:** ~10 ч, 5-6 атомарных коммитов. **Не новая фича.**


## Per-stitch tracking (P3) — закрыт 08.11.2026

- [x] **P3 (TD-PT-3, feature):** Глобальный счётчик петель на экране таймера. `UpdateStitchUseCase` (D-инвариант: `currentPatternRowId != null` → иначе `ValidationError`), `ProjectProgressCoordinator.updateStitch`, `TimerContract.currentStitch` + `IncrementStitch`/`DecrementStitch`, UI блок `+1/-1` в `TimerScreen` (только при `currentPatternRowId != null`). Запись через `ProjectRepository.updateProjectProgress(..., currentStitch)`. Триггер D (`stitch > 0 → row IS NOT NULL`) уже в v8. **Факт:** `feat(timer): global stitch counter (P3 per-stitch tracking)`.

## 3NF — отказ от денормализации currentRowNumber (P2) — закрыт 09.11.2026

- [x] **P2 (DB/DDD, 3NF):** `projects.current_row_number` удалена (миграция v9→v10). Поле было транзитивной зависимостью: `currentRowNumber` derived от `current_pattern_row_id` через `pattern_rows.row_number`. §11.2 считал это «примером правильной денормализации» — ошибка (профилирования не было, единственный потребитель — badge). Теперь: `LEFT JOIN pattern_rows` в `ProjectDao.getAllProjectsFlow`/`getAllProjects`/`getProjectById`, маппер `ProjectWithCurrentRowNumber.toDomain`, `Project.currentRowNumber` остаётся в Domain как derived (UI не меняется). Триггеры B и C сняты (инвариант не существует физически), A и D сохранены. `onCreate` переведён на `CREATE_PROJECTS_V10`. Это открывает D&D-reorder: bulk-shift `pattern_rows.row_number` без второго writer-а на `projects`. Факт: `refactor(data): 3NF — drop current_row_number (P2)`.

## Backup DTO 1.3 — currentRowNumber удалён (P2) — закрыт 10.11.2026

- [x] **P2 (Backup/3NF):** `ProjectDto.currentRowNumber` удалён (формат бэкапа 1.2 → 1.3). Поле было денормализацией, устранённой в v10 (`f989e0a`). При импорте 1.2 и старше Gson игнорирует `"currentRowNumber"`, `DtoMappers.ProjectDto.toDomain` выставляет `currentRowNumber = RowCount.ZERO`; реальное значение восстанавливается через `LEFT JOIN pattern_rows` при первом чтении из БД. `DataImporterImpl.withoutPatternLink()` упрощён (`currentRowNumber = 0` убран, поле исчезло). Тесты: `DtoMappersTest.currentVersion_isOneThree`, `DataExporterImplTest.exportToWritesJSONVersion13WithProjectsSessionsAndPatternTables`, `DataImporterImplTest` (импорт 1.2 с `"currentRowNumber": 4` → 0, обратная совместимость). Факт: `feat(backup): DTO 1.3 — drop currentRowNumber (P2)`.

## Аудит архитектуры (10.11.2026)

- [x] **P1 (Clean Arch):** Парсинг текста исключения в `DataImporterImpl`. **Закрыто 10.11.2026.** Заменено на типизированное `InvalidBackupOperationsException` в Data-слое (`BackupRepositoryImpl`). `DataImporterImpl` ловит его без парсинга строк.
- [x] **P1 (i18n):** Хардкод русского текста в `AppError` — **закрыт 11.11.2026**. Введён `ErrorCode` (enum) в `AppError`. Domain/Data возвращают только код, технические детали — в `details`. В Presentation добавлен `ErrorMapper` (`ErrorCode` → `@StringRes`). Русские тексты удалены из Domain/Data, все строки для UI — в `strings.xml`. Тесты обновлены на проверку `error.code`.
- [x] **P1 (bug):** Экспорт SVG/PDF (поток закрывался через use до записи). **[Закрыто 16.11.2026]**
- [x] **P1 (bug):** Туториал редактора показывался каждый раз (два collect в одном launch). **[Закрыто 16.11.2026]**
- [x] **P1 (SRP):** `AppDatabase` — 45 строк, миграции и callback вынесены. **Проверено/закрыто 25.12.2026.**
- [x] **P2 (DDD/VO):** `BackupRepository` использует `Pair<Long, T>` — **закрыт 11.11.2026**. Созданы `PatternRowWithId(patternId: PatternId, row: PatternRow)` и `PatternRepeatWithId(patternId: PatternId, repeat: PatternRepeat)`. `BackupRepository` (и `ExportContext`) переведены на эти типы. Обновлены `BackupRepositoryImpl`, `DataExporterImpl`, `DataImporterImpl`.
- [x] **P2 (DIP):** Gson внутри `DataImporterImpl`/`DataExporterImpl` — **закрыт 11.11.2026**. Создан интерфейс `BackupJsonParser` (Data). Реализация `GsonBackupParser` инкапсулирует Gson. `DataImporterImpl` и `DataExporterImpl` зависят только от интерфейса, Application-слой больше не знает про Gson.
- [ ] **P3 (Kotlin):** `SnapshotContext` в `BackupRepositoryImpl` остаётся `inner`: использует DAO внешнего класса, наружу не передаётся. Не стоит переделки.

## Глобальные выводы Большого код-ревью (10.11.2026)

### DDD / Domain
- [x] **P2 (DDD):** `Pattern` — God Aggregate (13+ полей). Разделить на `PatternMetadata`, `PatternCalibration`, `PatternContent`. **Закрыто 25.12.2026.**
- [x] **P2 (DDD):** `Project` — God Aggregate. Смешаны прогресс, метаданные и sync. Кандидат на разделение. **Закрыто 25.12.2026.**
- [x] **Снято 27.12.2026** (ряд живёт только внутри `Pattern`, свой id схемы ему не нужен): **P3 (DDD):** `PatternRow` без `patternId` — утечка границ агрегата в Data-слой (метод `getOperationsForRow`, из-за которого пункт заведён, удалён 25.12.2026; он требовал оба id).

### Presentation / Android
- [x] **P2 (SRP):** `PatternEditorViewModel` — God State (15+ полей), `@Suppress("LargeClass")`, `TODO(P2)` без issue. **Закрыто 25.12.2026:** `State` из трёх частей, история вынесена в `OperationHistoryEditor`, `@Suppress` и `TODO` нет.
- [x] **P2 (Bug):** `TimerViewModel.combine` — race condition — **Закрыто 11.11.2026:** `combine` больше не читает `_state.value` и не делает `_state.value = it`; только `_state.update { current -> current.copy(elapsedTime, status, startTimestamp) }`. CAS по контракту `MutableStateFlow`, конкурентные `onIntent`-апдейты не затираются.
- [x] **P2 (Compose):** конфликт жестов `PatternCanvas` тестами не воспроизведён (тап, долгий тап, панорама, тап после панорамы). Расчёт клетки и отрисовка вынесены в `CanvasGeometry` и `PatternCanvasDrawing`. **Закрыто 25.12.2026.** Pinch-zoom на устройстве не проверялся.
- [x] **P2 (QA):** Compose-тесты основных экранов и sheet-ов есть (25.12.2026). Без тестов: статистика, настройки, `EditOperationDialog`, `PatternCanvas`.
- [x] **P3 (UX):** `CreatePatternDialog` не прокручивался. **Закрыто 25.12.2026** (`verticalScroll`, тест `performScrollTo`).

### Стратегия / CTO / PM / SMM
- [x] **P1 (bug):** Экспорт SVG/PDF (поток закрывался через use до записи). **[Закрыто 16.11.2026]**
- [x] **P1 (bug):** Туториал редактора показывался каждый раз (два collect в одном launch). **[Закрыто 16.11.2026]**
- [x] **P1 (Strategy):** Scope Creep. Pattern Editor (v1.1) вытеснил Sync (v1.0). Нужен пересмотр приоритетов. **Решено 25.12.2026:** приоритет — Sync, в редакторе только исправления.
- [x] **P1 (bug):** Экспорт SVG/PDF (поток закрывался через use до записи). **[Закрыто 16.11.2026]**
- [x] **P1 (bug):** Туториал редактора показывался каждый раз (два collect в одном launch). **[Закрыто 16.11.2026]**
- [x] **P1 (SMM):** Package name `com.knittrackk.app` ≠ бренд `KnitTrack`. Блокер для Google Play (переименование до релиза). **Закрыт 15.11.2026** (`43c2f52`: пакет и applicationId теперь `com.knittrack.app`).
- [x] **P2 (CTO):** Нет Crashlytics / remote-сбора крэшей. **(Закрыто 15.11.2026: подключен Firebase Crashlytics, BoM 33.7.0)**
- [ ] **P2 (CTO):** Нет benchmark-тестов (производительность JOIN на Canvas не измерена).
- [ ] **P2 (SMM):** Нет скриншотов и описания для Google Play.
- [x] **P2 (PM):** Нет Acceptance Criteria для D&D-reorder рядов. **Закрыто 26.12.2026:** критерии в HANDOVER §3.1, перенос отменяется и доступен из TalkBack.
- [ ] **P3 (PM):** Нет метрик успеха (DAU/MAU, Retention).

### QA
- [x] **P2 (QA):** полный путь миграций v5..v9 → v10. **Закрыто 25.12.2026** (`MigrationFullPathTest`).
- [x] **P2 (QA):** `ProjectRepositoryImplRoomTest` дополнен (`getAllProjects`, `rowId = null`). **Закрыто 25.12.2026.**

## Архитектурные рекомендации (08.11.2026)

- [x] (дубль) `PatternDirection` OCP — закрыт.
- [x] **P2 (Clean Arch):** `Result<T>` без комбинаторов (`map`, `fold`, `onError`). — **Закрыто 10.11.2026 (`1bd767f`):** добавлены комбинаторы, применены в сервисах.
- [x] **P3 (QA):** Инфраструктура Compose-тестов. **Закрыт 19.12.2026:** `ComposeUiTestBase` (Robolectric + `createComposeRule`, `ComponentActivity` регистрируется правилом, без `ui-test-manifest`), эталон — `EmptyStateViewTest`. Покрытие экранов — отдельные пункты.

## Открытые P3 после сессии 07.11.2026

- [x] (дубль) SQL триггеров раппорта. **Проверено/закрыто 25.12.2026.**
- [x] **P3 (LIN/DBA):** Оптимизация UPDATE-триггера. Добавить `WHEN OLD.repeat_code != NEW.repeat_code` в `trg_repeat_code_check_update`, чтобы не делать 3-way JOIN при каждом UPDATE операции (даже если цвет/символ не меняются). **Закрыто 25.12.2026 (миграция v11).**
- [x] **P3 (AND):** Защита от забытых миграций в `DatabaseModule` — **закрыт 07.11.2026**. Интеграционный тест `DatabaseModuleMigrationsTest.provideAppDatabaseMigratesFromPreviousVersion`: создаёт БД на `CURRENT-1`, открывает через production-путь `DatabaseModule.provideAppDatabase`, проверяет `version == CURRENT`. Reflection на `@Database.version` недоступен (аннотация `CLASS` retention), поэтому `CURRENT_DB_VERSION` hardcoded в тесте — при bump version обновлять константу.
- [x] **P3 (QA):** Тест на `Channel` без потери событий — **закрыт 08.11.2026**. 3 теста в `SettingsViewModelTest`: (а) guard `isExporting` не запускает второй `exportDataService`, (б) два последовательных `RequestExport` дают 2 `ExportSuccess` (Channel не теряет повторный эмит), (в) `RequestExport` + `ImportData` параллельно — оба эффекта доходят. Паттерн: `CompletableDeferred` для suspend `coAnswers` + `effect.take(N).toList()`.
- [x] **P3 (UX):** Контекстная логика показа туториала — **закрыт 08.11.2026**. Решение: не угадывать «контекст» (по отзывам на KnitCompanion — пользователи не хотят автоматики, хотят доступ к помощи в любой момент). Иконка `?` (`Icons.Default.Help`) в `TopAppBar` `PatternEditorScreen` → `Intent.ShowEditTutorial`. `State.tutorialManuallyRequested` защищает ручной показ от затирания следующим эмитом `editTutorialShownFlow`. `DismissEditTutorial` сбрасывает флаг + `setEditTutorialShown(true)`. 2 теста: `showEditTutorialManually_overridesStoredFlag`, `dismissEditTutorial_resetsManualFlag`.
- [x] **P3 (UX):** Drag-and-drop для перемещения ряда — **Закрыто 15.11.2026.** Реализовано через библиотеку `Reorderable` (иконка `DragHandle` на `FilterChip`). При drop вызывается `Intent.UpdateRowNumber`.
- [x] **P3 (Accessibility):** Иконка `List` в `TopAppBar` `PatternEditorScreen` как альтернатива long-press (WCAG 2.1, 2.5.1 Pointer Gestures). **Закрыто 25.12.2026.**
- [ ] **P3 (Performance):** Lazy-load операций на Canvas. Сейчас `getPatternById` грузит все операции всех рядов.

## Ревью сессии 11.11.2026 (Архитектурные долги)

- [x] **P1 (Android/UI):** Интеграция `ErrorMapper` в UI. Сейчас ViewModels отправляют generic `R.string.error_unknown`, игнорируя специфичные `ErrorCode`. Нужно научить ViewModels маппить `Result.Error(AppError)` через `ErrorMapper.map(error.code)` перед отправкой в Effect. — **Закрыто 11.11.2026:** ViewModels (PatternEditor, Timer) маппят `ErrorMapper.map(error.code)`; тесты ассертят через `ErrorMapper.map`.
- [x] **P2 (Clean Arch):** `ErrorMapper` — `object`, завязанный на Android `R.string`. — **Закрыто 11.11.2026:** введён `ErrorStringProvider` (interface, `core/common`) + `AndroidErrorStringProvider` (Data). ViewModels и `PatternEditorPlatformDeps` зависят от интерфейса. `ErrorMapper` остался внутри Data-реализации. KMP/Wear-путь (Compose-extension) — при реальной миграции. **Пересмотрено 28.12.2026:** интерфейс и реализация только передавали вызов, их нет; `ErrorMapper` живёт в `presentation/common`.
- [x] **P2 (DDD/SRP):** `AppDatabaseMigrations` — God File — **Закрыто 11.11.2026:** выяснено, что `d47ffb3` не завершён — в `AppDatabase.kt` оставался мёртвый дубль миграций (596 строк из 644). Дубль удалён; `AppDatabase.kt` = 44 строки (только `@Database` + DAO). `AppDatabaseMigrations` = 434 строки — приемлемо: каждая миграция изолирована в `object : Migration`. Дробление на `MigrationNToM.kt` отложено до реального роста.
- [x] **P2 (Kotlin/ISP):** `BackupImportVisitor` и `BackupExportSource` — интерфейсы с 8 методами. Это не совсем Kotlin-way и нарушает ISP. Переделать в `data class` с лямбдами (по аналогии с `PatternEditorCallbacks`) или разбить на более мелкие интерфейсы. **Решено 25.12.2026:** остаются интерфейсами.
- [x] **P2 (Clean Arch):** Extension `ProjectDto.withoutPatternLink()` — **закрыт 11.11.2026**. Перенесен из `DataImporterImpl` в `DtoMappers.kt` (Data-слой) с добавлением KDoc.
- [x] **P3 (Code Quality):** Detekt Baseline (`baseline.xml`, 64 KB) скрывает старый долг по KDoc. Постепенно вычищать baseline: удалять игнорируемые файлы из XML и дописывать KDoc при касании этих файлов. **Закрыто 25.12.2026:** baseline пуст.

- [x] **P2 (Clean Arch):** `BaseFlowUseCase` — `e as? Exception ?: Exception(e)`. — **Закрыто 15.11.2026:** `AppErrorMapper` принимает `Throwable`, каст убран.

## Ревью 11.11.2026 — Полная таксономия схем (Консилиум)

**Контекст:** Анализ конкурентов (Stitchmastery, KnitCompanion, Pattern Keeper, Crochet Chart, Pattern Weaver) и стандартов (Craft Yarn Council, JIS) выявил: текущая модель `Pattern` покрывает **только прямоугольные символьные схемы** (GridLayout). Для полноты продукта нужна систематизация всех типов схем, форматов и бисерных техник.

### 1. Типы схем (по геометрии)

| Тип | Пример | Поддержка | Приоритет |
|---|---|---|---|
| Прямоугольная (Grid) | Спицы, крючок, filet, пиксельные | ⚠️ Частично (нет rowSpan, colorwork UI) | — |
| Радиальная (Radial) | Круговое вязание, спираль | ❌ Нет (нужен ChartLayout) | P2 |
| Смещённая (Offset) | Бисер: пейот, кирпич | ❌ Нет (нужен OffsetGridLayout) | P3 |
| Диагональная (C2C) | Corner-to-Corner крючком | ❌ Нет | P3 |
| Свободная (Freeform) | Ирландское кружево, фриформ | ❌ Нет (YAGNI) | — |

### 2. Типы схем (по содержимому)

| Тип | Что важно | Поддержка | Приоритет |
|---|---|---|---|
| Символьная | K, P, O, K2tog и т.д. | ⚠️ 6 символов, нужно 100+ | P2 |
| Цветная (Colorwork) | Fair Isle, Intarsia | ⚠️ colorHex есть, UI нет | P2 |
| Косы/Араны | Перекрещивания, шишечки, листья | ⚠️ Косы-сетки работают, шишечки — нет | P1 |
| Ажурная (Lace) | Накиды, убавки | ✅ Работает | — |
| Бриошь (Brioche) | Двухцветные, спец-символы | ❌ Нет | P3 |
| Тунисское (Tunisian) | TSS, TKS, TPS (70+ символов) | ❌ Нет | P3 |
| Энтрелак (Entrelac) | Вязание квадратами | ❌ Нет | P3 |

### 3. Бисероплетение

| Техника | Геометрия | Поддержка | Приоритет |
|---|---|---|---|
| Пейот (Peyote) | Смещённая сетка | ❌ Нет | P3 |
| Кирпичный (Brick) | Смещённая сетка (поворот) | ❌ Нет | P3 |
| Станок (Loom) | Прямоугольная сетка | ⚠️ Технически возможно, UI нет | P3 |
| Ндебеле (Herringbone) | Смещённая сетка | ❌ Нет | P3 |
| Сетка (Netting) | Радиальная/диагональная | ❌ Нет | P3 |

### 4. Форматы (импорт/экспорт)

| Формат | Назначение | Поддержка | Приоритет |
|---|---|---|---|
| PDF | Pattern Keeper, печать | ❌ Нет | **P1** |
| SVG | Векторный экспорт | ✅ Да (`24c4099`) | — |
| PNG | Растровый экспорт | ❌ Нет | P2 |
| .knt2 | Stitchmastery | ❌ Нет | P3 (миграция) |
| .PAT / .OXS / .XSD | Pattern Keeper / Stitchmate | ❌ Нет | P3 (миграция) |

### 5. Архитектурный задел (SOLID + DDD)

**Проблема (OCP):** `Pattern` и `PatternCanvas` жёстко завязаны на прямоугольную 
сетку. Добавление радиальной или смещённой схемы потребует переписывания.

**Решение (P2, не блокер v1.0):**

1. Domain: `sealed class ChartLayout`:
   - `GridLayout(rows, columns)` — текущая, единственная реализация сейчас.
   - `RadialLayout(center, radius, rings)` — круговое вязание.
   - `OffsetGridLayout(staggerAxis, staggerAmount)` — бисер (пейот, кирпич).
2. Domain: `Pattern.layout: ChartLayout`. Инварианты операций (позиция, overlap, 
   bounds) переносятся в методы `ChartLayout` (полиморфизм, OCP).
3. Presentation: `PatternCanvas` — стратегия отрисовки по `layout` 
   (прямоугольная / полярная / смещённая).
4. Data: миграции не нужны — `ChartLayout` сериализуется в JSON 
   (поле `layout_type` + параметры).

**YAGNI-оговорка (§11.7):** `ChartLayout` не создаётся «на будущее». Он вводится 
вместе с первой не-Grid реализацией (P2). До этого `Pattern` остаётся плоским 
(rows + operations + columnStart) — этого достаточно для v1.0.

**Contract-first для родителя:** когда `ChartLayout` будет создан — сначала 
пишутся contract-тесты на родителя (общие инварианты: bounds, position, 
overlap detection, iteration order), затем для каждой реализации 
(`RadialLayoutTest`, `OffsetGridLayoutTest`). Это гарантирует, что все типы 
схем ведут себя согласованно на уровне Domain.

### 6. Приоритеты (итог Консилиума)

| Приоритет | Задача | Почему |
|---|---|---|
| P1 | `rowSpan` (вертикальные символы) | Шишечки, листья, японские араны. Без этого Pattern Editor неполный. |
| P1 | Экспорт PDF | Без PDF нет конкуренции с Pattern Keeper. (SVG закрыт 15.11.2026) |
| P2 | Библиотека символов (100+) | Сейчас 6 символов, стандарт (Craft Yarn Council, JIS) — 100+. |
| P2 | Colorwork UI (цвет на клетку) | Fair Isle / Intarsia — большой сегмент. |
| P2 | `ChartLayout` (radial, offset) | Круговое вязание — стандарт. |
| P3 | Бисер (пейот, кирпич, станок) | Отдельный домен, требует `OffsetGridLayout`. |
| P3 | Импорт .knt2 / .PAT / .OXS | Миграция пользователей с десктопа. |

### 7. Тесты (QA)

**Сейчас (P1, текущая модель `GridLayout`):**
- [ ] `PatternOperationMappersTest`: round-trip `OperationSpan(col, row)` — 
      `rowSpanOverride` не теряется.
- [x] `PatternRepositoryImplRoomTest`: round-trip `rowSpan`. **Проверено/закрыто 25.12.2026.**
- [x] `PatternRepositoryImplRoomTest`: round-trip `colorHex`. **Проверено/закрыто 25.12.2026.**
- [x] `PatternRepositoryImplRoomTest`: round-trip `repeatCode`. **Проверено/закрыто 25.12.2026.**
- [ ] `PatternTest`: инварианты агрегата (уже есть база — расширить 
      под новые атрибуты по мере появления).
- [ ] Фикстура `test_assets/aran_with_bobbles.json` — японский аран с 
      `rowSpan = 2-3`.

**При добавлении `ChartLayout` (P2):**
- [ ] Contract-тесты для `ChartLayout` (родитель): bounds, position, 
      overlap detection, iteration order — для ВСЕХ реализаций.
- [ ] `RadialLayoutTest`, `OffsetGridLayoutTest` — конкретные реализации.
- [ ] Фикстуры: `circle.json`, `peyote.json`, `c2c.json`.

**При добавлении Colorwork UI (P2):**
- [ ] `PatternCanvasTest` (Robolectric): отрисовка `colorHex`.
- [ ] Фикстура `fair_isle.json`.

**Compose/Robolectric:** `createComposeRule` в проекте нет (P3 в TECHDEBT). 
`PatternCanvasTest` возможен через Robolectric + симуляцию `PointerInput`, 
либо через `composeTestRule` — решать при старте задачи.

### 8. Ссылки
- Stitchmastery: PDF / SVG / .knt2 (десктоп, $50).
- Crochet Chart: бриошь, тунис (70+ символов).
- Pattern Keeper / Stitchmate: .PAT / .OXS / .XSD.
- Схемы-источники (11.11.2026): японский аран, шарф с косами, кардиган соты — 
  требуют `rowSpan` (шишечки) и/или `colorHex` (colorwork).

- [x] **P3 (infra):** Обновление стека до Kotlin 2 (K2 Compiler). **Закрыто 26.12.2026** (Kotlin 2.4.21). Требует синхронного обновления Compose Compiler, KSP, Hilt и Firebase BoM (до 34+). Несет риски регрессии.
- [ ] **P3 (ci):** Настроить передачу `google-services.json` в CI (решение владельца: секрет репозитория в base64, Crashlytics не отключать; сейчас используется `missingGoogleServicesStrategy = WARN`).
- [x] **P1 (CI):** Добавлен `assembleDebugAndroidTest` в workflow (чтобы androidTest не гнил). **(Закрыто 16.11.2026)** Убран 28.12.2026: папки androidTest больше нет.
- [x] **P1 (targetSdk):** Обновлен до 35, включен `enableEdgeToEdge`, `TimerScreen` обернут в `systemBarsPadding`. **(Закрыто 16.11.2026)**
- [x] **P1 (Canvas):** Добавлена отрисовка глифов символов на Canvas (было: только прямоугольники). **(Закрыто 16.11.2026)**
