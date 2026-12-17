# AutoCam Recorder — Архитектура и технические решения

Документ описывает архитектуру приложения, выбранный стек, ключевые ограничения платформы Android
и принятые технические решения. Версия: этап 1 (проектирование).

---

## 1. Цели и границы

**Цель.** Надёжная длительная фоновая видеозапись с CameraX, разбиением на сегменты,
расписанием через AlarmManager, сохранением в выбранную пользователем папку и полной историей сессий.

**Главные приоритеты (в порядке важности):**

1. Сохранность уже записанных файлов.
2. Стабильность фоновой записи (свёрнутое приложение, выключенный/заблокированный экран).
3. Корректная работа в рамках системных ограничений Android (без обхода и без «теневых» приёмов).
4. Простой интерфейс: состояние записи + одна кнопка старт/стоп.

**Вне границ v1 (архитектурно предусмотрено, но не реализуется):** виджет, Quick Settings Tile,
циклическая запись с автоудалением, профили записи, экспорт журнала, удалённая передача файлов.

**Принципиально не делаем:** скрытие индикаторов камеры/микрофона, отключение обязательных
уведомлений FGS, маскировку записи, передачу видео на серверы, обход ограничений OEM.

---

## 2. Стек и версии

| Компонент | Версия | Комментарий |
|---|---|---|
| AGP | 9.5.3 | Максимальный поддерживаемый API — 37 |
| Gradle | 9.6.0 | Уже в wrapper, совпадает с требованием AGP 9.5 |
| JDK | 17 | Минимум и дефолт для AGP 9.5 |
| Kotlin | 2.2.10 (встроенный в AGP) | AGP 9 компилирует Kotlin сам; плагин `kotlin-android` **не применяется** |
| Compose Compiler | плагин `org.jetbrains.kotlin.plugin.compose` 2.2.10 | Версия обязана совпадать с KGP |
| KSP | 2.2.10-2.0.2 | Для Room и Hilt вместо kapt |
| compileSdk / targetSdk | 37 | Последняя стабильная платформа (android-37.0) |
| minSdk | 26 | Android 8.0 — требование промпта, стек это позволяет |
| Compose BOM | 2026.03.01 | Material 3. BOM 2026.12 требует compileSdk 37.1, установлен android-37.0 → взят совместимый BOM |
| CameraX | 1.7.0 (video, camera2, lifecycle, core) | Стабильная ветка |
| Hilt | 2.61 | DI, KSP |
| Room | 2.8.5 | Миграции, Flow |
| DataStore Preferences | 1.3.0 | Настройки |
| Navigation Compose | 2.10.2 | Навигация |
| Media3 ExoPlayer | 1.11.1 | Воспроизведение (1.12.0 пока rc — не берём) |
| WorkManager | 2.12.0 | Только вспомогательные задачи, НЕ запуск записи по расписанию |
| Coroutines | 1.11.0 | Flow/корутины |
| Timber | 5.0.1 | Логирование |

Правило: только стабильные версии; alpha/beta не допускаются без технической необходимости
и фиксации причины в этом документе.

**Замечания по сборке (этап 2):**
- AGP 9 built-in Kotlin: плагин `kotlin-android` не применяется; Compose-плагин версии 2.2.10
  выравнивает KGP до 2.2.10.
- KSP 2.2.x регистрирует generated-исходники через `kotlin.sourceSets`, что AGP 9 запрещает по
  умолчанию → в `gradle.properties` выставлен `android.disallowKotlinSourceSets=false`
  (документированный флаг совместимости).
- `hiltViewModel()` в androidx.hilt 1.4.0 переехал в пакет `androidx.hilt.lifecycle.viewmodel.compose`.
- Машина сборки ограничена по RAM (8 ГБ) → `org.gradle.jvmargs=-Xmx1024m`, `org.gradle.parallel=false`,
  сборка через `--no-daemon`, чтобы избежать OOM при компиляции Compose/KSP.

---

## 3. Структура слоёв (Clean Architecture, один модуль `:app`)

Один модуль — осознанное решение для этапа v1: меньше Gradle-конфигурации и времени сборки,
границы слоёв обеспечиваются пакетами и правилами зависимостей (проверяется ревью и тестами).
Выделение `:core:*` / `:feature:*` возможно позже без переписывания домена.

```
ru.wizand.autocamrecorder
├── App.kt                       (@HiltAndroidApp, Timber, планировщик на старте)
├── MainActivity.kt              (@AndroidEntryPoint, edge-to-edge, Compose host)
├── di/                          Hilt-модули (Database, DataStore, Repository, Dispatchers, Clock)
├── domain/
│   ├── model/                   RecordingSession, RecordingFile, RecordingSchedule, RecordingSettings,
│   │                            RecordingState, VideoQuality, CameraLens, AppError, enums
│   ├── repository/              интерфейсы: RecordingRepository, ScheduleRepository, SettingsRepository,
│   │                            StorageRepository, ErrorLogRepository
│   └── usecase/                 StartRecordingUseCase, StopRecordingUseCase, ObserveRecordingStateUseCase,
│                                CreateScheduleUseCase, SchedulingPolicy, ComputeStorageEstimateUseCase,
│                                ReconcileRecordingsUseCase, CheckReadinessUseCase
├── data/
│   ├── database/                AppDatabase, Migrations
│   │   ├── entity/              RecordingSessionEntity, RecordingFileEntity, RecordingScheduleEntity, ErrorLogEntity
│   │   └── dao/                 SessionDao, FileDao, ScheduleDao, ErrorLogDao
│   ├── repository/              реализации интерфейсов домена (маппинг entity <-> domain, Flow)
│   ├── preferences/             SettingsDataSource (DataStore): качество, камера, длительность, сегмент,
│   │                            звук, папка (URI), KEEP_SCREEN_ON, ECO_MODE, минимальный остаток места
│   └── storage/                 StorageManager (SAF, MediaStore fallback), FileNaming, SpaceChecker,
│                                MediaProbe (длительность/разрешение/целостность)
├── service/
│   ├── recording/               RecordingService (FGS camera|microphone), RecordingManager (CameraX),
│   │                            SegmentController (ротация файлов), RecordingSessionController,
│   │                            WakeLockGuard, ThermalWatcher, ServiceStateBus
│   └── notification/            RecordingNotificationFactory, NotificationChannels, StopRecordingAction
├── receiver/
│   ├── schedule/                ScheduleAlarmReceiver, ExactAlarmPermissionReceiver
│   └── boot/                    BootCompletedReceiver, TimeChangeReceiver, PackageReplacedReceiver
├── worker/maintenance/          OrphanFileCleanupWorker, DbFileReconcileWorker, ThumbnailWarmupWorker
├── presentation/
│   ├── navigation/              AutoCamNavHost, Destinations
│   ├── screens/
│   │   ├── dashboard/           DashboardScreen, DashboardViewModel, DashboardUiState
│   │   ├── schedule/            ScheduleListScreen, ScheduleEditScreen, ScheduleViewModels
│   │   ├── recordings/          RecordingsScreen, SessionDetailScreen, PlayerScreen, ViewModels
│   │   ├── settings/            SettingsScreen, PermissionsScreen (диагностика), EcoScreen
│   │   └── permissions/         PermissionsScreen, ReadinessViewModel, OemHints
│   ├── components/              StatusCard, RecordButton, ScheduleChip, QualitySelector, EmptyState...
│   └── theme/                   Color, Type, Theme (light/dark/system), Locale
└── util/                        TimeProvider, Formatters, Result wrappers, Extensions
```

**Правила зависимостей:** `presentation → domain ← data`, `service → domain` (+ `data` только через
интерфейсы репозиториев), `receiver/worker → domain|service`. UI не знает про CameraX, Room и Service
напрямую: только доменные модели и UseCase. Сервис не содержит бизнес-логику расписаний — только
исполнение команды «начать/остановить сессию с параметрами».

---

## 4. Компоненты и ответственность

| Компонент | Ответственность | Не делает |
|---|---|---|
| `RecordingService` | FGS, жизненный цикл записи, уведомление, таймеры сессии/сегментов, обработка ошибок камеры, публикация состояния | Не планирует расписания, не считает «следующее событие» |
| `RecordingManager` | Абстракция камеры: перечисление камер/разрешений, проверка совместимости, bind/unbind, подготовка `Recorder`, старт/стоп сегмента | Не принимает решений о длительности и сегментации |
| `SegmentController` | Ротация файлов по длительности, нумерация, «последний сегмент», гарантия финализации | Не работает с UI |
| `ScheduleManager` (domain/`usecase` + data) | CRUD расписаний, вычисление следующего запуска, регистрация/отмена AlarmManager, политика конфликтов | Не запускает камеру в обход системных правил |
| `StorageManager` | Проверка/выбор папки SAF, создание файлов, свободное место, проверка целостности, имена | Не хранит метаданные (это Room) |
| `RecordingRepository` | История сессий/файлов, состояние записи как `StateFlow`, сверка Room ↔ файлы | Не управляет камерой |
| `SettingsRepository` | DataStore-настройки как `Flow` | — |

### 4.1. `RecordingManager` — почему CameraX и как обеспечивается заменяемость

Интерфейс домена:

```kotlin
interface RecordingManager {
    suspend fun getAvailableLenses(): Set<CameraLens>
    suspend fun resolveSupportedQuality(lens: CameraLens, requested: VideoQuality): VideoQuality
    suspend fun prepare(lens: CameraLens, quality: VideoQuality, withAudio: Boolean): Result<Unit>
    fun startSegment(output: FileDescriptor, onFinalized: (SegmentResult) -> Unit): Result<Unit>
    fun stopSegment()
    fun release()
}
```

Реализация `CameraXRecordingManager` использует `ProcessCameraProvider` + `VideoCapture` + `Recorder`.
Домен и сервис работают только с интерфейсом, поэтому переход на Camera2 (при проблемах на конкретных
устройствах) не затрагивает бизнес-логику.

**Ключевое техническое решение.** CameraX требует `LifecycleOwner`. Сервис не является Activity,
поэтому `RecordingService` реализует `LifecycleOwner` через собственный `LifecycleRegistry`
(`ON_CREATE`/`ON_START`/`ON_RESUME` при старте записи, обратные переходы при остановке).
Камера биндится на `LifecycleOwner` сервиса, а не Activity — это и даёт запись в фоне и при
выключенном экране.

**Превью на главном экране в v1 отсутствует** (осознанно): `ProcessCameraProvider` — синглтон,
одновременный bind из Activity и Service конфликтует по use case. Дашборд показывает состояние
записи (таймер, счётчик фрагментов, объём), а не живой видоискатель. Это экономит батарею и
устраняет класс ошибок `IllegalArgumentException: Camera already bound`. Превью — возможное
расширение через единый контроллер камеры в отдельном модуле.

---

## 5. Запись и сегментация

### 5.1. Последовательность сессии

```
START (UI / alarm / notification) → StartRecordingUseCase
  → preflight: разрешения, папка, свободное место, нет активной сессии, камера доступна
  → RecordingService.startForeground(type = camera [| microphone])
  → RecordingManager.prepare(...)
  → segment N: open FD (StorageManager) → Recorder.prepareRecording → start
       ├─ VideoRecordEvent.Status → обновление таймера БД/уведомления
       ├─ сегмент заполнен (SegmentController) → stop() → Finalize → probe → Room
       └─ старт сегмента N+1
  → STOP (пользователь / лимит длительности / нет места / критическая ошибка)
       → stop() → Finalize → probe → Room → session.status = COMPLETED/FAILED
       → stopForeground(remove) → release camera
```

### 5.2. Сегментация файлов — принятое решение и ограничение

`Recorder` CameraX **не умеет** писать несколько файлов из одного кодировщика: каждый сегмент —
это отдельный `PendingRecording`/`Recording`. Реализация:

1. Каждый сегмент — отдельный MP4, полученный через `Recorder.prepareRecording(...)` с
   `FileDescriptorOutputOptions` (FD из `ContentResolver.openFileDescriptor(uri, "rw")`).
2. По таймеру `stop()` → ждём `VideoRecordEvent.Finalize` (файл гарантированно закрыт) →
   проверка целостности (`MediaMetadataRetriever`: длительность > 0, есть video track) →
   запись в Room → сразу старт следующего сегмента.
3. Имя: `AutoCam_yyyy-MM-dd_HH-mm_segNNN.mp4`; дата/время фиксируются на старте **сессии**,
   номер сквозной по сессии (совпадает с примером из требований).

**Ограничение (документируется явно):** между сегментами есть разрыв — остановка и финализация
кодировщика + повторный `prepare` занимают ориентировочно 300–1500 мс в зависимости от устройства
и кодека. Полностью бесшовная смена файла на уровне CameraX невозможна.

**Меры минимизации разрыва:** камера не перебиндивается между сегментами (`bindToLifecycle`
вызывается один раз на сессию); проверка целостности вынесена на `Dispatchers.IO`;
следующий сегмент стартует сразу после `Finalize`. Реализовано на этапе 4:
`SegmentController` (домен) + ротация в `RecordingService` + `MediaProbe`.

**Поведение при ошибке сегмента (реализовано):** ранее финализированные файлы сохраняются,
сессия завершается со статусом ошибки без автоматического цикла перезапусков. Повторные попытки
старта сегмента не выполняются, чтобы не создавать бесконечный цикл при отказе камеры/кодировщика.
**Запасной вариант**, если разрыв критичен: собственный конвейер `MediaCodec` + `MediaMuxer`
(непрерывный энкодер, ротация только муксера) — дороже в разработке и рискованнее по совместимости;
рассматривается как отдельное улучшение, а не как базовый путь.

### 5.3. Лимит длительности

У `Recorder` нет «максимальной длительности», поэтому лимит (10/20/60/120 мин, без ограничения)
реализуется корутинным таймером сессии в `RecordingService`: по достижении — корректный `stop()`
последнего сегмента и завершение сессии со статусом `COMPLETED`. Таймер считается по
`SystemClock.elapsedRealtime()` (устойчив к смене системного времени).

### 5.4. Обработка сбоев

| Сбой | Реакция |
|---|---|
| `VideoRecordEvent.Finalize` с ошибкой | Пометить сегмент `FAILED`, сохранить предыдущие, лог, 1 повторная попытка сегмента, затем останов сессии с `FAILED` |
| Камера занята другим приложением | Останов с `ERROR_CAMERA_IN_USE`, уведомление с объяснением, лог |
| Нехватка места | Проверка раз в 5 с (порог из настроек, по умолчанию 500 МБ) → корректный останов |
| Ошибка кодировщика/перегрев | Останов, лог с кодом, запрет автоперезапуска (без циклов) |
| Процесс убит системой | `START_NOT_STICKY`; при следующем старте `ReconcileRecordingsUseCase` находит «висящую» сессию и восстанавливает метаданные по факту файлов |
| Потеря доступа к папке SAF | Останов, понятная ошибка + предложение выбрать папку заново; предыдущие файлы не трогаем |

Политика повторов: **не более одного** автоматического повтора на сегмент и **не более двух**
попыток восстановления сессии на один старт. Далее — только уведомление и лог.

---

## 6. Хранение

### 6.1. Выбор папки

Реализовано на этапе 5 (`DefaultRecordingStorage`, `SettingsScreen`), переработано на этапе
функциональных исправлений (видимость в галерее):

- **Папка по умолчанию, API 29+:** запись напрямую через CameraX `MediaStoreOutputOptions`
  в `Movies/AutoCamRecorder` (`DISPLAY_NAME`, `MIME_TYPE`, `RELATIVE_PATH`). `IS_PENDING`
  ведёт CameraX: незавершённый сегмент не виден в галерее; финальный URI берётся из
  `VideoRecordEvent.Finalize.outputResults`. Свои файлы — без разрешений.
- **Папка по умолчанию, API 26–28:** `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion=28`, runtime).
  Сегмент пишется во временный приватный файл (`getExternalFilesDir(Movies)/AutoCam`), после
  финализации переносится в публичный `Movies/AutoCamRecorder` и сканируется
  `MediaScannerConnection`. Незавершённая запись в галерею не попадает.
- **Выбранная пользователем папка (SAF):** `ACTION_OPEN_DOCUMENT_TREE` +
  `takePersistableUriPermission` (read+write), URI хранится в DataStore. Сегмент создаётся
  со скрытым именем (префикс `.`), после финализации переименовывается в финальное —
  галерея индексирует только готовые файлы. Запись напрямую в FD папки; при сбое создания
  документа — fallback на папку по умолчанию.
- Удаление/переименование (`RecordingFileOperator`) поддерживает `file://`, SAF-документы и
  `content://media/...` (через `ContentResolver`). Воспроизведение и миниатюры работают по
  URI из БД для всех вариантов.
- `ReconcileRecordingsUseCase` импортирует осиротевшие файлы (в т.ч. из MediaStore),
  дедуплицируя по URI и имени, и очищает зависшие `IS_PENDING`-записи/скрытые SAF-документы.

**Контроль места:** `freeSpace()` измеряет том фактической записи. Для SAF-папки том определяется
по document id (`primary:` или id тома SD-карты) и измеряется корректным `StatFs`; если том
определить нельзя (сторонний SAF-провайдер), используется оценка основного тома с честной пометкой
«приблизительно» (≈ на дашборде). Во время записи `SpaceWatcher` проверяет место раз в 5 с и
корректно останавливает сессию при падении ниже порога из настроек (§5.4).

### 6.2. Модель данных Room (v1)

`RecordingSessionEntity`: `id`, `startTime`, `endTime`, `status` (RUNNING/COMPLETED/FAILED/INTERRUPTED),
`quality`, `cameraLens`, `segmentDurationMinutes`, `totalDurationMs`, `errorMessage`, `scheduleId?`.

`RecordingFileEntity`: `id`, `sessionId` (FK, index), `uri`, `fileName`, `fileSize`, `durationMs`,
`width`, `height`, `creationTime`, `segmentIndex`, `status` (WRITING/OK/FAILED/MISSING).

`RecordingScheduleEntity`: `id`, `name`, `type` (ONCE/DAILY/WEEKDAYS), `startAt` (epoch для ONCE),
`startMinuteOfDay`, `durationMinutes` (0 = до ручной остановки), `daysMask`, `enabled`, `quality`,
`cameraLens`, `segmentMinutes`, `withAudio`, `lastRunAt`, `nextRunAt`.

`ErrorLogEntity`: `id`, `timestamp`, `severity`, `source`, `code`, `message`, `sessionId?`.

Миграции — только явные `Migration`, `exportSchema = true`, схема в `app/schemas`.
Никаких `fallbackToDestructiveMigration`.

### 6.3. Сверка и восстановление

`ReconcileRecordingsUseCase` при старте приложения и после аварийных завершений (пропускается,
если запись активна):
сессии `RUNNING` без живого сервиса → `INTERRUPTED`, файлы `WRITING` → проверка `MediaProbe`:
валидный → `OK` с заполнением длительности/разрешения, нулевой/битый → `FAILED` (не удаляем без
согласия пользователя). Файлы `OK`, физически отсутствующие → `MISSING`. Пустые не-`RUNNING`
сессии удаляются. Файлы в хранилище без записи в Room → добавляются как осиротевшие (дедупликация по
URI и имени). Зависшие `IS_PENDING`-записи MediaStore и скрытые SAF-документы очищаются.
Удаление файла из приложения (`DeleteRecordingFileUseCase`) сначала удаляет файл физически и
только при успехе — запись в БД; если это был последний файл сессии, сессия удаляется, иначе
пересчитываются её счётчики (`RoomRecordingRepository`).

---

## 7. Расписание: системные ограничения и стратегия (ключевой анализ)

### 7.1. Факты, на которых построено решение

1. **Android 12+ (API 31+).** Запуск FGS из фона запрещён, кроме исключений
   (`ForegroundServiceStartNotAllowedException`). Исключения включают: действие пользователя в UI,
   взаимодействие с уведомлением, точный будильник (exact alarm), `BOOT_COMPLETED`,
   `TIME_SET`/`TIMEZONE_CHANGED`, отключённую оптимизацию батареи и др.
2. **Android 14+ (API 34+).** Для FGS типа `camera`/`microphone` дополнительно проверяется
   while-in-use разрешение **в момент создания сервиса**. Если приложение в фоне — разрешение
   формально отсутствует, система бросает `SecurityException`. Исключения для while-in-use:
   запуск системным компонентом, взаимодействие с виджетом, **взаимодействие с уведомлением**,
   `PendingIntent` от другого видимого приложения, DPC, `VoiceInteractionService`,
   `START_ACTIVITIES_FROM_BACKGROUND`. **Точного будильника в этом списке нет.**
3. **Android 15+ (API 35+).** Из `BOOT_COMPLETED` запрещён запуск FGS типов `camera`, `microphone`,
   `dataSync`, `mediaPlayback`, `phoneCall`, `mediaProjection`. Разрешение `SYSTEM_ALERT_WINDOW`
   даёт исключение только при видимом overlay-окне (и не снимает while-in-use ограничение).
4. **Android 16+ (API 36+).** Дополнительных запретов именно на camera FGS не введено;
   сохраняются ограничения 14/15. Ограничения ориентации на больших экранах и predictive back
   учтены в UI.

**Вывод (важно и задокументировано в README):** начиная с Android 14 **гарантированный
автоматический старт камеры из полностью фонового состояния невозможен** ни через AlarmManager,
ни через WorkManager, ни через сервис-«сторож». Это не ограничение реализации, а политика ОС.
Поэтому приложение реализует два сценария и не обещает третьего.

### 7.2. Сценарии запуска по расписанию

| Условие | Поведение |
|---|---|
| **Режим ожидания (standby), Android 14+** — приложение открыто на переднем плане, экран удерживается включённым (`FLAG_KEEP_SCREEN_ON`), яркость минимальна (эко-режим) | Приложение «используемо», while-in-use разрешение камеры действует → будильник легально стартует camera FGS автоматически. **Основной рекомендованный сценарий надёжного автозапуска на 14+.** |
| Устройство ≤ Android 13 (API ≤ 33) и есть разрешение на точные будильники | Будильник → receiver → `startForegroundService` с типом `camera` (+`microphone`). Ожидаемый автозапуск |
| Android 14+ (API 34+), приложение ушло в фон / экран выключен / телефон заблокирован | Автозапуск **невозможен**. Показываем высокоприоритетное уведомление «Запись по расписанию — нажмите, чтобы начать». Нажатие = взаимодействие с уведомлением → легальный запуск camera FGS. Факт и причина отказа пишутся в журнал (`AUTO_START_BLOCKED_BY_OS`) и видны в истории |
| Android 14+, приложение на переднем плане в момент срабатывания | Автозапуск разрешён (приложение видимо) |
| Нет разрешения `SCHEDULE_EXACT_ALARM` | Планируем `setAndAllowWhileIdle` (может сработать с задержкой до десятков минут вне Doze / при выходе из Doze); в диагностике — статус «точность не гарантирована» и кнопка запроса |
| После перезагрузки | `BOOT_COMPLETED` → только **перерегистрация будильников** и сверка состояния. Запуск камеры не выполняется (запрещено с Android 14/15). Если расписание пропущено — уведомление «Пропущено по причине перезагрузки» |
| Изменение времени/часового пояса, обновление приложения | Пересчёт `nextRunAt` и перерегистрация всех будильников |

### 7.2.1. Режим ожидания (standby) — основная стратегия для Android 14+

Пользователь оставляет приложение открытым в эко-режиме: полноэкранный чёрный фон,
минимальная яркость, `FLAG_KEEP_SCREEN_ON`. Пока Activity видима и экран не гаснет:

- приложение находится в foreground-состоянии, `CAMERA`/`RECORD_AUDIO` действуют (while-in-use);
- срабатывание точного будильника → receiver → `startForegroundService(camera)` **разрешено**;
- запись стартует автоматически, без участия пользователя.

Это не обход ограничений, а легальное использование foreground-состояния (аналогично
видеоняне/радионяне, которые держат экран включённым).

**Честные ограничения режима ожидания (показываются в UI):**
- работает, только пока приложение открыто и экран включён; блокировка телефона кнопкой
  питания или уход в другое приложение прерывают режим → снова сценарий «уведомление»;
- повышенный расход батареи (на OLED чёрный экран экономичен, на LCD — нет);
- на некоторых OEM (в т.ч. Xiaomi/MIUI/HyperOS) системный таймаут сна может гасить экран
  поверх `FLAG_KEEP_SCREEN_ON` — помогает системная опция «Не выключать экран при зарядке»
  (Stay awake) и отключение оптимизации батареи для приложения;
- риск выгорания OLED при статичных элементах — в эко-режиме статичных ярких элементов нет
  (только тусклый текст статуса, периодически смещаемый).

Режим ожидания включается кнопкой на дашборде («Режим ожидания») и в настройках расписания
(опция «держать экран включённым до старта»). Реализация — этап 2 (эко-экран) и этап 6
(интеграция с расписанием).

### 7.3. Регистрация будильников

- Один `PendingIntent.getBroadcast` на расписание, `requestCode = schedule.id`,
  `FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT`.
- Тип: `RTC_WAKEUP`, `setExactAndAllowWhileIdle` (при наличии разрешения) либо
  `setAndAllowWhileIdle` / `setWindow` при его отсутствии.
- Повторяемость: повторяющиеся будильники не используются. После срабатывания receiver
  вычисляет следующее вхождение (`ZonedDateTime`, `ZoneId.systemDefault()`) и регистрирует заново.
- «Пересечения»: активна только одна сессия. Если приходит сигнал второго расписания во время
  записи — он **пропускается**, пишется `SCHEDULE_SKIPPED_OVERLAP`, пользователь видит это в истории
  и в карточке расписания. Политика конфликта явно показывается в UI расписаний.
- `nextRunAt` пересчитывается и кэшируется в Room для мгновенного показа на дашборде.

### 7.4. Что не используется для запуска

WorkManager — **не** механизм запуска камеры (периодические задачи ≥15 мин, нет гарантии времени,
и с Android 14 он не обходит while-in-use). WorkManager применяется только для обслуживания
(сверка БД/файлов, миниатюры, уборка).

---

## 8. Разрешения (сводно; детально — `docs/PERMISSIONS.md`)

| Разрешение | Когда | Зачем | Тип |
|---|---|---|---|
| `CAMERA` | всегда | запись | runtime |
| `RECORD_AUDIO` | если включён звук | звук | runtime |
| `POST_NOTIFICATIONS` | API 33+ | обязательное уведомление FGS + уведомления расписаний | runtime |
| `FOREGROUND_SERVICE` | API 28+ | FGS | normal |
| `FOREGROUND_SERVICE_CAMERA` | API 34+ | тип `camera` | normal |
| `FOREGROUND_SERVICE_MICROPHONE` | API 34+ | тип `microphone` | normal |
| `SCHEDULE_EXACT_ALARM` | API 31+ | точный старт по расписанию | special access |
| `RECEIVE_BOOT_COMPLETED` | всегда | восстановление расписаний | normal |
| `WAKE_LOCK` | всегда | удержание CPU во время записи | normal |
| `WRITE_EXTERNAL_STORAGE` | API 26–28 (`maxSdkVersion=28`) | папка по умолчанию `Movies/AutoCamRecorder` на Android 9 и ниже | runtime |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | опционально | не запрашиваем напрямую, ведём в настройки; в манифесте **не** объявляем (Play-политика) | — |
| SAF persistable URI | всегда | папка сохранения | special access (per-URI) |

`WRITE_EXTERNAL_STORAGE` используется только на API 26–28 (`maxSdkVersion="28"`) для папки по
умолчанию; на API 29+ запись идёт через MediaStore без широких разрешений.
`MANAGE_EXTERNAL_STORAGE` **не используется**.
`USE_EXACT_ALARM` не используем (ограниченная категория Play) — только `SCHEDULE_EXACT_ALARM`
с корректным fallback.

---

## 9. Экран и питание

- `FLAG_KEEP_SCREEN_ON` включается в двух случаях: (а) активная запись при включённой настройке
  «Не выключать экран во время записи»; (б) **режим ожидания** (standby, §7.2.1) — пока пользователь
  держит приложение открытым до старта по расписанию. Снимается при остановке/выходе из режима.
- Энергосберегающий (эко) режим: полноэкранный чёрный Compose-экран, минимальная яркость
  (`window.attributes.screenBrightness = 0.01f`, восстанавливается при выходе), скрытые элементы,
  двойное касание с защитой от случайного выхода (двойной тап + короткий таймаут подтверждения,
  блокировка выхода первые 2 секунды). Явно документируется, что это не отключает подсветку
  на всех матрицах и не заменяет блокировку экрана.
- Эко-экран одновременно является экраном режима ожидания: показывает тусклый статус
  («Ожидание записи по расписанию», ближайшее событие) и удерживает экран включённым.

---

## 10. Навигация, UI, локализация

- `Navigation Compose`, типы маршрутов — sealed `Destinations`: `dashboard`, `schedule`,
  `schedule/edit/{id}`, `recordings`, `recordings/session/{id}`, `player/{fileId}`, `settings`,
  `permissions`, `eco`.
- MainActivity: edge-to-edge + `Scaffold` с `WindowInsets` (требование Android 15/16).
- Predictive back: навигация через `NavHost`/`BackHandler` — совместимо с Android 16.
- Material 3, light/dark/system, динамические цвета — опционально в настройках.
- Локализация: `values/` (английский по умолчанию), `values-ru/` — русский; все строки в ресурсах.
- Все разрушающие действия — через `AlertDialog`-подтверждение.

---

## 11. Риски и меры

| Риск | Влияние | Мера |
|---|---|---|
| Невозможность автозапуска камеры с Android 14+ | Высокое | Два сценария + честный UI + журнал причин (см. §7.2) |
| Разрыв между сегментами | Среднее | Минимизация, документирование, задел на MediaCodec-конвейер |
| OEM-агрессивный battery killer (Xiaomi/Huawei/Oppo/Realme/Samsung) | Высокое | Экран диагностики с инструкциями по автозапуску и фону, без обещаний |
| SAF-провайдер не даёт seekable FD | Среднее | Fallback: запись в cache → перенос |
| Перегрев/троттлинг при длинной записи | Среднее | `ThermalStatus` API 29+, снижение качества при `SEVERE`, лог |
| Процесс убит системой | Среднее | `START_NOT_STICKY` + сверка при следующем запуске |
| AGP 9 built-in Kotlin / KSP-совместимость | Среднее | Версии зафиксированы, проверка сборкой на этапе 2 |
| Нехватка места на SD-карте | Высокое | Контроль порога, оценка объёма до старта, корректный останов |

---

## 12. Зафиксированные архитектурные решения (ADR-сводка)

1. Один модуль `:app` с пакетной Clean Architecture — быстрее и достаточнее для v1.
2. CameraX, а не Camera2 — стабильность и скорость; Camera2 возможен за интерфейсом `RecordingManager`.
3. Сегментация через последовательность `Recorder`-сессий — надёжность важнее бесшовности.
4. Запись напрямую в SAF-FD с fallback на cache+move.
5. `ScheduleManager` — свой планировщик поверх AlarmManager, WorkManager только для обслуживания.
6. Один активный сеанс записи; пересечения расписаний — пропуск с журналированием.
7. Без live-превью на дашборде — устраняет конфликт bind камеры.
8. Автозапуск камеры в фоне не гарантируется и не обещается; UI честно отражает ограничение.
9. **Режим ожидания (standby)** — основной путь надёжного автозапуска на Android 14+: приложение
   открыто в эко-режиме с удержанием экрана; это легальное foreground-состояние, а не обход.
