package com.fflite.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.fflite.app.ui.MainViewModel

@Composable
fun FFLiteBottomBar(
    currentRoute: String?,
    activeCount: Int,
    onNavigate: (String) -> Unit
) {
    NavigationBar(
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        val items = listOf(
            Triple(MainViewModel.ROUTE_HOME, "首页", Icons.Outlined.Home),
            Triple(MainViewModel.ROUTE_QUEUE, "队列", Icons.Outlined.List),
            Triple(MainViewModel.ROUTE_PRESETS, "预设", Icons.Outlined.Tune),
            Triple(MainViewModel.ROUTE_SETTINGS, "设置", Icons.Outlined.Settings)
        )
        items.forEach { (route, label, icon) ->
            NavigationBarItem(
                selected = currentRoute == route,
                onClick = { onNavigate(route) },
                icon = {
                    if (route == MainViewModel.ROUTE_QUEUE && activeCount > 0) {
                        BadgedBox(badge = { Badge { Text("$activeCount") } }) {
                            Icon(icon, label)
                        }
                    } else {
                        Icon(icon, label)
                    }
                },
                label = { Text(label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                    selectedTextColor = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                    indicatorColor = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    }
}
