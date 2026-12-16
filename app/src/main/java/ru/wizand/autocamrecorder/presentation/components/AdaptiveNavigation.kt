package ru.wizand.autocamrecorder.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow

data class NavItem(val route: String, val label: String, val icon: ImageVector)

/** Tells screens which navigation chrome surrounds them so they can skip duplicate insets. */
@Immutable
data class ShellInfo(val hasRail: Boolean = false, val hasBottomBar: Boolean = false)

val LocalShell = staticCompositionLocalOf { ShellInfo() }

/**
 * Bottom bar on narrow windows, navigation rail from 600dp width (tablets and phones in
 * landscape). When [visible] is false (detail screens, player, standby) content is shown bare.
 */
@Composable
fun AdaptiveNavigation(
    items: List<NavItem>,
    selectedRoute: String?,
    onSelect: (String) -> Unit,
    visible: Boolean,
    content: @Composable () -> Unit,
) {
    val useRail = rememberWidthClass() != WidthClass.Compact
    if (!visible) {
        CompositionLocalProvider(LocalShell provides ShellInfo()) { content() }
        return
    }
    val info = ShellInfo(hasRail = useRail, hasBottomBar = !useRail)
    if (useRail) {
        Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            AppNavigationRail(items, selectedRoute, onSelect)
            Box(Modifier.weight(1f).fillMaxSize()) {
                CompositionLocalProvider(LocalShell provides info) { content() }
            }
        }
    } else {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0),
            bottomBar = { AppBottomBar(items, selectedRoute, onSelect) },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                CompositionLocalProvider(LocalShell provides info) { content() }
            }
        }
    }
}

@Composable
fun AppBottomBar(items: List<NavItem>, selectedRoute: String?, onSelect: (String) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        items.forEach { item ->
            val selected = item.route == selectedRoute
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(item.route) },
                icon = { Icon(item.icon, contentDescription = null) },
                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

@Composable
fun AppNavigationRail(items: List<NavItem>, selectedRoute: String?, onSelect: (String) -> Unit) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
        items.forEach { item ->
            NavigationRailItem(
                selected = item.route == selectedRoute,
                onClick = { onSelect(item.route) },
                icon = { Icon(item.icon, contentDescription = null) },
                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                alwaysShowLabel = true,
                colors = NavigationRailItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
    }
}
