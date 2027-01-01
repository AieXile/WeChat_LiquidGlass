package io.github.liuran001.mmliquidglass

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.gesture.NavBackEvent
import top.yukonga.miuix.kmp.nav.gesture.PredictiveBackHandler
import top.yukonga.miuix.kmp.nav.transition.NavSwipeEdge
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope

// As in FlyKit's ModuleNavigationHost, preview the whole window while dragging.
// Only a committed back changes the stack and runs Expansion to the original row.
internal class DetailBackPreview {
    class Drag(val scope: NavTransitionScope, val event: NavBackEvent, val startY: Float)
    var drag by mutableStateOf<Drag?>(null)
        private set

    fun reset() { drag = null }

    @Composable
    fun Handler(enabled: Boolean, onBack: () -> Unit) {
        val scope = LocalNavTransitionScope.current
        DisposableEffect(scope) {
            onDispose { if (drag?.scope === scope) reset() }
        }
        PredictiveBackHandler(enabled, onProgress = { events ->
            var startY: Float? = null
            events.collect { event ->
                if (startY == null) startY = event.touchY
                drag = Drag(scope, event, startY)
            }
        }, onCommit = onBack, onCancel = ::reset)
    }
}

private val previewEasing = CubicBezierEasing(.1f, .1f, 0f, 1f)

internal fun Modifier.detailBackPreview(preview: DetailBackPreview, radius: Dp) = graphicsLayer {
    val drag = preview.drag ?: return@graphicsLayer
    val remaining = (1f + drag.scope.relativeDepth).coerceIn(0f, 1f)
    val fraction = previewEasing.transform(drag.event.progress) * remaining
    if (fraction <= 0f) return@graphicsLayer
    val direction = when (drag.event.swipeEdge) {
        NavSwipeEdge.Left -> 1f
        NavSwipeEdge.Right -> -1f
        NavSwipeEdge.None -> 0f
    }
    val margin = 8.dp.toPx()
    val limit = (size.height * .05f - margin).coerceAtLeast(0f)
    scaleX = 1f - .1f * fraction
    scaleY = scaleX
    translationX = direction * (size.width * .05f - margin).coerceAtLeast(0f) * fraction
    translationY = ((drag.event.touchY - drag.startY) * .1f).coerceIn(-limit, limit) * fraction
    shape = RoundedCornerShape(maxOf(radius, 28.dp))
    clip = true
}
