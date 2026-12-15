# План реализации AutoCam Recorder

План разбит на этапы из `PROMPT.txt`. Переход к следующему этапу — только после успешной сборки
и базовых проверок текущего. После каждого этапа обновляется `README.md`.

## Этап 1. Анализ и проектирование ✅

- [x] Изучены требования `PROMPT.txt`
- [x] Проверены актуальные стабильные версии библиотек (AGP 9.5.3, Gradle 9.6.0, CameraX 1.7.0, Room 2.8.5 и др.)
- [x] Проанализированы ограничения FGS/camera на Android 12–16 и разрешения точных будильников
- [x] Выбрана стратегия расписаний с двумя сценариями (см. ARCHITECTURE.md §7)
- [x] Подготовлена структура пакетов Clean Architecture
- [x] Созданы `ARCHITECTURE.md`, `docs/PERMISSIONS.md`, `docs/TEST_PLAN.md`, `IMPLEMENTATION_PLAN.md`

**Результат:** архитектура и план готовы, структура папок создана.

## Этап 2. Базовый проект ✅

**Цель:** собираемый APK с Compose, Material 3, Hilt, Navigation, темой и рабочей навигацией.

Задачи:
1. [x] Version Catalog: зафиксированы версии, подключены KSP, Compose plugin, Hilt, DataStore, Navigation, Timber, MockK.
2. [x] `build.gradle.kts`: Kotlin DSL + built-in Kotlin AGP 9 (без `kotlin-android`), KSP, Compose, build features, compile/target 37, min 26.
3. [x] Hilt: `App` (`@HiltAndroidApp`), `MainActivity` (`@AndroidEntryPoint`), модуль DI (`AppModule`).
4. [x] Тема Material 3 (light/dark/system), edge-to-edge, строки ru/en.
5. [x] Навигация: `dashboard`, `schedule`, `recordings`, `settings`, `permissions`, `eco`.
6. [x] Экраны с реальным подключением к ViewModel и настройкам (DataStore), без фиктивных кнопок.
   Состояние записи берётся из временного `UnavailableRecordingController` с честным статусом
   «Запись ещё не подключена» (замена в этапе 3). Кнопка старта disabled с пояснением.
7. [x] Unit-тесты (JUnit + MockK): `DashboardViewModelTest` (4), `SettingsViewModelTest` (3).
8. [x] Дополнительно: эко-экран режима ожидания (удержание экрана, мин. яркость, двойной тап
   с защитой) и экран диагностики разрешений с реальными статусами и запросами.

**Проверка:** `assembleDebug` ✅, `testDebugUnitTest` ✅ (7/7), `lintDebug` ✅ (0 ошибок).

## Этап 3. Камера и запись ✅

**Цель:** реальная запись видео в FGS, ручной старт/стоп, работа в фоне и при выключенном экране.

1. [x] `RecordingManager` + `CameraXRecordingManager`: список камер, resolve качества (480/720/1080 + fallback), звук.
2. [x] `RecordingService`: FGS `camera` [+`microphone`], LifecycleRegistry, уведомление со статусом/таймером/кнопкой Stop, `START_NOT_STICKY`, wake lock с продлением каждые 5 мин.
3. [x] `StartRecordingUseCase` / `StopRecordingUseCase` / `ObserveRecordingStateUseCase`: идемпотентность (вторая запись не запускается).
4. [x] Preflight: CAMERA/RECORD_AUDIO, папка, место; FGS-тип проверяется системой при старте.
5. [x] Публикация состояния в UI (RecordingStateBus); дашборд: таймер, фрагменты, размер, качество, камера, свободное место.
6. [x] Unit-тесты: FileNaming (2), Formatters (5), ServiceRecordingController (5), DashboardViewModel (3).

**Ограничения текущей реализации (переходят в этап 4):**
- один непрерывный файл за сессию; ротация фрагментов ещё не подключена;
- файл пишется в `getExternalFilesDir(Movies)/AutoCam` (SAF-папка — этап 5);
- Room-история — этап 5.

**Проверка:** `assembleDebug` ✅, `testDebugUnitTest` ✅ (18/18), `lintDebug` ✅ (0 ошибок).
Device-тесты (свёрнутое приложение, выключенный экран) — после этапа 4.

## Этап 4. Разделение файлов ✅

1. [x] `SegmentController`: план 5/10/15 мин, ожидаемое число фрагментов, ротация, лимит сессии.
2. [x] Ротация в `RecordingService`: `stop()` → `Finalize` → `MediaProbe` → следующий файл
   (`AutoCam_yyyy-MM-dd_HH-mm_segNNN.mp4`), камера не перебиндивается.
3. [x] Лимит сессии 10/20/60/120 мин / без ограничения — корректная остановка последнего файла.
4. [x] `MediaProbe`: проверка длительности/разрешения/размера; битый сегмент не рушит сессию молча.
5. [x] Счётчик завершённых фрагментов и суммарный размер в UI; номер фрагмента в уведомлении.
6. [x] Unit-тесты: `SegmentController` (9), `MediaProbe` (4).

**Задокументированное ограничение:** между фрагментами есть разрыв (остановка кодировщика +
повторный `prepareRecording`), ориентировочно 0.3–1.5 с. Полностью бесшовная ротация на CameraX
невозможна; см. ARCHITECTURE.md §5.2. При ошибке сегмента сессия завершается без цикла перезапусков,
ранее сохранённые файлы остаются нетронутыми.

**Проверка:** `assembleDebug` ✅, `testDebugUnitTest` ✅ (31/31), `lintDebug` ✅ (0 ошибок).
Проверка реальных MP4 и разрыва — device-тест (чек-лист `docs/TEST_PLAN.md`).

## Этап 5. Хранение данных ✅

1. [x] Room: 4 entity (Session/File/Schedule/ErrorLog), DAO, `AppDatabase` v1, экспорт схемы `app/schemas/…/1.json`.
2. [x] `RoomRecordingRepository`: Flow истории сессий/файлов, CRUD; интеграция в `RecordingService`
   (сессия RUNNING → COMPLETED/FAILED, файл WRITING → OK/FAILED).
3. [x] SAF: выбор папки (`OpenDocumentTree` + `takePersistableUriPermission`), отображение папки,
   кнопки «Выбрать»/«Проверить доступ»/«По умолчанию»; запись в SAF FD с fallback на локальную папку.
4. [x] `MediaProbe` по URI (file/content); `ReconcileRecordingsUseCase` при старте: RUNNING→INTERRUPTED,
   WRITING→OK/FAILED, импорт осиротевших файлов.
5. [x] WorkManager: `DbFileReconcileWorker` (периодически 6 ч) + reconcile при старте приложения.
6. [x] UI: история записей (список сессий → детали с файлами), выбор папки в настройках.
7. [x] Unit-тесты: Reconcile (3), обновлены Settings/Dashboard.

**Проверка:** `assembleDebug` ✅, `testDebugUnitTest` ✅ (34/34), `lintDebug` ✅ (0 ошибок).
Миграционные тесты и проверка восстановления после force-stop — device-тест (`docs/TEST_PLAN.md`).

## Этап 6. Расписание ✅

1. [x] CRUD расписаний (ONCE/DAILY/WEEKDAYS), daysMask, качество/длительность/сегмент/камера/звук.
2. [x] `AlarmScheduler`: `RTC_WAKEUP`, `setExactAndAllowWhileIdle` при наличии разрешения,
   иначе `setAndAllowWhileIdle`; requestCode по id; перерегистрация после срабатывания.
3. [x] `ScheduleAlarmReceiver`: пропуск при активной записи (уведомление), проверка разрешений,
   попытка автозапуска; при отказе системы — уведомление «нажмите, чтобы начать» (Android 14+).
4. [x] `BootCompletedReceiver`, `TimeChangeReceiver`, `PackageReplacedReceiver`, `ExactAlarmPermissionReceiver`
   → перерегистрация будильников (без запуска камеры из BOOT_COMPLETED).
5. [x] Политика пересечений: один сеанс, пропуск с уведомлением.
6. [x] Уведомления «готово к записи» / «пропущено» / «нужны разрешения»; ближайшее событие на дашборде.
7. [x] UI: список расписаний (вкл/выкл, удаление с подтверждением), редактор (тип, дата/время, дни,
   длительность, качество, камера, звук).
8. [x] Запись по расписанию использует параметры расписания (quality/lens/segment/duration/audio).
9. [x] Unit-тесты `ScheduleCalculator` (8): ONCE/DAILY/WEEKDAYS, границы суток, пустая маска, disabled.

**Проверка:** `assembleDebug` ✅, `testDebugUnitTest` ✅ (42/42), `lintDebug` ✅ (0 ошибок).
Device-тесты (срабатывание будильника, перезагрузка, Android 14+ сценарий уведомления) — `docs/TEST_PLAN.md`.

## Этап 7. Энергосбережение и диагностика ✅

1. [x] `FLAG_KEEP_SCREEN_ON` при записи и включённой настройке — централизованно в `MainActivity`
   через `MainViewModel.keepScreenOnActive` (запись+настройка ИЛИ эко-режим), без конфликтов.
2. [x] Эко-экран: чёрный фон, минимальная яркость, двойное касание с защитой (с этапа 2);
   удержание экрана переведено на общую шину `ScreenStateBus`.
3. [x] Экран диагностики разрешений + «Проверка готовности к автоматической записи».
4. [x] OEM-инструкции: Xiaomi/Redmi/Poco, Samsung, Huawei/Honor, Oppo/Realme/OnePlus, Vivo/iQOO,
   прочие; кнопка «Открыть настройки приложения»; явная оговорка об отсутствии гарантий.
5. [x] Unit-тесты `MainViewModel` (4): удержание экрана при записи/настройке/эко.

**Проверка:** `assembleDebug` ✅, `testDebugUnitTest` ✅ (46/46), `lintDebug` ✅ (0 ошибок).
Ручная проверка на двух устройствах с разными OEM — device-тест (`docs/TEST_PLAN.md`).

## Этап 8. Менеджер видео и завершение ✅

1. [x] Список записей, группировка по сессиям, сортировка по дате, миниатюры, метаданные.
2. [x] Media3 ExoPlayer: воспроизведение одного файла и последовательно фрагментов сессии.
3. [x] Переименование, удаление (с подтверждением, запрет удаления активного файла), Share, Open with (FileProvider).
4. [x] Журнал ошибок: запись из сервиса + экран просмотра; экспорт подготовлен архитектурно (вне v1).
5. [x] Release APK подписан (локальный ключ), версия 1.0.0; README + отчёт о тестировании.

**Проверка:** `assembleDebug` ✅, `assembleRelease` ✅ (подписан, verified), `testDebugUnitTest` ✅ (48/48),
`lintDebug` ✅ (0 ошибок). Device-тесты по чек-листу `docs/TEST_PLAN.md` — выполняются на устройстве.

**Примечание:** R8-минификация release отключена (тяжёлая для машины сборки 8 ГБ); APK надёжный, без обфускации.

---

## Правила работы (из PROMPT.txt §19)

- Перед каждым этапом — краткий план; после каждого — сборка и обновление README.
- Не оставлять неработающие кнопки и фиктивные функции.
- Не переходить дальше, пока текущий этап не собирается.
- Компиляция не доказывает работоспособность камеры — обязательны device-тесты.
