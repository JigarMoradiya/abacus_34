package com.jigar.me.ui.view.home.screens.grade_test

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.mutableFloatStateOf
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.snapshotFlow
import com.jigar.me.ui.view.home.screens.levels.level3.components.abResponsive
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbBackButton
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbFitToSpace
import com.jigar.me.ui.view.ab.AbIconButton
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AbacusFrameStyle
import com.jigar.me.ui.view.ab.AppDirection
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.LtrIsland
import com.jigar.me.ui.view.ab.abFixedStyle
import com.jigar.me.ui.view.ab.abFullScreenScrim
import com.jigar.me.ui.view.base.abacus_base.AbacusCalculations
import com.jigar.me.ui.view.base.abacus_base.AbacusTheme
import com.jigar.me.ui.view.base.abacus_base.components.abacus_canvas.AbacusWithDecimalCanvas
import com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper
import com.jigar.me.ui.view.home.common_ui.LocalTextToSpeechManager
import com.jigar.me.ui.view.home.screens.levels.level3.components.L3Numpad
import com.jigar.me.utils.AppConstants
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.abs

private enum class GTPhase { INTRO, PRESENT, ANSWER, FEEDBACK, TIMES_UP }

/**
 * The test player: part by part, one question at a time, a keypad for the answer. A real test has a 3-minute clock per part
 * (running while the child answers; a flash or spoken sum is shown first), a pause button, and no right / wrong until the
 * end. Practice ([practice] true, one part) has no clock and shows right (green) or the right answer (red tile) after each.
 * [onFinished] gets what was typed for each question ("" = not answered) and the seconds used.
 */
@Composable
internal fun GradeTestPlayer(
    gradeN: Int,
    parts: List<GTPart>,
    practice: Boolean,
    onQuit: () -> Unit,
    onFinished: (answers: List<List<String>>, seconds: Int) -> Unit,
) {
    val grade = GradeTestContent.grade(gradeN)
    val prefs = LocalPreferencesHelper.current
    val tts = LocalTextToSpeechManager.current
    val s = LocalAbScale.current.factor

    // the progress survives the screen being rebuilt (a system dark-mode or font change mid-test restarted it at Part 1;
    // review 2026-12-14): rememberSaveable, the questions themselves are kept by the route's GradeTestState
    val answers = rememberSaveable(
        saver = listSaver<List<MutableList<String>>, ArrayList<String>>(
            save = { list -> list.map { ArrayList(it) } },
            restore = { saved -> saved.map { it.toMutableList() } },
        ),
    ) {
        parts.map { p -> MutableList(p.questions.size) { "" } }
    }
    var partIndex by rememberSaveable { mutableIntStateOf(0) }
    var qIndex by rememberSaveable { mutableIntStateOf(0) }
    var typed by remember { mutableStateOf("") }
    // the number the keypad last put on the abacus (null once the child moves beads), see pushToAbacus
    var abacusInput by remember { mutableStateOf<Int?>(null) }
    var phase by rememberSaveable { mutableStateOf(GTPhase.ANSWER) }
    var paused by rememberSaveable { mutableStateOf(false) }
    var askQuit by rememberSaveable { mutableStateOf(false) }
    // the app is in the background: flash / listen stop (in practice too) and start again from the first number on return
    var away by remember { mutableStateOf(false) }
    var remaining by rememberSaveable { mutableIntStateOf(GradeTestContent.SECONDS_PER_PART) }
    var seconds by rememberSaveable { mutableIntStateOf(0) }
    var flashText by remember { mutableStateOf<String?>(null) }
    var finished by rememberSaveable { mutableStateOf(false) }

    val part = parts[partIndex]
    val question = part.questions[qIndex]
    val kind = part.spec.kind
    val withAbacus = kind == GTKind.VISUAL && (part.spec.abacus == GTAbacus.SHOWN || part.spec.abacus == GTAbacus.HIDDEN)
    val rods = remember(partIndex) { GradeTestContent.abacusRods(part) }
    val abCalc = remember { AbacusCalculations(rods) }

    fun startQuestion() {
        typed = ""
        abacusInput = null
        flashText = null
        abCalc.resetAbacusData()
        phase = if (kind == GTKind.FLASH || kind == GTKind.LISTEN) GTPhase.PRESENT else GTPhase.ANSWER
    }

    // the first question of the first part
    LaunchedEffect(Unit) { startQuestion() }
    LaunchedEffect(partIndex) { abCalc.resizeColumns(rods); abCalc.resetAbacusData() }

    fun finish() {
        if (finished) return
        finished = true
        tts.stop()
        onFinished(answers.map { it.toList() }, seconds)
    }

    fun endPart() {
        if (partIndex < parts.lastIndex) {
            partIndex += 1
            qIndex = 0
            remaining = GradeTestContent.SECONDS_PER_PART
            typed = ""
            phase = GTPhase.INTRO
        } else finish()
    }

    fun advance() {
        if (qIndex < part.questions.lastIndex) {
            qIndex += 1
            startQuestion()
        } else endPart()
    }

    // One answer on the abacus and the keypad (grades 1 to 3), as Exercise and Custom Challenge (owner 2026-12-10: "same as our
    // exercise and CCM mode"): moving beads writes the abacus number as the answer, typing sets the beads to the typed number, ✓
    // sends it. Parts that hide the number stay keypad only (the answer would show the hidden number). Same as iOS.
    fun syncAbacus(): Boolean {
        val p = parts[partIndex].spec
        return p.kind == GTKind.VISUAL && p.abacus == GTAbacus.SHOWN
    }

    // typed number -> beads (Custom Challenge's way). The bead change this makes is not the child's, so it is not written back.
    fun pushToAbacus() {
        if (!syncAbacus()) return
        val v = typed.toIntOrNull() ?: 0
        if (v.toString().length > abCalc.numberOfColumns) return   // more digits than rods: the beads stay as they are
        abacusInput = v
        if (v == 0) abCalc.resetAbacusData() else abCalc.setAbacusValueFromString(v.toString())
    }

    // beads moved by the child -> the answer; the keypad's last number is forgotten, so typing it again moves the beads again
    LaunchedEffect(abCalc) {
        snapshotFlow { abCalc.displayValue }.collect { shown ->
            if (!syncAbacus() || phase != GTPhase.ANSWER) return@collect
            val v = shown.toIntOrNull() ?: 0
            if (v == abacusInput) return@collect
            typed = if (v > 0) "$v" else ""
            abacusInput = null
        }
    }

    fun confirm() {
        if (typed.isEmpty() || phase != GTPhase.ANSWER || paused || askQuit) return
        answers[partIndex][qIndex] = typed
        if (practice) phase = GTPhase.FEEDBACK else advance()
    }

    // the part clock: only in a real test, only while the child answers
    val clockRuns = !practice && !paused && !askQuit && !finished && phase == GTPhase.ANSWER
    LaunchedEffect(clockRuns, partIndex) {
        while (clockRuns) {
            delay(1000)
            seconds += 1
            remaining -= 1
            if (remaining <= 0) {
                remaining = 0
                tts.stop()
                phase = GTPhase.TIMES_UP
                break
            }
        }
    }
    LaunchedEffect(phase) {
        if (phase == GTPhase.TIMES_UP) { delay(1600); endPart() }
    }

    // flash: "Watch the numbers", then each number on its own; listen: each number spoken. Restarts after a pause, and after
    // the app was left ([away], also in practice, which has no pause: numbers must not go on in the background).
    LaunchedEffect(phase, partIndex, qIndex, paused, askQuit, away) {
        if (phase != GTPhase.PRESENT) return@LaunchedEffect
        // paused: the number shown so far is hidden behind the pause popup (it is shown again from the start on resume)
        if (paused || askQuit || away) { flashText = null; return@LaunchedEffect }
        flashText = null
        delay(900)
        // a phone with no speech engine: the listen numbers are shown on screen instead, so the part can still be done
        if (kind != GTKind.FLASH && !tts.isReady) withTimeoutOrNull(2_000) { while (!tts.isReady) delay(100) }
        if (kind != GTKind.FLASH && !tts.isReady) {
            for ((i, v) in question.numbers.withIndex()) {
                flashText = if (v < 0) "−${-v}" else "$v"
                delay(1_200)
                flashText = ""
                if (i < question.numbers.lastIndex) delay(250)
            }
        } else if (kind == GTKind.FLASH) {
            for ((i, v) in question.numbers.withIndex()) {
                flashText = if (v < 0) "−${-v}" else "$v"
                delay(part.spec.flashMs.toLong())
                // a blank gap ("", not null: null is the "Watch the numbers" intro, which must not come back between numbers)
                flashText = ""
                if (i < question.numbers.lastIndex) delay(250)
            }
        } else {
            for ((i, v) in question.numbers.withIndex()) {
                val words = (if (v < 0) tts.phrase(R.string.minus) + " " else "") + tts.words(abs(v))
                speakAndWait(tts, words, "gt_${partIndex}_${qIndex}_$i")
                delay(350)
            }
        }
        phase = GTPhase.ANSWER
    }

    // leaving the app pauses (the clock and any flash / speech stop)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_STOP && !finished) { tts.stop(); away = true; if (!practice) paused = true }
            if (e == Lifecycle.Event.ON_START) away = false
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); tts.stop() }
    }

    BackHandler(enabled = !finished) {
        if (practice) { tts.stop(); onQuit() } else if (!askQuit) { tts.stop(); askQuit = true }
    }

    GTPaletteFor(grade) { Box(Modifier.fillMaxSize()) {
        GTScene(grade, decorate = false)
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime))
                .padding(top = com.jigar.me.data.local.data.DeviceInfo.screenTopPadding(), bottom = 10.dp * s),
        ) {
            // ── top bar: placed like every screen's top bar (AbTopBar insets and paddings, owner 2026-12-10) ──
            AppDirection {
                Row(
                    Modifier.fillMaxWidth().padding(
                        start = com.jigar.me.data.local.data.DeviceInfo.screenHorizontalPadding(),
                        end = com.jigar.me.ui.view.home.theme.AppDimens.Dimens16,
                    ),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp * s),
                ) {
                    if (practice) AbBackButton { tts.stop(); onQuit() }
                    else AbIconButton(Icons.Rounded.Pause, tone = AbTone.Secondary) { if (!finished) { tts.stop(); paused = true } }
                    GTPartChip(part.spec.kind, partIndex, parts.size, practice, Modifier.weight(1f, fill = false))
                    Spacer(Modifier.weight(1f))
                    GTProgressDots(answers[partIndex], qIndex, part.spec.kind.style().color, practice, part, phase == GTPhase.FEEDBACK)
                    GTSmallPill("${qIndex + 1} / ${part.questions.size}")
                    if (!practice) GTTimerPill(remaining)
                }
            }
            Spacer(Modifier.height(8.dp * s))
            // ── abacus | question | keypad ──
            LtrIsland {
              // the question card is only as wide as its question, with a minimum (owner 2026-12-10 on the Xiaomi: "center question
              // card not need more width, set wrap width with some minimum"); the abacus (or empty room) takes the rest
              BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp * s)) {
                val keypadW = minOf(300.dp * s, maxWidth * 0.245f)
                val questionW = gtSafeClamp(gtQuestionWidth(question, part.spec, maxHeight, s).value, 160f * s, (maxWidth * 0.42f).value).dp
                val gap = 10.dp * s
                // The abacus is drawn smaller than its slot, so the card is moved to halfway between where the abacus really
                // ends and the keypad (owner 2026-12-10: "question card keep in center of abacus and keypad"). Only ever to the
                // left, never past the abacus.
                var rowLeft by remember { mutableFloatStateOf(0f) }
                var abacusRight by remember { mutableStateOf<Float?>(null) }
                val shiftPx = abacusRight?.let { right ->
                    with(LocalDensity.current) {
                        val a = right - rowLeft
                        val k = maxWidth.toPx() - keypadW.toPx()
                        val w = questionW.toPx()
                        val now = k - gap.toPx() - w
                        gtSafeClamp(a + (k - a - w) / 2f - now, -now, 0f)
                    }
                } ?: 0f
                Row(
                    Modifier.fillMaxSize().onGloballyPositioned { rowLeft = it.positionInRoot().x },
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    val panel = @Composable { shift: Float ->
                        GTQuestionPanel(
                            question, part.spec, phase, typed, flashText, answers[partIndex][qIndex],
                            onNext = { advance() },
                            modifier = Modifier.offset { IntOffset(shift.roundToInt(), 0) }.width(questionW).fillMaxHeight(),
                        )
                    }
                    if (withAbacus) {
                        GTAbacusPanel(
                            abCalc, rods, part.spec.abacus == GTAbacus.SHOWN, prefs, Modifier.weight(1f).fillMaxHeight(),
                            onAbacusRight = { abacusRight = it },
                        )
                        panel(shiftPx)
                    } else {
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) { panel(0f) }
                    }
                    BoxWithConstraints(Modifier.fillMaxHeight().width(keypadW)) {
                        val disabled = phase != GTPhase.ANSWER
                        L3Numpad(
                            typedValue = if (phase == GTPhase.PRESENT) "" else typed,
                            onDigit = { d -> if (!disabled && typed.length < GradeTestContent.maxTypedDigits(part)) { typed += d.toString(); pushToAbacus() } },
                            onDelete = { if (!disabled && typed.isNotEmpty()) { typed = typed.dropLast(1); pushToAbacus() } },
                            onConfirm = { confirm() },
                            modifier = Modifier.fillMaxSize().alpha(if (disabled) 0.5f else 1f),
                            confirmEnabled = !disabled && typed.isNotEmpty(),
                            hint = if (syncAbacus() && phase == GTPhase.ANSWER) {
                                { GTTightHint(stringResource(R.string.exercise_use_keypad_or_abacus), abResponsive(14f)) }
                            } else null,
                            followsDark = true,
                        )
                        if (disabled) Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { })
                    }
                }
              }
            }
        }

        // ── overlays ──
        if (phase == GTPhase.INTRO) {
            GTPopup(tone = part.spec.kind.style().color, onDismiss = null, widthFraction = 0.42f) { guard ->
                Box(Modifier.size(56.dp * s).background(part.spec.kind.style().color, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                    GTGlyph(34.dp * s, 34.dp * s, 24f) { partGlyph(part.spec.kind) }
                }
                AbShrinkText(stringResource(R.string.grade_test_part_of, partIndex + 1, parts.size), abFixedStyle(15f * s, FontWeight.Bold), com.jigar.me.ui.view.ab.LocalAbColors.current.textSecondary, minScale = 0.7f)
                AbShrinkText(stringResource(part.spec.kind.style().name), abFixedStyle(26f * s), com.jigar.me.ui.view.ab.LocalAbColors.current.textPrimary, minScale = 0.6f, textAlign = TextAlign.Center)
                AbButton(stringResource(R.string.grade_test_lets_go), tone = AbTone.Success, size = AbSize.Medium, fillWidth = true) {
                    guard.run { startQuestion() }
                }
            }
        }
        if (phase == GTPhase.TIMES_UP) {
            Box(Modifier.fillMaxSize().abFullScreenScrim(GTInk.copy(alpha = 0.45f)).clickable(remember { MutableInteractionSource() }, null) { }, contentAlignment = Alignment.Center) {
                Row(
                    Modifier.background(GTRed, RoundedCornerShape(50)).padding(horizontal = 28.dp * s, vertical = 12.dp * s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GTGlyph(30.dp * s, 30.dp * s, 14f) { clock(Color.White) }
                    Spacer(Modifier.width(10.dp * s))
                    Text(stringResource(R.string.grade_test_times_up), style = abFixedStyle(30f * s), color = Color.White)
                }
            }
        }
        if (paused && !askQuit) {
            GTPopup(tone = GTBlue, onDismiss = { paused = false }, widthFraction = 0.4f) { guard ->
                Text(stringResource(R.string.grade_test_paused), style = abFixedStyle(26f * s), color = com.jigar.me.ui.view.ab.LocalAbColors.current.textPrimary)
                AbButton(stringResource(R.string.grade_test_resume), tone = AbTone.Success, size = AbSize.Medium, fillWidth = true) { guard.run { paused = false } }
                AbButton(stringResource(R.string.grade_test_quit), tone = AbTone.Ghost, size = AbSize.Medium, fillWidth = true) { guard.run { askQuit = true } }
            }
        }
        if (askQuit) {
            GTPopup(tone = GTRed, onDismiss = { askQuit = false; paused = false }, widthFraction = 0.46f) { guard ->
                AbShrinkText(
                    stringResource(R.string.grade_test_quit_ask), abFixedStyle(19f * s), com.jigar.me.ui.view.ab.LocalAbColors.current.textPrimary, Modifier.fillMaxWidth(),
                    minScale = 0.7f, maxLines = 3, textAlign = TextAlign.Center,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
                    AbButton(stringResource(R.string.grade_test_resume), Modifier.weight(1f), tone = AbTone.Ghost, size = AbSize.Medium, fillWidth = true) {
                        guard.run { askQuit = false; paused = false }
                    }
                    AbButton(stringResource(R.string.grade_test_quit), Modifier.weight(1f), tone = AbTone.Danger, size = AbSize.Medium, fillWidth = true) {
                        guard.run { finished = true; tts.stop(); onQuit() }
                    }
                }
            }
        }
    } }
}

/** Speaks [text] and returns when it is said (at most a few seconds, so a silent phone never hangs the test). */
internal suspend fun speakAndWait(tts: com.jigar.me.ui.jetpack.utils.TextToSpeechManager, text: String, id: String) {
    // normally the voice reports when it is done; the limit is only for a voice that never does (longer for a slow voice)
    val limit = GradeTestContent.speechWaitMs(text.length, tts.speechRate())
    withTimeoutOrNull(limit) {
        suspendCancellableCoroutine { cont ->
            tts.speak(text, id) { if (cont.isActive) cont.resume(Unit) }
            cont.invokeOnCancellation { }
        }
    }
}

@Composable
internal fun GTPartChip(kind: GTKind, index: Int, count: Int, practice: Boolean, modifier: Modifier) {
    val s = LocalAbScale.current.factor
    val style = kind.style()
    val name = stringResource(style.name)
    val text = if (practice) stringResource(R.string.grade_test_practice_title, name)
    else "${stringResource(R.string.grade_test_part_of, index + 1, count)} · $name"
    Row(
        modifier.height(40.dp * s).background(LocalGTPalette.current.glass.copy(alpha = 0.95f), RoundedCornerShape(50)).padding(start = 6.dp * s, end = 14.dp * s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(28.dp * s).background(style.color, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
            GTGlyph(18.dp * s, 18.dp * s, 24f) { partGlyph(kind) }
        }
        Spacer(Modifier.width(8.dp * s))
        AbShrinkText(text, abFixedStyle(16f * s), LocalGTPalette.current.ink, minScale = 0.6f)
    }
}

@Composable
internal fun GTSmallPill(text: String) {
    val s = LocalAbScale.current.factor
    Box(Modifier.height(36.dp * s).background(LocalGTPalette.current.glass.copy(alpha = 0.95f), RoundedCornerShape(50)).padding(horizontal = 12.dp * s), contentAlignment = Alignment.Center) {
        Text(text, style = abFixedStyle(16f * s, tabular = true), color = LocalGTPalette.current.ink, maxLines = 1)
    }
}

/** mm:ss, red and pulsing in the last 15 s. */
@Composable
internal fun GTTimerPill(remaining: Int) {
    val s = LocalAbScale.current.factor
    val hurry = remaining <= 15
    val pulse = if (hurry) {
        val loop = rememberInfiniteTransition(label = "gtTimer")
        val v by loop.animateFloat(1f, 1.1f, infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "gtTimerPulse")
        v
    } else 1f
    Row(
        Modifier.scale(pulse).height(36.dp * s).background(if (hurry) GTRed else LocalGTPalette.current.glass.copy(alpha = 0.95f), RoundedCornerShape(50)).padding(horizontal = 12.dp * s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val clockInk = if (hurry) Color.White else LocalGTPalette.current.ink
        GTGlyph(16.dp * s, 16.dp * s, 14f) { clock(clockInk) }
        Spacer(Modifier.width(6.dp * s))
        Text("%d:%02d".format(remaining / 60, remaining % 60), style = abFixedStyle(16f * s, tabular = true), color = if (hurry) Color.White else LocalGTPalette.current.ink, maxLines = 1)
    }
}

/** 10 small dots for the part: answered (part colour), the current one (ringed), the rest white. Practice: green / red. */
@Composable
private fun GTProgressDots(answers: List<String>, current: Int, color: Color, practice: Boolean, part: GTPart, feedback: Boolean) {
    val s = LocalAbScale.current.factor
    Row(
        Modifier.height(36.dp * s).background(LocalGTPalette.current.glass.copy(alpha = 0.75f), RoundedCornerShape(50)).padding(horizontal = 10.dp * s),
        horizontalArrangement = Arrangement.spacedBy(4.dp * s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        answers.forEachIndexed { i, a ->
            val done = i < current || (i == current && feedback)
            val face = when {
                !done -> LocalGTPalette.current.paper
                practice -> if (GradeTestStore.isRight(part.questions[i], a)) GTGreen else GTRed
                else -> color
            }
            Box(
                Modifier
                    .size(10.dp * s)
                    .background(face, RoundedCornerShape(50))
                    .border(if (i == current) 2.dp * s else 1.dp, if (i == current) LocalGTPalette.current.ink else LocalGTPalette.current.ink.copy(alpha = 0.25f), RoundedCornerShape(50)),
            )
        }
    }
}

/** The abacus for a visual part: a readout ("735" while the number is shown, "? ? ?" while hidden), Reset, the abacus. */
@Composable
internal fun GTAbacusPanel(
    abCalc: AbacusCalculations,
    rods: Int,
    shown: Boolean,
    prefs: com.jigar.me.data.pref.AppPreferencesHelper,
    modifier: Modifier,
    onAbacusRight: (Float) -> Unit,
    /** The championship hides the rod names (owner 2026-12-28); the Grade Test keeps them. */
    hideRodNames: Boolean = false,
    /** The championship uses the plain frame (owner 2026-12-28: "remove abacus frame"); the Grade Test keeps the toy frame. */
    frameStyle: AbacusFrameStyle = AbacusFrameStyle.Toy,
    /** The championship's abacus has no frame at all (owner 2026-12-28). */
    hideFrame: Boolean = false,
    /** A plain colour behind the abacus itself (the championship: white inside the frame, owner 2026-12-28). */
    abacusBackground: Color? = null,
    /**
     * The readout and the abacus kept together at their real shape and placed at the END of the space (the championship: next to
     * the hint / keypad, owner 2026-12-28). The abacus is never squeezed narrower than it is drawn.
     */
    alignEnd: Boolean = false,
    /** Where [alignEnd] sets the readout + abacus in its space: the end (default) or, e.g., the centre. */
    fitAlignment: Alignment = Alignment.CenterEnd,
) {
    val s = LocalAbScale.current.factor
    val readout = @Composable {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp * s)) {
            Box(
                Modifier.height(32.dp * s).widthIn(min = 72.dp * s).background(if (shown) (if (LocalGTPalette.current.night) Color(0xFF48484A) else GTInk) else Color(0xFFC7CDEB), RoundedCornerShape(8.dp * s)).padding(horizontal = 12.dp * s),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (shown) abCalc.displayValue else "? ? ?", style = abFixedStyle(18f * s, tabular = true), color = Color.White, maxLines = 1)
            }
            Box(
                Modifier.size(32.dp * s).background(GTBlue, RoundedCornerShape(50))
                    .clickable { abCalc.resetAbacusData(); com.jigar.me.ui.jetpack.utils.AudioPlayerManager.playAbacusReset() },
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(Icons.Rounded.Refresh, null, Modifier.size(20.dp * s), tint = Color.White)
            }
        }
    }
    val abacus = @Composable {
          // its real right edge on screen (after the fit scale), for placing the question card
          Box(
              Modifier.onGloballyPositioned { onAbacusRight(it.boundsInRoot().right) }
                  // drawn a little inside the frame's outer edge, so its corners never show outside the rounded frame
                  .then(
                      if (abacusBackground != null) Modifier.drawBehind {
                          val inset = 8.dp.toPx()
                          drawRoundRect(
                              abacusBackground, topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                              size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
                              cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()),
                          )
                      } else Modifier,
                  ),
          ) {
            AbacusWithDecimalCanvas(
                // always the wooden Grade Test abacus, whatever theme the child picked in Settings (owner 2026-12-10)
                selectedTheme = AbacusTheme.GRADE_TEST_WOOD,
                screenType = AppConstants.AbacusScreen.screenTypeLevel3,
                isBeadSoundOn = prefs.getCustomParamBoolean(AppConstants.Settings.Setting_sound, true),
                isDisplayCurrentAbacusInput = false,
                abacusData = abCalc,
                numberOfColumns = rods,
                rodMovement = emptyList(),
                showDirectionHint = false,
                frameStyle = frameStyle,
                hideRodNames = hideRodNames,
                hideFrame = hideFrame,
                onRodMovementChange = {},
                onShowDirectionHintsChange = {},
                onShowHighlighterChange = {},
                onReset = {},
                onNext = {},
            )
          }
    }
    if (alignEnd) {
        // readout + abacus scaled together from their natural size (never squeezed) and set at the end of the space
        AbFitToSpace(modifier.padding(8.dp * s), alignment = fitAlignment, hugWidth = true) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                readout()
                Spacer(Modifier.height(6.dp * s))
                abacus()
            }
        }
    } else {
        Column(
            // no card behind the abacus: the world scene shows through, as on iOS (owner 2026-12-10: "remove background")
            modifier.padding(8.dp * s),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            readout()
            Spacer(Modifier.height(6.dp * s))
            AbFitToSpace(Modifier.fillMaxWidth().weight(1f)) { abacus() }
        }
    }
}

/** The question: a column sum, "47 × 6 =", a flashed number, or the speaker; with the answer line under it. */
@Composable
private fun GTQuestionPanel(
    q: GTQuestion,
    spec: GTPartSpec,
    phase: GTPhase,
    typed: String,
    flashText: String?,
    given: String,
    onNext: () -> Unit,
    modifier: Modifier,
) {
    val s = LocalAbScale.current.factor
    val feedback = phase == GTPhase.FEEDBACK
    val right = GradeTestStore.isRight(q, given)
    val style = spec.kind.style()
    val gp = LocalGTPalette.current
    Column(
        // In the part's colour (owner 2026-12-10: "plain background not look good"): a chunky coloured rim like the part tiles on
        // the start screen, and paper that warms from white at the top to the part's tint (numbers stay on light paper).
        modifier
            .background(lerp(gp.card, style.color, 0.5f), RoundedCornerShape(22.dp * s))
            .padding(bottom = 4.dp * s)
            .background(lerp(gp.card, style.color, 0.28f), RoundedCornerShape(22.dp * s))
            .padding(3.dp * s)
            .background(Brush.verticalGradient(listOf(gp.card, gp.wash(style.color, style.tint))), RoundedCornerShape(19.dp * s))
            .padding(horizontal = 12.dp * s, vertical = 10.dp * s),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val h = maxHeight
            when {
                // Flash, and Listen on a phone with no speech engine (the numbers are shown instead)
                gtNumbersOnScreen(spec.kind, phase == GTPhase.PRESENT, flashText) -> AnimatedContent(
                    // fills the card, so its size never animates (a shrinking box cut "Watch the numbers" while it faded)
                    flashText, Modifier.fillMaxSize(), contentAlignment = Alignment.Center,
                    transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(120)) }, label = "gtFlash",
                ) { t ->
                    // every frame fills the card and centres its text (AnimatedContent alone left-aligns children of different sizes)
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (t == null) {
                            Text(stringResource(R.string.grade_test_watch), style = abFixedStyle(22f * s, FontWeight.Bold), color = gp.ink2, textAlign = TextAlign.Center)
                        } else if (t.isNotEmpty()) {
                            Text(t, style = abFixedStyle(minOf(110f * s, h.value * 0.6f), tabular = true), color = gp.ink, maxLines = 1)
                        }
                    }
                }
                spec.kind == GTKind.LISTEN && phase == GTPhase.PRESENT -> {
                    val loop = rememberInfiniteTransition(label = "gtSpeaker")
                    val wave by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(900)), label = "gtWave")
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        GTGlyph(minOf(96.dp * s, h * 0.5f), minOf(96.dp * s, h * 0.5f), 24f) { speaker(GTGreenEdge, wave) }
                        Text(stringResource(R.string.grade_test_listen), style = abFixedStyle(22f * s, FontWeight.Bold), color = gp.ink2)
                    }
                }
                spec.kind == GTKind.VISUAL || spec.kind == GTKind.MENTAL -> GTSumColumn(q.numbers, typed, feedback, right, given, h, gp.accent(style.color))
                spec.kind == GTKind.MULDIV -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
                    Text("${q.numbers[0]} ${q.op} ${q.numbers[1]} =", style = abFixedStyle(minOf(46f * s, h.value * 0.28f), tabular = true), color = gp.ink, maxLines = 1)
                    GTAnswerBox(typed, feedback, right, given, minOf(44f * s, h.value * 0.26f), gp.accent(style.color))
                }
                else -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
                    Text("?", style = abFixedStyle(minOf(40f * s, h.value * 0.25f)), color = gp.ink2)
                    GTAnswerBox(typed, feedback, right, given, minOf(44f * s, h.value * 0.26f), gp.accent(style.color))
                }
            }
        }
        if (feedback) {
            if (!right) Text(
                stringResource(R.string.grade_test_answer_is, "${q.answer}"), style = abFixedStyle(18f * s), color = gp.ink, maxLines = 1,
                modifier = Modifier.padding(top = 4.dp * s),
            )
            AbButton(stringResource(R.string.grade_test_next_q), Modifier.padding(top = 6.dp * s), tone = AbTone.Primary, size = AbSize.Small) { onNext() }
        }
    }
}

/**
 * The width the question card needs for [q] in a row [rowH] tall (the same sizes [GTQuestionPanel] and [GTSumColumn] use):
 * the widest line plus the card's padding. The caller keeps it between a minimum and a share of the screen.
 */
private fun gtQuestionWidth(q: GTQuestion, spec: GTPartSpec, rowH: Dp, s: Float): Dp {
    val room = rowH.value - 20f * s                      // the card's top and bottom padding
    val pad = 24f * s + 12f + 16f * s                    // card padding, the text's own padding, a little air
    val chars: Int
    val font: Float
    when (spec.kind) {
        GTKind.VISUAL, GTKind.MENTAL -> {
            val lineH = minOf(room / (q.numbers.size + 1.8f), 46f * s)
            font = lineH * 0.84f
            chars = maxOf(q.numbers.maxOf { "$it".length }, "${q.answer}".length, 2) + 1
        }
        GTKind.MULDIV -> {
            font = minOf(46f * s, room * 0.28f)
            chars = "${q.numbers.getOrElse(0) { 0 }} ${q.op} ${q.numbers.getOrElse(1) { 0 }} =".length
        }
        GTKind.FLASH -> {
            font = minOf(110f * s, room * 0.6f)
            chars = maxOf(q.numbers.maxOf { "${kotlin.math.abs(it)}".length } + 1, 2)
        }
        else -> return 160.dp * s
    }
    return (font * 0.64f * chars + pad).dp
}

/** The typed answer's colour, when a screen wants it apart from the question's ink (the championship, owner 2026-12-28); null = ink. */
internal val LocalGTTypedInk = androidx.compose.runtime.staticCompositionLocalOf<Color?> { null }

/** Digits the answer box keeps room for from the start, so it never grows while typing (the championship); 0 = grows. */
internal val LocalGTAnswerChars = androidx.compose.runtime.staticCompositionLocalOf { 0 }

/** The answer under a question: what is typed (or "?"); after a practice answer green (right) or a solid red tile (wrong). */
@Composable
internal fun GTAnswerBox(typed: String, feedback: Boolean, right: Boolean, given: String, size: Float, accent: Color) {
    val s = LocalAbScale.current.factor
    val gp = LocalGTPalette.current
    // white with a border in the part's colour, so it stands out on the tinted card
    val face = when { !feedback -> gp.paper; right -> GTGreen; else -> GTRed }
    val ink = if (feedback) Color.White else if (typed.isEmpty()) gp.ink2.copy(alpha = 0.5f) else (LocalGTTypedInk.current ?: gp.ink)
    Box(
        Modifier.heightIn(min = (size * 1.35f).dp).widthIn(min = (LocalGTAnswerChars.current.let { c -> if (c > 0) maxOf(size * 2.4f, size * 0.64f * c + 30f * s) else size * 2.4f }).dp).background(face, RoundedCornerShape(14.dp * s))
            .border(2.dp, if (feedback) face else lerp(gp.paper, accent, 0.45f), RoundedCornerShape(14.dp * s)).padding(horizontal = 14.dp * s),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (feedback) (if (right) "$given ✓" else given) else typed.ifEmpty { "?" },
            style = abFixedStyle(size, tabular = true), color = ink, maxLines = 1,
        )
    }
}

/** The numbers one under the other, right-aligned, a minus sign on its own row; a line; the answer. Sized to the room. */
@Composable
internal fun GTSumColumn(numbers: List<Int>, typed: String, feedback: Boolean, right: Boolean, given: String, room: Dp, accent: Color) {
    val s = LocalAbScale.current.factor
    val lines = numbers.size + 1.8f
    val lineH = minOf(room.value / lines, 46f * s)
    val font = lineH * 0.84f
    Column(horizontalAlignment = Alignment.End) {
        numbers.forEachIndexed { i, v ->
            val t = if (i > 0 && v < 0) "−${-v}" else "$v"
            Box(Modifier.height(lineH.dp), contentAlignment = Alignment.CenterEnd) {
                Text(t, style = abFixedStyle(font, tabular = true), color = LocalGTPalette.current.ink, maxLines = 1, modifier = Modifier.padding(horizontal = 6.dp))
            }
        }
        Box(Modifier.padding(vertical = (lineH * 0.12f).dp).height(3.dp).width((font * 0.62f * (maxOf(numbers.maxOf { "$it".length }, 2) + 1)).dp).background(accent, RoundedCornerShape(2.dp)))
        GTAnswerBox(typed, feedback, right, given, font * 0.92f, accent)
    }
}

/**
 * A short hint of a few lines in the empty answer display, lines close together (owner 2026-12-10: "decrease space gap between
 * line", "I didn't tell increase text size"). The size is found as on iOS: start at [maxSize] or 26% of the box height and
 * shrink (to 60%) until the text fits with Baloo's own 1.6x lines, so it wraps the same; it is drawn with 1.2x lines.
 * `<b>…</b>` runs are heavier and blue.
 */
@Composable
private fun GTTightHint(markup: String, maxSize: Float) {
    val gp = LocalGTPalette.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        val text = remember(markup, gp) {
            buildAnnotatedString {
                var rest = markup
                while (true) {
                    val open = rest.indexOf("<b>"); val close = rest.indexOf("</b>")
                    if (open < 0 || close < open) { append(rest); break }
                    append(rest.substring(0, open))
                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = gp.accent(GTBlue))) { append(rest.substring(open + 3, close)) }
                    rest = rest.substring(close + 4)
                }
            }
        }
        val start = minOf(maxSize, maxHeight.value * 0.26f)
        val wPx = with(density) { maxWidth.roundToPx() }
        val hPx = with(density) { maxHeight.toPx() }
        var size = start
        while (size > start * 0.6f) {
            val st = abFixedStyle(size, FontWeight.Bold).let { it.copy(lineHeight = (it.fontSize.value * 1.6f).sp) }
            if (measurer.measure(text, st, constraints = Constraints(maxWidth = maxOf(1, wPx))).size.height <= hPx) break
            size -= 0.25f
        }
        val style = abFixedStyle(size, FontWeight.Bold).let { it.copy(lineHeight = (it.fontSize.value * 1.2f).sp) }
        Text(text, style = style, color = gp.ink2, textAlign = TextAlign.Center)
    }
}
