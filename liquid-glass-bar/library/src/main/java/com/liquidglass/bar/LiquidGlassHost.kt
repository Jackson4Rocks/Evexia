package com.liquidglass.bar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.liquidglass.bar.backdrop.backdrops.layerBackdrop
import com.liquidglass.bar.backdrop.backdrops.rememberLayerBackdrop
import com.liquidglass.bar.tabbar.FloatingTabBarScrollConnection

/**
 * Provides the app backdrop that every glass surface samples, and optionally
 * routes the page's scroll into the bar's fold.
 *
 * The [content] slot is drawn into a recorded graphics layer. The [bar] slot
 * must sit *outside* that layer — a glass surface that recorded itself into
 * the backdrop it samples would feed back on every frame. That is why the two
 * are separate parameters:
 *
 * ```
 * val navScroll = rememberFloatingTabBarScrollConnection()
 *
 * LiquidGlassHost(
 *     config = LiquidGlassConfig(enabled = true),
 *     scrollConnection = navScroll,
 *     bar = {
 *         LiquidGlassBar(
 *             tabs = tabs,
 *             selectedIndex = selected,
 *             onTabSelected = { selected = it },
 *             scrollConnection = navScroll,
 *             modifier = Modifier.align(Alignment.BottomCenter),
 *         )
 *     },
 * ) {
 *     AppContent(Modifier.fillMaxSize())
 * }
 * ```
 *
 * The window background is painted into the recording as well. A page that
 * paints no background of its own would otherwise record as transparent, and
 * glass over it would show the sharp page instead of blurred content.
 *
 * If your app already owns its root layout, this helper is optional. Provide
 * [LocalLiquidGlassConfig] and [LocalAppBackdrop] yourself and apply
 * `Modifier.layerBackdrop(appBackdrop)` to the content to sample.
 */
@Composable
fun LiquidGlassHost(
    config: LiquidGlassConfig,
    modifier: Modifier = Modifier,
    scrollConnection: FloatingTabBarScrollConnection? = null,
    content: @Composable BoxScope.() -> Unit,
    bar: @Composable BoxScope.() -> Unit = {},
) {
    // The recording is only worth its draw pass while a surface can read it.
    val recordsBackdrop = config.enabled && !config.reduceDynamicBlur && isGlassSupported()
    val windowBackground = MaterialTheme.colorScheme.background
    val paintBackdrop: ContentDrawScope.() -> Unit = remember(windowBackground) {
        {
            drawRect(windowBackground)
            drawContent()
        }
    }
    val appBackdrop = rememberLayerBackdrop(onDraw = paintBackdrop)

    CompositionLocalProvider(
        LocalLiquidGlassConfig provides config,
        LocalAppBackdrop provides appBackdrop,
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (recordsBackdrop) Modifier.layerBackdrop(appBackdrop) else Modifier)
                    .then(
                        if (scrollConnection != null) {
                            Modifier.nestedScroll(scrollConnection)
                        } else {
                            Modifier
                        },
                    ),
                content = content,
            )
            bar()
        }
    }
}
