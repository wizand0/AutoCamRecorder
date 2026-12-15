# Room entities and generated code
-keep class ru.wizand.autocamrecorder.data.database.entity.** { *; }
# Domain enums resolved via valueOf
-keepclassmembers enum ru.wizand.autocamrecorder.domain.model.** { *; }
# Media3 / CameraX ship consumer rules; keep our service/receivers entry points
-keep class ru.wizand.autocamrecorder.service.recording.RecordingService { *; }
-keep class ru.wizand.autocamrecorder.receiver.** { *; }
