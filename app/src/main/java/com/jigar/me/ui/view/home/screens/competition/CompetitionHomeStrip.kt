package com.jigar.me.ui.view.home.screens.competition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.abSquash
import com.jigar.me.ui.view.ab.AbTypography

/**
 * The gold championship strip on Home (iOS CompetitionHomeStrip): it takes the place of the "Choose your activity" line (same
 * height, same rods) while an event is coming, open, running or showing results, so nothing else on Home moves.
 */
@Composable
fun CompetitionHomeStrip(event: CPEvent, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val s = LocalAbScale.current.factor
    val h = (26 * s).dp
    val gold = Color(0xFFFFC53D)
    val goldDeep = Color(0xFFE0A800)
    val label = when (event.stage) {
        "contest" -> when {
            event.myEntry == null -> if (event.isPaid) R.string.competition_strip_join_now else R.string.competition_strip_join
            event.myEntry.finished -> R.string.competition_strip_sent
            // in the middle of the paper: "continue now", not "start now" (owner 2026-12-30)
            event.myEntry.partsDone > 0 -> R.string.competition_strip_continue
            else -> R.string.competition_strip_play
        }
        "register" -> if (event.myEntry != null) R.string.competition_strip_joined else if (event.isPaid) R.string.competition_strip_join_now else R.string.competition_strip_join
        "results" -> if (event.myEntry == null) R.string.competition_strip_results else R.string.competition_strip_your_result
        "soon" -> R.string.competition_strip_soon
        else -> R.string.competition_strip_results_soon
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        StripRod(leading = true, Modifier.weight(1f))
        Row(
            Modifier
                .padding(bottom = 3.dp)
                .height(h)
                .abSquash(face = Color.Transparent, edge = null, cornerRadius = h / 2, edgeHeight = 0.dp, onClick = onClick)
                .drawBehind {
                    val corner = CornerRadius(size.height / 2)
                    drawRoundRect(Color(0xFFA87C00), topLeft = Offset(0f, 3.dp.toPx()), size = size, cornerRadius = corner)
                    drawRoundRect(Brush.verticalGradient(listOf(gold, goldDeep)), size = size, cornerRadius = corner)
                    val sw = 2.dp.toPx()
                    drawRoundRect(
                        Color.White.copy(alpha = 0.85f), topLeft = Offset(sw / 2, sw / 2),
                        size = androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw),
                        cornerRadius = CornerRadius(size.height / 2 - sw / 2), style = Stroke(width = sw),
                    )
                }
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(h * 0.62f), tint = Color.White)
            Text(
                "${stringResource(R.string.competition_title)} · ${stringResource(label)}", color = Color.White,
                style = AbTypography.fixed(12f * s, FontWeight.ExtraBold).copy(shadow = Shadow(Color.Black.copy(alpha = 0.2f), Offset(0f, 1f), 0f)),
                maxLines = 1, overflow = TextOverflow.Clip,
            )
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(h * 0.6f), tint = Color.White)
        }
        StripRod(leading = false, Modifier.weight(1f))
    }
}

@Composable
private fun StripRod(leading: Boolean, modifier: Modifier) {
    val s = LocalAbScale.current.factor
    val bead = (9 * s).dp
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (leading) Box(Modifier.size(bead).drawBehind { drawCircle(Color(0xFFFFC53D)) })
        Box(
            Modifier.weight(1f).height(3.dp).drawBehind {
                val a = if (leading) 0.05f else 0.55f
                val b = if (leading) 0.55f else 0.05f
                drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFFE0A800).copy(alpha = a), Color(0xFFE0A800).copy(alpha = b))), cornerRadius = CornerRadius(size.height / 2))
            },
        )
        if (!leading) Box(Modifier.size(bead).drawBehind { drawCircle(Color(0xFFFFC53D)) })
    }
}
