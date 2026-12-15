# AutoCam Recorder

Фоновый видеорекордер для Android с записью по расписанию, разбиением видео на фрагменты
и хранением записей в выбранной пользователем папке.

Статус: **все 8 этапов завершены** (v1.0.0). Фоновая запись CameraX с сегментами, расписания,
Room-история, SAF-папка, менеджер видео с Media3, журнал ошибок. 48/48 unit-тестов, lint без ошибок,
подписанный release APK. Device-тесты камеры/FGS/расписаний — по чек-листу на устройстве.

## Документация

| Документ | Содержание |
|---|---|
| [ARCHITECTURE.md](ARCHITECTURE.md) | архитектура, стек, версии, ограничения Android, принятые решения |
| [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md) | поэтапный план разработки и критерии готовности |
| [docs/PERMISSIONS.md](docs/PERMISSIONS.md) | разрешения, FGS-типы, точные будильники, SAF, OEM-ограничения |
| [docs/TEST_PLAN.md](docs/TEST_PLAN.md) | unit/instrumentation-тесты и ручной чек-лист |
| [docs/TEST_REPORT.md](docs/TEST_REPORT.md) | отчёт о тестировании (48/48 unit, lint, release) |
| [PROMPT.txt](PROMPT.txt) | исходные требования |

## Технологии

Kotlin 2.2.10 (built-in Kotlin в AGP 9.5.3) · Jetpack Compose (BOM 2026.03.01, совместим с compileSdk 37.0) · Material 3 ·
MVVM + Clean Architecture · Hilt 2.61 · CameraX 1.7.0 · Foreground Service · AlarmManager ·
WorkManager 2.12.0 · Room 2.8.5 · DataStore 1.3.0 · Navigation Compose 2.10.2 ·
Media3 ExoPlayer 1.11.1 · Coroutines 1.11.0 · Timber · JUnit 4 + MockK.

`compileSdk`/`targetSdk` = 37, `minSdk` = 26, JDK 17, Gradle 9.6.0.

## Структура исходников

```
app/src/main/java/ru/wizand/autocamrecorder/
├── data/         Room (entity/dao), repository-реализации, DataStore, SAF-хранилище
├── domain/       модели, интерфейсы репозиториев, use case-ы
├── presentation/ навигация, экраны (dashboard/schedule/recordings/settings/permissions), тема
├── service/      RecordingService, RecordingManager, уведомления
├── receiver/     будильники расписаний, boot/time-change/package-replaced
├── worker/       обслуживающие задачи WorkManager
├── di/           Hilt-модули
└── util/         время, форматирование, расширения
```

## Важное ограничение (честно)

Начиная с Android 14 система не разрешает запускать `camera` foreground service из фона.
Поэтому приложение использует три сценария:
1. **Режим ожидания (рекомендуется для расписаний на Android 14+):** приложение остаётся открытым
   в эко-режиме (чёрный экран, минимальная яркость, экран не гаснет). Приложение «используемо»,
   и запись по расписанию стартует автоматически. Работает, пока экран включён и приложение открыто.
2. Автозапуск, если система его разрешает (приложение видимо, Android ≤ 13 и т.п.).
3. Иначе — уведомление с кнопкой «Начать запись»; нажатие запускает запись легально.
Причина отказа фиксируется в журнале и показывается пользователю.

Подробнее — [ARCHITECTURE.md §7](ARCHITECTURE.md#7-расписание-системные-ограничения-и-стратегия-ключевой-анализ).

## Сборка

```powershell
.\gradlew assembleDebug          # сборка debug APK
.\gradlew testDebugUnitTest      # unit-тесты
.\gradlew lintDebug              # статический анализ
```

SDK-путь задаётся в `local.properties` (`sdk.dir`). В текущем окружении переменная `JAVA_HOME`
указывает на несуществующую папку, поэтому перед запуском команд в PowerShell:

```powershell
$env:JAVA_HOME = "E:\Android\Android Studio\jbr"
```

(в Android Studio сборка работает без этой настройки — IDE использует свой JBR).

На машинах с малым объёмом RAM (≤8 ГБ) в `gradle.properties` уже выставлены
`-Xmx1024m` и `org.gradle.parallel=false`; при OOM используйте `--no-daemon`.

## История этапов

- **Этап 1** ✅ анализ требований, версии библиотек, ограничения фонового запуска, архитектура,
  структура пакетов, документы.
- **Этап 2** ✅ базовый проект: Compose + Material 3, Hilt, Navigation, тема (light/dark/system),
  локализация ru/en, экраны dashboard/schedule/recordings/settings/permissions/eco, настройки
  через DataStore, диагностика разрешений, эко-экран режима ожидания, unit-тесты ViewModel.
- **Этап 3** ✅ камера и запись: CameraX 1.7.0, Foreground Service (`camera` [+`microphone`]),
  постоянное уведомление, ручной старт/стоп, идемпотентность, подбор качества, wake lock,
  статистика на дашборде (таймер/размер/фрагменты/качество/камера/место), 18 unit-тестов.
- **Этап 4** ✅ разделение файлов: сегменты 5/10/15 мин, лимит сессии 10/20/60/120/без ограничения,
  проверка целостности MP4, счётчик фрагментов и суммарный размер в UI; 31 unit-тест.
- **Этап 5** ✅ хранение данных: Room v1 (сессии/файлы/расписания/журнал), история записей в UI,
  выбор папки SAF с persistable-доступом, запись в SAF с fallback, reconcile при старте и периодически;
  34 unit-теста.
- **Этап 6** ✅ расписания: AlarmManager (точные/неточные будильники), ONCE/DAILY/WEEKDAYS,
  восстановление после перезагрузки/смены времени/обновления, пропуск пересечений, уведомление
  «нажмите, чтобы начать» на Android 14+, ближайшее событие на дашборде; 42 unit-теста.
- **Этап 7** ✅ энергосбережение и диагностика: keep-screen-on при записи (централизованно), эко-режим,
  OEM-инструкции (Xiaomi/Samsung/Huawei/Oppo/Realme/Vivo), готовность к автозаписи; 46 unit-тестов.
- **Этап 8** ✅ менеджер видео и завершение: Media3-плеер (одиночный/последовательный), миниатюры,
  удаление/переименование/поделиться/открыть, журнал ошибок, подписанный release APK v1.0.0; 48 unit-тестов.

## Сборка release

Release подписывается локальным ключом (`app/release.keystore`, учётные данные в `keystore.properties`,
оба файла в `.gitignore`). R8-минификация отключена (ограничение машины сборки 8 ГБ).

```powershell
$env:JAVA_HOME = "E:\Android\Android Studio\jbr"
.\gradlew assembleRelease --no-daemon
```

APK: `app/build/outputs/apk/release/app-release.apk`.

### Известное ограничение

Между фрагментами есть технологический разрыв (~0.3–1.5 с): CameraX не позволяет менять файл
без остановки кодировщика. Ранее записанные файлы при этом не теряются. Подробности —
[ARCHITECTURE.md §5.2](ARCHITECTURE.md).