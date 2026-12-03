/*
 * Vendored from Kyant0/backdrop v2.0.0 (io.github.kyant0:backdrop)
 * https://github.com/Kyant0/backdrop — Copyright 2025 Kyant0, Apache License 2.0
 *
 * Vendored so the library ships as source with this app (binary AARs compiled
 * against older Compose broke at runtime) and to add a backdrop resolution
 * scale for cheaper effect rendering. KMP expect/actual declarations were
 * merged into this single Android source set. Package renamed accordingly.
 */
package com.liquidglass.bar.backdrop.highlight

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.fastCoerceAtMost
import com.liquidglass.bar.backdrop.RuntimeShaderCacheImpl
import com.liquidglass.bar.backdrop.internal.ShapeProvider
import com.liquidglass.bar.backdrop.internal.blur
import com.liquidglass.bar.backdrop.internal.clipOutline
import com.liquidglass.bar.backdrop.internal.setRuntimeShader
import com.liquidglass.bar.backdrop.isRuntimeShaderSupported
import kotlin.math.ceil

internal class HighlightElement(
    val shapeProvider: ShapeProvider,
    val highlight: () -> Highlight?
) : ModifierNodeElement<HighlightNode>() {

    override fun create(): HighlightNode {
        return HighlightNode(shapeProvider, highlight)
    }

    override fun update(node: HighlightNode) {
        node.shapeProvider = shapeProvider
        node.highlight = highlight
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "highlight"
        properties["shapeProvider"] = shapeProvider
        properties["highlight"] = highlight
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HighlightElement) return false

        if (shapeProvider != other.shapeProvider) return false
        if (highlight != other.highlight) return false

        return true
    }

    override fun hashCode(): Int {
        var result = shapeProvider.hashCode()
        result = 31 * result + highlight.hashCode()
        return result
    }
}

internal class HighlightNode(
    var shapeProvider: ShapeProvider,
    var highlight: () -> Highlight?
) : DrawModifierNode, Modifier.Node() {

    override val shouldAutoInvalidate: Boolean = false

    private var highlightLayer: GraphicsLayer? = null

    private val paint =
        Paint().apply {
            style = PaintingStyle.Stroke
        }
    private var clipPath: Path? = null

    private val runtimeShaderCache = RuntimeShaderCacheImpl()

    private var prevStyle: HighlightStyle? = null
    private var prevGeometry: HighlightGeometry? = null
    private var outline: Outline? = null
    private var prevStrokeWidth = Float.NaN
    private var prevBlurRadius = Float.NaN

    override fun ContentDrawScope.draw() {
        val highlight = highlight()
        if (highlight == null || highlight.width.value <= 0f) {
            return drawContent()
        }

        drawContent()

        val highlightLayer = highlightLayer
        if (highlightLayer != null) {
            val size = size
            val density: Density = this
            val layoutDirection = layoutDirection
            val shape = shapeProvider.shape
            val geometry = HighlightGeometry(shape, size, layoutDirection, density.density)
            val geometryChanged = geometry != prevGeometry

            val safeSize =
                IntSize(
                    ceil(size.width).toInt() + 2,
                    ceil(size.height).toInt() + 2
                )

            if (geometryChanged) {
                prevGeometry = geometry
                outline = shape.createOutline(size, layoutDirection, density)
                clipPath = null
            }
            val outline = checkNotNull(outline)
            val clipPath =
                if (outline is Outline.Rounded) {
                    clipPath ?: Path().also { clipPath = it }
                } else {
                    null
                }

            val paintChanged = configurePaint(highlight, geometry, geometryChanged)

            highlightLayer.alpha = highlight.alpha
            highlightLayer.blendMode = highlight.style.blendMode
            if (paintChanged) {
                highlightLayer.record(safeSize) {
                    translate(1f, 1f) {
                        val canvas = drawContext.canvas
                        canvas.save()
                        canvas.clipOutline(outline, clipPath)
                        canvas.drawOutline(outline, paint)
                        canvas.restore()
                    }
                }
            }

            translate(-1f, -1f) {
                drawLayer(highlightLayer)
            }
        }
    }

    override fun onAttach() {
        val graphicsContext = requireGraphicsContext()
        highlightLayer = graphicsContext.createGraphicsLayer()
    }

    override fun onDetach() {
        val graphicsContext = requireGraphicsContext()
        highlightLayer?.let { layer ->
            graphicsContext.releaseGraphicsLayer(layer)
            highlightLayer = null
        }
        clipPath = null
        runtimeShaderCache.clear()
        prevStyle = null
        prevGeometry = null
        outline = null
        prevStrokeWidth = Float.NaN
        prevBlurRadius = Float.NaN
    }

    private fun DrawScope.configurePaint(
        highlight: Highlight,
        geometry: HighlightGeometry,
        geometryChanged: Boolean,
    ): Boolean {
        val styleChanged = prevStyle != highlight.style
        if (styleChanged) {
            paint.color = highlight.style.color
            prevStyle = highlight.style
        }

        val strokeWidth = ceil(highlight.width.toPx().fastCoerceAtMost(size.minDimension / 2f)) * 2f
        val strokeWidthChanged = strokeWidth != prevStrokeWidth
        if (strokeWidthChanged) {
            paint.strokeWidth = strokeWidth
            prevStrokeWidth = strokeWidth
        }

        val blurRadius = highlight.blurRadius.toPx()
        val blurChanged = blurRadius != prevBlurRadius
        if (blurChanged) {
            paint.blur(blurRadius)
            prevBlurRadius = blurRadius
        }

        if (isRuntimeShaderSupported() && (geometryChanged || styleChanged)) {
            val shader =
                with(highlight.style) {
                    createShader(
                        shape = geometry.shape,
                        runtimeShaderCache = runtimeShaderCache
                    )
                }
            paint.setRuntimeShader(shader)
        }

        return geometryChanged || styleChanged || strokeWidthChanged || blurChanged
    }
}

private data class HighlightGeometry(
    val shape: Shape,
    val size: Size,
    val layoutDirection: LayoutDirection,
    val density: Float,
)
