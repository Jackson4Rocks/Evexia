/*
 * Glass rendering is Kyant0/backdrop (Apache-2.0), vendored under `backdrop/`.
 * This integration was adapted from EchoMusicApp/Echo-Music's
 * GlassEffectConfig/Modifier.liquidGlass (GPL-3.0), cut down to a single
 * configuration object. See NOTICE.md.
 */
package com.liquidglass.bar

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.liquidglass.bar.backdrop.drawBackdrop
import com.liquidglass.bar.backdrop.effects.blur
import com.liquidglass.bar.backdrop.effects.colorControls
import com.liquidglass.bar.backdrop.effects.lens
import com.liquidglass.bar.backdrop.highlight.Highlight
import com.liquidglass.bar.backdrop.highlight.HighlightElement
import com.liquidglass.bar.backdrop.internal.ShapeProvider
import com.liquidglass.bar.backdrop.shadow.Shadow

/** Apple-matched defaults, fixed rather than exposed as sliders. */
private const val VIBRANCY = 1f
private const val BLUR_RADIUS_DP = 8f
private const val LENS_HEIGHT = 0.5f
private const val LENS_AMOUNT = 0.5f
private const val LENS_MAX_DP = 48f
private const val SURFACE_OPACITY = 0.4f

/**
 * Resolution fraction the glass surface records and processes its backdrop at.
 * A third is nine times fewer pixels than full resolution through the colour
 * matrix, the blur and the lens shader; the blur hides the upscale.
 */
private const val GLASS_RESOLUTION_SCALE = 0.33f

/**
 * The frost fallback under [LiquidGlassConfig.performanceMode]: no lens to bend
 * what is behind it, so the blur is twice the radius and the recording smaller.
 */
private const val FROST_BLUR_RADIUS_DP = 16f
private const val FROST_RESOLUTION_SCALE = 0.25f

/**
 * A lightweight visual match for liquid glass over a stable background.
 *
 * Keeps the translucent tint, directional highlight and hairline, but does no
 * backdrop capture, blur, lens refraction or shadow. When glass is disabled or
 * unsupported, [fallbackColor] preserves the control's filled appearance.
 */
@Composable
fun Modifier.lightweightLiquidGlass(
    shape: CornerBasedShape,
    fallbackColor: Color,
): Modifier {
    val config = LocalLiquidGlassConfig.current
    val useGlass = config.enabled && !config.reduceDynamicBlur && isGlassSupported()
    val glassTint = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        Color(0xFFFAFAFA)
    } else {
        Color(0xFF121212)
    }
    val shapeProvider = ShapeProvider { shape }

    return clip(shape)
        .background(
            color = if (useGlass) glassTint.copy(alpha = SURFACE_OPACITY) else fallbackColor,
            shape = shape,
        )
        .then(
            if (useGlass) {
                HighlightElement(
                    shapeProvider = shapeProvider,
                    highlight = { Highlight.Default },
                )
            } else {
                Modifier
            },
        )
        .border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape)
}

/**
 * Just the rim of liquid glass: the directional [Highlight] that catches the
 * light along a glass edge, for a control that keeps its own fill. No backdrop
 * capture, so it costs a stroke. Nothing at all while glass is off or
 * unsupported.
 */
@Composable
fun Modifier.liquidGlassRim(shape: CornerBasedShape): Modifier {
    val config = LocalLiquidGlassConfig.current
    if (!config.enabled || !isGlassSupported()) return this
    val shapeProvider = remember(shape) { ShapeProvider { shape } }
    return then(
        HighlightElement(
            shapeProvider = shapeProvider,
            highlight = { Highlight.Default },
        ),
    )
}

/**
 * Renders this composable as a liquid glass surface sampling [LocalAppBackdrop]:
 * vibrancy, blur and lens refraction, then a theme-adaptive tint.
 *
 * Returns the receiver unchanged on devices without `RenderEffect` support.
 * Under [LiquidGlassConfig.reduceDynamicBlur] the surface is filled solid
 * instead; under [LiquidGlassConfig.performanceMode] the lens is dropped and
 * the blur frosts instead.
 *
 * [shape] must be a [CornerBasedShape]: the backdrop lens effect throws for any
 * other shape type.
 */
@Composable
fun Modifier.liquidGlass(
    shape: CornerBasedShape,
    /** Drawn over the glass in place of the theme's default tint, when set. */
    surfaceTint: Color? = null,
): Modifier {
    val config = LocalLiquidGlassConfig.current
    if (!config.enabled || !isGlassSupported()) return this
    if (config.reduceDynamicBlur) {
        return background(MaterialTheme.colorScheme.surface, shape)
            .border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape)
    }
    val backdrop = LocalAppBackdrop.current
    val exportedBackdrop = LocalGlassExport.current
    val density = LocalDensity.current
    val resolutionScale = if (config.performanceMode) {
        FROST_RESOLUTION_SCALE
    } else {
        GLASS_RESOLUTION_SCALE
    }
    val blurRadiusDp = if (config.performanceMode) FROST_BLUR_RADIUS_DP else BLUR_RADIUS_DP
    val blurPx = with(density) { blurRadiusDp.dp.toPx() } * resolutionScale
    val lensHeightPx = with(density) { (LENS_HEIGHT * LENS_MAX_DP).dp.toPx() } * resolutionScale
    val lensAmountPx = with(density) { (LENS_AMOUNT * LENS_MAX_DP).dp.toPx() } * resolutionScale
    val themeTint = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        Color(0xFFFAFAFA)
    } else {
        Color(0xFF121212)
    }
    val surfaceTintColor = surfaceTint ?: themeTint.copy(alpha = SURFACE_OPACITY)

    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            colorControls(saturation = 1f + 0.5f * VIBRANCY)
            blur(blurPx)
            if (!config.performanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                lens(
                    refractionHeight = lensHeightPx,
                    refractionAmount = lensAmountPx,
                    depthEffect = true,
                    chromaticAberration = true,
                )
            }
        },
        highlight = { Highlight.Default },
        shadow = { Shadow.Default },
        onDrawSurface = {
            drawRect(color = surfaceTintColor, size = size)
        },
        exportedBackdrop = exportedBackdrop,
        backdropScale = resolutionScale,
    )
}
