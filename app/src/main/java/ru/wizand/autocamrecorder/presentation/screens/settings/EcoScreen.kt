package ru.wizand.autocamrecorder.presentation.screens.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ru.wizand.autocamrecorder.R

private const val EXIT_GUARD_MS = 2_000L
private const val CONFIRM_RESET_MS = 3_000L
private const val MIN_BRIGHTNESS = 0.01f

@Composable
fun EcoScreen(onExit: () -> Unit) {
    val activity = LocalContext.current.findActivity()
    var confirmExit by remember { mutableStateOf(false) }
    val enteredAt = remember { System.currentTimeMillis() }
    val currentOnExit by rememberUpdatedState(onExit)

    DisposableEffect(activity) {
        val window = activity?.window
        val previousBrightness = window?.attributes?.screenBrightness ?: -1f
        window?.apply {
            attributes = attributes.apply {
                screenBrightness = MIN_BRIGHTNESS
                addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose {
            window?.apply {
                attributes = attributes.apply {
                    screenBrightness = previousBrightness
                    clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }
    }

    LaunchedEffect(confirmExit) {
        if (confirmExit) {
            kotlinx.coroutines.delay(CONFIRM_RESET_MS)
            confirmExit = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (System.currentTimeMillis() - enteredAt >= EXIT_GUARD_MS) {
                            if (confirmExit) currentOnExit() else confirmExit = true
                        }
                    },
                )
            }
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = stringResource(R.string.eco_standby_title),
            style = MaterialTheme.typography.titleSmall,
            color = Color(0xFF565656),
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.eco_keep_screen),
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF3E3E3E),
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(if (confirmExit) R.string.eco_exit_confirm else R.string.eco_exit_hint),
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF454545),
            textAlign = TextAlign.Center,
        )
    }
}

private fun Context.findActivity(): Activity? {
    var context: Context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}
