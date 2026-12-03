/*
 * The bar's structure and inline/expanded behaviour are EchoMusicApp/Echo-Music's
 * AppFloatingNavBar + FloatingMiniPlayer (GPL-3.0), over the FloatingTabBar
 * vendored under `tabbar/`. The now-playing row is replaced by accessory slots
 * so the host app supplies its own player UI.
 */
@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.liquidglass.bar

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liquidglass.bar.haptics.Haptic
import com.liquidglass.bar.haptics.rememberHaptics
import com.liquidglass.bar.tabbar.FloatingTabBar
import com.liquidglass.bar.tabbar.FloatingTabBarDefaults
import com.liquidglass.bar.tabbar.FloatingTabBarScrollConnection

/** One tab in the bar. The standalone (last, by default) tab shows only its icon. */
@Immutable
data class LiquidGlassTab(
    val label: String,
    val icon: ImageVector,
)

/** Colours the host can override. Defaults follow the material's own rules. */
@Immutable
data class LiquidGlassBarColors(
    val contentColor: Color,
    val selectedContentColor: Color,
    val unselectedContentColor: Color,
    val indicatorColor: Color,
)

object LiquidGlassBarDefaults {
    @Composable
    fun colors(
        contentColor: Color = glassContentColor(),
        selectedContentColor: Color = contentColor,
        unselectedContentColor: Color = contentColor.copy(alpha = 0.65f),
        indicatorColor: Color = glassIndicatorColor(),
    ): LiquidGlassBarColors = LiquidGlassBarColors(
        contentColor = contentColor,
        selectedContentColor = selectedContentColor,
        unselectedContentColor = unselectedContentColor,
        indicatorColor = indicatorColor,
    )
}

/**
 * The liquid glass navigation bar: the iOS 26 shape where an optional accessory
 * and the tabs are one component rather than two stacked bars.
 *
 * Expanded, it is a full-width accessory pill sitting over the tab pill and a
 * separate circular standalone tab. Scrolling down collapses it inline: the
 * tabs fold down to the selected one, the accessory narrows into the gap
 * between it and the standalone tab, and the whole thing becomes a single row.
 * Scrolling back up expands it.
 *
 * The fold is driven by [scrollConnection]. Dispatch the host page's scroll
 * into it with `Modifier.nestedScroll(scrollConnection)` — [LiquidGlassHost]
 * does this for you.
 *
 * ### Accessories
 *
 * [inlineAccessory] and [expandedAccessory] are two densities of the same host
 * content. Pass both to get the shared-element morph between them; pass only
 * one to get a simple enter/exit. The modifier they receive is already sized
 * and positioned by the bar, with the glass material applied.
 *
 * @param standaloneTabIndex the tab drawn as its own circle rather than inside
 *   the pill. Defaults to the last tab, matching Apple Music's Search. Pass
 *   null to keep every tab in the pill.
 */
@Composable
fun LiquidGlassBar(
    tabs: List<LiquidGlassTab>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    scrollConnection: FloatingTabBarScrollConnection,
    modifier: Modifier = Modifier,
    colors: LiquidGlassBarColors = LiquidGlassBarDefaults.colors(),
    standaloneTabIndex: Int? = tabs.lastIndex,
    inlineAccessory: (@Composable (Modifier) -> Unit)? = null,
    expandedAccessory: (@Composable (Modifier) -> Unit)? = null,
) {
    // Held so a fresh shape each pass does not invalidate the glass outline
    // cache on every surface.
    val pillShape = remember { RoundedCornerShape(percent = 50) }
    val haptics = rememberHaptics()

    // The tab content lambdas are captured once per contentKey and held until it
    // changes, so handlers read the current callback through this.
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)

    // A factory, not a value: each surface gets its own glass modifier and so
    // its own shape-outline cache.
    val glassSurface: @Composable () -> Modifier = { Modifier.liquidGlass(shape = pillShape) }

    FloatingTabBar(
        selectedTabKey = selectedIndex,
        scrollConnection = scrollConnection,
        modifier = modifier
            .windowInsetsPadding(floatingBarInsets)
            .padding(horizontal = NAV_BAR_GUTTER)
            .padding(bottom = NAV_BAR_LIFT)
            .fillMaxWidth(),
        tabBarContentModifier = glassSurface,
        inlineAccessory = inlineAccessory?.let { content ->
            { accessoryModifier, _ ->
                content(accessoryModifier.then(glassSurface()))
            }
        },
        expandedAccessory = expandedAccessory?.let { content ->
            { accessoryModifier, _ ->
                content(accessoryModifier.fillMaxWidth().then(glassSurface()))
            }
        },
        // Transparent: the glass surface underneath is the background.
        colors = FloatingTabBarDefaults.colors(
            backgroundColor = Color.Transparent,
            accessoryBackgroundColor = Color.Transparent,
            indicatorColor = colors.indicatorColor,
        ),
        // Flat: every glass surface already draws its own Shadow.Default as
        // part of the backdrop pass. A library shadow on top would be a second
        // offscreen layer and a second shadow render for each surface.
        elevations = FloatingTabBarDefaults.elevations(
            inlineElevation = 0.dp,
            expandedElevation = 0.dp,
        ),
        sizes = FloatingTabBarDefaults.sizes(
            tabBarContentPadding = PaddingValues(PILL_INSET),
            tabExpandedContentPadding = PaddingValues(vertical = TAB_VERTICAL_PADDING),
            inlineComponentSpacing = INLINE_SPACING,
            inlineBarPadding = PaddingValues(
                start = INLINE_GUTTER - NAV_BAR_GUTTER,
                end = INLINE_GUTTER - NAV_BAR_GUTTER,
                bottom = INLINE_LIFT,
            ),
        ),
        // Declared `Any?`: a fresh list every pass is a changed argument by
        // identity and defeats skipping.
        contentKey = remember(selectedIndex, tabs, colors) {
            listOf(selectedIndex, tabs, colors)
        },
    ) {
        tabs.forEachIndexed { index, tab ->
            val isSelected = index == selectedIndex
            val tint = if (isSelected) colors.selectedContentColor else colors.unselectedContentColor
            val onClick = {
                if (!isSelected) haptics.play(Haptic.Select)
                currentOnTabSelected(index)
            }
            if (index == standaloneTabIndex) {
                standaloneTab(
                    key = index,
                    icon = {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(TAB_ICON_SIZE),
                        )
                    },
                    onClick = onClick,
                )
            } else {
                tab(
                    key = index,
                    icon = {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(TAB_ICON_SIZE),
                        )
                    },
                    title = {
                        Text(
                            text = tab.label,
                            style = tabLabelStyle(),
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = TAB_ICON_LABEL_GAP),
                        )
                    },
                    onClick = onClick,
                )
            }
        }
    }
}

/**
 * How far the floating bar stands off the bottom edge: the system navigation
 * bar's inset, but never less than a gesture bar's.
 */
private val floatingBarInsets: WindowInsets
    @Composable get() = WindowInsets.navigationBars.union(WindowInsets(bottom = GESTURE_BAR_FLOOR))

/** A gesture bar's inset, 45px at a 3x density. */
private val GESTURE_BAR_FLOOR = 15.dp

/** The bar's margin at either side of the screen: Apple's 19pt. */
private val NAV_BAR_GUTTER = 19.dp

/** How far above the system inset the bar sits. */
private val NAV_BAR_LIFT = 6.dp

/** The gap between the pill's glass edge and the tabs inside it. */
private val PILL_INSET = 4.dp

/** Each tab's vertical padding. Pairs with PILL_INSET to hold the bar height. */
private val TAB_VERTICAL_PADDING = 6.5.dp

/** The gap between a tab's glyph and its label. */
private val TAB_ICON_LABEL_GAP = 1.dp

/** A tab's glyph box. With the padding above, the bar settles at 62dp. */
private val TAB_ICON_SIZE = 28.dp

/** A tab's label: Apple's 10pt, letter-spaced as SF Pro Text sets it. */
@Composable
private fun tabLabelStyle(): TextStyle =
    MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.5.sp)

/** The collapsed row's margin at either side, and its items' spacing. */
private val INLINE_GUTTER = 28.dp
private val INLINE_SPACING = 14.dp

/**
 * Half the difference between the expanded 62dp tab row and the collapsed 48dp
 * one, so one folds onto the other's centre line.
 */
private val INLINE_LIFT = 7.dp
