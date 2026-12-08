package com.jigar.me.ui.view.ab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A chunky pill you tap to pick an option ("2-digit", "×12", "Small Friend +4"). Picked = filled with its [tint]
 * (the brand colour when null). Same look as the Level 3 setup chips, with an optional tint for groups of options.
 * [locked]: Premium only, greyed with a lock; the tap still runs [onClick] (which opens the paywall).
 * iOS mirror: Common/AbKit/AbPickChip.swift
 */
@Composable
fun AbPickChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    minWidth: Dp = 0.dp,
    locked: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val face = tint ?: colors.brandPrimary
    val ink = if (selected) Color.White else if (locked) colors.textSecondary.copy(alpha = 0.7f) else colors.textPrimary
    Row(
        modifier
            .alpha(if (locked) 0.75f else 1f)
            .semantics { this.selected = selected }
            .abSquash(
                face = if (selected) face else colors.bgSecondary,
                edge = if (selected) face.abDarkened(0.3f) else colors.outline,
                stroke = if (selected) null else colors.outline,
                cornerRadius = AbShapes.pill,
                edgeHeight = 4.dp * s,
                sound = AbSound.Button,
                onClick = onClick,
            )
            .heightIn(min = 34.dp * s)
            .widthIn(min = minWidth * s)
            .padding(horizontal = 12.dp * s),
        horizontalArrangement = Arrangement.spacedBy(4.dp * s, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (locked) Icon(Icons.Rounded.Lock, null, Modifier.size(11.dp * s), tint = ink)
        Text(
            label,
            style = AbTypography.fixed(14f * s, if (selected) FontWeight.ExtraBold else FontWeight.SemiBold),
            color = ink,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Lays its children out in rows, wrapping to the next row when one is full (start-aligned, follows the layout
 * direction). Each row's children are centred vertically on the row.
 */
@Composable
fun AbFlowLayout(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    rowSpacing: Dp = 8.dp,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val rowGap = rowSpacing.roundToPx()
        val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val placeables = measurables.map { it.measure(Constraints(maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else Constraints.Infinity)) }
        val rows = mutableListOf<MutableList<Int>>()
        var rowW = 0
        placeables.forEachIndexed { i, p ->
            val needed = rowW + gap + p.width
            if (rows.isEmpty() || needed > maxW) {
                rows += mutableListOf(i)
                rowW = p.width
            } else {
                rows.last() += i
                rowW = needed
            }
        }
        val rowHeights = rows.map { r -> r.maxOf { placeables[it].height } }
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth
        else rows.maxOfOrNull { r -> r.sumOf { placeables[it].width } + gap * (r.size - 1) } ?: 0
        val height = rowHeights.sum() + rowGap * (rows.size - 1).coerceAtLeast(0)
        layout(width.coerceAtLeast(constraints.minWidth), height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            var y = 0
            rows.forEachIndexed { r, row ->
                var x = 0
                for (i in row) {
                    val p = placeables[i]
                    p.placeRelative(x, y + (rowHeights[r] - p.height) / 2)
                    x += p.width + gap
                }
                y += rowHeights[r] + rowGap
            }
        }
    }
}
