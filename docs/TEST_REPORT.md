# Отчёт о тестировании AutoCam Recorder

Версия: 1.0.0 · Дата: 2026-12-15 · Сборка: AGP 9.5.3 / Gradle 9.6.0 / compileSdk 37 / minSdk 26.

## 1. Автоматические проверки (выполнены)

| Проверка | Результат |
|---|---|
| `assembleDebug` | ✅ BUILD SUCCESSFUL |
| `assembleRelease` (подписан) | ✅ BUILD SUCCESSFUL, `apksigner verify` = OK |
| `testDebugUnitTest` | ✅ 48/48, 0 падений |
| `lintDebug` | ✅ 0 ошибок |
| `lintVitalRelease` | ✅ пройдено при сборке release |

### Покрытие unit-тестами (48)

| Набор | Тестов | Что проверяется |
|---|---|---|
| `SegmentControllerTest` | 9 | план фрагментов, ротация, лимит сессии, нумерация |
| `ScheduleCalculatorTest` | 8 | ONCE/DAILY/WEEKDAYS, границы суток, пустая маска, disabled |
| `ServiceRecordingControllerTest` | 5 | идемпотентность старта, диспетчеризация, отказ без смены состояния |
| `FormattersTest` | 5 | длительность/размер |
| `ReconcileRecordingsUseCaseTest` | 3 | RUNNING→INTERRUPTED, WRITING→OK/FAILED |
| `MediaProbeTest` | 4 | валидация длительности/дорожки |
| `MainViewModelTest` | 4 | удержание экрана (запись/настройка/эко) |
| `DashboardViewModelTest` | 3 | состояния, делегирование старт/стоп |
| `SettingsViewModelTest` | 3 | сохранение настроек, clamp |
| `PlayerViewModelTest` | 2 | одиночное/последовательное воспроизведение, фильтр OK |
| `FileNamingTest` | 2 | формат имени сегмента |

## 2. Device-тесты (требуют реального устройства)

Автотесты не покрывают камеру, FGS и будильники — это проверяется на устройстве по
[`TEST_PLAN.md`](TEST_PLAN.md). Статус: **ожидают выполнения на устройстве** (эмулятор недостаточен).

Ключевые сценарии для ручной проверки:
- запись в фоне / при выключенном экране;
- сегменты 5/10/15 мин и лимит сессии;
- расписания: автозапуск (где разрешено) и уведомление на Android 14+;
- восстановление расписаний после перезагрузки;
- потеря доступа к папке, нехватка места, занятая камера;
- восстановление истории после force-stop;
- воспроизведение, удаление/переименование/поделиться.

Матрица версий: Android 12, 13, 14, 15, 16 (минимум по устройству на 12/14/16).

## 3. Известные ограничения

- Разрыв между фрагментами ~0.3–1.5 с (CameraX не поддерживает бесшовную смену файла).
- Автозапуск камеры из полного фона невозможен на Android 14+ — сценарий уведомления.
- Контроль свободного места для SAF на SD — приблизительная оценка (основной том).
- R8-минификация release отключена (ограничение машины сборки).

## 4. Артефакты

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK (подписан): `app/build/outputs/apk/release/app-release.apk`
- Схема Room: `app/schemas/ru.wizand.autocamrecorder.data.database.AppDatabase/1.json`
