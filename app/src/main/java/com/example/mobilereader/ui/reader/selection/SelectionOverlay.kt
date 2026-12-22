package com.example.mobilereader.ui.reader.selection

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.collectLatest

private val HANDLE_RADIUS = SelectionHitRules.HANDLE_RADIUS


@Composable
fun SelectionHandles(controller: SelectionController, color: Color) {
    if (!controller.active) return
    val radius = with(LocalDensity.current) { HANDLE_RADIUS.toPx() }
    val frame = rememberActiveSurfaceFrameTicker(controller)

    Canvas(Modifier.fillMaxSize()) {
        controller.selection
        controller.layoutRevision
        frame.longValue
        controller.caretPlacementOf(SelectionEdge.START)?.let { placement ->
            drawHandle(placement.caret, SelectionEdge.START, placement.isRtl, radius, color)
        }
        controller.caretPlacementOf(SelectionEdge.END)?.let { placement ->
            drawHandle(placement.caret, SelectionEdge.END, placement.isRtl, radius, color)
        }
    }
}


@Composable
internal fun rememberActiveSurfaceFrameTicker(controller: SelectionController): MutableLongState {
    val ticker = remember { mutableLongStateOf(0L) }
    LaunchedEffect(controller) {
        snapshotFlow { controller.surfaceMoving() }.collectLatest { moving ->
            if (moving) {
                while (true) withFrameNanos { ticker.longValue = it }
            }
        }
    }
    return ticker
}


private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHandle(
    caret: Rect,
    edge: SelectionEdge,
    isRtl: Boolean,
    radius: Float,
    color: Color,
) {
    val center = SelectionHitRules.handleCenter(caret, edge, radius, isRtl)
    drawCircle(color = color, radius = radius, center = center)

    val corner = if (SelectionHitRules.handleHangsLeft(edge, isRtl)) {
        Offset(center.x, center.y - radius)
    } else {
        Offset(center.x - radius, center.y - radius)
    }
    drawRect(color = color, topLeft = corner, size = Size(radius, radius))
}


@Composable
fun rememberSelectionOnScreen(controller: SelectionController): Boolean {
    val frame = rememberActiveSurfaceFrameTicker(controller)
    val onScreen by remember(controller) {
        derivedStateOf {
            controller.selection
            controller.layoutRevision
            frame.longValue
            controller.toolbarBounds() != null
        }
    }
    return onScreen
}
