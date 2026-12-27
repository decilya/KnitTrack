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
    val uuid: PatternUuid,
    val reading: PatternReading,        // technique, direction, isReversible
    val background: PatternBackground,  // imageUri, offsetX, offsetY, scale
    val content: PatternContent         // legend, rows, repeats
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

**Инвариант (`PatternContent.init`):** `rows` упорядочены по `rowNumber` по
возрастанию; `rows.map { it.id }.distinct().size == rows.size`;
`repeats.map { it.code }.distinct().size == repeats.size`.

`Project.progress.currentRowNumber: RowCount` — производное значение: в БД не
хранится, читается через JOIN с `pattern_rows` (см. §6).

## 6. Инварианты и защита

| # | Инвариант | Domain | База |
|---|---|---|---|
| A | Текущий ряд принадлежит схеме проекта | `KnittingProgress.rowAfterMove`: ряд берётся из схемы проекта | `trg_progress_check_*` |
| D | Петли есть только при выбранном ряде | `UpdateStitchUseCase`; `MoveChartRowUseCase` при смене ряда обнуляет петли | `trg_progress_check_*` |
| E | Раппорт операции описан в той же схеме | `PatternOperationCheck` | `trg_repeat_code_check_*` |

Номер текущего ряда в проекте не хранится: он читается через `LEFT JOIN pattern_rows`
(`ProjectWithCurrentRowNumber`). Поэтому перенумеровать ряды схемы можно, не трогая проекты.

### 6.1. Триггеры

Текст — в `DatabaseSchema.kt`, при установке их создаёт `DatabaseCallback`, проверяет `DatabaseCallbackTest`.
Что важно не сломать:

- SQLite не поддерживает `INSERT OR UPDATE` в одном `CREATE TRIGGER`, поэтому триггеров по два.
  `UPDATE OF …` фильтрует только обновления: вставка проверяется всегда.
- `pattern_id IS NEW.pattern_id`, а не `=`: у проекта без схемы `pattern_id` равен `NULL`,
  и сравнение через `=` пропустило бы чужой ряд.
- `repeat_code` не может быть внешним ключом: код раппорта уникален только внутри схемы.
- `WHEN OLD.repeat_code IS NOT NEW.repeat_code`, а не `!=`: иначе переходы с `NULL` прошли бы без проверки.
- Удаление раппорта не проверяется: в приложении его нет. Появится — понадобится третий триггер, `BEFORE DELETE`.
- Room не видит триггеры, и в `app/schemas` их нет. Миграция, которая пересоздаёт таблицу, создаёт их снова.

### 6.2. Смена схемы у проекта

Смена `pattern_id` без сброса текущего ряда отбивается триггером: ряд прежней схемы не принадлежит новой.
Сбросить прогресс до смены — ответственность репозитория.

## 7. Что не покрыто (YAGNI)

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
