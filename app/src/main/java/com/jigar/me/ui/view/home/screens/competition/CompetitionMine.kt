package com.jigar.me.ui.view.home.screens.competition

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.abFixedStyle
import com.jigar.me.ui.view.home.screens.grade_test.GTInk

private val SoftInk = Color(0xFF5F64A0)

/** "Championship Dec 2026": the championship by its month (owner 2026-12-28 / 12-29). */
@Composable
internal fun cpTitle(contestEndsAt: String): String = "${stringResource(R.string.competition_title)} ${CPDates.monthYear(contestEndsAt)}"

/** The small "My championships" pill in the page's top bar (only when the child has a past championship with a result). */
@Composable
internal fun MineButton(onTap: () -> Unit) {
    val s = LocalAbScale.current.factor
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.height(40.dp * s).background(Color(0xFFE0A800).copy(alpha = 0.45f), shape).padding(bottom = 3.dp * s)
            .background(Color.White, shape).border(2.dp, Color(0xFFE0A800), shape).clip(shape).clickable { onTap() }
            .padding(horizontal = 14.dp * s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp * s),
    ) {
        Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(20.dp * s), tint = Color(0xFFE0A800))
        Text(stringResource(R.string.competition_my_title), style = abFixedStyle(14f * s), color = GTInk, maxLines = 1)
    }
}

/**
 * My championships (owner 2026-12-29): every past championship of this child with a result, newest first, kept for ever.
 * A tap opens its result, certificate and answer review.
 */
@Composable
internal fun MineScreen(past: List<CPPastEvent>, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val s = LocalAbScale.current.factor
    BackHandler { onBack() }
    Frame(stringResource(R.string.competition_my_title), onBack) {
        LazyColumn(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp * s),
            contentPadding = PaddingValues(bottom = 8.dp * s),
        ) {
            items(past, key = { it.id }) { p -> PastCard(p) { onOpen(p.id) } }
        }
    }
}

@Composable
private fun PastCard(p: CPPastEvent, onTap: () -> Unit) {
    val s = LocalAbScale.current.factor
    val (main, dark) = CPCertificatePainter.tone(p.award)
    val shape = RoundedCornerShape(16.dp * s)
    Row(
        Modifier.fillMaxWidth().background(main.copy(alpha = 0.3f), shape).padding(bottom = 3.dp * s)
            .background(Color.White, shape).border(1.5.dp, main.copy(alpha = 0.5f), shape).clip(shape).clickable { onTap() }
            .padding(horizontal = 12.dp * s, vertical = 8.dp * s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp * s),
    ) {
        Box(Modifier.size(44.dp * s).background(main, RoundedCornerShape(50)).border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(24.dp * s), tint = Color.White)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy((-2).dp * s)) {
            // owner 2026-12-29: the title is "Championship Dec 2026" (its month), not the long event name
            AbShrinkText(cpTitle(p.contestEndsAt), abFixedStyle(17f * s), GTInk, minScale = 0.6f, maxLines = 1)
            AbShrinkText(
                "${stringResource(CompetitionRules.categoryName(p.paper))} · " +
                    stringResource(R.string.competition_age_group, CompetitionRules.ageGroupNumbers(p.ageGroup)),
                abFixedStyle(12.5f * s, FontWeight.Bold), SoftInk, minScale = 0.6f, maxLines = 1,
            )
        }
        Column(Modifier.widthIn(max = 200.dp * s), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy((-2).dp * s)) {
            AbShrinkText(stringResource(CompetitionRules.award(p.award)), abFixedStyle(16f * s), dark, minScale = 0.6f, maxLines = 1)
            AbShrinkText(
                "${p.right} / ${p.total}" + (p.rank?.let { " · ${stringResource(R.string.competition_rank)} $it" } ?: ""),
                abFixedStyle(12.5f * s, FontWeight.Bold, tabular = true), SoftInk, minScale = 0.6f, maxLines = 1,
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(24.dp * s), tint = SoftInk)
    }
}
