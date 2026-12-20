package com.fflite.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fflite.app.ui.MainViewModel
import com.fflite.app.ui.theme.prism.PrismGlassSurface
import com.fflite.app.ui.theme.prism.PrismShapes

/**
 * 底部导航：玻璃质感的悬浮导航条，选中项用主色药丸高亮。
 */
@Composable
fun FFLiteBottomBar(
    currentRoute: String?,
    activeCount: Int,
    onNavigate: (String) -> Unit
) {
    PrismGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = PrismShapes.continuous(26.dp),
        alpha = 0.82f
    ) {
        NavigationBar(
            modifier = Modifier.fillMaxWidth(),
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            tonalElevation = 0.dp
        ) {
            val items = listOf(
                Triple(MainViewModel.ROUTE_HOME, "首页", Icons.Outlined.Home),
                Triple(MainViewModel.ROUTE_QUEUE, "队列", Icons.Outlined.List),
                Triple(MainViewModel.ROUTE_PRESETS, "预设", Icons.Outlined.Tune),
                Triple(MainViewModel.ROUTE_SETTINGS, "设置", Icons.Outlined.Settings)
            )
            items.forEach { (route, label, icon) ->
                val selected = currentRoute == route
                val indicator by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        androidx.compose.ui.graphics.Color.Transparent
                    },
                    animationSpec = spring(
                        dampingRatio = 0.75f,
                        stiffness = 324f
                    ),
                    label = "nav-indicator"
                )
                NavigationBarItem(
                    selected = selected,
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
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = indicator,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}
