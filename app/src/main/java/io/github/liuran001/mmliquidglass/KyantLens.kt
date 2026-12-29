package io.github.liuran001.mmliquidglass

import android.annotation.TargetApi
import android.graphics.Canvas
import android.graphics.RenderNode
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.shape.RoundedCornerShape
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.shapes.Capsule
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.abs

// Backdrop catalog 28df770f: LiquidButton, LiquidBottomTabs and AdaptiveLuminanceGlassContent.
@TargetApi(31)
internal class KyantLens(dp: Float, private val kind: Int, radius: Float) {
    private val density = Density(dp)
    private val drawScope = CanvasDrawScope()
    private val scope = KyantScope(shape(radius))

    private fun shape(radius: Float) = when (kind) {
        KyantGlassRenderer.PANEL -> RoundedCornerShape(radius, radius, 0f, 0f)
        KyantGlassRenderer.BAR -> if (radius > 0f) RoundedCornerShape(radius) else Capsule()
        else -> Capsule()
    }

    fun updateRadius(radius: Float) {
        scope.updateShape(shape(radius))
    }

    companion object {
        @JvmStatic fun shadowPaint(dp: Float): android.graphics.Paint {
            val shadow = Shadow.Default
            return android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                setShadowLayer(shadow.radius.value * dp, shadow.offset.x.value * dp,
                    shadow.offset.y.value * dp, shadow.color.toArgb())
            }
        }
    }

    fun configure(canvas: Canvas, layer: RenderNode, w: Int, h: Int, lum: Float): android.graphics.Shader? {
        var highlight: android.graphics.Shader? = null
        drawScope.draw(density, LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(canvas),
            Size(w.toFloat(), h.toFloat())) {
            scope.update(this)
            scope.apply {
                if (kind == KyantGlassRenderer.PANEL) {
                    val v = (lum * 2f - 1f).coerceIn(-1f, 1f)
                    val l = v * abs(v)
                    colorControls(brightness = .1f + l * (if (l > 0) .4f else .3f),
                        contrast = 1f - l.coerceAtLeast(0f), saturation = 1.5f)
                    blur((8f + l * (if (l > 0) 8f else 6f)) * density)
                    lens(24f * density, size.minDimension / 2f, depthEffect = true)
                } else {
                    vibrancy()
                    blur((if (kind == KyantGlassRenderer.BAR) 8f else 2f) * density)
                    val bar = kind == KyantGlassRenderer.BAR
                    // QQ's native toolbar can be shorter than two 24dp lens
                    // bands. Keep the opposing normals apart at the midline.
                    val edge = if (bar && LiquidGlassModule.app() == HostApp.QQ)
                        minOf(24f * density, size.minDimension * .40f)
                    else (if (bar) 24f else 12f) * density
                    lens(edge, 24f * density)
                }
            }
            layer.setRenderEffect(scope.renderEffect?.asAndroidRenderEffect())
            if (kind != KyantGlassRenderer.PANEL) {
                val shader = with(HighlightStyle.Default) { createShader(scope.shape, scope) }
                if (shader != null) highlight = KyantScope.nativeShader(shader)
            }
        }
        return highlight
    }
}
