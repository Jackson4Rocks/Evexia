/*
 * Liquid Glass Bar — configuration and shared glass primitives.
 *
 * The rendering engine under `backdrop/` is vendored from Kyant0/backdrop
 * v2.0.0 (Apache-2.0). The glass integration and the bar were extracted from
 * BitChord (GPL-3.0); see NOTICE.md at the root of this export.
 */
package com.liquidglass.bar

import android.os.Build
import androidx.compose.animation.core.spring
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.liquidglass.bar.backdrop.Backdrop
import com.liquidglass.bar.backdrop.backdrops.LayerBackdrop

/**
 * Host-controlled switches for the liquid glass bar.
 *
 * Everything here has an equivalent in BitChord's Settings. The defaults are
 * the "full effect" path, so a host that just wants the bar can leave this
 * alone.
 *
 * @param enabled turn the material on. When false, surfaces stay transparent
 *   and the host is expected to draw a normal opaque bar instead. The layout
 *   and all motion still work.
 * @param reduceAnimation collapse the selection pill's travel/lift springs and
 *   the glyph pop to instant snaps.
 * @param reduceDynamicBlur stop sampling the app backdrop. The bar then paints
 *   the theme surface solid. This is also automatically forced when the device
 *   does not support `RenderEffect`.
 * @param performanceMode drop the lens refraction shader and use a wider frost
 *   blur at a smaller backdrop resolution instead.
 */
@Immutable
data class LiquidGlassConfig(
    val enabled: Boolean = true,
    val reduceAnimation: Boolean = false,
    val reduceDynamicBlur: Boolean = false,
    val performanceMode: Boolean = false,
)

/**
 * The active configuration. Wrap the host content and the bar in this, or use
 * [LiquidGlassHost] which provides it for you.
 */
val LocalLiquidGlassConfig = staticCompositionLocalOf { LiquidGlassConfig() }

/**
 * The backdrop content (the host app UI) that glass surfaces sample.
 *
 * [LiquidGlassHost] provides this from a recorded graphics layer. If you build
 * the integration yourself, provide a `LayerBackdrop` here and draw the host
 * content into it with `Modifier.layerBackdrop(...)`.
 */
val LocalAppBackdrop = staticCompositionLocalOf<Backdrop> {
    error("No LiquidGlassHost / LocalAppBackdrop provided")
}

/**
 * Internal hand-off between the tab bar's own glass and the selection lens:
 * the bar records the glass it draws here so the pill refracts that surface
 * rather than the page behind it.
 */
internal val LocalGlassExport = compositionLocalOf<LayerBackdrop?> { null }

/**
 * The backdrop pipeline requires `RenderEffect` on a `RenderNode`, available
 * from Android 12 (API 31). Below that the bar falls back to a flat surface.
 */
fun isGlassSupported(sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
    sdkInt >= Build.VERSION_CODES.S

/**
 * The spring the selection indicator and the tab glyphs both travel on.
 *
 * Damping 0.72 and stiffness 320: one soft pass beyond the mark and done,
 * about a third of a second end to end.
 */
internal val GlassSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 320f)

/**
 * Icon and label colour for content sitting on glass. Glass shows artwork
 * rather than the theme's surface, so pure black/white is the only dependable
 * tint. Chosen from the theme's surface luminance.
 */
@Composable
fun glassContentColor(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.Black else Color.White

/**
 * The selected-tab indicator: a white lift in both themes. In light theme it
 * is the inverse of the content colour; in dark theme a faint white lift over
 * the bar rather than a black scrim sunk into it.
 */
@Composable
fun glassIndicatorColor(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        Color.White.copy(alpha = 0.5f)
    } else {
        Color.White.copy(alpha = DARK_INDICATOR_OPACITY)
    }

private const val DARK_INDICATOR_OPACITY = 0.14f

/**
 * The hairline along a bar's edge, and what stands in for the glass rim
 * wherever the glass itself is not drawn.
 */
internal val GLASS_EDGE_WIDTH = 0.5.dp
internal val GLASS_EDGE_COLOR = Color.White.copy(alpha = 0.10f)
