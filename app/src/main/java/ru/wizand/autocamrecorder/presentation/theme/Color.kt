package ru.wizand.autocamrecorder.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ---- Light palette ----
val LightPrimary = Color(0xFF00696D)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFC2EEF0)
val LightOnPrimaryContainer = Color(0xFF00282A)
val LightSecondary = Color(0xFF486163)
val LightSecondaryContainer = Color(0xFFD6E8E9)
val LightOnSecondaryContainer = Color(0xFF0B2022)
val LightTertiary = Color(0xFF5B5F8F)
val LightTertiaryContainer = Color(0xFFE0E0FF)
val LightOnTertiaryContainer = Color(0xFF14174A)
val LightError = Color(0xFFBA1A1A)
val LightErrorContainer = Color(0xFFFFDAD6)
val LightOnErrorContainer = Color(0xFF410002)
val LightBackground = Color(0xFFF2F6F6)
val LightOnSurface = Color(0xFF151B1C)
val LightOnSurfaceVariant = Color(0xFF3B4748)
val LightOutline = Color(0xFF627071)
val LightOutlineVariant = Color(0xFFBFCACB)

// ---- Dark palette ----
val DarkPrimary = Color(0xFF58D8DE)
val DarkOnPrimary = Color(0xFF003739)
val DarkPrimaryContainer = Color(0xFF004F52)
val DarkOnPrimaryContainer = Color(0xFFB3F3F6)
val DarkSecondary = Color(0xFFB1CBCD)
val DarkSecondaryContainer = Color(0xFF2F4749)
val DarkOnSecondaryContainer = Color(0xFFCDE7E9)
val DarkTertiary = Color(0xFFBEC2FF)
val DarkTertiaryContainer = Color(0xFF434776)
val DarkOnTertiaryContainer = Color(0xFFE0E0FF)
val DarkError = Color(0xFFFFB4AB)
val DarkErrorContainer = Color(0xFF93000A)
val DarkOnErrorContainer = Color(0xFFFFDAD6)
val DarkBackground = Color(0xFF0D1314)
val DarkOnSurface = Color(0xFFE1E8E8)
val DarkOnSurfaceVariant = Color(0xFFBBC8C9)
val DarkOutline = Color(0xFF8A9899)
val DarkOutlineVariant = Color(0xFF3A4748)

/** Semantic colours that Material 3 does not provide out of the box. */
@Immutable
data class ExtraColors(
    val recording: Color,
    val onRecording: Color,
    val recordingContainer: Color,
    val onRecordingContainer: Color,
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

val LightExtraColors = ExtraColors(
    recording = Color(0xFFD32B26),
    onRecording = Color(0xFFFFFFFF),
    recordingContainer = Color(0xFFFFDAD6),
    onRecordingContainer = Color(0xFF410002),
    success = Color(0xFF1B7F3B),
    successContainer = Color(0xFFCBF1D5),
    onSuccessContainer = Color(0xFF05301A),
    warning = Color(0xFF8A5A00),
    warningContainer = Color(0xFFFFE3A8),
    onWarningContainer = Color(0xFF2B1A00),
)

val DarkExtraColors = ExtraColors(
    recording = Color(0xFFFF6B63),
    onRecording = Color(0xFF410002),
    recordingContainer = Color(0xFF55201D),
    onRecordingContainer = Color(0xFFFFDAD6),
    success = Color(0xFF63D98C),
    successContainer = Color(0xFF14432A),
    onSuccessContainer = Color(0xFFC2F2D0),
    warning = Color(0xFFFFC247),
    warningContainer = Color(0xFF4A3500),
    onWarningContainer = Color(0xFFFFE3A8),
)

val LocalExtraColors = staticCompositionLocalOf { LightExtraColors }

val MaterialTheme.extra: ExtraColors
    @Composable
    @ReadOnlyComposable
    get() = LocalExtraColors.current
