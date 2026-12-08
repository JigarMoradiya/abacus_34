package com.jigar.me.ui.view.home.screens.worksheets

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Pinch
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jigar.me.BuildConfig
import com.jigar.me.R
import com.jigar.me.data.local.data.DeviceInfo
import com.jigar.me.ui.view.ab.AbBackground
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbFitOnPhone
import com.jigar.me.ui.view.ab.AbParentalGate
import com.jigar.me.ui.view.ab.AbShapes
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbTheme
import com.jigar.me.ui.view.ab.AbToggle
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AbTopBar
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.LtrIsland
import com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper
import com.jigar.me.ui.view.home.common_ui.dialogs.FreemiumPaywallBottomSheet
import com.jigar.me.ui.view.home.common_ui.dialogs.PaywallContext
import com.jigar.me.ui.view.home.theme.AppDimens
import com.jigar.me.utils.AppAnalytics
import com.jigar.me.utils.progress.ProgressSyncManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

/*
 * One worksheet card: the live A4 sheet (exactly what prints), New sheet, the answer page, Print and Share PDF. Every
 * other choice is in the Filter panel. Print and Share are behind the grown-up gate; a free user after the free window
 * gets 1 sheet a day, the next one opens the paywall (owner 2026-12-04).
 * iOS mirror: Abacus/Main/Worksheets/WorksheetMakerView.swift
 */

private enum class WSOutputKind { PRINT, SHARE }

/** A new sheet: any 32-bit seed but 0 (iOS `UInt32.random(in: 1...UInt32.max)`, same bit pattern). */
private fun newSeed(): Int {
    var v = 0
    while (v == 0) v = Random.nextInt()
    return v
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * [startWithFilters]: debug previews, open with the Filter panel showing. [previewOptions]: debug previews only, start with
 * these filters instead of the saved ones.
 */
@Composable
fun WorksheetMakerScreen(card: WSCard, onBack: () -> Unit, startWithFilters: Boolean = false, previewOptions: WSOptions? = null) {
    AbTheme { MakerContent(card, onBack, startWithFilters, previewOptions) }
}

@Composable
private fun MakerContent(card: WSCard, onBack: () -> Unit, startWithFilters: Boolean, previewOptions: WSOptions?) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val context = LocalContext.current
    val prefs = LocalPreferencesHelper.current
    val configuration = LocalConfiguration.current
    val scope = rememberCoroutineScope()

    val defaults = remember { WorksheetStore.defaults() }
    var options by remember { mutableStateOf(previewOptions ?: WorksheetStore.options(prefs, card)) }
    // a free user who used today's sheet on this card sees that sheet again (reprint / share it later for free)
    var seed by rememberSaveable { mutableIntStateOf(WorksheetStore.startSeed(prefs, card, newSeed())) }
    var showAnswers by rememberSaveable { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(startWithFilters) }
    /** The pages the full-screen viewer shows (made when it opens); null = closed. */
    var zoomPages by remember { mutableStateOf<List<List<WSPrim>>?>(null) }
    /** A locked page count tapped by a free user: picked for them if they buy Premium on the paywall it opened. */
    var wantedPages by remember { mutableStateOf<Int?>(null) }
    var pendingOutput by remember { mutableStateOf<WSOutputKind?>(null) }
    var showPaywall by remember { mutableStateOf(false) }
    // true only when the paywall opens right after the grown-up gate (Print / Share); a locked Pages chip opens it without one,
    // so the paywall must ask the gate itself before any purchase (kids app rule)
    var paywallAfterGate by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var paid by remember { mutableStateOf(WorksheetStore.paid(prefs)) }
    var unlimited by remember { mutableStateOf(WorksheetStore.unlimited(prefs)) }
    var usedToday by remember { mutableStateOf(WorksheetStore.freeSheetUsedToday(prefs)) }
    var locked by remember { mutableStateOf(WorksheetStore.locked(prefs)) }

    val text = remember(configuration) { WorksheetStore.text(context) }
    val page = remember(options, seed, showAnswers, text) { WorksheetPage.build(card, options, seed, showAnswers, text) }

    fun refreshPlan() {
        paid = WorksheetStore.paid(prefs)
        unlimited = WorksheetStore.unlimited(prefs)
        usedToday = WorksheetStore.freeSheetUsedToday(prefs)
        locked = WorksheetStore.locked(prefs)
    }

    /** Full screen with every page of the sheet (or of its answers), one under the other. */
    fun openZoom() {
        if (zoomPages == null) zoomPages = WorksheetPage.pages(card, options, seed, showAnswers, text)
    }

    /** What the sheet holds, for analytics (short values: Firebase keeps 100 characters). */
    fun params(): Array<Pair<String, Any>> {
        val p = mutableListOf<Pair<String, Any>>(
            "card" to card.raw, "paper" to options.paper.raw, "answer_key" to (if (options.answerKey) 1 else 0), "pages" to options.pages,
        )
        when (card) {
            WSCard.ADD_SUB -> {
                p += "sheet" to options.sheet.raw
                if (options.sheet == WSSheetMode.READ) p += "rods" to options.rods
                else {
                    p += "formula" to options.formula.raw
                    p += "digits" to options.digits
                    p += "rows" to options.rows
                    if (options.formula == WSFormulaMode.CHIPS) p += "chips" to options.chips.joinToString(",").take(100)
                }
            }
            WSCard.MULTIPLY, WSCard.DIVIDE -> {
                p += "type" to options.mtype
                if (options.mtype == "tables") p += "tables" to options.tables
            }
        }
        return p.toTypedArray()
    }

    /** After the grown-up gate: the free daily sheet, then the PDF to the print window or the share sheet. */
    fun output(kind: WSOutputKind) {
        val sheet = WorksheetAllowance.sheetId(card, options, seed)
        if (!WorksheetStore.mayOutput(prefs, sheet)) {
            AppAnalytics.log(AppAnalytics.WORKSHEET_LIMIT, "card" to card.raw)
            wantedPages = null
            paywallAfterGate = true
            showPaywall = true
            return
        }
        val activity = context.findActivity() ?: return
        val o = options
        val at = seed
        busy = true
        scope.launch {
            val file = withContext(Dispatchers.Default) { WorksheetOutput.makePDF(context, card, o, at, WorksheetStore.paid(prefs), text) }
            busy = false
            if (file == null) {
                Toast.makeText(context, context.getString(R.string.ws_error), Toast.LENGTH_LONG).show()
                return@launch
            }
            val finished: (Boolean) -> Unit = { done ->
                if (done) {
                    WorksheetStore.countDownload(prefs, card)
                    ProgressSyncManager.ask()
                    WorksheetStore.markOutput(prefs, sheet)
                    usedToday = WorksheetStore.freeSheetUsedToday(prefs)
                    AppAnalytics.log(if (kind == WSOutputKind.PRINT) AppAnalytics.WORKSHEET_PRINT else AppAnalytics.WORKSHEET_SHARE, *params())
                }
            }
            when (kind) {
                WSOutputKind.PRINT -> WorksheetOutput.print(activity, file, file.nameWithoutExtension, o.paper, finished)
                WSOutputKind.SHARE -> WorksheetOutput.share(activity, file, finished)
            }
        }
    }

    LaunchedEffect(Unit) {
        // more than 1 page is for paid users only: a free user (or a plan that ended) is back on 1 page
        val allowed = WorksheetAllowance.pages(options.pages, paid)
        if (allowed != options.pages) options = options.copy(pages = allowed)
        AppAnalytics.log(AppAnalytics.WORKSHEET_OPEN, "card" to card.raw)
        if (BuildConfig.DEBUG && WorksheetDebug.openZoom) openZoom()
        if (BuildConfig.DEBUG && WorksheetDebug.writePdf) {
            // `--ez ab_ws_pdf true`: this sheet's real PDF in the app's external files dir (adb pull .../files/ws_test.pdf)
            val o = options
            withContext(Dispatchers.IO) {
                val made = WorksheetOutput.makePDF(context, card, o, seed, WorksheetStore.paid(prefs), text)
                val dir = context.getExternalFilesDir(null)
                if (made != null && dir != null) {
                    val out = File(dir, "ws_test.pdf")
                    made.copyTo(out, overwrite = true)
                    android.util.Log.d("Worksheets", "test PDF ${out.absolutePath}")
                }
            }
        }
    }
    // each change of the filters is kept for this card (not the first value: opening the screen changes nothing)
    LaunchedEffect(card) { snapshotFlow { options }.drop(1).collect { WorksheetStore.save(prefs, card, it) } }
    // back from the store or another app: the plan may have changed
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) refreshPlan() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    BackHandler(enabled = zoomPages != null) { zoomPages = null }

    Box(Modifier.fillMaxSize()) {
        AbBackground(card.world, Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
            AbTopBar(
                title = stringResource(card.titleRes),
                onBack = onBack,
                modifier = Modifier.padding(start = DeviceInfo.screenHorizontalPadding(), end = AppDimens.Dimens16, top = DeviceInfo.screenTopPadding()),
            ) {
                FiltersButton(options.changedCount(card, defaults)) { showFilters = true }
            }

            // the sheet as tall as the room, the buttons beside it, the pair centred
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(horizontal = AppDimens.Dimens16).padding(bottom = 12.dp * s)) {
                val column = (if (LocalAbScale.current.isTablet) 360 else 330).dp * s
                val gap = 28.dp * s
                val ratio = WorksheetPDF.ratio(options.paper)
                val pageW = maxOf(0.dp, minOf(maxHeight * ratio, maxWidth - column - gap))
                val roomH = maxHeight
                Row(
                    Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SheetPreview(page.prims, pageW, pageW / ratio, options.pages) { openZoom() }
                    AbFitOnPhone(Modifier.width(column).height(roomH)) {
                        MakerActions(
                            card = card, options = options, page = page, text = text, column = column,
                            showAnswers = showAnswers, onShowAnswers = { showAnswers = it },
                            unlimited = unlimited, usedToday = usedToday, locked = locked, busy = busy,
                            onNewSheet = {
                                seed = newSeed()
                                AppAnalytics.log(AppAnalytics.WORKSHEET_MAKE, *params())
                            },
                            onPrint = { if (!busy) pendingOutput = WSOutputKind.PRINT },
                            onShare = { if (!busy) pendingOutput = WSOutputKind.SHARE },
                        )
                    }
                }
            }
        }

        if (showFilters) {
            WorksheetFilterPanel(
                card = card, options = options, defaults = defaults, text = text,
                pagesLocked = !paid,
                onChange = { options = it },
                onLockedPages = { n ->
                    wantedPages = n
                    AppAnalytics.log(AppAnalytics.WORKSHEET_LIMIT, "card" to card.raw, "pages" to n)
                    paywallAfterGate = false
                    showPaywall = true
                },
                onClose = { showFilters = false },
            )
        }
        zoomPages?.let { pages -> WorksheetZoomViewer(pages, options.paper) { zoomPages = null } }
        if (pendingOutput != null) {
            AbParentalGate(
                onSuccess = {
                    val kind = pendingOutput
                    pendingOutput = null
                    if (kind != null) output(kind)
                },
                onClose = { pendingOutput = null },
            )
        }
        if (showPaywall) {
            FreemiumPaywallBottomSheet(
                paywallContext = PaywallContext.WORKSHEETS,
                gateAlreadyPassed = paywallAfterGate,
                onSubscriptionActivated = {
                    refreshPlan()
                    paid = true
                    unlimited = true
                    wantedPages?.let { options = options.copy(pages = it) }
                    wantedPages = null
                },
                onDismiss = {
                    showPaywall = false
                    refreshPlan()
                    // bought on this paywall: the page count they tapped is picked for them
                    if (paid) wantedPages?.let { options = options.copy(pages = it); wantedPages = null }
                },
            )
        }
    }
}

// ─── Header ───

@Composable
private fun FiltersButton(changed: Int, onClick: () -> Unit) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    Box {
        // a little lower than the other small buttons (owner 2026-12-05)
        AbButton(stringResource(R.string.ws_filters), tone = AbTone.Secondary, size = AbSize.Compact, icon = Icons.Rounded.Tune, onClick = onClick)
        if (changed > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp * s, y = (-6).dp * s)
                    .defaultMinSize(minWidth = 20.dp * s, minHeight = 20.dp * s)
                    .background(colors.accentPink, CircleShape)
                    .border(1.5.dp, Color.White, CircleShape)
                    .padding(horizontal = 4.dp * s),
                contentAlignment = Alignment.Center,
            ) {
                Text("$changed", style = AbTypography.fixed(11f * s, FontWeight.Black), color = Color.White, maxLines = 1)
            }
        }
    }
}

// ─── The sheet ───

/** The live page: a tap (or a pinch) opens it full screen. More pages: blank sheets peek out behind the first one. */
@Composable
private fun SheetPreview(prims: List<WSPrim>, width: Dp, height: Dp, pages: Int, onOpen: () -> Unit) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val open by rememberUpdatedState(onOpen)
    val shape = RoundedCornerShape(6.dp * s)
    val shadow = Color.Black.copy(alpha = 0.22f)
    Box(
        Modifier
            .size(width, height)
            // pinching the small sheet opens it full screen, where it zooms (single-finger taps go on to the click)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var zoom = 1f
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } >= 2) {
                            zoom *= event.calculateZoom()
                            if (zoom > 1.08f) { open(); break }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { open() },
    ) {
        if (pages > 1) {
            for (i in listOf(2, 1)) {
                Box(
                    Modifier
                        .matchParentSize()
                        .offset(x = 6.dp * s * i, y = 5.dp * s * i)
                        .shadow(4.dp * s, shape, ambientColor = shadow, spotColor = shadow)
                        .background(Color.White, shape)
                        .border(1.dp, Color.Black.copy(alpha = 0.08f), shape),
                )
            }
        }
        // the printed page always reads left to right inside (its Arabic header aligns itself)
        LtrIsland {
            WorksheetPageCanvas(prims, Modifier.matchParentSize().shadow(8.dp * s, shape, ambientColor = shadow, spotColor = shadow).clip(shape))
        }
        if (pages > 1) {
            Row(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 10.dp * s, y = (-10).dp * s)
                    .heightIn(min = 28.dp * s)
                    .background(colors.accentPink, CircleShape)
                    .border(2.dp, Color.White, CircleShape)
                    .padding(horizontal = 10.dp * s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp * s),
            ) {
                Icon(Icons.Rounded.FileCopy, null, Modifier.size(14.dp * s), tint = Color.White)
                Text("$pages", style = AbTypography.fixed(13f * s, FontWeight.Black), color = Color.White, maxLines = 1)
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 10.dp * s, y = 10.dp * s)
                .size(36.dp * s)
                .background(colors.brandPrimary, CircleShape)
                .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Pinch, null, Modifier.size(19.dp * s), tint = Color.White)
        }
    }
}

// ─── Actions ───

/**
 * The label size (kit units) that keeps [label] on one line in [room] (iOS AbButton shrinks its label to 0.7 at most):
 * a long translation such as "Compartilhar PDF" gets a smaller font instead of being cut.
 */
@Composable
private fun fittedLabel(label: String, base: Float, room: Dp): Float? {
    val measurer = rememberTextMeasurer()
    val s = LocalAbScale.current.factor
    val width = remember(label, base, s) { measurer.measure(label, AbTypography.fixed(base * s, FontWeight.Bold), maxLines = 1, softWrap = false).size.width }
    // 4 % to spare: a label made exactly as wide as its room can still drop its last word (French "Partager le PDF" did)
    val roomPx = with(androidx.compose.ui.platform.LocalDensity.current) { room.toPx() } * 0.96f
    if (width <= roomPx || width == 0) return null
    // down to 55 %: long labels such as French "Imprimer / Enregistrer" stay whole on one line
    return maxOf(base * 0.55f, base * roomPx / width)
}

@Composable
private fun MakerActions(
    card: WSCard, options: WSOptions, page: WSPageResult, text: WSText, column: Dp,
    showAnswers: Boolean, onShowAnswers: (Boolean) -> Unit,
    unlimited: Boolean, usedToday: Boolean, locked: Boolean, busy: Boolean,
    onNewSheet: () -> Unit, onPrint: () -> Unit, onShare: () -> Unit,
) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val shape = RoundedCornerShape(AbShapes.md * s)
    val empty = page.empty
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
        Column(
            Modifier.fillMaxWidth().background(colors.bgSecondary, shape).border(2.dp, colors.outline, shape).padding(12.dp * s),
            verticalArrangement = Arrangement.spacedBy(3.dp * s),
        ) {
            AbShrinkText(WorksheetPage.title(card, options, text), style = AbTypography.fixed(18f * s, FontWeight.ExtraBold), color = colors.textPrimary, minScale = 0.7f)
            Text(
                WorksheetPage.subtitle(card, options, page.layout, text),
                style = AbTypography.fixed(13f * s, FontWeight.SemiBold),
                color = colors.textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val newSheet = stringResource(R.string.ws_new_sheet)
        AbButton(
            newSheet, tone = AbTone.Primary, size = AbSize.Medium, icon = Icons.Rounded.Autorenew, fillWidth = true,
            labelSize = fittedLabel(newSheet, 17f, column - (22 + 22 + 8 + 22).dp * s), onClick = onNewSheet,
        )

        Box(Modifier.fillMaxWidth().background(colors.bgSecondary, shape).border(2.dp, colors.outline, shape).padding(horizontal = 12.dp * s)) {
            AbToggle(isOn = showAnswers, label = stringResource(R.string.ws_show_answers), onChange = onShowAnswers)
        }

        val half = (column - 10.dp * s) / 2 - (10 + 10 + 22 + 8).dp * s
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
            val print = stringResource(R.string.ws_print)
            val share = stringResource(R.string.ws_share_pdf)
            // the icons only when both labels fit whole at full size; long labels (French "Imprimer / Enregistrer") drop both
            // icons so the words stay big (owner 2026-12-05). Same as iOS.
            val icons = fittedLabel(print, 17f, half) == null && fittedLabel(share, 17f, half) == null
            val room = if (icons) half else half + (22 + 8).dp * s
            AbButton(
                print, Modifier.weight(1f), tone = AbTone.Warning, size = AbSize.Medium, enabled = !empty && !busy, icon = if (icons) Icons.Rounded.Print else null,
                fillWidth = true, horizontalPaddingOverride = 10f, labelSize = fittedLabel(print, 17f, room), onClick = onPrint,
            )
            AbButton(
                share, Modifier.weight(1f), tone = AbTone.Success, size = AbSize.Medium, enabled = !empty && !busy, icon = if (icons) Icons.Rounded.IosShare else null,
                fillWidth = true, horizontalPaddingOverride = 10f, labelSize = fittedLabel(share, 17f, room), onClick = onShare,
            )
        }

        if (!unlimited) {
            Text(
                stringResource(if (locked) R.string.ws_premium_note else if (usedToday) R.string.ws_free_used else R.string.ws_free_note),
                Modifier.fillMaxWidth(),
                style = AbTypography.fixed(12f * s, FontWeight.SemiBold),
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ─── Debug previews ───

/**
 * Debug builds only: the `ab_screen` previews (AbKitGallery.kt), as iOS. `worksheets` = the 3 cards (a tap opens the
 * maker), `worksheetmaker:N` / `worksheetfilters:N` = card N (1 Add-Sub, 2 Multiplication, 3 Division), the second with
 * the Filter panel open; `worksheetpreset:N` / `worksheetpresetfilters:N` = fixed filters: 1 chosen formulas, 2 Read the
 * abacus, 3 multiplication 3x2, 4 long division 3/1 corner, 5 Letter paper, 6 five pages.
 * Extras: `--ez ab_ws_filters_end true` (Filter panel scrolled to the bottom), `--ez ab_ws_zoom true` (open the viewer),
 * `--ez ab_ws_pdf true` (the real PDF to <external files>/ws_test.pdf).
 */
object WorksheetPreviews {
    private val names = setOf("worksheets", "worksheetmaker", "worksheetfilters", "worksheetpreset", "worksheetpresetfilters")

    fun handles(name: String): Boolean = name.substringBefore(':') in names

    @Composable
    fun Render(name: String) {
        val context = LocalContext.current
        remember {
            context.findActivity()?.intent?.let {
                WorksheetDebug.filtersAtEnd = it.getBooleanExtra("ab_ws_filters_end", false)
                WorksheetDebug.openZoom = it.getBooleanExtra("ab_ws_zoom", false)
                WorksheetDebug.writePdf = it.getBooleanExtra("ab_ws_pdf", false)
            }
        }
        val kind = name.substringBefore(':')
        val n = name.substringAfter(':', "1").toIntOrNull() ?: 1
        when (kind) {
            "worksheets" -> {
                var open by remember { mutableStateOf<WSCard?>(null) }
                val card = open
                if (card == null) WorksheetsHomeScreen(onBack = {}, onOpenCard = { open = it })
                else WorksheetMakerScreen(card, onBack = { open = null })
            }
            "worksheetmaker", "worksheetfilters" ->
                WorksheetMakerScreen(WSCard.entries[(n - 1).coerceIn(0, 2)], onBack = {}, startWithFilters = kind == "worksheetfilters")
            else -> {
                val d = WorksheetStore.defaults()
                val (card, o) = when (n) {
                    2 -> WSCard.ADD_SUB to d.copy(sheet = WSSheetMode.READ)
                    3 -> WSCard.MULTIPLY to d.copy(mtype = "3x2")
                    4 -> WSCard.DIVIDE to d.copy(mtype = "3/1", divStyle = WSDivStyle.CORNER)
                    5 -> WSCard.MULTIPLY to d.copy(paper = WSPaper.LETTER)
                    6 -> WSCard.MULTIPLY to d.copy(pages = 5)
                    else -> WSCard.ADD_SUB to d.copy(formula = WSFormulaMode.CHIPS, chips = listOf("sf+4", "sf-3", "bf+9", "bf-6", "fa+7"))
                }
                WorksheetMakerScreen(card, onBack = {}, startWithFilters = kind == "worksheetpresetfilters", previewOptions = o)
            }
        }
    }
}
