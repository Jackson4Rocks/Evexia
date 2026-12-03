package com.jackson4rocks.evexia.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.jackson4rocks.evexia.ui.AppScreen
import com.jackson4rocks.evexia.ui.theme.DF
import com.liquidglass.bar.LiquidGlassBar
import com.liquidglass.bar.LiquidGlassBarColors
import com.liquidglass.bar.LiquidGlassTab
import com.liquidglass.bar.tabbar.FloatingTabBarScrollConnection

private data class BottomBarTab(
    val screen: AppScreen,
    val tab: LiquidGlassTab,
)

private val tabs = listOf(
    BottomBarTab(AppScreen.Home, LiquidGlassTab("Home", Icons.Outlined.Home)),
    BottomBarTab(AppScreen.Subjects, LiquidGlassTab("Subjects", Icons.Outlined.FolderOpen)),
    BottomBarTab(AppScreen.Timetable, LiquidGlassTab("Events", Icons.Outlined.CalendarMonth)),
    BottomBarTab(AppScreen.Tasks, LiquidGlassTab("Tasks", Icons.Outlined.CheckCircle)),
    BottomBarTab(AppScreen.QuickTools, LiquidGlassTab("Tools", Icons.Outlined.MoreHoriz)),
)
private val glassTabs = tabs.map { it.tab }

@Composable
fun EvexiaBottomBar(
    selectedRoot: AppScreen,
    onSelect: (AppScreen) -> Unit,
    scrollConnection: FloatingTabBarScrollConnection,
    modifier: Modifier = Modifier,
) {
    val colors = DF.colors
    LiquidGlassBar(
        tabs = glassTabs,
        selectedIndex = tabs.indexOfFirst { it.screen == selectedRoot }.coerceAtLeast(0),
        onTabSelected = { index -> tabs.getOrNull(index)?.screen?.let(onSelect) },
        scrollConnection = scrollConnection,
        modifier = modifier,
        standaloneTabIndex = null,
        colors = androidx.compose.runtime.remember(colors) {
            LiquidGlassBarColors(
                contentColor = colors.textPrimary,
                selectedContentColor = colors.accentInk,
                unselectedContentColor = colors.textSecondary,
                indicatorColor = colors.accent.copy(alpha = if (colors.dark) 0.22f else 0.28f),
            )
        },
    )
}
