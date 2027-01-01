package com.jigar.me.ui.view.home.screens.competition

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jigar.me.R
import com.jigar.me.ui.view.home.common_ui.LocalTextToSpeechManager
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AppDirection
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.LtrIsland
import com.jigar.me.ui.view.ab.AbBackButton
import com.jigar.me.ui.view.ab.abFixedStyle
import com.jigar.me.ui.view.base.abacus_base.AbacusCalculations
import com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper
import com.jigar.me.ui.view.home.screens.grade_test.GTAbacusPanel
import com.jigar.me.ui.view.home.screens.grade_test.GTAnswerBox
import com.jigar.me.ui.view.home.screens.grade_test.GTBlue
import com.jigar.me.ui.view.home.screens.grade_test.GTGlyph
import com.jigar.me.ui.view.home.screens.grade_test.GTGold
import com.jigar.me.ui.view.home.screens.grade_test.GTKind
import com.jigar.me.ui.view.home.screens.grade_test.GTPartChip
import com.jigar.me.ui.view.home.screens.grade_test.GTPopup
import com.jigar.me.ui.view.home.screens.grade_test.GTRed
import com.jigar.me.ui.view.home.screens.grade_test.GTSmallPill
import com.jigar.me.ui.view.home.screens.grade_test.GTSumColumn
import com.jigar.me.ui.view.home.screens.grade_test.GTTimerPill
import com.jigar.me.ui.view.home.screens.grade_test.LocalGTPalette
import com.jigar.me.ui.view.home.screens.grade_test.partGlyph
import com.jigar.me.ui.view.home.screens.grade_test.speakAndWait
import com.jigar.me.ui.view.home.screens.grade_test.style
import com.jigar.me.ui.view.home.screens.levels.level3.components.L3Numpad
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** The next part's intro starts it by itself after this (the server closes a paper after 5 minutes away). */
private const val NEXT_PART_SECONDS = 60

private enum class CPPhase { INTRO, STARTING, PRESENT, ANSWER, SENDING, SEND_FAILED, FAILED }

/**
 * One championship part (iOS CompetitionPlayerView): the part card (Start), then 10 server questions on the Grade Test
 * player's look (abacus | question card | keypad, math left to right). The clock is the server's: it starts on Start, keeps
 * running if the app is closed (no pause), and at 0:00 the part is sent as it is. Answers are kept on the phone until sent.
 */
@Composable
internal fun CompetitionPlayer(
    event: CPEvent,
    partNumber: Int,
    partsCount: Int,
    previewPart: CPPart? = null,
    onLeave: () -> Unit,
    onSent: (next: Int?) -> Unit,
) {
    val context = LocalContext.current
    val prefs = LocalPreferencesHelper.current
    val tts = LocalTextToSpeechManager.current
    val scope = rememberCoroutineScope()
    val s = LocalAbScale.current.factor

    var phase by remember { mutableStateOf(CPPhase.INTRO) }
    var failText by remember { mutableIntStateOf(R.string.competition_err_other) }
    var part by remember { mutableStateOf<CPPart?>(null) }
    var receivedAt by remember { mutableLongStateOf(0L) }
    var index by remember { mutableIntStateOf(0) }
    var typed by remember { mutableStateOf("") }
    val answers = remember { mutableStateListOf<String?>() }
    // per answer: given on the abacus (sent with the part, shown in the admin panel)
    val byAbacus = remember { mutableStateListOf<Boolean>() }
    var remaining by remember { mutableIntStateOf(180) }
    var flashText by remember { mutableStateOf<String?>(null) }
    var flashValue by remember { mutableStateOf<Int?>(null) }
    var askLeave by remember { mutableStateOf(false) }
    val abCalc = remember { AbacusCalculations(3) }

    val questions = part?.questions.orEmpty()
    val question = questions.getOrNull(index)
    val kind = when (part?.kind) { "mental" -> GTKind.MENTAL; "muldiv" -> GTKind.MULDIV; "flash" -> GTKind.FLASH; "listen" -> GTKind.LISTEN; else -> GTKind.VISUAL }
    val withAbacus = part?.kind == "visual" && (part?.mode == "shown" || part?.mode == "hidden")
    val isSet = question?.type == "set"
    // How children answer, chosen for the event in the admin panel (owner 2026-12-28): "keypad" (the abacus is only a tool),
    // "abacus" (no keypad, then Done) or "both" (beads and keypad show one answer, ✓ sends it). "Set the abacus" is always on the
    // beads. As iOS.
    // a Mental part is keypad only, whatever the event's mode (owner 2026-12-29)
    // each question its own mode (owner 2026-12-31)
    val mode = CompetitionRules.answerMode(event.answerMode, part?.kind, question?.answerMode)
    val abacusOnly = mode == "abacus"
    val both = mode == "both"
    val answerOnAbacus = abacusOnly || isSet
    // "both" / "abacus": the abacus in every part. "keypad": no abacus at all (owner 2026-12-28), except a "Set the abacus" question,
    // which is answered on the beads
    val showAbacus = abacusOnly || both || isSet
    val syncNow by androidx.compose.runtime.rememberUpdatedState(both && !isSet)
    // one rod more than the question's biggest number, at most 7 (owner 2026-12-28)
    val rods = minOf(CompetitionRules.columns(questions) + 1, 7)
    val typedInk = if (LocalGTPalette.current.night) Color(0xFF8FA2FF) else GTBlue
    // "both": the keypad's number on the beads, the beads' number in the answer box ([abacusInput]: the keypad's last number)
    var abacusInput by remember { mutableStateOf<Int?>(null) }
    var fromAbacus by remember { mutableStateOf(false) }

    fun pushToAbacus() {
        if (!syncNow) return
        val v = typed.toIntOrNull() ?: 0
        if (v.toString().length > abCalc.numberOfColumns) return
        abacusInput = v
        if (v == 0) abCalc.resetAbacusData() else abCalc.setAbacusValueFromString(v.toString())
    }

    fun beginQuestion() {
        typed = ""
        abacusInput = null
        fromAbacus = false
        flashText = null
        flashValue = null
        abCalc.resetAbacusData()
        phase = if (question?.type == "flash" || question?.type == "listen" ||
            questions.getOrNull(index)?.type in listOf("flash", "listen")) CPPhase.PRESENT else CPPhase.ANSWER
    }

    /** The part's clock end on this phone's clock, and the time used so far (ms, at most the part's time). */
    fun endsAtDevice(p: CPPart) = receivedAt + (CompetitionRules.isoMs(p.endsAt) - CompetitionRules.isoMs(p.serverTime))
    fun usedNow(p: CPPart): Int = (p.seconds * 1000L - (endsAtDevice(p) - System.currentTimeMillis())).coerceIn(0L, p.seconds * 1000L).toInt()

    /**
     * Owner 2026-12-28: never lose answers. The part is marked "to send" with the time the child took, then sent with 3 tries;
     * if all fail, the answers stay on the phone: "Couldn't send" (Try again / Send later), a notification for the parent and a
     * background send as soon as the phone is online.
     */
    fun newRecord(p: CPPart) = CPPending(event.id, p.part, p.questions.size, endsAtDevice(p), childName = event.myEntry?.childName.orEmpty())

    /**
     * Leave (asked first): the answers given so far go to the server with "leave", which closes the paper. Between parts (no
     * part open) the part before is sent again with "leave" (the server only closes the paper). Through the outbox, so a phone
     * without internet sends it later.
     */
    fun leaveNow() {
        val p = part
        val record = if (p != null && previewPart == null) {
            val before = CompetitionOutbox.get(prefs, event.id, p.part) ?: newRecord(p)
            before.copy(finished = true, leave = true, usedMs = before.usedMs ?: usedNow(p))
        } else if (previewPart == null && partNumber > 1) {
            // the part before may still be waiting to go (no internet): keep its answers, only add "leave"
            CompetitionOutbox.get(prefs, event.id, partNumber - 1)?.copy(finished = true, leave = true)
                ?: CPPending(event.id, partNumber - 1, 0, 0L, finished = true, childName = event.myEntry?.childName.orEmpty(), leave = true)
        } else null
        if (record == null) { onLeave(); return }
        CompetitionOutbox.put(prefs, record)
        phase = CPPhase.SENDING
        scope.launch {
            val r = CompetitionOutbox.send(context, prefs, record, tries = 3)
            if (r is CPCall.Err && CompetitionOutbox.keeps(r.code)) CompetitionOutbox.scheduleBackground(context)
            onLeave()
        }
    }

    fun send() {
        val p = part ?: return
        if (phase == CPPhase.SENDING) return
        phase = CPPhase.SENDING
        tts.stop()
        if (previewPart != null) { onSent(if (p.part < p.partsCount) p.part + 1 else null); return }
        val before = CompetitionOutbox.get(prefs, event.id, p.part)
        val record = when {
            before?.finished == true -> before
            // finished in time: the time used now; the clock ran out (or a closed app): the time of the last answer, at most the part's time
            remaining > 0 -> (before ?: newRecord(p)).copy(finished = true, usedMs = usedNow(p))
            else -> (before ?: newRecord(p)).let { it.copy(finished = true, usedMs = (it.usedMs ?: p.seconds * 1000).coerceAtMost(p.seconds * 1000)) }
        }
        CompetitionOutbox.put(prefs, record)
        scope.launch {
            when (val r = CompetitionOutbox.send(context, prefs, record, tries = 3)) {
                is CPCall.Ok -> onSent(r.value.nextPart)
                // the answers are still on the phone: "Couldn't send, your answers are safe" + notification + background send
                is CPCall.Err -> if (CompetitionOutbox.keeps(r.code)) {
                    phase = CPPhase.SEND_FAILED
                    CompetitionOutbox.notifyNotSent(context, record.childName)
                    CompetitionOutbox.scheduleBackground(context)
                } else { failText = cpErrorText(r.code); phase = CPPhase.FAILED }
            }
        }
    }

    fun tick() {
        val p = part ?: return
        if (previewPart != null) return
        remaining = CompetitionRules.secondsLeft(CompetitionRules.isoMs(p.endsAt), CompetitionRules.isoMs(p.serverTime), receivedAt, System.currentTimeMillis())
        if (remaining <= 0 && (phase == CPPhase.ANSWER || phase == CPPhase.PRESENT)) {
            // time is up before ✓: the answer on screen still counts (owner 2026-12-30), given at the very end of the clock
            if (phase == CPPhase.ANSWER && answers.getOrNull(index) == null) {
                CompetitionRules.shownAnswer(answerOnAbacus, abCalc.displayValue, typed)?.let { a ->
                    answers[index] = a
                    byAbacus[index] = answerOnAbacus || (both && fromAbacus)
                    CompetitionStore.saveAnswers(prefs, event.id, p.part, answers.toList())
                    CompetitionStore.saveAbacus(prefs, event.id, p.part, byAbacus.toList())
                    CompetitionOutbox.get(prefs, event.id, p.part)?.let { CompetitionOutbox.put(prefs, it.copy(usedMs = p.seconds * 1000)) }
                }
            }
            send()
        }
    }

    fun begin(p: CPPart) {
        part = p
        receivedAt = System.currentTimeMillis()
        // this part is "to send" from now on, until the server has its answers (kept even if the app is closed)
        if (previewPart == null) CompetitionOutbox.put(prefs, (CompetitionOutbox.get(prefs, event.id, p.part) ?: newRecord(p)).copy(endsAtDeviceMs = endsAtDevice(p)))
        abCalc.resizeColumns(minOf(CompetitionRules.columns(p.questions) + 1, 7))
        abCalc.resetAbacusData()
        answers.clear()
        byAbacus.clear()
        // a preview (test logins, debug samples) starts fresh and keeps nothing; a real part goes on where it was
        if (previewPart != null) {
            repeat(p.questions.size) { answers.add(null); byAbacus.add(false) }
        } else {
            answers.addAll(CompetitionStore.savedAnswers(prefs, event.id, p.part, p.questions.size))
            byAbacus.addAll(CompetitionStore.savedAbacus(prefs, event.id, p.part, p.questions.size))
        }
        index = answers.indexOfFirst { it == null }.let { if (it < 0) maxOf(p.questions.size - 1, 0) else it }
        tick()
        if (previewPart == null && remaining <= 0) { send(); return }
        typed = ""
        abCalc.resetAbacusData()
        phase = if (p.questions.getOrNull(index)?.type in listOf("flash", "listen")) CPPhase.PRESENT else CPPhase.ANSWER
    }

    LaunchedEffect(Unit) { previewPart?.let { begin(it) } }

    // "both": beads moved by the child -> the answer (the keypad's last number is forgotten)
    LaunchedEffect(abCalc) {
        androidx.compose.runtime.snapshotFlow { abCalc.displayValue }.collect { shown ->
            if (!syncNow || phase != CPPhase.ANSWER) return@collect
            val v = shown.toIntOrNull() ?: 0
            if (v == abacusInput) return@collect
            typed = if (v > 0) "$v" else ""
            abacusInput = null
            fromAbacus = true
        }
    }

    LaunchedEffect(part) { while (true) { delay(500); tick() } }

    fun start() {
        if (phase != CPPhase.INTRO) return
        phase = CPPhase.STARTING
        scope.launch {
            when (val r = CompetitionStore.startPart(context, event.id, partNumber)) {
                is CPCall.Ok -> begin(r.value)
                is CPCall.Err -> when (r.code) {
                    // a part already sent (another phone, or a lost answer): carry on with the next one
                    "part_done" -> onSent(if (partNumber < partsCount) partNumber + 1 else null)
                    // the paper closed (left, or too long away): no more parts, the event page shows waiting / results
                    "paper_closed" -> onLeave()
                    else -> { failText = cpErrorText(r.code); phase = CPPhase.FAILED }
                }
            }
        }
    }

    fun confirm() {
        val p = part ?: return
        if (phase != CPPhase.ANSWER) return
        // a preview (test logins) only looks through the paper: Next moves on with or without an answer (owner 2026-12-31)
        val answer = CompetitionRules.shownAnswer(answerOnAbacus, abCalc.displayValue, typed)
        if (answer == null && previewPart == null) return
        if (answer != null) {
            answers[index] = answer
            byAbacus[index] = answerOnAbacus || (both && fromAbacus)
        }
        if (previewPart == null) {
            CompetitionStore.saveAnswers(prefs, event.id, p.part, answers.toList())
            CompetitionStore.saveAbacus(prefs, event.id, p.part, byAbacus.toList())
        }
        // the time of this answer: if the app closes now, a later send still knows the answers were given in time
        if (previewPart == null) CompetitionOutbox.get(prefs, event.id, p.part)?.let { CompetitionOutbox.put(prefs, it.copy(usedMs = usedNow(p))) }
        if (index + 1 < questions.size) {
            index += 1
            typed = ""
            abacusInput = null
            fromAbacus = false
            flashText = null
            flashValue = null
            abCalc.resetAbacusData()
            phase = if (questions[index].type in listOf("flash", "listen")) CPPhase.PRESENT else CPPhase.ANSWER
        } else send()
    }

    // flash: each number (or abacus picture) on its own; listen: each number spoken
    LaunchedEffect(phase, index, part) {
        val q = question ?: return@LaunchedEffect
        if (phase != CPPhase.PRESENT) return@LaunchedEffect
        flashText = null
        delay(800)
        if (q.type == "listen" && tts.isReady) {
            for ((i, v) in q.values.withIndex()) {
                val words = (if (v < 0) tts.phrase(R.string.minus) + " " else "") + tts.words(abs(v))
                speakAndWait(tts, words, "cp_${index}_$i")
                delay(350)
            }
        } else {
            for ((i, v) in q.values.withIndex()) {
                flashText = if (i > 0 && v < 0) "−${-v}" else "${abs(v)}"
                flashValue = v
                delay((q.ms ?: 1200).toLong())
                flashText = ""
                flashValue = null
                if (i < q.values.lastIndex) delay(200)
            }
        }
        phase = CPPhase.ANSWER
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        onDispose { tts.stop() }
    }

    // once the paper has started, Back asks first: leaving ends the championship for this child (owner 2026-12-28)
    BackHandler(enabled = phase == CPPhase.ANSWER || phase == CPPhase.PRESENT || (phase == CPPhase.INTRO && partNumber > 1)) { askLeave = true }

    Box(Modifier.fillMaxSize()) {
        val p = part
        if (p != null && phase != CPPhase.INTRO && phase != CPPhase.STARTING) {
            Column(
                Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime))
                    .padding(top = com.jigar.me.data.local.data.DeviceInfo.screenTopPadding(), bottom = 10.dp * s),
            ) {
                AppDirection {
                    Row(
                        Modifier.fillMaxWidth().padding(
                            start = com.jigar.me.data.local.data.DeviceInfo.screenHorizontalPadding(),
                            end = com.jigar.me.ui.view.home.theme.AppDimens.Dimens16,
                        ),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp * s),
                    ) {
                        AbBackButton { askLeave = true }
                        GTPartChip(kind, p.part - 1, p.partsCount, false, Modifier.weight(1f, fill = false))
                        Spacer(Modifier.weight(1f))
                        GTSmallPill("${minOf(index + 1, questions.size)} / ${questions.size}")
                        GTTimerPill(remaining)
                    }
                }
                Spacer(Modifier.height(8.dp * s))
                // the typed answer in blue, apart from the question's navy digits (owner 2026-12-28), in the card and above the keypad
                // the answer box as wide as the longest answer allowed from the start: the question never moves while typing
                androidx.compose.runtime.CompositionLocalProvider(
                    com.jigar.me.ui.view.home.screens.grade_test.LocalGTTypedInk provides typedInk,
                    com.jigar.me.ui.view.home.screens.grade_test.LocalGTAnswerChars provides CompetitionRules.maxTyped(questions),
                ) {
                LtrIsland {
                    // one-row question (owner 2027-01-01): the card starts under the back button and keeps the same room on the right,
                    // so the card and the keypad group sit in the middle of the screen even with the camera cut-out on one side
                    // a missing number or an abacus picture in the sum: always the question on top, the answer below (owner 2027-01-01)
                    val oneRowLayout = CompetitionRules.horizontal(event.questionLayout, question?.layout) ||
                        (question?.type == "sum" && question?.beadsRow != null) ||
                        (question?.hide != null && question?.type in listOf("sum", "times", "divide"))
                    val dens = androidx.compose.ui.platform.LocalDensity.current
                    val insL = WindowInsets.safeDrawing.getLeft(dens, androidx.compose.ui.unit.LayoutDirection.Ltr)
                    val insR = WindowInsets.safeDrawing.getRight(dens, androidx.compose.ui.unit.LayoutDirection.Ltr)
                    val sidePad = com.jigar.me.data.local.data.DeviceInfo.screenHorizontalPadding()
                    val playPad = if (oneRowLayout) with(dens) {
                        PaddingValues(start = sidePad + maxOf(0, insR - insL).toDp(), end = sidePad + maxOf(0, insL - insR).toDp())
                    } else PaddingValues(horizontal = 12.dp * s)
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(playPad)) {
                        // Owner 2026-12-28: the question card on the LEFT, only as wide as its question (with a minimum); on the
                        // right the answer side: the abacus (with Done) or the working abacus and the keypad. A smaller keypad.
                        // four rows of keys (no answer bar: the answer shows in the question card), so a little wider keeps the keys' shape
                        val keypadW = minOf(260.dp * s, maxWidth * 0.22f)
                        val hintW = minOf(190.dp * s, maxWidth * 0.2f)
                        // with the working abacus beside it the card gives up more room (owner 2027-01-01: a long sum left a tiny abacus); the row shrinks to fit
                        val cardW = gtSafeClampDp(cpQuestionWidth(question, kind, maxHeight, s, CompetitionRules.maxTyped(questions)), 170.dp * s, maxWidth * (if (showAbacus) 0.36f else 0.45f))
                        val showNumber = p.mode == "shown" && question?.type != "read" && !isSet
                        if (oneRowLayout) {
                            // Owner 2026-12-28 "horizontal": the question in one row across the top, a smaller abacus and keypad below
                            // keypad only (an abacus picture in the sum, a missing number): a shorter keypad, so the question on top
                            // gets more room (owner 2026-12-31). As iOS.
                            val bottomH = maxHeight * (if (showAbacus) 0.62f else 0.56f)  // keypad only: a slightly shorter question card (owner 2027-01-01)
                            val boxH = maxHeight
                            val boxW = maxWidth
                            // three rows of four keys (owner 2027-01-01): about square keys, a third bigger than four rows of three
                            val smallKeypadW = minOf(bottomH * 1.3f, maxWidth * 0.3f, 340.dp * s)
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp * s)) {
                                // the card only as wide as its row (owner 2026-12-28: "background card make it smaller"), centred
                                val topH = boxH - bottomH - 8.dp * s
                                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                    CPQuestionCard(question, kind, phase == CPPhase.PRESENT, typed, flashText, flashValue,
                                        Modifier.width(gtSafeClampDp(cpRowWidth(question, topH, s, CompetitionRules.maxTyped(questions)), 300.dp * s, boxW)).fillMaxHeight(), oneRow = true, number = index + 1)
                                }
                                // the abacus, the hint and the keypad as one group in the middle (owner 2026-12-28): each only as wide as it
                                // is drawn (the abacus fits the height at its own shape, never squeezed)
                                val abacusAreaW = bottomH * (0.18f * rods + 0.12f) * 1.1f
                                Row(
                                    Modifier.fillMaxWidth().height(bottomH),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp * s, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (abacusOnly) {
                                        GTAbacusPanel(
                                            abCalc, rods, showNumber, prefs as com.jigar.me.data.pref.AppPreferencesHelper,
                                            Modifier.width(abacusAreaW).fillMaxHeight(), onAbacusRight = {}, hideRodNames = true, abacusBackground = Color.White,
                                            alignEnd = true, fitAlignment = Alignment.Center,
                                        )
                                        Column(Modifier.width(200.dp * s), verticalArrangement = Arrangement.spacedBy(8.dp * s), horizontalAlignment = Alignment.CenterHorizontally) {
                                            CPHeading(stringResource(R.string.competition_answer_on_abacus))
                                            AbButton(stringResource(if (previewPart != null) R.string.grade_test_next_q else R.string.competition_done), tone = AbTone.Success, size = AbSize.Medium, fillWidth = true,
                                                enabled = phase == CPPhase.ANSWER && (previewPart != null || CompetitionRules.shownAnswer(answerOnAbacus, abCalc.displayValue, typed) != null)) { confirm() }
                                        }
                                    } else {
                                        if (showAbacus) {
                                            GTAbacusPanel(
                                                abCalc, rods, showNumber, prefs as com.jigar.me.data.pref.AppPreferencesHelper,
                                                Modifier.width(abacusAreaW).fillMaxHeight(), onAbacusRight = {}, hideRodNames = true, abacusBackground = Color.White,
                                            alignEnd = true, fitAlignment = Alignment.Center,
                                            )
                                        }
                                        if (!isSet) {
                                            Column(
                                                Modifier.width(hintW).fillMaxHeight(),
                                                verticalArrangement = Arrangement.spacedBy(6.dp * s, Alignment.CenterVertically),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                            ) {
                                                // the icon(s) over the pill: abacus or keypad (Both), the keypad (Keypad only)
                                                com.jigar.me.ui.view.home.screens.activities.exercise.components.ExerciseHintBadges(26.dp * s, abacusFirst = true, keypadOnly = !both)
                                                CPHintPill(stringResource(if (both) R.string.competition_use_both else R.string.competition_use_keypad))
                                            }
                                        }
                                        Box(Modifier.padding(start = 12.dp * s).fillMaxHeight().width(smallKeypadW), contentAlignment = Alignment.Center) {
                                            val disabled = phase != CPPhase.ANSWER
                                            if (isSet) {
                                                AbButton(stringResource(if (previewPart != null) R.string.grade_test_next_q else R.string.competition_done), tone = AbTone.Success, size = AbSize.Medium, fillWidth = true, enabled = !disabled && (previewPart != null || CompetitionRules.shownAnswer(answerOnAbacus, abCalc.displayValue, typed) != null)) { confirm() }
                                            } else {
                                                L3Numpad(
                                                    typedValue = if (phase == CPPhase.PRESENT) "" else typed,
                                                    onDigit = { d -> if (!disabled && typed.length < CompetitionRules.maxTyped(questions)) { if (typed == "0") typed = ""; typed += d.toString(); fromAbacus = false; pushToAbacus() } },
                                                    onDelete = { if (!disabled && typed.isNotEmpty()) { typed = typed.dropLast(1); fromAbacus = false; pushToAbacus() } },
                                                    onConfirm = { confirm() },
                                                    modifier = Modifier.fillMaxSize().alpha(if (disabled) 0.5f else 1f),
                                                    confirmEnabled = !disabled && (typed.isNotEmpty() || previewPart != null),
                                                    hint = null,
                                                    followsDark = true,
                                                    typedColor = typedInk,
                                                    showDisplay = false,
                                                    threeRows = true,
                                                )
                                                if (disabled) Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { })
                                            }
                                        }
                                    }
                                }
                            }
                            return@BoxWithConstraints
                        }
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
                            CPQuestionCard(question, kind, phase == CPPhase.PRESENT, typed, flashText, flashValue, Modifier.width(cardW).fillMaxHeight(), number = index + 1)
                            if (abacusOnly) {
                                // answers on the abacus: one abacus with Done (no keypad)
                                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp * s)) {
                                    CPHeading(stringResource(R.string.competition_answer_on_abacus))
                                    GTAbacusPanel(
                                        abCalc, rods, showNumber, prefs as com.jigar.me.data.pref.AppPreferencesHelper,
                                        // the abacus the child works on keeps its frame, white inside it (no card around it)
                                        Modifier.weight(1f).fillMaxWidth(), onAbacusRight = {}, hideRodNames = true, abacusBackground = Color.White,
                                    )
                                    AbButton(stringResource(if (previewPart != null) R.string.grade_test_next_q else R.string.competition_done), Modifier.widthIn(max = 220.dp * s), tone = AbTone.Success, size = AbSize.Medium, fillWidth = true,
                                        enabled = phase == CPPhase.ANSWER && (previewPart != null || CompetitionRules.shownAnswer(answerOnAbacus, abCalc.displayValue, typed) != null)) { confirm() }
                                }
                            } else {
                                if (showAbacus) {
                                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.End) {
                                        if (isSet) CPHeading(stringResource(R.string.competition_kind_set))
                                        GTAbacusPanel(
                                            abCalc, rods, showNumber, prefs as com.jigar.me.data.pref.AppPreferencesHelper,
                                            // the abacus the child works on keeps its frame, white inside it (no card around it)
                                            Modifier.weight(1f).fillMaxWidth(), onAbacusRight = {}, hideRodNames = true, abacusBackground = Color.White,
                                            // at its real shape, next to the hint / keypad: the free room stays left of it (owner 2026-12-28)
                                            alignEnd = true,
                                        )
                                    }
                                    // "both": the two ways to answer, between the abacus and the keypad (as Custom Challenge on a phone)
                                    if (both && !isSet) {
                                        Column(
                                            Modifier.width(hintW).fillMaxHeight(),
                                            verticalArrangement = Arrangement.spacedBy(8.dp * s, Alignment.CenterVertically),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            com.jigar.me.ui.view.home.screens.activities.exercise.components.ExerciseHintBadges(30.dp * s, abacusFirst = true)
                                            CPHintPill(stringResource(R.string.competition_use_both))
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f))
                                    Column(
                                        Modifier.width(hintW).fillMaxHeight(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp * s, Alignment.CenterVertically),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        com.jigar.me.ui.view.home.screens.activities.exercise.components.ExerciseHintBadges(30.dp * s, keypadOnly = true)
                                        CPHintPill(stringResource(R.string.competition_use_keypad))
                                    }
                                }
                                Box(Modifier.padding(start = 12.dp * s).fillMaxHeight(0.9f).align(Alignment.CenterVertically).width(keypadW), contentAlignment = Alignment.Center) {
                                    val disabled = phase != CPPhase.ANSWER
                                    if (isSet) {
                                        AbButton(stringResource(if (previewPart != null) R.string.grade_test_next_q else R.string.competition_done), tone = AbTone.Success, size = AbSize.Large, fillWidth = true, enabled = !disabled && (previewPart != null || CompetitionRules.shownAnswer(answerOnAbacus, abCalc.displayValue, typed) != null)) { confirm() }
                                    } else {
                                        L3Numpad(
                                            typedValue = if (phase == CPPhase.PRESENT) "" else typed,
                                            onDigit = { d -> if (!disabled && typed.length < CompetitionRules.maxTyped(questions)) { if (typed == "0") typed = ""; typed += d.toString(); fromAbacus = false; pushToAbacus() } },
                                            onDelete = { if (!disabled && typed.isNotEmpty()) { typed = typed.dropLast(1); fromAbacus = false; pushToAbacus() } },
                                            onConfirm = { confirm() },
                                            modifier = Modifier.fillMaxSize().alpha(if (disabled) 0.5f else 1f),
                                            confirmEnabled = !disabled && (typed.isNotEmpty() || previewPart != null),
                                            // how to answer is said beside the keypad, not in its answer box
                                            hint = null,
                                            followsDark = true,
                                            typedColor = typedInk,
                                            showDisplay = false,
                                        )
                                        if (disabled) Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { })
                                    }
                                }
                                // Keypad only: the hint and the keypad in the middle of the free room
                                if (!showAbacus) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                } }
            }
        }

        // ── overlays ──
        when (phase) {
            CPPhase.INTRO, CPPhase.STARTING -> GTPopup(tone = GTGold, onDismiss = null, widthFraction = 0.5f) { guard ->
                Text(stringResource(R.string.grade_test_part_of, partNumber, partsCount), style = abFixedStyle(24f * s), color = LocalAbColors.current.textPrimary)
                // a part already started on this phone (the app was closed): its clock kept running, so no "starts when you tap"
                val resumed = remember(partNumber) { previewPart == null && CompetitionOutbox.get(prefs, event.id, partNumber) != null }
                Text(stringResource(R.string.competition_part_info, 10, 3), style = abFixedStyle(15f * s, FontWeight.Bold), color = LocalAbColors.current.textSecondary)
                AbShrinkText(
                    stringResource(if (resumed) R.string.competition_resume_info else R.string.competition_intro_rules), abFixedStyle(13f * s, FontWeight.SemiBold), LocalAbColors.current.textSecondary,
                    Modifier.fillMaxWidth(), minScale = 0.7f, maxLines = 3, textAlign = TextAlign.Center,
                )
                // parts 2+: the paper is under way (owner 2026-12-28: no leaving), so no "Later" and it starts by itself in a minute
                val nextPart = !resumed && partNumber > 1
                if (nextPart) {
                    var left by remember(partNumber) { mutableStateOf(NEXT_PART_SECONDS) }
                    LaunchedEffect(partNumber) {
                        while (left > 0) { delay(1000); left -= 1 }
                        if (phase == CPPhase.INTRO) start()
                    }
                    Text(stringResource(R.string.competition_next_in, "0:%02d".format(left)), style = abFixedStyle(13f * s, FontWeight.Bold), color = GTBlue)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
                    if (!resumed && !nextPart) AbButton(stringResource(R.string.competition_later), Modifier.weight(1f), tone = AbTone.Ghost, size = AbSize.Medium, fillWidth = true, enabled = phase == CPPhase.INTRO) {
                        guard.run { onLeave() }
                    }
                    AbButton(
                        stringResource(when { phase == CPPhase.STARTING -> R.string.competition_starting; resumed -> R.string.competition_continue; else -> R.string.competition_start }), Modifier.weight(1f),
                        tone = AbTone.Primary, size = AbSize.Medium, fillWidth = true, enabled = phase == CPPhase.INTRO,
                    ) { guard.run { start() } }
                }
            }
            CPPhase.SENDING -> GTPopup(tone = GTBlue, onDismiss = null, widthFraction = 0.4f) { _ ->
                Text(stringResource(R.string.competition_sending), style = abFixedStyle(20f * s), color = LocalAbColors.current.textPrimary)
                androidx.compose.material3.CircularProgressIndicator(color = GTBlue)
            }
            CPPhase.SEND_FAILED -> GTPopup(tone = GTRed, onDismiss = null, widthFraction = 0.46f) { guard ->
                Text(stringResource(R.string.competition_send_failed), style = abFixedStyle(20f * s), color = LocalAbColors.current.textPrimary)
                AbShrinkText(
                    stringResource(R.string.competition_send_failed_info), abFixedStyle(13f * s, FontWeight.SemiBold), LocalAbColors.current.textSecondary,
                    Modifier.fillMaxWidth(), minScale = 0.7f, maxLines = 3, textAlign = TextAlign.Center,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
                    // the answers stay on the phone: the event page's "Send now", the notification, or the background send
                    AbButton(stringResource(R.string.competition_send_later), Modifier.weight(1f), tone = AbTone.Ghost, size = AbSize.Medium, fillWidth = true) {
                        guard.run { onLeave() }
                    }
                    AbButton(stringResource(R.string.competition_try_again), Modifier.weight(1f), tone = AbTone.Success, size = AbSize.Medium, fillWidth = true) {
                        guard.run { phase = CPPhase.ANSWER; send() }
                    }
                }
            }
            CPPhase.FAILED -> GTPopup(tone = GTRed, onDismiss = null, widthFraction = 0.42f) { guard ->
                AbShrinkText(stringResource(failText), abFixedStyle(19f * s), LocalAbColors.current.textPrimary, Modifier.fillMaxWidth(), minScale = 0.7f, maxLines = 3, textAlign = TextAlign.Center)
                AbButton(stringResource(R.string.competition_back), tone = AbTone.Primary, size = AbSize.Medium, fillWidth = true) { guard.run { onLeave() } }
            }
            else -> Unit
        }
        if (askLeave) {
            GTPopup(tone = GTRed, onDismiss = { askLeave = false }, widthFraction = 0.46f) { guard ->
                Text(stringResource(R.string.competition_leave_title), style = abFixedStyle(20f * s), color = LocalAbColors.current.textPrimary)
                AbShrinkText(
                    stringResource(R.string.competition_leave_info), abFixedStyle(13f * s, FontWeight.SemiBold), LocalAbColors.current.textSecondary,
                    Modifier.fillMaxWidth(), minScale = 0.7f, maxLines = 3, textAlign = TextAlign.Center,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
                    AbButton(stringResource(R.string.competition_stay), Modifier.weight(1f), tone = AbTone.Ghost, size = AbSize.Medium, fillWidth = true) { guard.run { askLeave = false } }
                    AbButton(stringResource(R.string.competition_leave), Modifier.weight(1f), tone = AbTone.Danger, size = AbSize.Medium, fillWidth = true) {
                        guard.run { askLeave = false; tts.stop(); leaveNow() }
                    }
                }
            }
        }
    }
}

/** The width the horizontal layout's top card needs for [q] in one row [cardH] tall (the sizes the card's content uses). */
/** The answer box's width as GTAnswerBox draws it with room for [chars] digits. */
/** The question card's header band height (dp, times the scale). */
private const val CP_CARD_HEADER = 28f

private fun cpBoxW(size: Float, chars: Int, s: Float) = maxOf(size * 2.4f, size * 0.64f * chars + 30f * s)

private fun cpRowWidth(q: CPQuestion?, cardH: Dp, s: Float, chars: Int = 0): Dp {
    if (q == null) return 300.dp * s
    val room = cardH.value - 30f * s - CP_CARD_HEADER * s  // card padding, rim and the header band
    val font = minOf(44f * s, room * 0.5f)
    val box = cpBoxW(font * 0.9f, chars, s)
    val pad = 24f * s + 16f + 40f * s
    fun digits(v: Int?) = kotlin.math.abs(v ?: 0).toString().length
    val w: Float = when {
        q.type == "read" || q.type == "set" || q.type == "listen" -> 300f * s
        q.type == "flash" -> font * 1.4f * 0.64f * (q.numbers.maxOf { digits(it) } + 1) + 200f * s
        q.type == "times" || q.type == "divide" -> font * 0.64f * "${q.values.getOrElse(0) { 0 }} × ${q.values.getOrElse(1) { 0 }} = ".length + box
        else -> {
            var total = 0f
            q.numbers.forEachIndexed { i, n ->
                if (i > 0) total += font * 0.9f
                total += when {
                    i == q.hide -> box
                    q.beadsRow == i -> room * 0.9f * (0.27f * maxOf(digits(n), 2) + 0.06f) + 8f
                    else -> font * 0.62f * digits(n)
                }
            }
            total += font * 0.9f + when {
                q.hide == null -> box
                q.beadsRow == -1 -> room * 0.9f * (0.27f * maxOf(digits(q.result), 2) + 0.06f) + 8f
                else -> font * 0.62f * digits(q.result)
            }
            total + 4f * s * (q.numbers.size * 2 + 2)
        }
    }
    return (w + pad).dp
}

private fun gtSafeClampDp(v: Dp, lo: Dp, hi: Dp): Dp = if (lo > hi) hi else v.coerceIn(lo, hi)

/**
 * The width the question card needs for [q] in a row [rowH] tall (the same sizes the card's content uses): the widest line
 * plus the card's padding (as the Grade Test's question card). The caller keeps it between a minimum and half the screen.
 */
private fun cpQuestionWidth(q: CPQuestion?, kind: GTKind, rowH: Dp, s: Float, chars: Int = 0): Dp {
    if (q == null) return 170.dp * s
    val room = rowH.value - 50f * s                       // card padding, rim and the kind label above the question
    val pad = 24f * s + 16f + 16f * s
    fun digits(v: Int?) = kotlin.math.abs(v ?: 0).toString().length
    val w: Float = when {
        q.type == "read" || q.type == "set" -> 200f * s
        q.type == "listen" -> 170f * s
        q.type == "flash" -> minOf(100f * s, room * 0.6f) * 0.64f * (q.numbers.maxOf { digits(it) } + 1)
        q.type == "times" || q.type == "divide" -> {
            val font = minOf(42f * s, room * 0.3f)
            font * 0.64f * ("${q.values.getOrElse(0) { 0 }} × ${q.values.getOrElse(1) { 0 }} = ${q.result ?: ""}".length)
        }
        q.hide != null || q.beadsRow != null -> {
            val font = minOf(40f * s, room * 0.26f)
            val pictureH = room * 0.62f
            var total = 0f
            q.numbers.forEachIndexed { i, n ->
                if (i > 0) total += font * 0.9f
                total += when {
                    i == q.hide -> cpBoxW(font * 0.9f, chars, s)
                    q.beadsRow == i -> pictureH * (0.27f * maxOf(digits(n), 2) + 0.06f) + 8f
                    else -> font * 0.62f * digits(n)
                }
            }
            total += font * 0.9f
            total += when {
                q.hide == null -> cpBoxW(font * 0.9f, chars, s)
                q.beadsRow == -1 -> pictureH * (0.27f * maxOf(digits(q.result), 2) + 0.06f) + 8f
                else -> font * 0.62f * digits(q.result)
            }
            // measured on the Xiaomi: the row draws about 80% of this sum (the box and digits are narrower than their font box)
            (total + 4f * s * (q.numbers.size * 2 + 2)) * 0.8f
        }
        else -> {
            val lineH = minOf(room / (q.numbers.size + 1.8f), 46f * s)
            val font = lineH * 0.84f
            // the column or the answer box under it (room for the longest answer), whichever is wider
            maxOf(font * 0.62f * (q.numbers.maxOf { digits(it) } + 1).coerceAtLeast(3) + font * 0.5f, cpBoxW(font * 0.92f, chars, s))
        }
    }
    return (w + pad).dp
}

/**
 * The question card in the part's colour (owner 2027-01-01: less plain): a header band in the part's colour with the question's
 * number and, on mixed-in questions, what to do ("Read the abacus"); the question below. The label never sits beside the
 * question, so a long one-row sum keeps the whole width.
 */
@Composable
private fun CPQuestionCard(q: CPQuestion?, kind: GTKind, presenting: Boolean, typed: String, flashText: String?, flashValue: Int?, modifier: Modifier, oneRow: Boolean = false, number: Int = 0) {
    val s = LocalAbScale.current.factor
    val gp = LocalGTPalette.current
    val style = kind.style()
    val accent = gp.accent(style.color)
    Column(
        modifier
            .background(lerp(gp.card, style.color, 0.5f), RoundedCornerShape(22.dp * s))
            .padding(bottom = 4.dp * s)
            .background(lerp(gp.card, style.color, 0.28f), RoundedCornerShape(22.dp * s))
            .padding(3.dp * s)
            .background(Brush.verticalGradient(listOf(gp.card, gp.wash(style.color, style.tint))), RoundedCornerShape(19.dp * s)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val label = q?.kindLabel
        Row(
            Modifier.fillMaxWidth().height(CP_CARD_HEADER.dp * s)
                .background(style.color, RoundedCornerShape(topStart = 19.dp * s, topEnd = 19.dp * s))
                .padding(horizontal = 8.dp * s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp * s),
        ) {
            if (number > 0) Box(Modifier.size(20.dp * s).background(Color.White, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                Text("$number", style = abFixedStyle(11.5f * s, FontWeight.ExtraBold, tabular = true), color = style.color, maxLines = 1)
            }
            if (label != null) AbShrinkText(stringResource(label), abFixedStyle(12.5f * s, FontWeight.Bold), Color.White, Modifier.weight(1f, fill = false), minScale = 0.6f, maxLines = 1)
        }
        Row(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp * s, vertical = 8.dp * s), verticalAlignment = Alignment.CenterVertically) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            val h = maxHeight
            if (q == null) return@BoxWithConstraints
            when {
                presenting && q.type == "listen" -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(minOf(80.dp * s, h * 0.45f)).background(style.color, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                        GTGlyph(minOf(48.dp * s, h * 0.28f), minOf(48.dp * s, h * 0.28f), 24f) { partGlyph(GTKind.LISTEN) }
                    }
                    Text(stringResource(R.string.grade_test_listen), style = abFixedStyle(20f * s, FontWeight.Bold), color = gp.ink2)
                }
                presenting -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    when {
                        flashText == null -> Text(stringResource(R.string.grade_test_watch), style = abFixedStyle(22f * s, FontWeight.Bold), color = gp.ink2, textAlign = TextAlign.Center)
                        flashText.isEmpty() -> Unit
                        q.flashBeads == true && flashValue != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                            if (flashValue < 0) Text("−", style = abFixedStyle(minOf(60f * s, h.value * 0.4f)), color = gp.ink)
                            CPAbacusPicture(abs(flashValue), h * 0.85f)
                        }
                        else -> Text(flashText, style = abFixedStyle(minOf(100f * s, h.value * 0.6f), tabular = true), color = gp.ink, maxLines = 1)
                    }
                }
                q.type == "flash" || q.type == "listen" -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
                    Text("?", style = abFixedStyle(minOf(40f * s, h.value * 0.25f)), color = gp.ink2)
                    GTAnswerBox(typed, false, false, "", minOf(44f * s, h.value * 0.26f), accent)
                }
                q.type == "read" -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp * s)) {
                    CPAbacusPicture(q.values.firstOrNull() ?: 0, h * 0.6f, zoom = 1.5f)
                    GTAnswerBox(typed, false, false, "", minOf(36f * s, h.value * 0.2f), accent)
                }
                q.type == "set" -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
                    // the number to show in a big tile in the part's colour (owner 2027-01-01: "Show 75" looked too plain)
                    Box(
                        Modifier.background(lerp(style.color, Color.Black, 0.18f), RoundedCornerShape(18.dp * s)).padding(bottom = 4.dp * s)
                            .background(style.color, RoundedCornerShape(18.dp * s)).padding(horizontal = 22.dp * s, vertical = 2.dp * s),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${q.values.firstOrNull() ?: 0}", style = abFixedStyle(minOf(52f * s, h.value * 0.36f), tabular = true), color = Color.White, maxLines = 1)
                    }
                    AbShrinkText(stringResource(R.string.competition_set_hint), abFixedStyle(13f * s, FontWeight.Bold), gp.ink2, Modifier.fillMaxWidth(), minScale = 0.6f, maxLines = 2, textAlign = TextAlign.Center)
                }
                q.type == "times" || q.type == "divide" ->
                    if (oneRow) CPFact(q, typed, minOf(44f * s, h.value * 0.5f), accent, inline = true)
                    else CPFact(q, typed, minOf(42f * s, h.value * 0.3f), accent)
                q.hide != null || q.beadsRow != null || (oneRow && q.type == "sum") -> CPEquation(q, typed, h, accent)
                else -> GTSumColumn(q.values, typed, false, false, "", h, accent)
            }
        }
        }
    }
}

/** "47 × 6 = [box]", or "? × 6 = 42" with the box in place of the missing number. */
@Composable
private fun CPFact(q: CPQuestion, typed: String, size: Float, accent: Color, inline: Boolean = false) {
    val s = LocalAbScale.current.factor
    val gp = LocalGTPalette.current
    val sign = if (q.type == "times") "×" else com.jigar.me.ui.view.ab.AbDivisionSign.show("÷")
    val v = q.values
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp * s)) {
            for (i in 0..1) {
                if (q.hide == i) GTAnswerBox(typed, false, false, "", size * 0.85f, accent)
                else Text("${v.getOrElse(i) { 0 }}", style = abFixedStyle(size, tabular = true), color = gp.ink, maxLines = 1)
                if (i == 0) Text(sign, style = abFixedStyle(size), color = gp.ink)
            }
            Text("=", style = abFixedStyle(size), color = gp.ink)
            if (q.hide != null) Text("${q.result ?: 0}", style = abFixedStyle(size, tabular = true), color = gp.ink, maxLines = 1)
            // the one-row (horizontal) layout: the answer box in the row
            else if (inline) GTAnswerBox(typed, false, false, "", size * 0.85f, accent)
        }
        if (q.hide == null && !inline) GTAnswerBox(typed, false, false, "", size * 0.95f, accent)
    }
}

/**
 * A sum with a missing number or one number drawn as an abacus, in one row as the Exam module shows its abacus questions
 * ("23 + [box] = 58", "[abacus] + 25 = [box]"): the numbers, the signs, the box, the abacus at a good size. The row shrinks to fit.
 */
@Composable
private fun CPEquation(q: CPQuestion, typed: String, room: Dp, accent: Color) {
    val s = LocalAbScale.current.factor
    val gp = LocalGTPalette.current
    // a short card (the horizontal layout's top row) gets bigger text for its height
    val short = room.value < 160f * s
    val font = if (short) minOf(44f * s, room.value * 0.5f) else minOf(40f * s, room.value * 0.26f)
    val pictureH = if (short) room * 0.9f else room * 0.62f
    CPFitCentered(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp * s)) {
            q.numbers.forEachIndexed { i, n ->
                if (i > 0) {
                    val minus = if (i == q.hide) q.hideMinus == true else (n ?: 0) < 0
                    Text(if (minus) "−" else "+", style = abFixedStyle(font), color = gp.ink)
                }
                when {
                    i == q.hide -> GTAnswerBox(typed, false, false, "", font * 0.9f, accent)
                    q.beadsRow == i -> CPAbacusPicture(abs(n ?: 0), pictureH)
                    else -> Text("${abs(n ?: 0)}", style = abFixedStyle(font, tabular = true), color = gp.ink, maxLines = 1)
                }
            }
            Text("=", style = abFixedStyle(font), color = gp.ink)
            when {
                q.hide != null && q.beadsRow == -1 -> CPAbacusPicture(q.result ?: 0, pictureH)
                q.hide != null -> Text("${q.result ?: 0}", style = abFixedStyle(font, tabular = true), color = gp.ink, maxLines = 1)
                else -> GTAnswerBox(typed, false, false, "", font * 0.9f, accent)
            }
        }
    }
}

/**
 * The abacus on its own white card (as the question card), so every bead colour shows on the yellow world (owner 2026-12-28),
 * with an optional heading ("Show your answer on the abacus").
 */
@Composable
private fun CPAbacusCard(title: String?, modifier: Modifier, content: @Composable () -> Unit) {
    val s = LocalAbScale.current.factor
    val gp = LocalGTPalette.current
    Column(
        modifier
            .background(lerp(gp.card, GTBlue, 0.35f), RoundedCornerShape(22.dp * s))
            .padding(bottom = 4.dp * s)
            .background(lerp(gp.card, GTBlue, 0.18f), RoundedCornerShape(22.dp * s))
            .padding(3.dp * s)
            .background(gp.card, RoundedCornerShape(19.dp * s))
            .padding(horizontal = 8.dp * s, vertical = 8.dp * s),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (title != null) {
            Box(Modifier.background(Color(0xFFEEF1FF), RoundedCornerShape(50)).padding(horizontal = 12.dp * s, vertical = 3.dp * s)) {
                AbShrinkText(title, abFixedStyle(13f * s), Color(0xFF2A3FB0), minScale = 0.6f, maxLines = 1)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

/** A small blue heading pill above the abacus ("Show your answer on the abacus"). */
@Composable
private fun CPHeading(text: String) {
    val s = LocalAbScale.current.factor
    Box(Modifier.padding(bottom = 4.dp * s).background(Color(0xFFEEF1FF), RoundedCornerShape(50)).padding(horizontal = 12.dp * s, vertical = 3.dp * s)) {
        AbShrinkText(text, abFixedStyle(13f * s), Color(0xFF2A3FB0), minScale = 0.6f, maxLines = 1)
    }
}

/** The "how to answer" line in the same pill as "Show your answer on the abacus" (owner 2026-12-28), up to two lines.
 *  The Both line's <b> marks (used by the Exercise-style hint) are dropped: one colour in the pill. */
@Composable
private fun CPHintPill(text: String) {
    val s = LocalAbScale.current.factor
    Box(Modifier.background(Color(0xFFEEF1FF), RoundedCornerShape(16.dp * s)).padding(horizontal = 12.dp * s, vertical = 5.dp * s)) {
        Text(text.replace("<b>", "").replace("</b>", ""), style = abFixedStyle(13f * s), color = Color(0xFF2A3FB0),
            textAlign = TextAlign.Center, maxLines = 3)
    }
}

/** Measures [content] at its natural size (no width limit), shrinks it to fit the space (never grows it) and centres it. */
@Composable
internal fun CPFitCentered(modifier: Modifier, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, modifier) { measurables, constraints ->
        val p = measurables.first().measure(androidx.compose.ui.unit.Constraints())
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val k = if (p.width > 0 && p.height > 0) minOf(1f, w.toFloat() / p.width, h.toFloat() / p.height) else 1f
        layout(w, h) {
            p.placeWithLayer((w - p.width) / 2, (h - p.height) / 2) {
                scaleX = k
                scaleY = k
            }
        }
    }
}

/** Our abacus (the Grade Test wood, toy frame) as a still picture of [value], [height] tall. */
@Composable
internal fun CPAbacusPicture(value: Int, height: Dp, zoom: Float = 1f) {
    val prefs = LocalPreferencesHelper.current
    val rods = maxOf(value.toString().length, 2)
    val calc = remember(value) { AbacusCalculations(rods).also { it.setAbacusValueFromString(value.toString()) } }
    // the box is as wide as the drawn abacus (its own width : height, from the canvas sizes, as iOS CPAbacusFit.natural) and a
    // small gap on each side, so it never touches the + or = and leaves no empty space (owner 2027-01-01: "space issue near abacus")
    // zoom > 1: the picture drawn bigger around its centre (Read the abacus, owner 2027-01-01: the canvas has its own largest size,
    // so a bigger box alone does not grow it)
    val context = LocalContext.current
    val ratio = remember(rods) {
        val d = com.jigar.me.ui.view.base.abacus_base.AbacusTheme.dimensionPreset(context, screenType = com.jigar.me.utils.AppConstants.AbacusScreen.screenTypeExam)
        val w = d.beadWidth * rods + d.rectLineWidth * 2 + d.columnSpaces * rods * 2 + (if (rods > 7) d.decimalSeparatorGap else 0.dp)
        val h = d.beadHeight * 7 + d.rectLineWidth * 2 + d.extraSpace * 2 + d.beamHeight
        w / h
    }
    Box(Modifier.padding(horizontal = 4.dp).height(height).width(height * ratio * zoom)) {
        // hugWidth: the canvas draws from its start edge and stretches into any width it is given, so it must keep its own width
        // to stay centred in the box (owner 2027-01-01: "space issue near abacus" in the answers, where pictures are smaller)
        com.jigar.me.ui.view.ab.AbFitToSpace(Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom }, hugWidth = true) {
            com.jigar.me.ui.view.base.abacus_base.components.abacus_canvas.AbacusWithDecimalCanvas(
                selectedTheme = com.jigar.me.ui.view.base.abacus_base.AbacusTheme.GRADE_TEST_WOOD,
                screenType = com.jigar.me.utils.AppConstants.AbacusScreen.screenTypeExam,
                isBeadSoundOn = false,
                isDisplayCurrentAbacusInput = false,
                abacusData = calc,
                numberOfColumns = rods,
                rodMovement = emptyList(),
                showDirectionHint = false,
                frameStyle = com.jigar.me.ui.view.ab.AbacusFrameStyle.Classic,
                hideRodNames = true,
                onRodMovementChange = {},
                onShowDirectionHintsChange = {},
                onShowHighlighterChange = {},
                onReset = {},
                onNext = {},
            )
        }
    }
}
