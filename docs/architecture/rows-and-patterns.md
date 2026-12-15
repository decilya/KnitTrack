# Ряды и схемы в KnitTrack

## 1. Назначение

Документ фиксирует семантику понятий «ряд» и «схема». При изменении кода
документ обновляется в том же коммите (§7.4 `.cursorrules`).

## 2. Ключевое определение

`PatternRow.rowNumber: RowNumber` — **идентификатор позиции в definition
схемы** (1-based). Уникальность — composite UNIQUE `(pattern_id, row_number)`
в БД (миграция 4→5, `index_pattern_rows_pattern_id_row_number`) и инвариант
`Pattern.init` в Domain (`rows.map { it.rowNumber }.distinct().size == rows.size`).
`PatternRow` не содержит `patternId` в Domain — владеет `Pattern` aggregate.

Физическое вязание может проходить один `PatternRow` несколько раз
(укороченные ряды, повторы раппортов). Это моделируется через `PatternRepeat`
(справочник раппортов) и `PatternOperation` (операции внутри ряда), а не
дублированием `PatternRow`.

## 3. Техники

### 3.1. Спицы, прямое (поворотное)

- Нечётные (лицевые) ряды: справа налево. Чётные (изнаночные): слева направо.
- Чётные ряды часто не рисуют — вяжут «по рисунку».
- Кромочные петли — вне узора.
- `PatternDirection.ALTERNATING` — модель для этой техники: чётные индексы
  LTR, нечётные RTL (см. §4).

### 3.2. Спицы, круговое

- Все ряды читаются справа налево, только лицевая сторона.
- Кромочных нет. Маркер — начало ряда.
- «По спирали» — частный случай: `PatternRow` не имеет физической границы,
  `rowNumber` — номер витка в definition.
- `PatternDirection` = `LTR` (правши) / `RTL` (левши). **Не** `ALTERNATING`.

### 3.3. Крючок, поворотное

- Чередование направления. Петли подъёма (1–3 ВП).
- `PatternDirection.ALTERNATING` — модель.

### 3.4. Крючок, круговое (с соединением)

- Соединительный столбик в конце. Все ряды в одну сторону.
- `PatternDirection` = `LTR` / `RTL` (не `ALTERNATING`).

### 3.5. Крючок, спираль

- Без соединительного. Маркер — граница. `rowNumber` — номер витка.
- `PatternDirection` = `LTR` / `RTL`.

### 3.6. Бисер

- Мозаика (пейот): сдвиг на полбисерины, чётные/нечётные смещены.
- Кирпичный стежок: подвешивание за нитки, базовый ряд.
- Крестик: пары бисерин.
- Подтехники внутри `Technique.BEADING`; не значения enum. При потребности
  различения — `subTechnique` (P3).

## 4. Направление чтения (`PatternDirection`)

`PatternDirection { LTR, RTL, ALTERNATING }` — **три значения**, каждое
означает правило чтения операций, а не физическое вращение полотна:

- **LTR** — все ряды читаются слева направо. Круговое вязание (правши),
  бисерные техники, любые техники без поворотов.
- **RTL** — все ряды читаются справа налево. Круговое (левши), зеркальные
  схемы.
- **ALTERNATING** — чётность 0-based индекса ряда: чётные индексы → LTR,
  нечётные → RTL. Поворотные техники (спицы прямое, крючок поворотное).

### 4.1. Круговое/спираль — не отдельное направление

Отдельного `PatternDirection.CIRCULAR` **нет** и не будет. Круговое вязание
и спираль — это свойство `Technique` + отсутствие поворотов:

- `Technique` = `KNITTING` или `CROCHET`.
- `Pattern.direction` = `LTR` (правши) / `RTL` (левши), **не** `ALTERNATING`.
- `Pattern.getDirectionForRow(row)` (контракт 7b-fix) для `LTR`/`RTL`
  возвращает базовое направление для всех рядов; для `ALTERNATING` —
  инвертирует по чётности индекса.

Различие «круговое vs поворотное» определяется `Technique` + выбором
`direction`, а не отдельным значением enum.

## 5. Модель данных (упрощённо; полная — `Pattern.kt`)

```kotlin
enum class Technique { KNITTING, CROCHET, BEADING }
enum class PatternDirection { LTR, RTL, ALTERNATING }

data class Pattern(
    val id: PatternId,
    val name: PatternName,
    val technique: Technique,
    val direction: PatternDirection,
    val isReversible: Boolean,
    val backgroundImageUri: String? = null,
    val imageOffsetX: Float = 0f,
    val imageOffsetY: Float = 0f,
    val imageScale: Float = 1f,
    val legend: Set<Symbol> = emptySet(),
    val rows: List<PatternRow> = emptyList(),
    val repeats: List<PatternRepeat> = emptyList()
)

data class PatternRow(
    val id: PatternRowId,
    val rowNumber: RowNumber,
    val operations: List<PatternOperation> = emptyList()
)

data class PatternRepeat(
    val code: String,
    val stitchCount: StitchCount,
    val rowCount: RowCount
)
```

**Инвариант (`Pattern.init`):** `rows` упорядочены по `rowNumber` по
возрастанию; `rows.map { it.id }.distinct().size == rows.size`;
`repeats.map { it.code }.distinct().size == repeats.size`.

`Project.currentRowNumber: RowCount` — денормализация для UI (badge без JOIN
на `pattern_rows`). Constraint: `currentRowNumber = pattern_rows.row_number`
для `currentPatternRowId`.

## 6. Инварианты и защита

| # | Инвариант | Domain | Trigger | Presentation |
|---|---|---|---|---|
| A | `row IS NOT NULL → row принадлежит pattern` | `ProgressService.markRow` | `trg_progress_check` (v10) | — |
| B | `row IS NOT NULL → currentRowNumber = row.rowNumber` — **снят в v10 (3NF)** | — (derived через JOIN) | — | UI (derived) |
| C | `row IS NULL → currentRowNumber = 0` — **снят в v10 (3NF)** | — (derived через JOIN) | — | UI (derived) |
| D | `currentStitch > 0 → currentPatternRowId != null` | `Project.markRow` (P2-4) | `trg_progress_check` (v10) | — |
| E | `repeat_code ∈ pattern_repeats(pattern_id, code)` | `AddPatternOperationService.validateRepeat` | `trg_repeat_code_check` (v9) | — |

**v10 (P2, 3NF):** `projects.current_row_number` удалена. `currentRowNumber` — derived
через `LEFT JOIN pattern_rows pr ON pr.id = p.current_pattern_row_id` (маппер в
`EntityMappers.ProjectWithCurrentRowNumber.toDomain`). Инварианты B и C больше не
существуют физически: денормализация, которую они защищали, устранена. Триггер
`trg_progress_check` в v10 содержит только A и D. Это открывает путь к D&D-reorder
рядов: bulk-shift `pattern_rows.row_number` не требует второго writer-а на `projects`.

D-инвариант (`stitch > 0 → row IS NOT NULL`) — **закрыт в 7f-D-5** (`MIGRATION_7_8`), включается вместе с
per-stitch tracking (7f-B). В текущем коде `RowMarkService.updateProgress`
всегда пишет `currentStitch = StitchCount.ZERO`, `TimerViewModel` не пишет
`current_stitch` в БД — триггер D был бы мёртвым кодом.

### 6.1. Триггер `trg_progress_check`

```sql
-- SQLite не поддерживает INSERT OR UPDATE в одном CREATE TRIGGER.
-- Два отдельных триггера: INSERT (без OF) + UPDATE OF (фильтр по колонкам).

CREATE TRIGGER trg_progress_check_insert
BEFORE INSERT ON projects
BEGIN
    -- A: ряд принадлежит схеме проекта
    SELECT RAISE(ABORT, 'Ряд не принадлежит схеме проекта')
    WHERE NEW.current_pattern_row_id IS NOT NULL
      AND NOT EXISTS (
        SELECT 1 FROM pattern_rows
        WHERE id = NEW.current_pattern_row_id
          AND pattern_id IS NEW.pattern_id
      );

    -- B: current_row_number = row_number
    SELECT RAISE(ABORT, 'Номер ряда не соответствует денормализации')
    WHERE NEW.current_pattern_row_id IS NOT NULL
      AND NOT EXISTS (
        SELECT 1 FROM pattern_rows
        WHERE id = NEW.current_pattern_row_id
          AND row_number = NEW.current_row_number
      );

    -- C: row IS NULL → number = 0
    SELECT RAISE(ABORT, 'Прогресс без ряда должен иметь номер 0')
    WHERE NEW.current_pattern_row_id IS NULL
      AND NEW.current_row_number != 0;
END;

CREATE TRIGGER trg_progress_check_update
BEFORE UPDATE OF
    current_pattern_row_id, current_row_number, current_stitch, pattern_id
ON projects
BEGIN
    SELECT RAISE(ABORT, 'Ряд не принадлежит схеме проекта')
    WHERE NEW.current_pattern_row_id IS NOT NULL
      AND NOT EXISTS (
        SELECT 1 FROM pattern_rows
        WHERE id = NEW.current_pattern_row_id
          AND pattern_id IS NEW.pattern_id
      );

    SELECT RAISE(ABORT, 'Номер ряда не соответствует денормализации')
    WHERE NEW.current_pattern_row_id IS NOT NULL
      AND NOT EXISTS (
        SELECT 1 FROM pattern_rows
        WHERE id = NEW.current_pattern_row_id
          AND row_number = NEW.current_row_number
      );

    SELECT RAISE(ABORT, 'Прогресс без ряда должен иметь номер 0')
    WHERE NEW.current_pattern_row_id IS NULL
      AND NEW.current_row_number != 0;
END;
```

**Gotchas SQLite (зафиксировать явно):**

- SQLite не поддерживает `INSERT OR UPDATE` в одном `CREATE TRIGGER` —
  нужно два триггера (`_insert` без `OF`, `_update` с `UPDATE OF col1, col2, ...`).
- `UPDATE OF col1, col2, ...` фильтрует только UPDATE-события. На INSERT
  триггер срабатывает всегда, независимо от `OF`-списка.
- `IS` (не `=`) в подзапросе A — NULL-safe. При `NEW.pattern_id IS NULL`
  подзапрос даёт 0 строк (FK `pattern_rows.pattern_id` NOT NULL), триггер
  корректно отбивает.

### 6.1.1. Триггеры `trg_repeat_code_check_*` (P2 #19, 05.11.2026)

SQLite **не может** сделать `FOREIGN KEY(repeat_code) → pattern_repeats(code)`:
PK `pattern_repeats` — composite `(pattern_id, code)`, а `code` глобально
не уникален (два паттерна могут иметь "A"). Валидация — через 3-way JOIN:

```sql
CREATE TRIGGER trg_repeat_code_check_insert
BEFORE INSERT ON pattern_operations
BEGIN
    SELECT RAISE(ABORT, 'Раппорт не принадлежит схеме')
    WHERE NEW.repeat_code IS NOT NULL AND NOT EXISTS (
        SELECT 1 FROM pattern_repeats pr
        INNER JOIN pattern_rows r ON r.pattern_id = pr.pattern_id
        WHERE r.id = NEW.pattern_row_id
          AND pr.code = NEW.repeat_code
    );
END;

CREATE TRIGGER trg_repeat_code_check_update
BEFORE UPDATE OF repeat_code ON pattern_operations
BEGIN
    SELECT RAISE(ABORT, 'Раппорт не принадлежит схеме')
    WHERE NEW.repeat_code IS NOT NULL AND NOT EXISTS (
        SELECT 1 FROM pattern_repeats pr
        INNER JOIN pattern_rows r ON r.pattern_id = pr.pattern_id
        WHERE r.id = NEW.pattern_row_id
          AND pr.code = NEW.repeat_code
    );
END;
```

**DELETE из `pattern_repeats` не покрыт:** в app нет `deleteRepeat`/`DeleteRepeatService`.
При появлении — третий триггер `BEFORE DELETE ON pattern_repeats` с `RAISE(ABORT)`.
Зафиксировано в TECHDEBT.

**Gotchas:**
- `WHERE NEW.repeat_code IS NOT NULL` — обязателен, иначе 3-way JOIN на каждом INSERT.
- `UPDATE OF repeat_code` срабатывает на **любом** UPDATE, где колонка в SET. **P3 (07.11.2026):** добавлен `WHEN OLD.repeat_code IS NOT NEW.repeat_code` — тело пропускается, если `repeat_code` не изменился (включая `NULL → NULL`). `IS NOT` (не `!=`) — NULL-safe.
- Оба триггера создаются в `MIGRATION_8_9` **и** в `DATABASE_CALLBACK.onCreate`.
  Миграция **идемпотентна**: `DROP TRIGGER IF EXISTS` перед CREATE.

### 6.2. Порядок `MIGRATION_5_6` (историческое, v6)

1. Санитизация A+B: `UPDATE projects SET current_pattern_row_id = NULL,
   current_row_number = 0 WHERE current_pattern_row_id IS NOT NULL AND
   (pattern_id IS NULL OR NOT EXISTS (SELECT 1 FROM pattern_rows WHERE
   id = current_pattern_row_id AND pattern_id = projects.pattern_id))`.
2. Санитизация B-fix: `UPDATE projects SET current_row_number = (SELECT
   row_number FROM pattern_rows WHERE id = current_pattern_row_id) WHERE
   current_pattern_row_id IS NOT NULL AND EXISTS (SELECT 1 FROM pattern_rows
   WHERE id = current_pattern_row_id AND pattern_id = projects.pattern_id)
   AND current_row_number != (SELECT row_number FROM pattern_rows WHERE
   id = current_pattern_row_id)`. Не теряет row.
3. Санитизация C: `UPDATE projects SET current_row_number = 0 WHERE
   current_pattern_row_id IS NULL AND current_row_number != 0`.
4. `CREATE TRIGGER trg_progress_check_insert` + `trg_progress_check_update`.
5. Room при сборке генерирует `schemas/com.knittrackk.app.data.local.AppDatabase/6.json`.

**Порядок обязателен:** триггер после всех UPDATE. Иначе санитизация упадёт
на RAISE.

`schemas/6.json` идентичен `5.json` — Room не экспортирует триггеры в schema
JSON. Тест проверяет триггеры через `SELECT name FROM sqlite_master WHERE
type='trigger' AND name LIKE 'trg_progress_check%'`, не через schema validation.

### 6.2.1. Порядок `MIGRATION_8_9`

1. **Санитизация:** `UPDATE pattern_operations SET repeat_code = NULL WHERE
   repeat_code IS NOT NULL AND NOT EXISTS (3-way JOIN ...)` — orphan → NULL.
2. `DROP TRIGGER IF EXISTS trg_repeat_code_check_insert` / `_update` — идемпотентность.
3. `CREATE TRIGGER trg_repeat_code_check_insert` + `_update`.
4. Room генерирует `schemas/9.json` (не экспортирует триггеры — как 6.json).

**Порядок обязателен:** санитизация **до** CREATE триггеров.

### 6.3. INSERT-путь

`ProjectEntity` defaults: `patternId = null, currentRowNumber = 0,
currentPatternRowId = null, currentStitch = 0`. `ProjectDao.insertProject`
(`@Insert(onConflict = REPLACE)`) пишет эти дефолты. Триггер A/B/C не
срабатывают. Raw INSERT вне Room — только `INSERT INTO projects_new` в
`MIGRATION_2_3` и `MIGRATION_4_5` (новые таблицы, триггер ещё не создан).

### 6.4. Смена `pattern_id`

Если `pattern_id` меняется без сброса `current_pattern_row_id` /
`current_row_number` → Trigger A отбивает (row старой схемы не принадлежит
новой). Ответственность UI/Repository: сбросить progress перед сменой.

### 6.5. `WHEN`-оптимизация (P3)

`WHEN NEW.current_row_number != OLD.current_row_number OR
NEW.current_pattern_row_id != OLD.current_pattern_row_id` пропускает
подзапросы при неизменных progress-полях. В SQLite `WHEN` применяется
до `BEGIN` — экономит и подзапросы, и `UPDATE`. Не «микрооптимизация»,
но P3: на текущих объёмах не критично.

## 7. Что не покрыто (YAGNI)

- **D: `stitch > 0 → row IS NOT NULL`** — **закрыт в 7f-D-5** (`MIGRATION_7_8`).
  Защищён триггером в БД (v8) + Domain-проверкой в `Project.markRow` (P2-4, 04.11.2026).
  Defense-in-depth: writer сейчас пишет `StitchCount.ZERO` (`RowMarkService.updateProgress`),
  D недостижим через app-код; обе защиты включатся при per-stitch tracking (P3).
- **«Длина ряда = current_stitch»** — дорогой JOIN `pattern_operations` +
  `symbols` на каждый UPDATE `projects`. Domain (`StitchCount` +
  `ProgressService`) ограничивает.
- **`pattern_id` в `pattern_operations`** — отдельный триггер
  `trg_check_symbol_owner` (ТЗ §3.1, строка 36) — отдельная задача.
- **Укороченные ряды как отдельная сущность** — `PatternRepeat` +
  `PatternOperation` покрывают.
- **Импорт схем** — будущая фича; `rowNumber` остаётся идентификатором.

## 8. Ссылки

- ТЗ v8.0 §3.1 — инварианты прогресса.
- `.cursorrules §1 п.2` — VO вместо примитивов.
- `HANDOVER.md §3` — статус проекта и план.
- `docs/architecture/vo-pattern.md` — VO-паттерн (создан ранее).
- Профильные руководства по чтению схем (DROPS, DMC и др.) — общая практика;
  в KnitTrack семантика `rowNumber` как идентификатора definition-позиции
  согласуется с ней.
