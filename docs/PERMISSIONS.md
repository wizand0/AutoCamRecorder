# Разрешения и системные ограничения Android

Документ фиксирует, какие разрешения запрашивает AutoCam Recorder, зачем, на каких версиях
и что приложение делает, если разрешение недоступно.

## 1. Сводная таблица

| Разрешение | min API | Тип | Обязательно | Зачем | Если не выдано |
|---|---|---|---|---|---|
| `CAMERA` | 26 | runtime | да | видеозапись | запись недоступна, статус «Нет разрешений», кнопка запроса |
| `RECORD_AUDIO` | 26 | runtime | нет (если звук выкл.) | аудио в видео | запись без звука (если пользователь отказался), предупреждение в UI |
| `POST_NOTIFICATIONS` | 33 | runtime | да для FGS и уведомлений | обязательное уведомление записи, уведомления расписаний | FGS запускается без видимого уведомления пользователю, но система показывает свой индикатор; предупреждение в диагностике |
| `FOREGROUND_SERVICE` | 28 | normal | да | длительная запись | — (выдаётся автоматически) |
| `FOREGROUND_SERVICE_CAMERA` | 34 | normal | да | тип FGS `camera` | `SecurityException` при старте FGS |
| `FOREGROUND_SERVICE_MICROPHONE` | 34 | normal | если звук вкл. | тип FGS `microphone` | `SecurityException` при старте с аудио |
| `SCHEDULE_EXACT_ALARM` | 31 | special access | нет | точный старт по расписанию | неточные будильники (`setAndAllowWhileIdle`), задержка возможна |
| `RECEIVE_BOOT_COMPLETED` | 26 | normal | да | восстановление расписаний после перезагрузки | расписания восстанавливаются при следующем открытии приложения |
| `WAKE_LOCK` | 26 | normal | да | не давать CPU засыпать во время записи | риск остановки записи при выключенном экране |
| SAF persistable URI | 26 | special access | да (выбор папки) | запись в выбранную папку | fallback на MediaStore `Movies/AutoCamRecorder` |

Не запрашиваются: `WRITE_EXTERNAL_STORAGE`, `MANAGE_EXTERNAL_STORAGE`, `READ_MEDIA_VIDEO`
для просмотра записей (используем SAF/URI из БД), `USE_EXACT_ALARM` (ограниченная категория Google Play).
`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` не объявляется; пользователя ведём в системные настройки.

## 2. Флаги foreground service

```xml
<service
    android:name=".service.recording.RecordingService"
    android:exported="false"
    android:foregroundServiceType="camera|microphone" />
```

Запуск — через `ServiceCompat.startForeground(service, id, notification, types)`, где `types` —
побитовая маска `FOREGROUND_SERVICE_TYPE_CAMERA` и (при включённом звуке)
`FOREGROUND_SERVICE_TYPE_MICROPHONE`. Порядок строгий: разрешения запрашиваются и выдаются **до**
старта FGS, иначе `SecurityException`.

## 3. Ограничения фонового запуска (важно)

- **Android 12+**: `ForegroundServiceStartNotAllowedException` при старте FGS из фона без исключений.
- **Android 14+**: FGS `camera`/`microphone` нельзя создать из фона, т.к. while-in-use разрешения
  не действуют вне переднего плана. Исключения: системный компонент, виджет, **взаимодействие
  с уведомлением**, PendingIntent от другого видимого приложения, DPC, VoiceInteraction.
- **Android 15+**: `BOOT_COMPLETED` не может запускать FGS `camera`/`microphone`.
- **Android 16+**: те же ограничения сохраняются.

Следствие: гарантированный **автоматический** старт камеры по будильнику с Android 14 невозможен.
Поведение приложения:
1. Если автозапуск разрешён (приложение видимо/API ≤ 33) — стартуем.
2. Иначе показываем уведомление с кнопкой «Начать запись»; нажатие — легальный запуск.
3. Причина отказа фиксируется в журнале (`AUTO_START_BLOCKED_BY_OS`).

## 4. Точные будильники

- `SCHEDULE_EXACT_ALARM` (API 31+): запрашивается через
  `ACTION_REQUEST_SCHEDULE_EXACT_ALARM`, проверяется `AlarmManager.canScheduleExactAlarms()`.
- При отзыве разрешения ОС останавливает приложение и отменяет точные будильники; обрабатываем
  `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` и перерегистрируем.
- Без разрешения используем `setAndAllowWhileIdle`; точность не гарантируется и это явно отображается.

## 5. Battery optimization и OEM

Приложение показывает экран «Проверка готовности к автоматической записи» со статусами:
разрешения, точные будильники, доступ к папке, автозапуск, battery optimization.
Для Xiaomi (MIUI/HyperOS), Samsung, Huawei (EMUI), Oppo/Realme/OnePlus (ColorOS/OxygenOS),
Vivo (FuntouchOS), Asus, Tecno/Infinix — отдельные подсказки, куда идти и что включить.
Мы не обещаем, что отключение оптимизации батареи гарантирует работу: производители могут
вводить собственные ограничения.

## 6. Папка сохранения (SAF)

- `ACTION_OPEN_DOCUMENT_TREE`, затем `takePersistableUriPermission` с read+write.
- Доступ проверяется открытием FD; при отказе — понятная ошибка и предложение выбрать папку заново.
- Широкие разрешения на файлы не запрашиваются.
