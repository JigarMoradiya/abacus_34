package com.jigar.me.ui.view.ab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints

/**
 * A popup's dim background that covers the whole screen, the safe area too (camera cutout, rounded corners, system bars),
 * while what is inside stays in the safe area. Popups live inside screens that pad their content by the safe area, so a
 * plain fillMaxSize().background(...) left a bright strip beside the cutout.
 *
 * It stretches this box out by the safe-area insets on every side (it may draw outside its parent, which does not clip),
 * paints [color] there, then pads its content back in by the same insets. In a parent that is not padded, the background
 * runs a little past the screen edge and the content keeps its place, so it is safe anywhere.
 */
fun Modifier.abFullScreenScrim(color: Color): Modifier = composed {
    val insets = WindowInsets.safeDrawing
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val left = insets.getLeft(density, direction)
    val right = insets.getRight(density, direction)
    val top = insets.getTop(density)
    val bottom = insets.getBottom(density)
    this
        .abBleed(left, top, right, bottom)
        .background(color)
        .abInset(left, top, right, bottom)
}

/** Stretches this box past its parent's bounds by the given pixels (it keeps reporting the parent's size). */
private fun Modifier.abBleed(left: Int, top: Int, right: Int, bottom: Int): Modifier = layout { measurable, constraints ->
    if (!constraints.hasBoundedWidth || !constraints.hasBoundedHeight) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val placeable = measurable.measure(Constraints.fixed(width + left + right, height + top + bottom))
    layout(width, height) { placeable.place(-left, -top) }
}

/** Pads the content in by the given pixels (physical left / right, like the insets). */
private fun Modifier.abInset(left: Int, top: Int, right: Int, bottom: Int): Modifier =
    layout { measurable, constraints ->
        val horizontal = left + right
        val vertical = top + bottom
        val inner = constraints.copy(
            minWidth = (constraints.minWidth - horizontal).coerceAtLeast(0),
            maxWidth = if (constraints.hasBoundedWidth) (constraints.maxWidth - horizontal).coerceAtLeast(0) else constraints.maxWidth,
            minHeight = (constraints.minHeight - vertical).coerceAtLeast(0),
            maxHeight = if (constraints.hasBoundedHeight) (constraints.maxHeight - vertical).coerceAtLeast(0) else constraints.maxHeight,
        )
        val placeable = measurable.measure(inner)
        val width = (placeable.width + horizontal).coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = (placeable.height + vertical).coerceIn(constraints.minHeight, constraints.maxHeight)
        // the insets are physical (left is left in RTL too) and place() is physical as well
        layout(width, height) { placeable.place(left, top) }
    }
