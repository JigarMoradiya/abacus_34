package com.jigar.me.ui.view.home.screens.worksheets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.jigar.me.BuildConfig
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbFlowLayout
import com.jigar.me.ui.view.ab.AbIconButton
import com.jigar.me.ui.view.ab.AbPickChip
import com.jigar.me.ui.view.ab.AbShapes
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbToggle
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.abDarkened
import com.jigar.me.ui.view.ab.abFullScreenScrim
import com.jigar.me.ui.view.ab.abScrimEntrance
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.roundToInt

/*
 * Every choice of a worksheet card except the card itself (owner 2026-12-04: 3 cards, the rest in a filter). A panel
 * from the side over a dimmed screen; each tap changes the sheet behind it at once. Only the filters that apply to the
 * current choice are shown (the formula chips only with "Choose formulas", the tables only for times tables ...).
 * iOS mirror: Abacus/Main/Worksheets/WorksheetFilterPanel.swift
 */

/** [pagesLocked]: more than 1 page is Premium only (owner 2026-12-04), 3, 5 and 10 show a lock; a tap calls [onLockedPages]. */
@Composable
fun WorksheetFilterPanel(
    card: WSCard,
    options: WSOptions,
    defaults: WSOptions,
    text: WSText,
    pagesLocked: Boolean,
    onChange: (WSOptions) -> Unit,
    onLockedPages: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val isTablet = LocalAbScale.current.isTablet
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    var closing by remember { mutableStateOf(false) }
    fun close() {
        if (closing) return
        closing = true
        shown = false
        scope.launch { delay(250); onClose() }
    }
    BackHandler { close() }
    // SwiftUI .spring(response: 0.38, dampingFraction: 0.86)
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = ((2.0 * PI / 0.38).pow(2)).toFloat()),
        label = "wsFilterPanel",
    )

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
        val width = minOf(maxWidth * (if (isTablet) 0.5f else 0.6f), 560.dp * s)
        val slide = with(LocalDensity.current) { (width + 60.dp).toPx() }
        Box(
            Modifier
                .fillMaxSize()
                .abScrimEntrance(shown)
                // the whole screen, the safe area too
                .abFullScreenScrim(colors.overlayScrim)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { close() },
        )
        // offset follows the layout direction: the panel slides out to its own side (the left in Arabic)
        Box(
            Modifier
                .width(width)
                .fillMaxHeight()
                .offset { IntOffset(((1f - progress) * slide).roundToInt(), 0) }
                .background(colors.bgPrimary, RoundedCornerShape(topStart = AbShapes.lg * s, bottomStart = AbShapes.lg * s))
                // a tap on the panel never reaches the scrim
                .pointerInput(Unit) { detectTapGestures(onTap = { }) }
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)),
        ) {
            Panel(card, options, defaults, text, pagesLocked, onChange, onLockedPages) { close() }
        }
    }
}

@Composable
private fun Panel(
    card: WSCard, options: WSOptions, defaults: WSOptions, text: WSText, pagesLocked: Boolean,
    onChange: (WSOptions) -> Unit, onLockedPages: (Int) -> Unit, onClose: () -> Unit,
) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val scroll = rememberScrollState()
    if (BuildConfig.DEBUG && WorksheetDebug.filtersAtEnd) {
        // `--ez ab_ws_filters_end true`: open scrolled to the bottom (Pages, Paper), for screenshots on the phone
        var done by remember { mutableStateOf(false) }
        // (maxValue is Int.MAX_VALUE until the first layout: wait for the real one)
        LaunchedEffect(scroll.maxValue) { if (!done && scroll.maxValue in 1 until Int.MAX_VALUE) { scroll.scrollTo(scroll.maxValue); done = true } }
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp * s, end = 18.dp * s, top = 14.dp * s, bottom = 8.dp * s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp * s),
        ) {
            Icon(Icons.Rounded.Tune, null, Modifier.size(22.dp * s), tint = colors.brandPrimary)
            Text(stringResource(R.string.ws_filters), Modifier.weight(1f), style = AbTypography.headline(s), color = colors.textPrimary, maxLines = 1)
            if (options.changedCount(card, defaults) > 0) {
                // a real button, as big as the other small buttons (owner 2026-12-04: the plain text was too small)
                AbButton(stringResource(R.string.ws_reset), tone = AbTone.Secondary, size = AbSize.Small, icon = Icons.Rounded.Replay) { onChange(defaults) }
            }
            AbIconButton(Icons.Rounded.Close, tone = AbTone.Secondary, onClick = onClose)
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 18.dp * s, vertical = 8.dp * s),
            verticalArrangement = Arrangement.spacedBy(16.dp * s),
        ) {
            when (card) {
                WSCard.ADD_SUB -> AddSubFilters(options, text, onChange)
                WSCard.MULTIPLY, WSCard.DIVIDE -> TimesFilters(card, options, text, onChange)
            }
            PageFilters(options, pagesLocked, onChange, onLockedPages)
        }

        AbButton(
            stringResource(R.string.tour_done), Modifier.padding(start = 18.dp * s, end = 18.dp * s, top = 8.dp * s, bottom = 12.dp * s),
            tone = AbTone.Primary, size = AbSize.Medium, icon = Icons.Rounded.Check, fillWidth = true, onClick = onClose,
        )
    }
}

// ─── Addition & Subtraction ───

private val allChipOrder: List<String> get() = WorksheetGen.chipKeys.sf + WorksheetGen.chipKeys.bf + WorksheetGen.chipKeys.fa
private fun List<String>.inChipOrder(): List<String> = sortedBy { allChipOrder.indexOf(it).coerceAtLeast(0) }

@Composable
private fun AddSubFilters(o: WSOptions, text: WSText, onChange: (WSOptions) -> Unit) {
    val colors = LocalAbColors.current
    Section(stringResource(R.string.ws_sheet)) {
        AbPickChip(stringResource(R.string.ws_sheet_sums), o.sheet == WSSheetMode.SUMS) { onChange(o.copy(sheet = WSSheetMode.SUMS)) }
        AbPickChip(stringResource(R.string.ws_sheet_read), o.sheet == WSSheetMode.READ) { onChange(o.copy(sheet = WSSheetMode.READ)) }
    }
    if (o.sheet == WSSheetMode.READ) {
        Section(stringResource(R.string.ws_rods)) {
            for (n in 1..3) AbPickChip(text.n(if (n == 1) text.rodOne else text.rodMany, n), o.rods == n) { onChange(o.copy(rods = n)) }
        }
        Section(stringResource(R.string.ws_page)) {
            AbPickChip(text.readWrite, o.readMode == WSReadMode.WRITE) { onChange(o.copy(readMode = WSReadMode.WRITE)) }
            AbPickChip(text.readColour, o.readMode == WSReadMode.COLOUR) { onChange(o.copy(readMode = WSReadMode.COLOUR)) }
            AbPickChip(text.readBoth, o.readMode == WSReadMode.BOTH) { onChange(o.copy(readMode = WSReadMode.BOTH)) }
        }
    } else {
        val note = when (o.formula) {
            WSFormulaMode.ANY -> stringResource(R.string.ws_note_any)
            WSFormulaMode.DIRECT -> stringResource(R.string.ws_note_direct)
            WSFormulaMode.CHIPS -> if (o.chips.isEmpty()) text.pickFormula else stringResource(R.string.ws_note_chips)
        }
        Section(stringResource(R.string.ws_formulas), note) {
            AbPickChip(stringResource(R.string.ws_formula_any), o.formula == WSFormulaMode.ANY) { onChange(o.copy(formula = WSFormulaMode.ANY)) }
            AbPickChip(text.directOnly, o.formula == WSFormulaMode.DIRECT) { onChange(o.copy(formula = WSFormulaMode.DIRECT)) }
            AbPickChip(stringResource(R.string.ws_formula_choose), o.formula == WSFormulaMode.CHIPS) { onChange(o.copy(formula = WSFormulaMode.CHIPS)) }
        }
        if (o.formula == WSFormulaMode.CHIPS) {
            ChipGroup(text.smallFriend, WorksheetGen.chipKeys.sf, colors.brandSecondary, o, onChange)
            ChipGroup(text.bigFriend, WorksheetGen.chipKeys.bf, colors.accentOrange, o, onChange)
            ChipGroup(text.family, WorksheetGen.chipKeys.fa, colors.accentPurple, o, onChange)
        }
        Section(stringResource(R.string.ws_digits)) {
            for (n in 1..3) AbPickChip(pluralStringResource(R.plurals.l3_n_digit, n, n), o.digits == n) { onChange(o.copy(digits = n)) }
        }
        Section(stringResource(R.string.ws_numbers_in_sum)) {
            AbPickChip(stringResource(R.string.ws_mixed), o.rows == 0) { onChange(o.copy(rows = 0)) }
            for (n in 3..7) AbPickChip("$n", o.rows == n, minWidth = 40.dp) { onChange(o.copy(rows = n)) }
        }
        if (o.formula == WSFormulaMode.ANY) {
            AbToggle(isOn = o.minus, label = stringResource(R.string.ws_minus_numbers), onChange = { onChange(o.copy(minus = it)) })
        }
    }
}

/** One formula family: its name, an "All" chip, then +4 +3 ... −1. */
@Composable
private fun ChipGroup(name: String, keys: List<String>, tint: Color, o: WSOptions, onChange: (WSOptions) -> Unit) {
    val s = LocalAbScale.current.factor
    val all = keys.all { it in o.chips }
    LabeledRow(name, AbTypography.fixed(14f * s, FontWeight.ExtraBold), tint.abDarkened(0.15f)) {
        AbPickChip(stringResource(R.string.ws_all), all, tint = tint) {
            val chips = if (all) o.chips.filter { it !in keys } else (o.chips.toSet() + keys).toList()
            onChange(o.copy(chips = chips.inChipOrder()))
        }
        for (key in keys) {
            val on = key in o.chips
            AbPickChip(key.drop(2).replace("-", "−"), on, tint = tint, minWidth = 40.dp) {
                val chips = if (on) o.chips.filter { it != key } else o.chips + key
                onChange(o.copy(chips = chips.inChipOrder()))
            }
        }
    }
}

// ─── Multiplication / Division ───

@Composable
private fun TimesFilters(card: WSCard, o: WSOptions, text: WSText, onChange: (WSOptions) -> Unit) {
    val context = LocalContext.current
    val isDivide = card == WSCard.DIVIDE
    val types = if (isDivide) WorksheetGen.divideTypes else WorksheetGen.multiplyTypes
    val op = if (isDivide) o.divSign.raw else "×"
    Section(stringResource(R.string.ws_type)) {
        AbPickChip(stringResource(if (isDivide) R.string.ws_division_facts else R.string.ws_times_tables), o.mtype == "tables") { onChange(o.copy(mtype = "tables")) }
        for (t in types) {
            val label = "${WorksheetStore.digitShort(context, t.a)} $op ${WorksheetStore.digitShort(context, t.b)}"
            AbPickChip(label, o.mtype == t.id) { onChange(o.copy(mtype = t.id)) }
        }
    }
    if (o.mtype != "tables") {
        // right under Type: step by step (working lines) or the final answer only (owner 2026-12-05)
        Section(stringResource(R.string.ws_answer_space)) {
            AbPickChip(stringResource(R.string.ws_step_by_step), o.workLines) { onChange(o.copy(workLines = true)) }
            AbPickChip(stringResource(R.string.ws_final_only), !o.workLines) { onChange(o.copy(workLines = false)) }
        }
    }
    if (isDivide) {
        val note = stringResource(if (o.divSign == WSDivSign.OBELUS) R.string.ws_sign_obelus_where else R.string.ws_colon_where)
        Section(stringResource(R.string.ws_division_sign), note) {
            for (sign in WSDivSign.entries) AbPickChip(sign.raw, o.divSign == sign, minWidth = 48.dp) { onChange(o.copy(divSign = sign)) }
        }
    }
    if (o.mtype == "tables") {
        Section(stringResource(R.string.ws_tables)) {
            for (choice in WorksheetModel.tablesChoices) {
                AbPickChip(text.tablesText(choice.id), o.tables == choice.id, minWidth = 40.dp) { onChange(o.copy(tables = choice.id)) }
            }
        }
        Section(stringResource(R.string.ws_up_to)) {
            for (n in listOf(10, 12, 20)) AbPickChip("×$n", o.upTo == n, minWidth = 48.dp) { onChange(o.copy(upTo = n)) }
        }
    } else if (isDivide) {
        Section(stringResource(R.string.ws_division_style), stringResource(styleWhere(o.divStyle))) {
            for (st in WSDivStyle.entries) AbPickChip(stringResource(styleName(st)), o.divStyle == st) { onChange(o.copy(divStyle = st)) }
        }
    }
}

private fun styleName(st: WSDivStyle): Int = when (st) {
    WSDivStyle.BRACKET -> R.string.ws_style_bracket
    WSDivStyle.CORNER -> R.string.ws_style_corner
    WSDivStyle.COLON -> R.string.ws_style_colon
    WSDivStyle.TAIL -> R.string.ws_style_tail
}

private fun styleWhere(st: WSDivStyle): Int = when (st) {
    WSDivStyle.BRACKET -> R.string.ws_style_bracket_where
    WSDivStyle.CORNER -> R.string.ws_style_corner_where
    WSDivStyle.COLON -> R.string.ws_colon_where
    WSDivStyle.TAIL -> R.string.ws_style_tail_where
}

// ─── Every card ───

@Composable
private fun PageFilters(o: WSOptions, pagesLocked: Boolean, onChange: (WSOptions) -> Unit, onLockedPages: (Int) -> Unit) {
    val colors = LocalAbColors.current
    Box(Modifier.fillMaxWidth().height(1.5.dp).background(colors.outline))
    Section(stringResource(R.string.ws_pages), if (pagesLocked) stringResource(R.string.ws_pages_premium_note) else null) {
        for (n in WSOptions.pageChoices) {
            val locked = pagesLocked && n > 1
            AbPickChip("$n", o.pages == n, minWidth = 48.dp, locked = locked) {
                if (locked) onLockedPages(n) else onChange(o.copy(pages = n))
            }
        }
    }
    AbToggle(isOn = o.answerKey, label = stringResource(R.string.ws_answer_key_page), onChange = { onChange(o.copy(answerKey = it)) })
    AbToggle(isOn = o.nameLine, label = stringResource(R.string.ws_name_line), onChange = { onChange(o.copy(nameLine = it)) })
    Section(stringResource(R.string.ws_paper)) {
        AbPickChip("A4", o.paper == WSPaper.A4, minWidth = 56.dp) { onChange(o.copy(paper = WSPaper.A4)) }
        AbPickChip(stringResource(R.string.ws_letter), o.paper == WSPaper.LETTER, minWidth = 56.dp) { onChange(o.copy(paper = WSPaper.LETTER)) }
    }
}

// ─── Building blocks ───

@Composable
private fun Section(title: String, note: String? = null, content: @Composable () -> Unit) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    Column(verticalArrangement = Arrangement.spacedBy(6.dp * s)) {
        LabeledRow(title, AbTypography.label(s), colors.textSecondary, content)
        if (note != null) {
            Text(note, style = AbTypography.fixed(12f * s, FontWeight.SemiBold), color = colors.textSecondary)
        }
    }
}

/**
 * The name and its buttons on one row when they fit the panel (a short name, a few buttons: owner 2026-12-04), else the
 * name above the buttons, which wrap. Short names share one 92-unit column so the buttons line up row to row.
 * (iOS ViewThatFits: the one-row form is measured at its natural width first.)
 */
@Composable
private fun LabeledRow(label: String, style: TextStyle, color: Color, content: @Composable () -> Unit) {
    val s = LocalAbScale.current.factor
    SubcomposeLayout(Modifier.fillMaxWidth()) { constraints ->
        val oneRow = subcompose("row") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.widthIn(min = 92.dp * s)) { Text(label, style = style, color = color, maxLines = 1, softWrap = false) }
                Spacer(Modifier.width(12.dp * s))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp * s), verticalAlignment = Alignment.CenterVertically) { content() }
            }
        }.map { it.measure(Constraints()) }
        val rowW = oneRow.maxOfOrNull { it.width } ?: 0
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else rowW
        if (rowW <= width) {
            val h = oneRow.maxOfOrNull { it.height } ?: 0
            layout(width, h) { oneRow.forEach { it.placeRelative(0, 0) } }
        } else {
            val stacked = subcompose("stack") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp * s)) {
                    Text(label, style = style, color = color)
                    AbFlowLayout(spacing = 6.dp * s, rowSpacing = 8.dp * s) { content() }
                }
            }.map { it.measure(Constraints(maxWidth = width)) }
            val h = stacked.maxOfOrNull { it.height } ?: 0
            layout(width, h) { stacked.forEach { it.placeRelative(0, 0) } }
        }
    }
}
