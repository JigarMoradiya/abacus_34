package com.jigar.me.ui.view.home.screens.competition

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.abFixedStyle
import com.jigar.me.ui.view.home.screens.grade_test.GTInk
import com.jigar.me.ui.view.home.screens.grade_test.GTKind
import com.jigar.me.ui.view.home.screens.grade_test.GTRed
import com.jigar.me.ui.view.home.screens.grade_test.style
import kotlin.math.abs

private val InkSoft = Color(0xFF5F64A0)
private val Line = Color(0xFFDDD5F5)
private val RightTint = Color(0xFFE3F7EE)
private val RightEdge = Color(0xFF2BB673)

internal fun cpKind(kind: String?): GTKind = when (kind) {
    "mental" -> GTKind.MENTAL
    "muldiv" -> GTKind.MULDIV
    "flash" -> GTKind.FLASH
    "listen" -> GTKind.LISTEN
    else -> GTKind.VISUAL
}

/**
 * The answer review after the results (owner 2026-12-29): a tab per part (its kind and score), then the part's questions in two
 * columns: the question, the child's answer (wrong = solid red tile, as everywhere for kids) and the right answer where it differs.
 */
@Composable
internal fun CompetitionReviewPage(r: CPResult, onBack: () -> Unit) {
    val s = LocalAbScale.current.factor
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val part = r.review.getOrNull(selected)
    Frame(stringResource(R.string.competition_answers_title), onBack) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp * s)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp * s)) {
                r.review.forEachIndexed { i, p -> PartTab(i + 1, p, i == selected, Modifier.weight(1f)) { selected = i } }
            }
            if (part == null) return@Column
            val note = when {
                !part.sent -> R.string.competition_review_not_done
                part.late -> R.string.competition_review_late
                else -> null
            }
            if (note != null) {
                Row(
                    Modifier.fillMaxWidth().background(Color(0xFFFFF8E1), RoundedCornerShape(10.dp * s)).border(1.5.dp, Color(0xFFFFC94A), RoundedCornerShape(10.dp * s))
                        .padding(horizontal = 10.dp * s, vertical = 4.dp * s),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp * s),
                ) {
                    Icon(Icons.Rounded.Info, null, Modifier.size(16.dp * s), tint = Color(0xFFE0A800))
                    AbShrinkText(stringResource(note), abFixedStyle(12.5f * s, FontWeight.Bold), GTInk, minScale = 0.6f, maxLines = 1)
                }
            }
            val accent = cpKind(part.kind).style().color
            // one full-width list (owner 2026-12-29): the question in full size on the left, both answers on the right; it scrolls
            HeaderRow()
            androidx.compose.runtime.key(selected) {
                androidx.compose.foundation.lazy.LazyColumn(
                    Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp * s),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 8.dp * s),
                ) {
                    items(part.questions.size) { j -> ReviewRow(j + 1, part.questions[j], accent) }
                }
            }
        }
    }
}

private val NumberW = 28
private val AnswerW = 120

@Composable
private fun PartTab(n: Int, p: CPReviewPart, selected: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val s = LocalAbScale.current.factor
    val st = cpKind(p.kind).style()
    val shape = RoundedCornerShape(14.dp * s)
    Row(
        modifier.height(44.dp * s)
            .background(if (selected) st.color else Color.White, shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) st.color else Line, shape)
            .clip(shape).clickable { onTap() }
            .padding(horizontal = 10.dp * s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp * s),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy((-4).dp * s)) {
            AbShrinkText(stringResource(R.string.competition_part_n, n), abFixedStyle(13.5f * s), if (selected) Color.White else GTInk, minScale = 0.6f, maxLines = 1)
            AbShrinkText(stringResource(st.short), abFixedStyle(11f * s, FontWeight.Bold), if (selected) Color.White.copy(alpha = 0.85f) else InkSoft, minScale = 0.6f, maxLines = 1)
        }
        Box(
            Modifier.background(if (selected) Color.White else st.tint, RoundedCornerShape(50)).padding(horizontal = 8.dp * s, vertical = 2.dp * s),
        ) {
            Text(if (p.sent) "${p.right}/${p.questions.size}" else "—", style = abFixedStyle(13f * s, tabular = true), color = GTInk, maxLines = 1)
        }
    }
}

@Composable
private fun HeaderRow() {
    val s = LocalAbScale.current.factor
    val style = abFixedStyle(12f * s, FontWeight.Bold)
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp * s), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp * s)) {
        Spacer(Modifier.width(NumberW.dp * s))
        AbShrinkText(stringResource(R.string.competition_col_question), style, InkSoft, Modifier.weight(1f), minScale = 0.6f, maxLines = 1)
        AbShrinkText(stringResource(R.string.competition_col_yours), style, InkSoft, Modifier.width(AnswerW.dp * s), minScale = 0.6f, maxLines = 1,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        AbShrinkText(stringResource(R.string.competition_col_right), style, InkSoft, Modifier.width(AnswerW.dp * s), minScale = 0.6f, maxLines = 1,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun ReviewRow(n: Int, q: CPReviewQuestion, accent: Color) {
    val s = LocalAbScale.current.factor
    val shape = RoundedCornerShape(14.dp * s)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp * s).background(Color.White, shape).border(1.dp, Line, shape)
            .padding(horizontal = 12.dp * s, vertical = 2.dp * s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp * s),
    ) {
        Box(Modifier.size(NumberW.dp * s).background(accent, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
            Text("$n", style = abFixedStyle(15f * s, tabular = true), color = Color.White, maxLines = 1)
        }
        // sums and pictures stay left to right in every language (as the player); full size, a second line only when needed
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                ReviewQuestion(q.question, 24f * s, 48.dp * s, maxWidth)
            }
        }
        val given = q.given?.trim()?.takeIf { it.isNotEmpty() }
        when {
            q.right -> AnswerChip(given ?: "", RightTint, GTInk, RightEdge, check = true)
            given == null -> AnswerChip("—", Color(0xFFF1F1F6), InkSoft, null)
            else -> AnswerChip(given, GTRed, Color.White, null)
        }
        if (q.right) Spacer(Modifier.width(AnswerW.dp * s))
        else AnswerChip("${q.answer}", RightTint, GTInk, RightEdge)
    }
}

@Composable
private fun AnswerChip(text: String, fill: Color, ink: Color, edge: Color?, check: Boolean = false) {
    val s = LocalAbScale.current.factor
    val shape = RoundedCornerShape(10.dp * s)
    Row(
        Modifier.width(AnswerW.dp * s).height(34.dp * s).background(fill, shape).let { if (edge != null) it.border(1.5.dp, edge, shape) else it }
            .padding(horizontal = 6.dp * s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (check) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp * s), tint = RightEdge)
        AbShrinkText(text, abFixedStyle(22f * s, tabular = true), ink, minScale = 0.5f, maxLines = 1)
    }
}

/**
 * A question as groups ("45", "+ 28", "− 13", "= 88"), on one line when it fits [room], else on two lines split before a sign
 * (owner 2026-12-29: "if question is long make it in 2 line"); a number on the abacus is a small picture.
 */
@Composable
private fun ReviewQuestion(q: CPQuestion, font: Float, picture: Dp, room: Dp) {
    val s = LocalAbScale.current.factor
    val style = abFixedStyle(font, tabular = true).let {
        it.copy(platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false), lineHeight = it.fontSize * 1.1f, lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
            androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.Both))
    }
    val t = @Composable { text: String -> Text(text, style = style, color = GTInk, maxLines = 1) }
    val missing = @Composable {
        Box(Modifier.border(1.5.dp, InkSoft, RoundedCornerShape(6.dp * s)).padding(horizontal = 8.dp * s)) {
            Text("?", style = style, color = InkSoft, maxLines = 1)
        }
    }
    val group = @Composable { content: @Composable () -> Unit ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp * s)) { content() }
    }
    // pictures smaller when the question needs two lines, so both lines stay readable
    val pic = picture
    TwoLines(room, 4.dp * s) {
        when (q.type) {
            "read" -> CPAbacusPicture(q.values.firstOrNull() ?: 0, picture)
            "set" -> t(stringResource(R.string.competition_set_show, "${q.values.firstOrNull() ?: 0}"))
            "times", "divide" -> {
                val sign = if (q.type == "times") "×" else com.jigar.me.ui.view.ab.AbDivisionSign.show("÷")
                group {
                    for (i in 0..1) {
                        if (q.hide == i) missing() else t("${q.values.getOrElse(i) { 0 }}")
                        if (i == 0) t(sign)
                    }
                }
                if (q.hide != null) group { t("="); t("${q.result ?: 0}") }
            }
            else -> {
                val many = q.numbers.size > 4
                q.numbers.forEachIndexed { i, n ->
                    val minus = if (i == q.hide) q.hideMinus == true else (n ?: 0) < 0
                    group {
                        if (i > 0) t(if (minus) "−" else "+") else if (minus) t("−")
                        when {
                            i == q.hide -> missing()
                            q.beadsRow == i -> CPAbacusPicture(abs(n ?: 0), if (many) pic else picture)
                            else -> t("${abs(n ?: 0)}")
                        }
                    }
                }
                if (q.hide != null) group {
                    t("=")
                    if (q.beadsRow == -1) CPAbacusPicture(q.result ?: 0, if (many) pic else picture) else t("${q.result ?: 0}")
                }
            }
        }
    }
}

/** Places its children in one line when they fit [room], else in two lines split where they balance best (start-aligned). */
@Composable
private fun TwoLines(room: Dp, gap: Dp, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content) { measurables, _ ->
        val ps = measurables.map { it.measure(androidx.compose.ui.unit.Constraints()) }
        val g = gap.roundToPx()
        val limit = room.roundToPx()
        fun width(a: Int, b: Int) = (a until b).sumOf { ps[it].width } + g * maxOf(0, b - a - 1)
        val split = if (ps.size < 2 || width(0, ps.size) <= limit) ps.size
            else (1 until ps.size).minBy { maxOf(width(0, it), width(it, ps.size)) }
        val rows = listOf(0 until split, split until ps.size).filter { !it.isEmpty() }
        val rowW = rows.map { width(it.first, it.last + 1) }
        val rowH = rows.map { r -> r.maxOf { ps[it].height } }
        val lineGap = (2 * density).toInt()
        val w = rowW.maxOrNull() ?: 0
        val h = rowH.sum() + lineGap * (rows.size - 1)
        layout(w, h) {
            var y = 0
            rows.forEachIndexed { i, r ->
                var x = 0
                for (j in r) {
                    val p = ps[j]
                    p.place(x, y + (rowH[i] - p.height) / 2)
                    x += p.width + g
                }
                y += rowH[i] + lineGap
            }
        }
    }
}
