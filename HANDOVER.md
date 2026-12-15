# HANDOVER — KnitTrac

**Состояние:** см. `git log --oneline -1`, `git status --short`.
**Тесты:** 532 уникальных, 0 failures. Detekt: 0.

---

## 0. КАК ИСПОЛЬЗОВАТЬ

Полный контекст проекта KnitTrac. Прочитай целиком.

**В первом ответе ИИ:**
1. Подтвердить понимание.
2. Спросить, с какого дня начинать.
3. Не начинать с комплиментов. Не писать «ты абсолютно прав».
4. Верифицировать факты через grep/cat перед действиями.

**Ограничение:** у ИИ нет доступа к файловой системе. Все команды запрашиваются у пользователя.

**Перед чтением — узнать актуальное состояние.** В шапке нет HEAD-хэша:
коммит не может содержать собственный хэш. Актуальный HEAD и рабочее
дерево — в git:

    cd /mnt/c/Users/decilya/projects/KnitTrac
    git log --oneline -1
    git status --short

---

## 1. ПРОЕКТ

**KnitTrac** — Android-приложение для учёта времени вязания. Глобальный счётчик рядов на уровне проекта, статистика, sync между устройствами.

**GitHub:** https://github.com/decilya/KnitTrack
**Remote:** origin, SSH
**Ветка:** main. Feature branches не создаются.
**Локально:** /mnt/c/Users/decilya/projects/KnitTrac

**Окружение:** Windows 10 + WSL2. Сборка в PowerShell. JDK 17. Локаль C.UTF-8.

---

## 2. СТЕК

Kotlin 1.9.22, Compose BOM 2024.02.00, Room 2.6.1, DataStore 1.0.0, Hilt 2.50, KSP 1.9.22-1.0.17, Gson 2.10.1, Timber 5.0.1, YandexAds 8.3.0, ycharts 2.1.0, AGP 8.6.0, Gradle 8.7. compileSdk 35, targetSdk 34, minSdk 26. Тесты: JUnit 4.13.2, MockK 1.13.9, coroutines-test 1.7.3. Detekt 1.23.7.

gradle/libs.versions.toml НЕ существует — версии инлайн.

---

## 3. ЦЕЛЬ v1.0

Релиз в Google Play через 2.5–3 месяца (январь 2027). Scope: таймер, проекты, сессии, статистика, настройки, счётчик рядов, sync через Firebase Firestore.

Backend v2.0 (через 6–12 мес): Symfony. Решение обратимо.

Firebase: Spark бесплатный — 50k чтений/день, 20k записей/день, 1 GiB. Blaze при превышении, budget alert $5. Data Safety Declaration в Play.

---

## 4. АРХИТЕКТУРА

### 4.1. Слои

Presentation — Service — Repository — Provider — DAO/DataStore/Cache.
Gateway — рядом с Repository, для внешних систем (Firestore), используется SyncService.

### 4.2. Три понятия (НЕ ПУТАТЬ)

ServiceProvider = DI-регистрация (Hilt @Module), аналог services.yaml.
Provider = источник данных НИЖЕ Repository, аналог EntityManagerInterface.
Gateway = обёртка над внешней системой, аналог HTTP Client.

### 4.3. Provider

Ниже Repository, не между Service и Repository. RepositoryImpl делегирует Provider-у. При одном источнике Provider не вводится.

### 4.4. Gateway

Обёртка над внешней системой. Живёт рядом с Repository. Используется SyncService. Не вводить сейчас. Появится на Фазе 3.

### 4.5. Маппинг Symfony — KnitTrac

services.yaml — Hilt @Module.
Service — *Service.
Doctrine Repository — *Repository.
EntityManager — *Dao.
Entity — *Entity.
DTO — *Dto.
EventDispatcher — _effect.emit.

### 4.6. Пакеты

core — Result, AppError, TimeProvider, LocaleService, SyncStatus, logging, localization, common.
data — dto, local, mapper, repository, di.
domain — entity, repository, service.
platform — timer, service, notification, di.
presentation — feature_*, common.

---

## 4.5. АРХИТЕКТУРНЫЕ ПРИНЦИПЫ

### Пять источников истины (приоритет при конфликте)

1. Clean Architecture
2. DDD
3. SOLID
4. Symfony-подобность
5. Clean Code

### 4.5.1. Clean Architecture

1. Зависимости направлены внутрь.
2. Domain не знает про Android. В domain/ запрещены import android.*, androidx.*, com.google.gson.*, androidx.room.*. Проверяется архитектурным тестом (День 4).
3. Границы через интерфейсы (domain — интерфейс, data/platform — реализация, Hilt @Binds).
4. Сущности пересекают границы, DTO — нет.
5. Use case = один сценарий.

### 4.5.2. DDD

Entity — Project, Session.
Value Object — Duration, ProjectName, ThemeMode.
Aggregate — Project + Session (FK CASCADE).
Repository — ProjectRepository, SessionRepository.
Domain Service — AddProjectService, SaveSessionService.

1. VO только в Domain. Приватный конструктор, три фабрики: create (throws), createOrNull, createOrDefault.
2. Persistence Ignorance. Entity не знает про VO. ProjectEntity.totalTimeSeconds: Long, не Duration.
3. Пример: SessionEntity.durationSeconds: Long — OK. SessionEntity.duration: Duration — нет, Room не умеет.
4. Инварианты в VO.
5. ProjectName (VO) vs String name в Entity — подтверждающий пример.

### 4.5.3. SOLID

S — одна причина изменения. ProjectRepositoryImpl меняется только при изменении хранения проектов.
O — новый AppError приводит к ошибке компиляции в when.
L — ProjectRepositoryImpl полностью заменяет ProjectRepository. Пример нарушения: updateTotalTime возвращал Success при rows == 0, исправлено в спринте 2c.
I — дробить интерфейс, если уже видно, что клиенты используют часть.
D — Service инжектит интерфейс, не impl. В конструкторе @Inject только интерфейсы и VO.

### 4.5.4. DI

Hilt — единственный контейнер.

1. Всё через @Inject constructor.
2. Scope на @Binds. Не на impl.
3. @Provides для внешних (Gson, DataStore, AppDatabase).
4. Квалификаторы для одинаковых типов (@IoDispatcher, @DefaultDispatcher).
5. @ApplicationContext только где реально нужен.
6. DataStore delegate один. Дубликат = рантайм-краш.

### 4.5.5. Clean Code

Имена: спецификация, произносимо, без типов. Глагол для метода, существительное для класса.
Функции: максимум 30 строк, один уровень абстракции, максимум 5 параметров, ранний возврат.
Комментарии: только WHY. KDoc на русском. TODO только с issue.
Формат: 4 пробела, без trailing whitespace.

### 4.5.6. Symfony-подобность

Совпадает: Controller — ViewModel+Screen. Service — *Service. Repository. EntityManager — *Dao. Entity — *Entity. DTO — *Dto. services.yaml — Hilt @Module. Form — VO + ValidationError. EventDispatcher — _effect.emit.

Отличается (Android-специфика): Compose, MVI, Flow, Room.

При конфликте Android-идиома побеждает.

Запреты:
- Нет Manager (исключение LocaleService до Дня 4).
- Нет Helper, Utils, Handler.
- Нет ServiceProvider в коде приложения.
- Нет Provider между Service и Repository.

### 4.5.7. Что проверяется автоматически

Clean Architecture — Detekt ForbiddenImport + DomainLayerTest.
SOLID (SRP) — Detekt LongMethod, LargeClass.
SOLID (DIP) — ручной review + architecture test.
DI (scope) — кастомное @Singleton на impl.
Clean Code (имена) — Detekt NamingConvention.
Clean Code (функции) — Detekt LongParameterList, ReturnCount.
Clean Code (комментарии) — Detekt ForbiddenComment (отключено).
Symfony (суффиксы) — Detekt ClassNaming.

Не проверяется автоматически: VO vs примитив, границы агрегатов DDD, уровень абстракции.

### 4.5.8. Приоритеты при конфликте

1. VO vs примитив в Entity: Persistence Ignorance.
2. Дробить класс: SOLID.
3. Symfony-паттерн vs Android-идиома: Symfony-запрет, если идиома не улучшает читаемость.
4. Функция более 30 строк: лимит с оговоркой.
5. Ручной код vs инструмент: инструмент.

---

## 5. ЖЁСТКИЕ ПРАВИЛА КОДА

1. KDoc на русском к классу и публичному методу.
2. Имена — английский camelCase. Не backtick-русские.
3. Комментарии внутри методов — русский.
4. Без markdown в KDoc.
5. В commit не упоминать KDoc, не упоминать BUILD SUCCESSFUL.
6. KDoc-парность через grep -o: количество /** должно равняться */.
7. Никаких file-level @Singleton на impl — только на @Binds.

---

## 6. cat И HEREDOC

Когда cat с heredoc: только для файлов без кириллицы. Порог по строкам не важен.

Проблема: heredoc портит многострочные вставки с русским. История: EmptyStateView.kt, TimerForegroundService.kt, TimerManagerImplTest.kt.

Когда python3 + patch(): всегда для файлов с кириллицей.

def patch(path, old, new, expected, label): читает файл, считает old, если не равно expected — падает, иначе заменяет и пишет.

def write_new(path, content, label): если файл существует — падает, иначе создаёт.

Свойства: expected падает до записи. write_new падает, если файл существует. Кириллица корректно в UTF-8.

Проверка после записи (для созданного или изменённого .kt-файла): head/tail, KDoc-парность через grep -o, отсутствие маркера завершения heredoc внутри файла.

---

## 7. GIT WORKFLOW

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

---

## 12.5. САМОПРОВЕРКА ПОСЛЕ ПАТЧА

Уровень 1. Файл не испорчен. KDoc-парность, нет маркеров heredoc.
Уровень 2. Изменения соответствуют. grep новой и старой сигнатуры.
Уровень 3. Git status корректен. Ровно N файлов M/A.
Уровень 4. Кодировка. file = UTF-8, не UTF-16.

Если хоть один не прошёл — git checkout -- файл.

---

## 12.6. ЧЕК-ЛИСТЫ ПЕРЕД PUSH

### 12.6.1. До коммита (5 пунктов)

1. Сборка зелёная, число тестов сверено с XML-отчётом.
2. git status --short — ровно N файлов.
3. KDoc-парность не сломана.
4. Нет маркеров heredoc в .kt.
5. Ручной прогон grep-проверок из 12.5.

XML-отчёт: app/build/test-results/testDebugUnitTest/*.xml.

### 12.6.2. До релиза / важного коммита (11 пунктов)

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

### 12.6.3. Код-ревью фичи (структурное)

Архитектура: границы слоёв, зависимости обоснованы, нет god-классов, нет методов более 30 строк.
DI: всё через конструктор, нет @Singleton на impl, scope на @Binds, один DataStore delegate.
Ошибки: все catch логируют, CancellationException пробрасывается, нет голых catch без тела.
Тесты: покрытие, camelCase-имена, без Thread.sleep, диспетчеры через Dispatchers.setMain.
Git: один коммит = одна операция, сообщение по стандарту, число тестов указано.

### 12.6.4. Общее ревью проекта

Триггер: перед коммитом в domain, data/repository, di, перед релизным тэгом.

Скрипт в WSL проверяет: файлы более 400 строк, известный техдолг (P1), блокеры (TODO без issue, FIXME, HACK, XXX, println, double-bang, UTF-8, KDoc-парность, DataStore delegate), git status, git log.

После Дня 1 удалить из скрипта пункты, покрытые detekt.yml: @Singleton, AppErrorMapper, TODO, FIXME, HACK, println, KDoc-парность.

### 12.6.5. Порядок перед push

1. Сборка PowerShell: .\gradlew.bat clean test.
2. Сверить число тестов с XML.
3. Чек-лист 12.6.1 (5).
4. Скрипт 12.6.4 (если триггер).
5. git status --short.
6. git add явно, не git add .
7. git commit по стандарту.
8. git log --oneline -3.
9. git push origin main.

Запрещено: push без сборки, git add ., коммит без числа тестов, force-push без --force-with-lease.

---

## 12.7. САМОПРОВЕРКА ПОСЛЕ PUSH

git log --oneline -3.

Проверить визуально, что HEAD совпадает с ожидаемым коммитом. При соло-разработке достаточно — push через SSH подтверждается выводом git push.

Если push не прошёл (rejected, error) — разбираться по выводу git push, без дополнительных git fetch.

---

## 12.8. DEFINITION OF DONE

Фича готова, если:

1. Проходит .\gradlew.bat clean test, число сверено с XML.
2. Новые ветви логики покрыты тестами.
3. Пройден чек-лист 12.6.2.
4. Пройден чек-лист 12.6.1.
5. В commit message указано, какие принципы из 4.5.8 конфликтовали и почему выбран приоритет. Если конфликтов не было — явно написать «конфликтов не было».

---

## 12.9. WORKFLOW НОВОЙ ФИЧИ

ИИ не пишет код новой фичи, пока не пройдены фазы 1–3 и пользователь не подтвердил план.

Триггер: новая функциональность.

Не триггер: KDoc, форматирование, переименование локальной переменной, опечатка, правка одного теста. Для сжатого workflow — одна строка плана и «делаю, ок?».

Фаза 1. Разведка. Прочитать HANDOVER.md. grep по сущностям. Прочитать все файлы, которых фича коснётся. Проверить похожие фичи, техдолг, ROADMAP, TECHDEBT. Критерий выхода: ИИ назвал ВСЕ файлы и обосновал полноту. Если фича триггерит изменение в domain, data/repository, di, AndroidManifest.xml, схеме БД или public API — минимум один из названных файлов в этих пакетах.

Фаза 2. Проектирование. Влияние. Архитектура по слоям. SOLID. DDD. Идемпотентность. Безопасность. Надёжность. Экономия батареи. Для UI-only фичи часть пунктов N/A с обоснованием.

Фаза 3. План и схема (STOP). Схема потоков данных (ASCII или mermaid). Последовательность шагов. Оценка объёма. Риски. STOP.

Фаза 4. Реализация. Точно по плану. Патч через python3 и patch(expected=N). Самопроверка после каждого патча.

Фаза 5. Self-review (до сборки). SOLID. DDD. Безопасность (grep новых Timber, double-bang, System.currentTimeMillis, catch). Идемпотентность. Надёжность. Экономия батареи. Соответствие плану. Чек-листы 12.6.1 п. 3, 4, 5 и 12.6.2 п. 1, 2, 3, 4, 5, 6, 10.

Фаза 6. Сборка, тесты, коммит. PowerShell .\gradlew.bat clean test. Чек-листы 12.6.1 п. 1, 2 и 12.6.2 п. 7, 8, 9. Коммит через python (heredoc с кириллицей запрещён). Push.

### 12.9.1. Итоговый flow

разведка, проектирование, план плюс схема, STOP, реализация, self-review, СБОРКА, commit, push. Если фейл — обратно в реализацию.

### 12.9.2. Что запрещено

Начинать код без фаз 1–3. Пропускать STOP. Коммитить без зелёной сборки. Коммитить без self-review. Расширять scope за пределы плана. «Потом починим». Писать код до подтверждения плана. Heredoc для commit message с кириллицей.

---

## 12.10. ВЕТКИ

Все коммиты в main. Feature branches не создаются.

1. Соло-проект, нет PR-ревью.
2. Нет параллельной работы, merge commits запрещены.
3. Pre-commit hook работает одинаково.
4. Откат на main — git revert или git reset --hard HEAD~1.
5. Крупная экспериментальная переработка — git stash или отдельный коммит.

Правило пересматривается при появлении второго разработчика.

---

## 12.11. САМОПРОВЕРКА ДОКУМЕНТАЦИИ (docs)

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

## 14. СОСТОЯНИЕ — P1

**Все P1-блокеры из этого раздела закрыты.** Актуальный статус — см. `TECHDEBT.md`.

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

## 19. ЧТО НЕ ДЕЛАТЬ

Firebase не начинать (Фаза 3, 4-6 недель).
Gateway не вводить (даже тонкий).
Provider в код не вводить — источников пока один.
Backtick-тесты — переписаны в ноябре 2026 (правило стало стандартом, пункт удален).
Feature flags, Security, Performance — после релиза.

---

## 20. ПРАВИЛА РАБОТЫ С ИИ

1. Не доверять памяти — верифицировать grep или файлом.
2. Сборка до коммита.
3. Python плюс patch с expected. cat с heredoc — только без кириллицы.
4. Heredoc-маркеры проверять.
5. Кириллица — только UTF-8 через python.
6. git status --short до git add.
7. Коммит — одна операция.
8. Проверка после патча — KDoc, сигнатуры, git status.

Процессные уроки (сессия 19.10.2026):
1. `git add .` запрещён (HANDOVER §7). `git add -u` (tracked) + явный `git add` (новые).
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


### Post-commit sanity: `git ls-tree -r HEAD -- <new_file>`

Pre-commit (`gradlew test detekt`) валидирует **working tree**, не коммит. Если новый файл не добавлен в индекс (`git add -u` его пропускает, т.к. файл untracked), сборка пройдёт, коммит запушен, но в remote файла нет — build broken для всех, кто клонирует.

**Правило (post-commit, обязательно для каждого нового файла):**
1. До коммита: `git status --short` — проверить, что в `??` нет файлов, которые должны быть в коммите.
2. `git add -u` **+ явный `git add <path>`** для каждого нового файла.
3. `git ls-files --stage <new_file>` — файл в индексе.
4. После push: `git ls-tree -r HEAD -- <new_file>` и `git ls-tree -r origin/main -- <new_file>` — оба **не пустые**.

**Симптом нарушения:** pre-commit 3s (incremental, всё UP-TO-DATE), коммит запушен, `git ls-tree origin/main -- <new_file>` пуст. Пример: P1-D, `7e75b24` без `SessionId.kt` → `2d7b0fc` fix-forward.

## 21. ПРОФИЛЬ ПОЛЬЗОВАТЕЛЯ

decilya — backend-разработчик (Symfony, Laravel), пишет Android впервые, думает как архитектор. Стремится к подобию Symfony/Laravel. Работает в WSL и PowerShell. Проект соло, цель — читаемость через год и защита от ИИ-дрейфа.

Ценит: конкретику, критику без комплиментов, обоснование, честное «не знаю», аргументированный спор.

Не любит: «ты абсолютно прав» без обоснования, код без разведки, обещания «за 5 минут», игнорирование PII и Security.

---

## 21.5. СОХРАНЕНИЕ HANDOVER В РЕПОЗИТОРИЙ

Этот документ — HANDOVER.md в корне репозитория. Обновляется в конце каждой сессии.

Workflow:

1. Начало сессии: открыть HANDOVER.md из репозитория.
2. Работа по плану.
3. Конец: обновить HANDOVER.md — HEAD, тесты, что закрыто, что перенесено, новые P0/P1, фокус следующей сессии.
4. Если в сессии был код — обновить HANDOVER.md в том же коммите,
   что и код (шапка: HEAD, тесты; раздел 15; при необходимости раздел 14).
   Если сессия — только верификация без правок кода (прогон тестов,
   migration-тест) — отдельный коммит docs(handover). Push.
5. Передача: скопировать актуальный HANDOVER.md из репозитория.

Почему: восстановление из истории чата ненадёжно. HANDOVER.md — единственный источник истины.

---

## 22. СТРУКТУРА ФАЙЛОВ

Корень репозитория:

README.md — описание (UTF-8).
ROADMAP.md — план v1.0.
HANDOVER.md — этот документ.
AGENTS.md — правила для ИИ-агента.
.gitattributes — LF/CRLF (День 1).
.gitignore — дополнен (День 1).
.githooks/pre-commit — (День 1).

docs/architecture:

PHILOSOPHY.md, STANDARDS.md, TECHDEBT.md, CONTRIBUTING.md — справочник, enforcement, долг, процесс.
PROJECT_MAP.md — карта слоев и архитектурных фактов.
vo-pattern.md — паттерн VO.
rows-and-patterns.md — семантика рядов и схем, инварианты trg_progress_check.
pattern-editor-design.md — дизайн Pattern Editor (7f-B).

config/detekt:

detekt.yml — (День 1).
baseline.xml — 9 записей (День 1).

scripts:

_archive/check_standards_legacy.py — архив regex-валидатора (заменён на detekt).

app/src/main/java/com/knittrack/app:

KnitTracApplication.kt.
MainActivity.kt.
core — base (BaseUseCase, BaseFlowUseCase), common (AppError, Result, SyncStatus, AppErrorMapper), di (DataStoreModule, DispatchersModule), localization (LocaleService, CategoryLocalizer), logging (FileLoggingTree).
data — dto, local (entity, dao, AppDatabase), mapper, repository, di.
domain — entity, repository, service.
platform — timer (SystemTimeProvider), service (TimerForegroundService), notification, di.
presentation — feature_projects, feature_settings, feature_stats, feature_timer, common.

app/src/test — 486 тестов (972 прогона: debug + release).

app/proguard-rules.pro — Gson, Coroutines, attributes (не пуст).

app/build.gradle.kts.
build.gradle.kts — root, detekt plugin.
settings.gradle.kts.

gradle/libs.versions.toml — НЕ существует.

---

## 23. ОТКРЫТЫЕ ВОПРОСЫ И ТЕХДОЛГ

1. Detekt и ktlint — оба (detekt это AST, ktlint это форматирование).
2. Структура PHILOSOPHY.md — 500 строк верхняя оценка.
3. coding-standards.md — удалить или архивировать.
4. Firebase project — создавать на Фазе 3, не раньше.
5. Signing config JKS — День 5 или 7.
6. Play Console account — проверить до Фазы 5.

Техдолг (расширение detekt.yml, P2 после релиза):

Включить ForbiddenComment (TODO без issue).
Включить TooGenericExceptionCaught.
Включить SwallowedException.
Каждое правило — отдельный коммит с анализом нарушений.

---

## 11. СТРАТЕГИЧЕСКОЕ ВИДЕНИЕ (Product Vision, ноябрь 2026)

**Цель:** KnitTrack — «тихий убийца» на рынке приложений для вязания. Мы не просто копируем флагманов, мы решаем их системные проблемы. Наш девиз: **«Самый удобный, надежный, эффективный по батарее и честный»**.

### 11.1. Анализ конкурентов и их «болей»

| Приложение | Лучшее (забираем) | Боль (решаем) |
|---|---|---|
| **KnitCompanion** | Magic Markers (умная подсветка), режим фокуса | Устаревший дизайн, «неуклюжий» интерфейс, сложный порог входа |
| **Pattern Keeper** | Учет завершенных стежков (Tally) | Страх потерять прогресс (регулярные жалобы), ломается импорт PDF |
| **Knitting Buddy** | Удобный подсчет петель | Навязчивая реклама, сбор данных, жалобы на разряд батареи |
| **Stitchart / My Row Counter** | Простота, ряд-за-рядом | Отсутствие глубокой аналитики, слабая защита от случайных нажатий |

### 11.2. Наши конкурентные преимущества (The "Killer Features")

1. **Абсолютная надежность (Local-first).** Room + явные миграции + Undo-стек (уже есть). Данные пользователя не теряются никогда. Мы не зависим от облака для базовой работы.
2. **Честная статистика (D-инвариант).** Мы запрещаем считать петли в отрыве от ряда. Это фундамент для будущей аналитики, которой нет у конкурентов (кто сколько реально провязал).
3. **Идеальный UX (Material 3).** Никакой перегрузки. Все критически важные действия (добавить петлю, сменить ряд) — в один тап. Нулевая задержка тач-скрина.
4. **Энергоэффективность.** Никаких фоновых процессов при погашенном экране. Отрисовка Canvas только измененных ячеек (минимум перерисовок).
5. **Приватность и монетизация.** Ноль рекламы, ноль трекеров. Честная модель: базовый функционал бесплатно, PRO (бэкап, аналитика) — за разовую плату или адекватную подписку.

### 11.3. Roadmap (ближайшие шаги после 7f-D)

1. **7f-D (сейчас):** Редактирование схем (update operation, delete row, legend editor) + **D-инвариант (миграция v7→v8)**.
2. **7f-E (Умный холст):** Режим фокуса (подсветка только текущего ряда, затемнение остальных). Визуальная навигация.
3. **7f-F (Импорт):** Умный импорт PDF/картинок с распознаванием сетки.
4. **7f-G (Заметки):** «Карманы» — быстрые заметки, привязанные к конкретному ряду/петле.
5. **7f-H (Синхронизация):** Опциональный облачный бэкап (для тех, кто боится потерять устройство).

## 24. ЧТО ДЕЛАТЬ СЕЙЧАС

### Next

**Закрыто (сессии 18.11 и 15.12.2026):** P1 «Импорт идемпотентен» (`70c4e8f`, `99d6517`), P2 «Таймер-персистентность» (шаги 1/3–3/3), `withoutPatternLink` + `currentStitch` (`8e9a279`), логирование ошибки `saveTimerSnapshot` (`f78e3bb`), тест reboot в PAUSED (`3d2170d`), снят `@Singleton` с `BackupRepositoryImpl` (`bc21fbd`). Детали — §15.

**Закрыто также:** P2 remap id при импорте, вариант A (`093fd49`).

**План на будущее** (по приоритету; перед каждым пунктом — recon целевых файлов, план в 3 фазы: разведка → проектирование → STOP; статус устаревших пунктов в `TECHDEBT.md` сверять с кодом):

*Этап 1. P2, риски импорта*
1. UNIQUE `(pattern_id, row_number)` fail-fast: типизированный `ErrorCode.ImportConflict`, строки EN/RU, UI-диалог «Конфликт рядов, обновите бэкап». Вероятно затронет `ErrorCode`/`AppErrorMapper`/`Result.kt` — нужен тег `[Owner-approved: <файл>]`.
2. D-инвариант (`stitch > 0 → row != null`) в Domain (`Project.markRow` / `ProgressService`): сейчас защищён только триггером БД.

*Этап 2. P2, качество и надёжность*
3. Инфраструктура Compose-тестов (`createComposeRule` + Robolectric): разблокирует `TimerScreen` permission flow (P1-5), `ProjectsListScreen`, `PatternEditorScreenTest`, sheet и `CreatePatternDialog`.
4. `TimerForegroundService` без unit-теста (Robolectric `ServiceController`); мелочи P3-A (лишний `startService(ACTION_STOP)`), P3-B (`00:00:00` на паузе после рестарта).
5. Тест полного пути миграций v5→v10; дополнить `ProjectRepositoryImplRoomTest` (`getAllProjects`, `updateProjectProgress(rowId = null)`).
6. Производительность: `ProgressService.markNextRow` грузит схему 3 раза на клик, `MarkRowUseCase` дублирует загрузку, `getOperationsForRow` грузит legend на каждый вызов.
7. `PatternCanvas`: конфликт жестов (`awaitEachGesture` + `touchSlop`).

*Этап 3. P1/P2, архитектура (нужен отдельный дизайн)*
8. `AppDatabase` God Class (статус сверить с кодом), `Pattern`/`Project` God Aggregate, `PatternDirection` по OCP.

*Этап 4. P3 и подготовка к релизу*
9. Мёртвая таблица `project_progress`: удалить (миграция v11) или реализовать запись.
10. Перед Google Play: переименовать пакет `com.knittrackk.app`, property для FGS `specialUse` (TD-PT-14), ручная проверка PDF-экспорта, скриншоты и описание.
11. Мелочи: дубли SQL-триггеров (`MIGRATION_8_9` / `onCreate`), чистка detekt baseline, настройки DataStore в бэкап, accessibility-иконка списка операций, lazy-load операций на Canvas, стабильный UUID схемы в бэкапе (формат 1.4) для устойчивого remap.

*Окружение:* pre-commit хук работает из WSL (`wsl.exe -e bash -lc 'git commit ...'`); при `NoDefaultCurrentDirectoryInExePath=1` хук и AGENTS.md используют `.\gradlew.bat`.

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

### Roadmap (стратегическое видение)
См. **§11. СТРАТЕГИЧЕСКОЕ ВИДЕНИЕ** ниже.

**Полная история** — `git log --oneline`. Записи о HEAD и числе тестов в этом документе не поддерживаются (§12.11 П1).



## 25. УРОКИ КОДА (сессия 01.11.2026)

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

**Правило:** если в Domain Service >2 public метода — проверить, это 1 причина изменения или 2+? Если 2+ — разбить на 2 сервиса, композиция через inject.

### Урок 33. Координатор vs God ViewModel: 2–3 deps на координатора

ViewModel с >4 зависимостями — кандидат на декомпозицию через **Presentation Coordinators** (не путать с Domain Services, Урок 32).

**Признак God ViewModel:**
- 5+ причин изменения (таймер + сессия + проекты + прогресс + savedState).
- combine + N обработчиков Intent'ов + state-update'ы в одном классе.
- Каждый новый сценарий → +1 dep в конструкторе.

**Решение (P1-C, 02.11.2026):** декомпозиция `TimerViewModel` (5 deps → 3):
- `TimerSessionCoordinator` (2 deps: `TimerService`, `SaveSessionService`) — start/pause/reset/saveSession + elapsedTime/state/sessionStartTime.
- `ProjectProgressCoordinator` (2 deps: `GetAllProjectsService`, `MarkNextRowUseCase`) — projects flow + markNext.
- `TimerViewModel` (3 deps: 2 координатора + `savedStateHandle`) — оркестратор: combine, Intent dispatch, guards.

**Правила:**
1. Координатор — в `presentation/feature_X/`, не в `domain/`. Domain Services — отдельно.
2. Координатор — **не** содержит State. Только Flows и Result'ы. State собирает VM (combine).
3. VM — оркестратор: combine + Intent dispatch + guards (`isSaving`, `isMarkingRow`). Не содержит бизнес-логики.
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
- §7.1 п.1: `git add -u` **+ явный `git add <path>` для каждого нового файла**.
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
4. **Где константа** — grep по обоим путям: `domain/service/` и `data/repository/` (HANDOVER §24 может указывать не на тот файл).

**Пример (P2-5, 02.11.2026):** HANDOVER §24 указывал `UpdatePatternRowNumberService`, реально — `PatternRepositoryImpl.kt:398` (companion). UNIQUE/CHECK отсутствуют, арифметики нет, shift-запросы корректно исключают TEMP. Fix — 1 строка + KDoc.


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
- **P2-2 (шаг 1/3):** `TimerServiceImpl.saveSnapshot()` логирует `Result.Error` из `saveTimerSnapshot` через `Timber.e` (причина + `ErrorCode`). Контракт `Unit` не изменён. `FakeSettingsRepository.saveFailure` — эмуляция сбоя. +1 тест `saveSnapshotFailureIsLoggedAsError`. Тесты 527 → 528, Detekt 0.
- **P3-2 (шаг 2/3):** тест `restoreFromSnapshotPausedRebootClearsAndStaysIdle` — reboot в PAUSED очищает снимок и оставляет IDLE. Продакшн-код не менялся (`isReboot` не зависит от state), поэтому тест зелёный сразу: фиксирует поведение, красной фазы нет. Тесты 528 → 529, Detekt 0.
- **P3-1 (шаг 3/3):** снят `@Singleton` с `BackupRepositoryImpl` (PHILOSOPHY §9). `RepositoryModule.bindBackupRepository` уже был `@Binds @Singleton` — модуль не менялся. Тест `BackupRepositoryImplTest.implementationIsNotAnnotatedWithSingleton` (reflection). Закрывает пункт `@Singleton` на `BackupRepositoryImpl` из TECHDEBT-списка. Тесты 529 → 530, Detekt 0.
- **P2 remap id (шаг 4/4, вариант A):** импорт бэкапа с другого устройства при коллизии `patterns.id` / `pattern_rows.id`. `PatternDao.upsertPatterns` / `upsertRows` возвращают `Map<Long, Long>` переназначенных id: нет локальной записи — INSERT с id из бэкапа; та же схема (id + name + technique + direction) / тот же ряд той же схемы — UPDATE; чужая — INSERT с новым id. `BackupRepository.savePatternsBatch` / `savePatternRowsBatch` возвращают эту карту. `DataImporterImpl`: visitor вынесен в `RemappingImportVisitor`, переписывает `patternId` (ряды, символы, раппорты, проекты) и `patternRowId` (операции, `currentPatternRowId`). Идемпотентность повторного импорта сохранена. Ограничение — в `TECHDEBT.md`. +2 теста `ImportIdCollisionTest`. Тесты 530 → 532, Detekt 0.
