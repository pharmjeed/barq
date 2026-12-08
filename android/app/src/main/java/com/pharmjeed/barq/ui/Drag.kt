package com.pharmjeed.barq.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import com.pharmjeed.barq.content.Token
import kotlin.math.roundToInt

/** What is being dragged: a token (most boards) or a path command. */
data class DragPayload(
    val key: String,
    val token: Token? = null,
    val cmd: String? = null,
    /** where it comes from (tray, a slot id, a pan …) */
    val source: String = "",
)

/**
 * Drag & drop for the play boards, in root (screen) coordinates — never mirrored by RTL. Drop targets register
 * their bounds; the ghost is drawn by [DragLayer]. Tap-tap alternatives are handled by each board.
 */
class DragDropState {
    var item by mutableStateOf<DragPayload?>(null)
        private set
    var position by mutableStateOf(Offset.Zero)
        private set
    var hover by mutableStateOf<String?>(null)
        private set
    val targets = HashMap<String, Rect>()
    var origin: Offset = Offset.Zero
    var onDrop: (DragPayload, String?) -> Unit = { _, _ -> }

    fun start(p: DragPayload, rootPos: Offset) {
        item = p
        position = rootPos
        hover = find(rootPos)
    }

    fun move(delta: Offset) {
        position = position + delta
        hover = find(position)
    }

    fun end() {
        val p = item
        val t = hover
        item = null
        hover = null
        if (p != null) onDrop(p, t)
    }

    fun cancel() {
        item = null
        hover = null
    }

    private fun find(pos: Offset): String? =
        targets.entries.filter { it.value.contains(pos) }.minByOrNull { it.value.width * it.value.height }?.key
}

/** Registers this element as a drop target named [id]. */
fun Modifier.dropTarget(state: DragDropState, id: String): Modifier = composed {
    DisposableEffect(state, id) {
        onDispose { state.targets.remove(id) }
    }
    Modifier.onGloballyPositioned { coords -> state.targets[id] = coords.boundsInRoot() }
}

/** Makes this element draggable with [payload]. */
fun Modifier.dragSource(state: DragDropState, payload: DragPayload, enabled: Boolean = true): Modifier = composed {
    val origin = remember { arrayOf(Offset.Zero) }
    val current by rememberUpdatedState(payload)
    Modifier
        .onGloballyPositioned { coords -> origin[0] = coords.positionInRoot() }
        .pointerInput(state, enabled) {
            if (enabled) {
                detectDragGestures(
                    onDragStart = { off -> state.start(current, origin[0] + off) },
                    onDragEnd = { state.end() },
                    onDragCancel = { state.cancel() },
                    onDrag = { change, amount ->
                        change.consume()
                        state.move(amount)
                    },
                )
            }
        }
        .graphicsLayer { alpha = if (state.item?.key == current.key) 0.35f else 1f }
}

/**
 * Hosts a board: [content] plus the floating ghost of the dragged item, drawn at the finger position.
 * [ghostSide] is the ghost size.
 */
@Composable
fun DragLayer(
    state: DragDropState,
    ghostSide: Dp,
    modifier: Modifier = Modifier,
    ghost: @Composable (DragPayload) -> Unit,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    Box(modifier = modifier.onGloballyPositioned { state.origin = it.positionInRoot() }) {
        content()
        val item = state.item
        if (item != null) {
            Box(modifier = Modifier.matchParentSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    val half = with(density) { ghostSide.toPx() } / 2f
                    Box(
                        modifier = Modifier.absoluteOffset {
                            val p = state.position - state.origin
                            IntOffset((p.x - half).roundToInt(), (p.y - half * 1.3f).roundToInt())
                        },
                    ) {
                        ghost(item)
                    }
                }
            }
        }
    }
}
