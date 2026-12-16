package ru.wizand.autocamrecorder.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.wizand.autocamrecorder.presentation.theme.Dimens

enum class WidthClass { Compact, Medium, Expanded }

/** Width classes follow the Material window size class breakpoints (600 / 840 dp). */
@Composable
fun rememberWidthClass(): WidthClass {
    val width = LocalConfiguration.current.screenWidthDp
    return remember(width) {
        when {
            width < 600 -> WidthClass.Compact
            width < 840 -> WidthClass.Medium
            else -> WidthClass.Expanded
        }
    }
}

@Composable
fun isShortScreen(): Boolean = LocalConfiguration.current.screenHeightDp < 480

/** Centres content and limits its width so text and controls are not stretched on tablets. */
@Composable
fun ContentContainer(
    modifier: Modifier = Modifier,
    maxWidth: Dp = Dimens.MaxContentWidth,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(modifier = Modifier.widthIn(max = maxWidth).fillMaxWidth()) { content() }
    }
}

/**
 * Two independent columns when [wide], otherwise [left] followed by [right] in a single column.
 */
@Composable
fun ResponsiveColumns(
    wide: Boolean,
    modifier: Modifier = Modifier,
    gap: Dp = Dimens.SectionGap,
    left: @Composable ColumnScope.() -> Unit,
    right: @Composable ColumnScope.() -> Unit,
) {
    if (wide) {
        Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(gap), content = left)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(gap), content = right)
        }
    } else {
        Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
            left()
            right()
        }
    }
}

/**
 * Grid of equally sized cells with equal row heights. The number of columns is reduced when
 * cells would become narrower than [minCellWidth]; rows are balanced (7 items in 5 columns
 * become 4 + 3, not 5 + 2).
 */
@Composable
fun AdaptiveGrid(
    count: Int,
    columns: Int,
    modifier: Modifier = Modifier,
    minCellWidth: Dp = 96.dp,
    gap: Dp = 8.dp,
    cell: @Composable (index: Int) -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val fit = ((maxWidth + gap) / (minCellWidth + gap)).toInt().coerceAtLeast(1)
        val maxCols = minOf(columns, fit, count.coerceAtLeast(1))
        val rows = (count + maxCols - 1) / maxCols
        val cols = if (rows <= 1) maxCols else (count + rows - 1) / rows
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    for (c in 0 until cols) {
                        val index = r * cols + c
                        Box(Modifier.weight(1f).fillMaxSize()) {
                            if (index < count) cell(index)
                        }
                    }
                }
            }
        }
    }
}
