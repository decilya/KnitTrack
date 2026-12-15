# HANDOVER — АРХИВ

Закрытые сессии, закрытые P0-блокеры, 7-дневный план (октябрь 2026) и снимки старых «Next/В работе». Вынесено из `HANDOVER.md` при уборке документа; актуальное состояние и план — в `HANDOVER.md` §3. Полная история — `git log --oneline`.

Ссылки вида «§N» внутри архива относятся к старой нумерации `HANDOVER.md` и сохранены как есть.

---


## 13. СОСТОЯНИЕ — P0-БЛОКЕРЫ

### P0-1. PII в логах

**Статус:** ЗАКРЫТ в коммите c96017b.

Файл: data/repository/ProjectRepositoryImpl.kt:92.

Строка Timber.e(e, "addProject failed: name=%s category=%s", project.name.value, project.category) пишет user input в файл на диске. При allowBackup уезжает в Google autobackup.

Fix: убрать project.name.value. Плюс SettingsScreen:300,311 — убрать uri. Плюс TimerForegroundService:237 — проверить. Плюс SaveSessionService:53 — русский на английский.

### P0-2. FileLoggingTree синхронный ввод-вывод

**Статус:** ЗАКРЫТ в коммите 022e94f.

file.appendText блокирует поток. Jank и износ eMMC.

Fix: Channel<LogEntry>(UNLIMITED) плюс consumer на Dispatchers.IO, trySend из log().

### P0-3. Миграция 2 к 3 не прогонялась

**Статус:** Принятый риск (18.10.2026). Instrumented-тест удалён, `2.json` в репозитории нет, эмулятор на AMD GPU крашится (`QEMU2 CPU0 thread`). Восстановить через `2.json` + Robolectric или прогон на USB-устройстве.

connectedDebugAndroidTest не запускался.

Fix: WHPX, reboot, эмулятор Pixel 6 API 33.

PowerShell от админа: Enable-WindowsOptionalFeature -Online -FeatureName HypervisorPlatform -All.

### P0-5. FGS type dataSync неверен

Manifest строка 40 (была): android:foregroundServiceType="dataSync".

**Статус:** ЗАКРЫТ (chore(build) 5aadf5e). dataSync → specialUse, property PROPERTY_SPECIAL_USE_FGS_SUBTYPE добавлен. Обоснование в Play Console — задача TECHDEBT (День 6).

Fix: specialUse с обоснованием в Play Console.

### P0-4. ProGuard — закрыт как не блокер

app/proguard-rules.pro содержит правила для Gson (DTO плюс domain), Coroutines, attributes. isMinifyEnabled = true стоит.

**Статус:** ЗАКРЫТ (chore(build) 5aadf5e). isShrinkResources = true, -keep class com.knittrackk.app.data.local.entity.** { *; } добавлены. assembleRelease успешен (5m 21s, R8 + resource shrink без ошибок).

### P0-6. @Singleton на impl-классах

ProjectRepositoryImpl.kt:32 и SessionRepositoryImpl.kt:31 были аннотированы @Singleton.

Правило 4.5.4: scope на @Binds, не на impl. RepositoryModule уже ставил @Singleton на @Binds — двойной scope.

**Статус:** ЗАКРЫТ (refactor(di), 16.10.2026). @Singleton и import javax.inject.Singleton сняты с обоих impl-классов. Скоуп остался только на @Binds в RepositoryModule.

---

## 15. ЗАКРЫТО В СЕССИЯХ

Полная история — `git log --oneline`. Сводка по сессиям; диапазоны
`<A>..<B>` пригодны для `git log <A>..<B>` в терминале. Одиночный
хэш — сессия из одного коммита.

Подготовка (спринты 2b-1...2d, docs-работа, fix check_standards) — 2f91e72..7f4ebf3:
- 2b-1: Result-API Settings/Locale, IoError, ShowError.
- 2b-2: IoError и CancellationException в exporter/importer.
- 2c: ProjectRepository.updateSyncStatus, чистка DAO.
- 2d: FileLoggingTree для release.
- docs(roadmap) — scope v1.0 (be47221).
- docs(readme) — замена черновика (d4f407b).
- docs(architecture) — манифест coding-standards.md (5c57644).
- docs(standards) — coding-standards.md v4.0 + валидатор (13a0384).
- fix check_standards.py (7f4ebf3).

День 1 (detekt, hook, git infrastructure) — c6c9a7a..b3c624a:
- detekt 1.23.7, config/detekt/detekt.yml, baseline.
- pre-commit hook через Windows gradlew.bat (WSL-safe).
- .gitattributes, HANDOVER.md в репозитории.

День 2 (PII, backup rules) — c96017b:
- PII redaction: ProjectRepositoryImpl, SettingsScreen, SaveSessionService.
- backup_rules.xml, data_extraction_rules.xml, манифест.

День 3 (FileLoggingTree) — 022e94f:
- Channel-based FileLoggingTree, consumer на Dispatchers.IO.
- log_doesNotBlockCaller — реальный регрессионный тест.

День 4 (release, DI, locale, DomainLayerTest, docs-fixes) — 5aadf5e..6a9c737:
- release-readiness: isShrinkResources, Room entity keep, FGS specialUse.
- Снятие @Singleton с impl-репозиториев.
- LocaleManager -> LocaleService (9 файлов, git mv).
- DomainLayerTest (архитектурный тест domain/).
- README.md (EN), README.ru.md (RU).
- Документация: fix placeholder в разделе 15, fix 21.5,
  синхронизация расхождений после Дня 4.

День 6 — разбиение стандартов, Provider-модель, TECHDEBT.md:
- Созданы STANDARDS.md, TECHDEBT.md, CONTRIBUTING.md.
- coding-standards.md переименован в PHILOSOPHY.md.
- Скрипт check_standards.py в архиве.
- ROADMAP.md: добавлен Gateway.

День 5 — Статический анализ миграции 2->3:
- Код MIGRATION_2_3 и Migration2To3Test проверены вручную, ошибок нет.
- Запуск connectedDebugAndroidTest отложен из-за отсутствия устройства (в TECHDEBT).

День 7 — README по папкам, ретроспектива:
- Созданы 10 README.md для ключевых пакетов (core, domain, data, presentation и т.д.).
- Обновлен корневой README.md (добавлены ссылки на документацию).
- TECHDEBT.md дополнен точными путями из код-ревью (System.currentTimeMillis, Manager-суффиксы).

Неделя 2, День 1 — TimeProvider:
- Создан FakeTimeProvider для тестов.
- AddProjectService, ProjectRepositoryImpl, SaveSessionService, SessionRepositoryImpl и DataExporterImpl переведены на TimeProvider.
- Убран default System.currentTimeMillis() из Session.kt.
- Время во всем проекте теперь управляется через TimeProvider (0 прямых вызовов в коде).

Неделя 2, День 2 — Рефакторинг Manager-классов:
- TimerManager -> TimerService.
- AdManager -> AdService.
- PaymentManager -> PaymentService (NoOpPaymentService).
- Все упоминания в DI, тестах и UI обновлены.

Неделя 2, День 3 — AppErrorMapper:
- IOException теперь мапится в IoError (дисковые операции).
- NetworkError удален как мертвый код (вернется на Фазе 3 с Firebase).

Неделя 2, День 4 — Тесты экспорта/импорта:
- Написаны Unit-тесты для DataExporterImpl и DataImporterImpl (3 теста).
- Покрыт сценарий успешной сериализации/десериализации JSON и обработки битого JSON.
- Для мока транзакции Room использован mockkStatic и secondArg.

Неделя 2, День 5 — Исправление P0 из код-ревью:
- BaseUseCase и BaseFlowUseCase теперь пробрасывают CancellationException (structured concurrency).
- NetworkError возвращен с @Deprecated для Фазы 3.
- DataImporterImpl мапит IllegalStateException (битый JSON) в IoError.
- pre-commit hook теперь блокирует коммит при падении сборки (exit 1).
- Detekt LongMethod игнорирует тесты.

Неделя 2, День 6 — Симметрия DI:
- Создан DataImportDependencies (Parameter Object).
- DataImporterImpl сокращен до 2 параметров.

Неделя 2, День 7 — Разделение God Classes:
- Создан интерфейс BackupRepository (domain) и BackupRepositoryImpl (data).
- DataExporterImpl и DataImporterImpl теперь отвечают только за JSON.
- Удалены DataExportDependencies и DataImportDependencies (лишняя абстракция).
- Удален mockkStatic — тесты мокают BackupRepository напрямую.
- Удалены UnusedImports по Detekt.

Неделя 2, День 8 — Правило God Class:
- В STANDARDS.md добавлен раздел 7 «Размеры и God Class» (3 оси диагностики, правило разделения вместо Parameter Object).

Неделя 2, День 9 — закрытие P2/P3 из код-ревью:
- STANDARDS.md раздел 5: правило *AndroidService / *Fgs для платформенных сервисов.
- TimerViewModel.kt: комментарий про elapsedTime переформулирован без литерала System.currentTimeMillis.
- FakeTimeProvider: поля @Volatile (видимость между потоками теста).

Ревизия техдолга (после закрытия P2/P3):
- Добавлены 2 открытых P2 в TECHDEBT.md: Timber в release, ProjectName.DEFAULT.
- ProjectRepository.updateSyncStatus НЕ является техдолгом: реализован (ProjectRepositoryImpl.kt:183) и покрыт 2 тестами (ProjectRepositoryImplTest.kt:178, 194).
- P0-3 (Migration2To3Test на устройстве) — **Принятый риск**.
- Timber в release: FileLoggingTree внедрен в KnitTracApplication. P2 закрыт. Эмулятор не работает (AMD GPU/WSL2 конфликт), прогнан только compile-time (assembleDebugAndroidTest).


---


Неделя 3, шаг 3.1a — Data Layer (8a42566):
- Миграция 3→4: projects += total_rows INTEGER NOT NULL DEFAULT 0, target_row_count INTEGER.
- Бэкфилл total_rows через SUM(row_count) из sessions.
- DAO: ProjectDao.incrementProjectTotals, SessionDao.incrementProjectTotals/decrementProjectTotals (MAX(0)), deleteSessionAndDecrementProjectTotals (@Transaction, throw при 0 rows).
- Robolectric подключён, Migration3To4Test (data-driven бэкфилл), SaveSessionServiceTest.
- Migration2To3Test (instrumented) удалён; 2→3 не покрыта — TECHDEBT.

Неделя 3, шаг 3.1b — UI счётчика (1d47215):
- TimerContract: + targetRowCount, IncrementRow, DecrementRow.
- TimerViewModel: маппинг targetRowCount при SelectProject и обновлении projects, handleIncrementRow / handleDecrementRow.
- TimerScreen: большая кнопка +1 (FAB 96dp, haptic), маленькая -1 (Icons.Remove), LinearProgressIndicator при targetRowCount > 0.

Неделя 3, шаг B — тесты и чистка (560195f):
- 4 теста в TimerViewModelTest: incrementRow_increasesCount, decrementRow_decreasesCount, decrementRow_atZero_staysZero, selectProject_setsTargetRowCount.
- 1 тест в SessionRepositoryImplTest: deleteSessionAndDecrementProjectTotals_returnsNotFoundErrorWhenDaoThrowsNoSuchElement (LIN-8).
- Удалён мёртвый UpdateRowCount (не вызывался ни из UI, ни из тестов).
- KDoc-рефы insertSessionAndIncrementProjectTime -> ...ProjectTotals (3 шт: SessionDao x2, SessionRepositoryImpl x1).
- SessionRepositoryImpl: catch (NoSuchElementException) -> NotFoundError до catch (Exception).
- TECHDEBT: убрана stale ProjectName.DEFAULT, слиты дубликаты Migration 2→3, добавлена секция «Техдолг по ревью 18.10.2026» (P0/P1/P2).

Стандарты — схема тегов (dab25a4):
- STANDARDS.md §8: схема тегов BIZ/LIN/AND/KOT/PROC/TD/DOC + P0/P1/P2, список исторических обозначений.
- CONTRIBUTING.md §Код-ревью: правило §5, ссылка на STANDARDS §8, пометка про PROC.

Неделя 3, шаг 3.1c — ввод targetRowCount (feat(add-project)):
- AddProjectParams += targetRowCount: Int? = null (обратная совместимость).
- AddProjectViewModel: State + targetRowCount / targetRowCountError,
  Intent.UpdateTargetRowCount, валидация negative в onIntent,
  проброс в AddProjectParams.
- AddProjectService: buildProject() обёрнут в try/catch IllegalArgumentException
  -> Result.Error(ValidationError), e.message сохраняется, Domain без Timber
  (HANDOVER 4.5.1), execute -> return when (Result), 2 return (Detekt ReturnCount).
- AddProjectScreen: OutlinedTextField (KeyboardType.Number), isError + supportingText,
  enabled кнопки Save блокируется при state.targetRowCountError != null.
- strings.xml + values-ru/strings.xml: target_row_count.
- AddProjectServiceTest: 4 теста, backticks заменены на camelCase,
  Dispatchers.Unconfined -> UnconfinedTestDispatcher, OptIn ExperimentalCoroutinesApi.

Неделя 3, i18n — полная RU-локализация (feat(i18n)):
- values-ru/strings.xml: 2 → 56 строк (полный перевод всех ключей EN).
- EN 56 = RU 56, ключи совпадают (comm -23 / comm -13 пусто), XML валиден.
- project_rows_count / project_rows_progress добавлены в оба файла
  (подготовка 3.1d — прогресс проекта в ProjectsListScreen).
- app_name = "KnitTrack" (бренд, значение совпадает с EN).
- TD-1 (RU-локализация 1/30) закрыт.

Pre-v7, шаг 3 — Миграция БД v4->v5 и исправление мапперов (feat(data)):
- Созданы новые Entity: PatternEntity, PatternRowEntity, ProjectProgressEntity.
- ProjectEntity: добавлены patternId, currentRowNumber, currentPatternRowId, currentStitch (с ForeignKey).
- AppDatabase: версия 5, написана MIGRATION_4_5 (пересоздание projects и sessions).
- Domain Project: добавлены новые поля.
- ИСПРАВЛЕН КРИТИЧЕСКИЙ БАГ: EntityMappers и DtoMappers теперь сохраняют totalRows и targetRowCount (ранее они терялись).
- Написан Migration4To5Test (Robolectric), проверяющий сохранность сессий и проектов.
- Написан Migration4To5Test (Robolectric), проверяющий сохранность сессий и проектов.

Pre-v7, шаг 7b-fix — ревью adb730b (fix(domain)):
- KDoc: {@code}/{@link} -> Markdown (`...`/[...]) в Pattern.kt.
- Pattern.init: require(rows.map { it.id }.toSet().size == rows.size) —
  защита от дубликатов id в rows (KOT/BIZ).
- +1 тест: create_withDuplicateRowId_throws.
- TECHDEBT: +6 P2 (Symbol.ownerPatternId, Project.patternId, isPositive,
  index.lock, God Class, PatternDirection OCP).

Pre-v7, шаг 7b — Pattern.getDirectionForRow (feat(domain)):
- Pattern.getDirectionForRow(row: PatternRow): PatternDirection.
- Кэш Map<PatternRowId, Int> (lazy, не в equals/hashCode).
- ALTERNATING: чётные индексы (0-based) -> LTR, нечётные -> RTL.
- require(rows.isNotEmpty()).
- +7 тестов (LTR, RTL, ALTERNATING, single row, empty, row not found, same id).
- SOLID P2 в TECHDEBT: Pattern — God Class (7e+), PatternDirection enum (OCP).
- 7-й процессный урок: git commit -m, index.lock.

Pre-v7, шаг 7b-prep (продолжение) — PatternRowId migration (0188029):
- PatternRow.id: Long -> PatternRowId.
- PatternOperation.patternRowId: Long -> PatternRowId.
- PatternRowId.kt + PatternRowIdTest.kt — в коммит (7 тестов).
- PatternRowTest: 3 места, PatternTest: 5 мест — обновлены.
- Конфликт 4.5.8: YAGNI vs SOLID. Выбран SOLID (приоритет 1):
  VO обязателен по STANDARDS §11 п.6 (инвариант + cross-aggregate reference).

Pre-v7, шаг 7b-prep — исправление P1 из ревью 19.10.2026 (fix(domain)):
- Создан PatternId (> 0 для сохранённых, ZERO для новых; create(0) throws,
  createOrDefault(-1) -> ZERO). PatternRowId — в de1d4b0 (7b-prep, P1-3).
- Pattern.id: Long -> PatternId. PatternRowId создан, но PatternRow.id
  остаётся Long — миграция вместе с PatternOperation.patternRowId в 7d
  (согласованное изменение).
- Pattern.init: require(imageScale.isFinite() && > 0), require(
  imageOffsetX/Y.isFinite()). Защита от NaN/Infinity.
- PatternRepeat: .value > 0 заменено на != StitchCount.ZERO / != RowCount.ZERO
  (семантика VO, не внутреннее представление).
- Pattern.kt KDoc: «fork — не добавлять» (усилено).
- Добавлены 4 теста-файла (99336af): PatternIdTest (7), TechniqueTest (6),
  PatternDirectionTest (5). Plus PatternTest + 6 тестов на NaN/Infinity.
  PatternNameTest + 1 тест на синхронизацию MAX_LENGTH с ProjectName.
  PatternRowIdTest (7) — в de1d4b0 (7b-prep, P1-3).
- PatternRowId создан, но не включён в коммит (мёртвый код): миграция
  PatternRow.id -> PatternRowId — в 7d вместе с PatternOperation.patternRowId.

Pre-v7, шаг 7a — Domain-модель схем Pattern Tracker (feat(domain)):
- Созданы 3 enum: Technique, PatternDirection, SymbolCategory
  (SymbolCategory: STANDARD/CUSTOM, без displayName — локализация в Presentation).
- Созданы 4 VO: PatternName (MAX_LENGTH = 100, синхронизирован с ProjectName),
  ColumnStart (0-based, для Canvas), RowNumber (1-based, для UI),
  Span (>= 1).
- Созданы 4 entity: Symbol (data class без репозитория; SymbolRepository — в 7d),
  PatternRepeat (инвариант stitchCount > 0, rowCount > 0), PatternRow (владеет
  operations, init проверяет уникальность columnStart), PatternOperation
  (entity-значение внутри PatternRow, содержит symbol: Symbol, effectiveColumnSpan — getter).
- Создан агрегат Pattern (immutable): init проверяет imageScale > 0, rows
  упорядочен по rowNumber, legend без дубликатов code, repeats без дубликатов code.
  fork — не метод (ForkPatternService в Application).
- Добавлены 8 тестов (PatternName, ColumnStart, RowNumber, Span, SymbolCategory,
  PatternRow, PatternRepeat, Pattern).
- Отклонение от консилиума v3: require(imageScale > 0) добавлен на Фазе 4.
- Открытый P2: backgroundImageUri/offsetX/offsetY/scale — кандидаты на BackgroundImage VO.

Pre-v7, шаг 6 — Value Objects RowCount и StitchCount (feat(domain)):
- Созданы VO RowCount и StitchCount с инвариантом >= 0.
- В Project.kt примитивы заменены на VO, init-блок с require удален.
- Мапперы (Entity и Dto) конвертируют Int <-> VO с createOrDefault.
- AddProjectService, TimerViewModel, ProjectsListViewModel обновлены.
- Тесты (AddProjectServiceTest, ProjectsListViewModelTest, TimerViewModelTest) обновлены.
- Добавлены тесты RowCountTest и StitchCountTest (границы).

Pre-v7, шаг 5 — Таблицы схем и DAO (feat(data)):
- Созданы SymbolEntity, PatternOperationEntity, PatternRepeatEntity.
- Расширен PatternDao (методы для операций).
- MIGRATION_4_5 дополнена созданием новых таблиц.
- Migration4To5Test обновлен (проверка 6 таблиц).

Pre-v7, шаг 1-2 — DTO 1.1 и подготовка сборки (feat(backup)):
- sourceSets.test.assets.srcDir, Coil, чистка дублей зависимостей в build.gradle.kts.
- ExportDataDto.CURRENT_VERSION 1.0 -> 1.1.
- ProjectDto: добавлены patternId, currentRowNumber, currentPatternRowId, currentStitch.
- ExportDataDto: добавлены списки patterns и patternRows.
- Созданы PatternDto и PatternRowDto. Все DTO покрыты KDoc.
- Тесты DtoMappersTest и DataExporterImplTest обновлены под v1.1.

Неделя 3, шаг 3.1d — прогресс проекта в списке (feat(projects)):
- ProjectsContract.ProjectUiModel += totalRows: Int = 0, targetRowCount: Int? = null.
- ProjectsListViewModel: маппинг project.totalRows и project.targetRowCount.
- ProjectsListScreen (ProjectCard): если target > 0 -> Text(project_rows_progress) + LinearProgressIndicator; иначе если totalRows > 0 -> Text(project_rows_count).
- ProjectsListViewModelTest: backticks -> camelCase, expectedUiModel += totalRows/targetRowCount, mockProject += те же поля, новый тест init_mapsNullTargetRowCountForProjectsWithoutTarget.


Сессия 13-15.11.2026 (rowSpan + SVG + BaseFlowUseCase):
- **P1 rowSpan (Фазы 1-3 + QA):** Domain (columnSpanOverride, rowSpanOverride), Data (SQL fix в `PatternDao.updateOperation`, mappers), UI (поле "Height" в `EditOperationDialog`), Canvas (двухпроходный рендер Z-index). QA: фикстура `aran_with_bobbles.json`, round-trip тест. Коммиты `dd2a083`, `9f47a8b`, `f59a605`, `61f76b6`.
- **P2 BaseFlowUseCase:** `AppErrorMapper.map` теперь принимает `Throwable`, костыль `as? Exception ?: Exception(e)` убран. Коммит `6df7a12`.
- **P1 SVG-экспорт:** Domain (`PatternImageExporter`), Data (`SvgPatternRenderer`), UseCase (`ExportPatternSvgUseCase`), UI (SAF `CreateDocument` + кнопка Share). Коммиты `98b941f`, `24c4099`.
- **Docs:** Созданы `AGENTS.md` (правила для ИИ) и `PROJECT_MAP.md` (карта слоев). Обновлен `TECHDEBT.md`.


Сессия 15.11.2026 (D&D reorder):
- **P1 D&D-reorder (UI):** `LazyRow` с `FilterChip` заменён на `ReorderableLazyListState` + `ReorderableItem`. Long-press + drag за иконку `DragHandle`. При drop вызывается `Intent.UpdateRowNumber` (существующий `UpdatePatternRowNumberService`). Haptic feedback на drag start/stop. Зависимость: `sh.calvin.reorderable:reorderable:3.1.0`. Коммит `6555ade`.


Сессия 15.11.2026 (PDF-экспорт):
- **P1 PDF-экспорт:** Domain (`PdfPatternExporter`), Data (`PdfPatternRenderer` на `android.graphics.pdf.PdfDocument`), UseCase (`ExportPatternPdfUseCase`). DI: второй `@Binds` (`bindPdfPatternExporter`), без `@Named` — два узких интерфейса (ISP). UI: `DropdownMenu` SVG/PDF на кнопке Share, второй SAF-launcher `application/pdf`. Тесты: `PdfPatternRendererTest` (smoke `SCHEMA_EMPTY`, без Robolectric) + `ExportPatternPdfUseCaseTest` (Success/Error/поток не закрыт). `PdfPatternRenderer` — integration, см. `TECHDEBT.md` P3.

---

## 16. КОНТЕКСТ ОБСУЖДЕНИЯ (15-16.10.2026)

Попытка ввести стандарты в другом чате: docs/architecture/coding-standards.md v4.0 (535 строк) и scripts/check_standards.py (regex-валидатор).

Проблемы стандартов:

1. Валидатор не работает. Regex без AST даёт false positives. Правильно: detekt.
2. Раздел 4 (Provider) переписан: Provider — ниже Repository.
3. Запрет backtick-тестов — неверное прочтение. Правило: английский, camelCase, backtick при 5 плюс словах.
4. DI-Logger — абстракция при 3 плюс использованиях и тестах.
5. Противоречия: AppErrorMapper, суффиксы, лимит 400 против стандарт 535.
6. Лимиты без оговорок.
7. Чек-лист 15 пунктов разбить на 5 плюс 10.
8. DELETE-идемпотентность — оговорка.

Ключевой сдвиг: 535-строчный стандарт — не защита, а намерение. Защита: компилятор и типы, detekt/ktlint, архитектурные тесты, README по папкам, pre-commit, PHILOSOPHY.md.

Разбиение стандарта на 5 артефактов (День 6):

docs/architecture/PHILOSOPHY.md — около 500 строк — справочник «почему».
docs/architecture/STANDARDS.md — около 60 строк — enforcement.
docs/architecture/TECHDEBT.md — около 40 строк — техдолг.
docs/architecture/CONTRIBUTING.md — около 30 строк — процесс.
detekt.yml — около 100 строк — автоправила.
README по папкам — 5 на 10 — навигация.

coding-standards.md удалить в Дне 6.

---

## 17. ПЛАН НА 7 ДНЕЙ

### День 1 (3 ч). Detekt и pre-commit и инфраструктура. ЗАКРЫТ.

Detekt 1.23.7. Конфиг config/detekt/detekt.yml. Baseline 9 записей.
Rules: LongMethod 30, LargeClass 300, LongParameterList 5, ReturnCount 2, naming, WildcardImport, UnusedImports, UnusedPrivateMember. FunctionNaming игнорирует Composable и Test.
.gitattributes, .gitignore дополнены.
.githooks/pre-commit и git config core.hooksPath .githooks.
Удалены 2 unused import.
Коммит c6c9a7a.

### День 2 (3 ч). PII и backup rules. ЗАКРЫТ.

ProjectRepositoryImpl:92 — убрать project.name.value.
SettingsScreen:300,311 — убрать uri.
TimerForegroundService:237 — проверить.
SaveSessionService:53 — русский на английский.
res/xml/backup_rules.xml и data_extraction_rules.xml.
Манифест: android:dataExtractionRules (API 31 плюс) и android:fullBackupContent (API меньше 31).

Deliverable: fix(privacy) PII redaction и backup rules.

### День 3 (3 ч). FileLoggingTree в Channel. ЗАКРЫТ.

Channel<LogEntry>(UNLIMITED) плюс consumer на Dispatchers.IO.
trySend из log(), close() при остановке.
Адаптировать 5 тестов, плюс 1 новый.

Deliverable: perf(logging) Channel-based FileLoggingTree.

### День 4 (2-2.5 ч). DI, architecture test, LocaleService, release config

Снять @Singleton с ProjectRepositoryImpl:32, SessionRepositoryImpl:31.
AppErrorMapper: заменить NetworkError на IoError (см. п.9 раздела 14 — конфликт маппингов).
LocaleService в LocaleService: 9 файлов.
Архитектурный тест DomainLayerTest — не существует, создать в app/src/test.
ProGuard: isShrinkResources = true, Room entity keep, assembleRelease.
FGS type: AndroidManifest.xml:40, dataSync в specialUse плюс property PROPERTY_SPECIAL_USE_FGS_SUBTYPE.

Deliverable: refactor(di) убрать @Singleton, architecture test, release config.

### День 5 (3 ч). WHPX и миграция 2 к 3. ОТЛОЖЕН (нет USB/эмулятора).

PowerShell от админа: Enable-WindowsOptionalFeature -Online -FeatureName HypervisorPlatform -All.
Reboot. Эмулятор Pixel 6 API 33.
.\gradlew.bat connectedDebugAndroidTest.

Deliverable: test(db) прогон Migration2To3Test.

Fallback: WHPX не ставится — TECHDEBT, перенос.

### День 6 (4-5 ч). Разбиение стандартов, Provider-модель. ЗАКРЫТ.

Шаг 1 (1.5 ч). Раздел 4 coding-standards.md — модель Provider.

Шаг 2 (2.5 ч). Разбиение на 5 артефактов. Удалить coding-standards.md. Переименовать scripts/check_standards.py в scripts/_archive/check_standards_legacy.py.

Шаг 3 (0.5 ч). В PHILOSOPHY.md и ROADMAP.md — раздел «Gateway — план появления».

Правки контента: убрать запрет backtick, DI-Logger при 3 плюс, оговорки для when-по-sealed и Composable, чек-лист 5 плюс 10, DELETE-идемпотентность, раздел 12.6 AppErrorMapper убрать.

Deliverable: docs(architecture) ревизия v5.0.

### День 7 (3 ч). README по папкам, ретроспектива. ЗАКРЫТ.

README по 10 папкам, 5 строк каждый.
Корневой README — ссылки на PHILOSOPHY, STANDARDS, CONTRIBUTING, ROADMAP.
Ретроспектива и план на неделю 2.

Deliverable: docs(readme) README по папкам.

---

## 18. МЕТРИКА УСПЕХА ЧЕРЕЗ 7 ДНЕЙ

PII в логах: есть — нет.
FileLoggingTree блокирует: да — нет.
Миграция 2 к 3 прогнана: нет — да.
@Singleton на impl: 2 — 0.
AppErrorMapper: есть конфликт — устранён.
LocaleService: Manager — LocaleService.
coding-standards.md: 535 — 0, разбит.
Detekt: нет — есть, готово.
Pre-commit hook: нет — есть, готово.
Архитектурных тестов: 0 — 1 плюс.
README по папкам: 1 — 1 плюс 10.
.gitattributes: нет — есть, готово.
.githooks/pre-commit: нет — есть, готово.
HANDOVER.md в репо: нет — есть, готово.
ProGuard rules: есть — есть, не блокер.
FGS type: dataSync — specialUse.

---

### Архив (7f-D и post-snapshot до 16.11.2026)

**Серия 7f-D закрыта** (7f-D-1..7): 11 коммитов, detekt 0. P1-долг после 7f-D — см. `TECHDEBT.md` §«Открытые P1 после 7f-D».

### Закрытые шаги (7f-D)
- **7f-D-1:** `UpdatePatternOperationService` — обновление операции (символ/span/цвет), валидация legend + overlap + self-exclusion, `PatternDao.updateOperation`.
- **7f-D-2:** `DeletePatternRowService` — удаление ряда с атомарным сбросом прогресса в проектах (транзакция).
- **7f-D-3:** `UpdatePatternRowNumberService` — сдвиг рядов через транзакцию, `TEMP_ROW_NUMBER = 999999`.
- **7f-D-4:** `AddSymbolService` / `DeleteSymbolService` — кастомные символы, защита от удаления системных и используемых в операциях.
- **7f-D-5:** D-инвариант (`stitch > 0 → row IS NOT NULL`), `MIGRATION_7_8`, триггеры v8. Domain-проверка — P2 в TECHDEBT.
- **7f-D-6:** `EditOperationDialog` + `RowEditorSheet` + Long-press на ячейке (операция) и на чипе ряда (ряд) + Haptic + туториал (первый запуск). `PatternEditorCallbacks` + `PendingCell` DTO. `PatternEditorUseCases` → 8 полей.
- **7f-D-7:** `LegendEditorSheet` + IconButton `Palette` в `PatternEditorScreen` + настройка `showLegendAddButton` в SettingsScreen (DataStore). `LegendEditorCallbacks` DTO. `PatternEditorUseCases` → 10 полей. Fix TimerScreen strings (EN: RU → EN).

- **Post-snapshot (09.11.2026):** P2 3NF — отказ от `projects.current_row_number` (миграция v9→v10). Derived через `LEFT JOIN pattern_rows` (projection `ProjectWithCurrentRowNumber` + `EntityMappers`). Триггеры B/C сняты, A/D сохранены. `onCreate` → `CREATE_PROJECTS_V10`. `Migration9To10Test` (7 кейсов) + `ProjectRepositoryImplRoomTest` (4 кейса, включая Flow-переизлучение при `pattern_rows.row_number` update). `LegacySchemaHelper` изолирует 5 миграционных тестов от current-схемы. Открывает D&D-reorder: bulk-shift без второго writer-а. Коммит `refactor(data): 3NF — drop current_row_number (P2)`.

- **Post-snapshot (08.11.2026):** P3 UX туториал Pattern Editor. Иконка `?` (`Icons.Default.Help`) в `TopAppBar` → `Intent.ShowEditTutorial` → `State.tutorialManuallyRequested = true` (защита от затирания следующим эмитом `editTutorialShownFlow`). `DismissEditTutorial` сбрасывает флаг. 2 теста в `PatternEditorViewModelTest`. Коммит `feat(pattern-editor): manual tutorial open (P3 UX)`.

- **Post-snapshot (08.11.2026):** P3 per-stitch tracking (TD-PT-3). `UpdateStitchUseCase` + `ProjectProgressCoordinator.updateStitch` + `TimerContract.currentStitch`/`IncrementStitch`/`DecrementStitch` + UI `+1/-1` в `TimerScreen`. D-инвариант (`row != null`) в UseCase; триггер D уже в v8. Тест `ProjectProgressCoordinatorTest.updateStitch_delegatesToUseCase`. Коммит `feat(timer): global stitch counter (P3 per-stitch tracking)`.

- **Post-snapshot (08.11.2026):** P3 (QA) тест `Channel` в `SettingsViewModel`. 3 теста: guard `isExporting` (второй `RequestExport` не стартует сервис), два последовательных `RequestExport` дают 2 `ExportSuccess` (Channel не теряет), `RequestExport` + `ImportData` параллельно — оба эффекта. Паттерн: `CompletableDeferred` для suspend `coAnswers` + `effect.take(N).toList()`. Закрыт P3 (QA). Коммит `test(presentation): Channel delivery tests for SettingsViewModel`.

- **Post-snapshot (07.11.2026):** P3 защита от забытых миграций. Тест `DatabaseModuleMigrationsTest` — интеграционный: `seedPreviousVersion()` создаёт БД, `PRAGMA user_version = CURRENT-1`, `DatabaseModule.provideAppDatabase(context)` триггерит `onUpgrade`, `assertEquals(CURRENT, version)`. Ловит пропуск `MIGRATION_N_N+1` в `addMigrations`. `CURRENT_DB_VERSION` hardcoded (reflection на `@Database.version` недоступен — `CLASS` retention). Закрыт P3 (AND). Коммит `test(data): DatabaseModuleMigrationsTest — защита от забытых миграций`.

- **Post-snapshot (07.11.2026):** P3 WHEN-оптимизация UPDATE-триггера (`CREATE_TRIGGER_REPEAT_UPDATE_V9` → `WHEN OLD.repeat_code IS NOT NEW.repeat_code`). Тело пропускается при неизменном `repeat_code` (включая NULL→NULL). `IS NOT` вместо `!=` — NULL-safe. Тест `migrate8To9_updateTriggerHasWhenOptimization` (sqlite_master.sql). Закрыт P3 (LIN/DBA). Коммит `perf(data): WHEN-оптимизация UPDATE-триггера repeat_code`.

- **Сессия 07.11.2026 (18 коммитов `d1f6865..2a2b2bb`):**
  - **P2 закрыты (все из код-ревью):** #19 `repeat_code` defense-in-depth (`d0f1462` + `a6f70e1`), P2 LIN/BIZ санитизация в Data (`634f89e`), P2 BIZ/UX молчаливое удаление (`634f89e`), P2 LIN/KOT `first()` в retry (`4eabb49`), P2 AND/QA разбиение `PatternEditorViewModelTest` (`2a2b2bb`), P2-гигиена camelCase (141 тест, `6a84c33` + `b862dd4`).
  - **P3 закрыты:** Color Picker сетка+HEX (`ddb80ec`), туториал на DataStore (`ce24455`).
  - **Техдолг закрыт попутно:** P2-4 D-инвариант в `Project.markRow` (`e450832`), P2-5 `TEMP_ROW_NUMBER = Int.MAX_VALUE` (`d1f6865`), #16/#23/#26 Settings/UI (`6643f09`), #12/#14 Application (`bb963c1`), #17 AppDatabase без INSTANCE (`54fa33d`).
  - **Финальное состояние:** 448 тестов, detekt 0, clean, origin синхрон.


### Next

### Закрыто в P1-долге
- **P1-A (02.11.2026):** `PatternEditorUseCases` (10 полей, God Bag) → 4 группы + `PatternEditorPlatformDeps`. VM — 5 параметров, без `@Suppress`. Коммит `refactor(presentation): split PatternEditorUseCases into 4 groups (P1-A)`.
- **P1-B (02.11.2026):** `ProgressService` (9 методов, 2 ответственности) → `RowMarkService` + `NextRowService`. Композиция через inject, Domain не дублирует логику. Коммит `refactor(domain): split ProgressService into RowMarkService + NextRowService (P1-B)`.
- **P1-C (02.11.2026):** `TimerViewModel` (5 deps) → `TimerSessionCoordinator` + `ProjectProgressCoordinator` + `savedStateHandle` = 3 deps (оркестратор). Коммит `refactor(presentation): decompose TimerViewModel into 2 coordinators (P1-C)`. Уточнение: `@Suppress` в файле отсутствовал (было 5 deps, не 6), но SRP-проблема (5 причин изменения) была реальной.
- **P1-D (02.11.2026):** `Session` VO (`SessionId`, `ProjectId`, `RowCount`), `SaveSessionParams` — VO, `SessionRepository` на границе VO, `SessionRepositoryImpl` разворачивает `.value`, `DtoMappers` обновлён (`Owner-approved §1.1`). Коммит `refactor(domain): Session — VO migration (P1-D)`.

- **P1-E (02.11.2026):** `Project.id: ProjectId`, `ProjectRepository` (+ `addProject: Result<ProjectId>`, `updateTotalTime` удалён — 0 usages), `ProjectRepositoryImpl`, `Add/GetProjectById/DeleteProjectService` — VO, `EntityMappers`/`DtoMappers` (`Owner-approved §1.1`), `RowMarkService`/`MarkRowUseCase`/`MarkNextRowUseCase`, `ProjectsListViewModel.toUiModel` — `id.value` (UI-слой Long). Коммит `refactor(domain): Project — VO migration (P1-E)`.

- **P2-1 (02.11.2026):** `Symbol.ownerPatternId: Long?` → `PatternId?`. `SymbolMappers`/`SymbolDtoMappers` — `.value` / `?.let { PatternId.createOrNull(it) }`. `AddSymbolService`/`DeleteSymbolService` — VO, без `.value`. Системные символы = `null`, кастомные = VO. Коммит `refactor(domain): Symbol.ownerPatternId — VO migration (P2-1)`.

- **P2-5 (02.11.2026):** `PatternRepositoryImpl.TEMP_ROW_NUMBER = 999_999` → `Int.MAX_VALUE` + KDoc. Уточнение §24: файл `PatternRepositoryImpl.kt:398`, не `UpdatePatternRowNumberService`. Коммит `refactor(data): TEMP_ROW_NUMBER = Int.MAX_VALUE (P2-5)`.

- **P2-4 (04.11.2026):** D-инвариант (`stitch > 0 → row IS NOT NULL`) — закрыт в Domain (`Project.markRow`). `RowMarkService.updateProgress` не тронут — пишет `StitchCount.ZERO`, D-проверка там недостижима (§11.7 Overengineering). Defense-in-depth к триггеру v8. Коммит `refactor(domain): D-инвариант в Project.markRow (P2-4)`.

- **P2-гигиена (05.11.2026):** закрыто 6 пунктов аудита Grok. **#16** Settings `Channel(BUFFERED)` + guard `isExporting/isImporting` + `try/finally`, **#23** `collectAsStateWithLifecycle` × 5, **#26** guard. Коммит `6643f09`. **#12** `StatsViewModel` через `GetProjectStatisticsService`, **#14** `SaveSessionService : BaseUseCase` + `@param:IoDispatcher`. Коммит `bb963c1`. **#17** `AppDatabase` без `INSTANCE`/`getDatabase`, `DatabaseModule` строит Room напрямую (`[Owner-approved]`). Коммит `54fa33d`. Recon 05.11.2026: **#9/#10** закрыты P1-D/E, **#13/#29/#35–40** — нечего делать, **#11** — enum (ТЗ §4), **#19** — миграция отдельно, **#31–33** — в P3.

### UX-решение 7f-D-6 (утверждено 01.11.2026)

После двух консилиумов (**Edit Mode** vs **Long-press**) и критического анализа принят **гибридный подход**:

- **P2-баг (05.11.2026):** Pattern Editor туториал — `SharedPreferences` → DataStore (`SettingsKeys.EDIT_TUTORIAL_SHOWN`, `SettingsRepository.editTutorialShownFlow`/`setEditTutorialShown`, `State.showEditTutorial`, `Intent.DismissEditTutorial`, `dismissEditTutorial()`). Нарушение §11.3 / §25 Урок 27. Коммит `fix(presentation): Pattern Editor туториал на DataStore`.
- **P2 (AND/QA) (05.11.2026):** `PatternEditorViewModelTest` разбит на 3 файла: `PatternEditorViewModelTestBase` (abstract, 12 моков + 6 хелперов), `PatternEditorViewModelTest` (12 lifecycle-тестов), `PatternEditorViewModelEditingTest` (17 тестов редактирования). Все `@Test` получили KDoc. `@Suppress("LargeClass")` снят. Коммит `refactor(test): split PatternEditorViewModelTest, add KDoc`.

- **P2-гигиена (05.11.2026):** Массовое переименование тестов. Все 141 тест с бэктиками (пробелы, тире) переведены в camelCase согласно `STANDARDS.md §12.6.2 п.9` (без backtick-кириллицы). Затронуто 29 файлов. Коммит `refactor(test): rename all backticked tests to camelCase`.

- **P3 UX (05.11.2026):** Color Picker для операций. В `EditOperationDialog` добавлена сетка 12 предустановленных цветов (`PRESET_COLORS`) + HEX-поле с валидацией через `Regex("^#[0-9A-Fa-f]{6}$")`. Кнопка OK неактивна при невалидном HEX. Коммит `feat(presentation): Color Picker for EditOperationDialog`.

- **P2 (LIN/KOT) (05.11.2026):** `PatternEditorViewModel`. Убран блокирующий `first()` из `retry()`. Автозагрузка первой схемы перенесена в реактивный `observePatternSummaries` (VM не управляет потоками, SRP соблюден). Коммит `refactor(presentation): observePatternSummaries auto-loads first pattern, remove first() from retry()`.

- **P2-баг (05.11.2026):** Архитектурный рефакторинг импорта бэкапа.
  Убрана бизнес-логика (санитизация) из `BackupRepositoryImpl`. Теперь репозиторий просто пишет данные.
  В `DataImporterImpl` добавлен маппинг `SQLiteConstraintException` (триггер БД) в `AppError.ValidationError` с понятным текстом.
  Импорт битого бэкапа прерывается, данные не теряются молча. Коммит `fix(data): map orphan repeat_code to ValidationError on import`.

- **P2-баг (05.11.2026):** `PatternEditorViewModel.retry()` — перезапускает `observePatternSummaries`, сбрасывает `errorRes`, fallback на первую схему. Коммит `fix(presentation): PatternEditorViewModel retry restart summaries`.

- **P2-баг (05.11.2026):** Санитизация `repeatCode` при импорте бэкапа.
  Ранее битый бэкап падал с `SQLiteConstraintException` (DatabaseError).
  Теперь в `BackupRepositoryImpl.savePatternOperationsBatch` orphan-коды
  зануляются с логом `Timber.w` перед вставкой. Коммит `fix(data): sanitize orphan repeat_code on import`.

- **P2 #19 (05.11.2026):** `repeat_code` defense-in-depth — 2 триггера (`trg_repeat_code_check_insert`/`_update`) в `MIGRATION_8_9` + `DATABASE_CALLBACK.onCreate`. FK невозможен (composite PK `pattern_repeats`). 3-way JOIN через `pattern_rows.pattern_id`. DELETE — вне scope (нет `deleteRepeat`). Коммит `feat(data): repeat_code defense-in-depth — MIGRATION_8_9 (P2 #19)`.
- **Long-press** на ячейке Canvas → `EditOperationDialog` (смена символа, HEX-цвет, span override, удаление операции).
- **Long-press** на `FilterChip` ряда → `RowEditorSheet` (перемещение через ввод номера, удаление с подтверждением).
- **Haptic feedback** (`HapticFeedbackType.LongPress`) при срабатывании long-press.
- **Туториал** при первом открытии Pattern Editor (один раз, `DataStore`): «Зажмите ячейку, чтобы изменить операцию».
- **Accessibility (P3):** иконка `List` в `TopAppBar` — альтернативный вход в список всех операций для пользователей, которым недоступен long-press.

**Причина выбора:** Edit Mode (подход KnitCompanion) нарушает OCP — `onCellTap` превращается в switch по режиму, ломает поток пользователя (тап в Edit Mode = редактирование, а не добавление). Long-press — отдельный коллбэк `onCellLongPress: (PatternRowId, ColumnStart) -> Unit` (чисто по SOLID, не трогает `onCellTap`), одно действие (быстро), привычно для Android. Скрытый жест компенсируется haptic + туториалом.

**Domain не меняется:** `UpdatePatternOperationService` (7f-D-1), `UpdatePatternRowNumberService` (7f-D-3), `DeletePatternRowService` (7f-D-2) — готовы. UI только вызывает UseCase через `PatternEditorUseCases` → **10 полей** (7f-D-7). God Bag, разбить на 4 группы — см. P1-A в `TECHDEBT.md`.

### Открытые задачи
- **P2:** Colorwork UI (палитра цветов), D&D-reorder рядов, God State в `PatternEditorViewModel` (15+ полей), Crashlytics.
- **P3:** ~13 в `TECHDEBT.md` (accessibility, lazy-load, i18n enum, и т.д.).
- **P3:** ~15 в `TECHDEBT.md`.

---

## ЖУРНАЛ СЕССИЙ (ноябрь-декабрь 2026, хвост старого HANDOVER)

- **P2 i18n:** Синхронизация EN/RU (152 строки), замена хардкода в UI (тосты, contentDescription). Коммит от 16.11.2026.

- **P1 targetSdk 35:** Обновлен targetSdk с 34 на 35 (требование Google Play), добавлен `enableEdgeToEdge()` в MainActivity, `TimerScreen` обернут в `systemBarsPadding()`. Коммит от 16.11.2026.

- **P1 Canvas глифы:** На Canvas добавлена отрисовка `symbol.textGlyph` внутри прямоугольников операций (оба прохода: rowSpan=1 и rowSpan>1). Лицевая/изнаночная/накид теперь визуально различимы. Коммит от 16.11.2026.

Сессия 18.11.2026 (P1 импорт идемпотентен, диапазон `70c4e8f..99d6517` + текущий docs-коммит):
- **Диагноз изменён по ходу:** исходная формулировка «Импорт не идемпотентен (`REPLACE` удаляет `project_progress`)» неточна. Реальная причина — `@Insert(REPLACE)` в `save*Batch` импорта: DELETE+INSERT через FK срабатывает на детей, а не на `project_progress`. FK-граф v10: `sessions.project_id -> projects.id ON DELETE CASCADE` (потеря сессий после экспорта), `projects.pattern_id / current_pattern_row_id -> patterns/pattern_rows ON DELETE SET NULL` (потеря привязки к схеме и текущего ряда у проектов вне бэкапа), `pattern_operations.symbol_code -> symbols.code ON DELETE RESTRICT` (жёсткий отказ импорта частичного бэкапа). `project_progress` подтверждена мёртвой: триггеры `trg_progress_check_*` — только `RAISE(ABORT)`, ни одного `INSERT INTO project_progress` в коде.
- **Выбор фикса:** UPDATE-then-INSERT (`@Transaction upsert*`: UPDATE по PK; при 0 затронутых — INSERT ABORT), не `@Upsert`. `@Upsert` в Room 2.6.1 реализован через try/catch `SQLiteConstraintException` с парсингом текста сообщения, что под Robolectric 4.11.1 на Windows даёт false red (fix — Robolectric 4.12+). Robolectric 4.11.1 в проекте, `gradle.properties` override отсутствует.
- **Шаг 1/3 (`70c4e8f`):** в 5 DAO добавлены `@Transaction upsert*(List)` + `insert*OrThrow` (ABORT) + `@Update update*`. Существующие `insert*` не тронуты, поведение production не меняется.
- **Шаг 2/3 (`99d6517`):** `BackupRepositoryImpl.save*Batch` переключены на `upsert*`, удалены мёртвые batch-методы `insertProjects`/`insertSessions` (единственный production use-site — сам импорт; `DataRoundTripTest.seed()` переведён на singular). `B1`: `ProjectDao.recomputeTotalsFromSessions()` пересчитывает `total_time_seconds`/`total_rows` из `SUM(sessions)` для всех проектов; `BackupRepository.recomputeProjectTotals()` — Domain-метод; `DataImporterImpl` вызывает его после `parser.parse` (внутри `withTransaction`). Восстановлен инвариант `projects.total_* == SUM(sessions)`. +5 тестов (`preservesSessionsCreatedAfterExport`, `preservesLocalProjectAbsentFromBackup`, `partialBackupWithLocalPattern`, `isIdempotent`, `recomputesTotals`), все Robolectric + реальный Room. PHILOSOPHY §6: merge через UPDATE-then-INSERT.
- **Шаг 3/3 (docs, текущий коммит):** HANDOVER + TECHDEBT.
- **Тесты:** 504 → 509. Detekt 0.

Сессия 18.11.2026 (P2 таймер-персистентность, шаги 1/3–3/3, диапазон `eebc738..HEAD`):
- **Проблема:** `TimerServiceImpl` держит `sessionStartElapsed`, `totalPausedDuration`, `lastPauseElapsed` в памяти. Смерть процесса (system kill, reboot, user swipe) обнуляет их — таймер не переживает перезапуск. `TimerForegroundService.handleSystemRestart()` сразу `stopSelf()`, потому что восстанавливать нечего.
- **Шаг 1/3:** `TimerSnapshot` (Domain, 5 полей), `TimerState.fromStringOrNull` (null на неизвестном — не fallback на IDLE, чтобы не маскировать повреждённые данные), +5 ключей в `SettingsKeys`, `SettingsRepository.timerSnapshotFlow` / `saveTimerSnapshot` / `clearTimerSnapshot`, реализация в `SettingsRepositoryImpl`. `build.gradle.kts`: DataStore 1.0.0 → 1.1.0 (в 1.0.0 на Windows-JVM `SingleProcessDataStore.writeData` падает на `File.renameTo` с IOException; 1.1.0 использует `Files.move` с `REPLACE_EXISTING`). +8 тестов: `TimerStateTest` (4), `SettingsRepositoryImplTest` (4, DataStore в `TestScope.backgroundScope` + flush через `dataStore.data.first()`).
- **Шаг 2/3:** `TimerServiceImpl` — чтение снапшота в `init`, сохранение в `start()`/`pause()`, очистка в `reset()`. Обработка reboot: если `sessionStartElapsed > nowElapsed`, снапшот невалиден, сброс в `IDLE` и очистка. +5 тестов в `TimerServiceImplTest` (restore RUNNING, restore PAUSED, reboot clear, start saves, reset clears).
- **Шаг 3/3:** `TimerForegroundService.handleSystemRestart` — при перезапуске процесса ждёт `isRestored`, затем `RUNNING` -> обновляет уведомление (collectJob), `PAUSED` -> показывает «на паузе», `IDLE` -> `stopSelf()`. Комментарий в `onTimeout` исправлен (specialUse не имеет таймаута).

Сессия 15.12.2026 (техдолг по таймеру/импорту):
- **P2-1 (`8e9a279`):** `withoutPatternLink()` обнуляет `currentStitch` (триггер D). Уже в HEAD, повторно не делался.
- **P2-2 (шаг 1/3):** `TimerServiceImpl.saveSnapshot()` логирует `Result.Error` из `saveTimerSnapshot` через `Timber.e` (причина + `ErrorCode`). Контракт `Unit` не изменён. `FakeSettingsRepository.saveFailure` — эмуляция сбоя. +1 тест `saveSnapshotFailureIsLoggedAsError`. Detekt 0.
- **P3-2 (шаг 2/3):** тест `restoreFromSnapshotPausedRebootClearsAndStaysIdle` — reboot в PAUSED очищает снимок и оставляет IDLE. Продакшн-код не менялся (`isReboot` не зависит от state), поэтому тест зелёный сразу: фиксирует поведение, красной фазы нет. Detekt 0.
- **P3-1 (шаг 3/3):** снят `@Singleton` с `BackupRepositoryImpl` (PHILOSOPHY §9). `RepositoryModule.bindBackupRepository` уже был `@Binds @Singleton` — модуль не менялся. Тест `BackupRepositoryImplTest.implementationIsNotAnnotatedWithSingleton` (reflection). Закрывает пункт `@Singleton` на `BackupRepositoryImpl` из TECHDEBT-списка. Detekt 0.
- **P2 remap id (шаг 4/4, вариант A):** импорт бэкапа с другого устройства при коллизии `patterns.id` / `pattern_rows.id`. `PatternDao.upsertPatterns` / `upsertRows` возвращают `Map<Long, Long>` переназначенных id: нет локальной записи — INSERT с id из бэкапа; та же схема (id + name + technique + direction) / тот же ряд той же схемы — UPDATE; чужая — INSERT с новым id. `BackupRepository.savePatternsBatch` / `savePatternRowsBatch` возвращают эту карту. `DataImporterImpl`: visitor вынесен в `RemappingImportVisitor`, переписывает `patternId` (ряды, символы, раппорты, проекты) и `patternRowId` (операции, `currentPatternRowId`). Идемпотентность повторного импорта сохранена. Ограничение — в `TECHDEBT.md`. +2 теста `ImportIdCollisionTest`. Detekt 0.

Итог сессии 15.12.2026: 530 тестов (debug, по XML-отчёту), 0 failures, Detekt 0.
