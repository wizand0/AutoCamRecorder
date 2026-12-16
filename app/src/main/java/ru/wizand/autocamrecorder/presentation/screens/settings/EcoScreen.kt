package ru.wizand.autocamrecorder.presentation.screens.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import ru.wizand.autocamrecorder.presentation.components.AppIcons
import ru.wizand.autocamrecorder.presentation.components.ContentContainer
import ru.wizand.autocamrecorder.presentation.components.WidthClass
import ru.wizand.autocamrecorder.presentation.components.rememberWidthClass

private const val EXIT_GUARD_MS = 2_000L
private const val CONFIRM_RESET_MS = 3_000L
private const val MIN_BRIGHTNESS = 0.01f

// The screen is intentionally very dark: it is shown on an OLED panel at minimum brightness
// and must not light up the room or burn in. Text is dim grey but still readable up close.
private val EcoCard = Color(0xFF111314)
private val EcoBorder = Color(0xFF2A2E30)
private val EcoTitle = Color(0xFFB4BBBD)
private val EcoBody = Color(0xFF8A9294)
private val EcoAccent = Color(0xFF58A7AB)

@Composable
fun EcoScreen(
    onExit: () -> Unit,
    viewModel: EcoViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel(),
) {
    val activity = LocalContext.current.findActivity()
    var confirmExit by remember { mutableStateOf(false) }
    val enteredAt = remember { System.currentTimeMillis() }
    val currentOnExit by rememberUpdatedState(onExit)
    val wide = rememberWidthClass() != WidthClass.Compact

    DisposableEffect(Unit) {
        viewModel.setEcoActive(true)
        onDispose { viewModel.setEcoActive(false) }
    }

    DisposableEffect(activity) {
        val window = activity?.window
        val previousBrightness = window?.attributes?.screenBrightness ?: -1f
        window?.apply {
            attributes = attributes.apply { screenBrightness = MIN_BRIGHTNESS }
        }
        onDispose {
            window?.apply {
                attributes = attributes.apply { screenBrightness = previousBrightness }
            }
        }
    }

    LaunchedEffect(confirmExit) {
        if (confirmExit) {
            kotlinx.coroutines.delay(CONFIRM_RESET_MS)
            confirmExit = false
        }
    }

    androidx.compose.foundation.layout.Box(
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
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        ContentContainer(maxWidth = 640.dp) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
            ) {
                // Mode card
                EcoPanel {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(AppIcons.Brightness, null, tint = EcoAccent, modifier = Modifier.size(32.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.eco_standby_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = EcoTitle,
                            )
                            Text(
                                stringResource(R.string.eco_mode_active),
                                style = MaterialTheme.typography.bodyMedium,
                                color = EcoAccent,
                            )
                        }
                    }
                    EcoValue(stringResource(R.string.eco_keep_screen), stringResource(R.string.eco_screen_on_value))
                    EcoValue(stringResource(R.string.eco_brightness_label), stringResource(R.string.eco_brightness_min))
                }

                // Exit instructions
                EcoPanel {
                    Text(
                        stringResource(R.string.eco_exit_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = EcoTitle,
                    )
                    EcoStep("1", stringResource(R.string.eco_exit_step_1), active = !confirmExit)
                    EcoStep("2", stringResource(R.string.eco_exit_step_2), active = confirmExit)
                    Text(
                        text = stringResource(if (confirmExit) R.string.eco_exit_confirm else R.string.eco_exit_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (confirmExit) EcoTitle else EcoBody,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EcoPanel(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    androidx.compose.material3.Surface(
        modifier = Modifier.fillMaxWidth(),
        color = EcoCard,
        shape = MaterialTheme.shapes.large,
        border = androidx.compose.foundation.BorderStroke(1.dp, EcoBorder),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun EcoValue(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = EcoBody, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelLarge, color = EcoTitle)
    }
}

@Composable
private fun EcoStep(number: String, text: String, active: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            number,
            style = MaterialTheme.typography.titleSmall,
            color = if (active) Color.Black else EcoBody,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .size(26.dp)
                .background(if (active) EcoAccent else EcoBorder, androidx.compose.foundation.shape.CircleShape)
                .padding(top = 2.dp),
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (active) EcoTitle else EcoBody,
            modifier = Modifier.weight(1f),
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
