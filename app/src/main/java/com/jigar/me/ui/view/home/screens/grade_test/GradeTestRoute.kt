package com.jigar.me.ui.view.home.screens.grade_test

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jigar.me.R
import com.jigar.me.data.pref.PreferencesHelper
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbParentalGate
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.abFixedStyle
import com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper
import com.jigar.me.ui.view.home.common_ui.dialogs.FreemiumLoginBottomSheet
import com.jigar.me.ui.view.home.common_ui.dialogs.FreemiumPaywallBottomSheet
import com.jigar.me.ui.view.home.common_ui.dialogs.PaywallContext
import com.jigar.me.ui.view.home.screens.home.viewmodels.HomeActivityViewModel
import com.jigar.me.utils.AppAnalytics
import com.jigar.me.utils.FreemiumManager
import com.jigar.me.utils.FreemiumWindow
import com.jigar.me.utils.extensions.findActivity

/** Where the Grade Test is. */
internal sealed class GTScreen {
    object Map : GTScreen()
    object Certificates : GTScreen()
    /** [countdown] true = the 3, 2, 1, Go! starts at once (Try again). */
    data class Start(val grade: Int, val countdown: Boolean = false) : GTScreen()
    data class Play(val grade: Int, val parts: List<GTPart>) : GTScreen()
    /** One part without a clock; [back] = the screen it came from (start or result). */
    data class Practice(val grade: Int, val partIndex: Int, val part: GTPart, val back: GTScreen) : GTScreen()
    data class Result(val grade: Int, val parts: List<GTPart>, val scores: List<GTScore>) : GTScreen()
}

/** Popups over the screen. */
internal sealed class GTOverlay {
    data class Paywall(val grade: Int) : GTOverlay()
    /** A guest taps a Premium grade: log in first (no grown-up question before it), then the paywall if needed. */
    data class Login(val grade: Int) : GTOverlay()
    /** The grown-up question, then the name popup, then (when [then] is set) that certificate. */
    data class Gate(val then: GTRecord?) : GTOverlay()
    data class Name(val then: GTRecord?) : GTOverlay()
    /** [previewName]: debug previews only, a sample name that is not saved. */
    data class Certificate(val record: GTRecord, val previewName: String? = null) : GTOverlay()
    data class PracticeDone(val right: Int, val total: Int) : GTOverlay()
    /** The ⓘ popup of the map. */
    object Info : GTOverlay()
}

/**
 * The Grade Test's state, kept by the navigation entry: coming back from a "Learn it" lesson shows the same result again.
 */
internal class GradeTestState : ViewModel() {
    var screen by mutableStateOf<GTScreen>(GTScreen.Map)
    var overlay by mutableStateOf<GTOverlay?>(null)
    var selected by mutableStateOf(0)
    var progress by mutableStateOf(GTProgress())
    var loaded = false
    var opened = false
    /** A push's grade / certificates (route values) applied once, not again after the screen is built anew. */
    var linkApplied = false
}

/** The Grade Test from Home (route `GradeTest`). */
@Composable
fun GradeTestRoute(
    homeActivityViewModel: HomeActivityViewModel,
    onBack: () -> Unit,
    onOpenLevel2Lesson: (Int) -> Unit,
    onOpenLevel2Home: () -> Unit,
    onOpenTimesTables: () -> Unit,
    /** From a push (2026-12-16): the grade the map opens on (0 = the child's next grade, as usual). */
    startGrade: Int = 0,
    /** From a push: the certificates list. */
    openCertificates: Boolean = false,
) {
    var isSubscribed by remember { mutableStateOf(homeActivityViewModel.isPurchasedForModule()) }
    LaunchedEffect(Unit) { homeActivityViewModel.isPurchasedFlow.collect { if (it) isSubscribed = true } }
    val state: GradeTestState = viewModel()
    if (!state.linkApplied) {
        state.linkApplied = true
        if (startGrade in 1..GradeTestContent.GRADES) state.selected = startGrade
        if (openCertificates) state.screen = GTScreen.Certificates
    }
    GradeTestFlow(
        state = state,
        isSubscribed = isSubscribed,
        onSubscribed = { isSubscribed = true },
        isLoggedIn = { homeActivityViewModel.isUserLoggedIn() },
        onLoggedIn = { homeActivityViewModel.refreshPurchaseState(); homeActivityViewModel.isPurchasedForModule() },
        onBack = onBack,
        onLearn = { link ->
            when (link) {
                is GTLearn.Level2 -> {
                    // the lesson itself when it is open for this child, else the lesson list (its own Premium locks)
                    val open = isSubscribed || (link.firstLesson <= 3 && !FreemiumWindow.hasEnded)
                    if (open) onOpenLevel2Lesson(link.firstLesson) else onOpenLevel2Home()
                }
                GTLearn.TimesTables -> onOpenTimesTables()
            }
        },
    )
}

/** The whole Grade Test flow: map, start, test, practice, result, certificates and their popups. */
@Composable
internal fun GradeTestFlow(
    state: GradeTestState,
    isSubscribed: Boolean,
    onSubscribed: () -> Unit,
    onBack: () -> Unit,
    onLearn: (GTLearn) -> Unit,
    isLoggedIn: () -> Boolean = { true },
    /** After a login from the Grade Test: refreshes the purchase state; true = the account has Premium. */
    onLoggedIn: () -> Boolean = { false },
) {
    // The app's Light / Dark choice from Settings (owner 2026-12-11: in Dark mode the Grade Test stayed light). Only the colours
    // are passed in, not the whole AbTheme, so the Grade Test's sizes and popups stay exactly as they were checked.
    val colors = if (com.jigar.me.ui.view.ab.AbThemeController.mode == com.jigar.me.ui.view.ab.AbThemeMode.Dark) {
        com.jigar.me.ui.view.ab.AbColors.Dark
    } else {
        com.jigar.me.ui.view.ab.AbColors.Light
    }
    androidx.compose.runtime.CompositionLocalProvider(com.jigar.me.ui.view.ab.LocalAbColors provides colors) {
        GradeTestFlowContent(state, isSubscribed, onSubscribed, onBack, onLearn, isLoggedIn, onLoggedIn)
    }
}

@Composable
private fun GradeTestFlowContent(
    state: GradeTestState,
    isSubscribed: Boolean,
    onSubscribed: () -> Unit,
    onBack: () -> Unit,
    onLearn: (GTLearn) -> Unit,
    isLoggedIn: () -> Boolean,
    onLoggedIn: () -> Boolean,
) {
    val prefs: PreferencesHelper = LocalPreferencesHelper.current
    val context = LocalContext.current
    val gate = rememberTapGate()
    if (!state.loaded) {
        state.loaded = true
        state.progress = GradeTestStore.load(prefs)
        if (state.selected == 0) state.selected = GradeTestContent.openingGrade(state.progress.highestPassed)
    }
    LaunchedEffect(Unit) {
        if (!state.opened) { state.opened = true; AppAnalytics.log(AppAnalytics.GRADE_TEST_OPEN) }
    }
    // a login (from here or anywhere) brought the child's passes back from the server: the map shows them now (release
    // review 2026-12-16: a child who passed on another phone saw the grades locked until reopening). As iOS.
    val restored by com.jigar.me.utils.progress.ProgressSyncManager.restored.collectAsState()
    LaunchedEffect(restored) { if (restored > 0) state.progress = GradeTestStore.load(prefs) }

    fun open(grade: Int) {
        when (FreemiumManager.gradeTestGate(grade, isSubscribed, isLoggedIn())) {
            FreemiumManager.GateResult.ALLOW -> state.screen = GTScreen.Start(grade)
            FreemiumManager.GateResult.REQUIRE_LOGIN, FreemiumManager.GateResult.REQUIRE_LOGIN_THEN_PAYWALL ->
                state.overlay = GTOverlay.Login(grade)
            else -> state.overlay = GTOverlay.Paywall(grade)
        }
    }

    fun startTest(grade: Int) {
        AppAnalytics.log(AppAnalytics.GRADE_TEST_START, "grade" to grade)
        state.screen = GTScreen.Play(grade, GradeTestContent.generate(grade, GradeTestContent.newSeed()))
    }

    fun practice(grade: Int, partIndex: Int, back: GTScreen) {
        AppAnalytics.log(AppAnalytics.GRADE_TEST_PRACTICE, "grade" to grade, "part" to GradeTestContent.grade(grade).parts[partIndex].kind.id)
        state.screen = GTScreen.Practice(grade, partIndex, GradeTestContent.practice(grade, partIndex, GradeTestContent.newSeed()), back)
    }

    /** The certificate of [record]: the grown-up question and the name first when the phone has no name yet. */
    fun certificate(record: GTRecord) {
        state.overlay = if (GradeTestStore.childName(prefs).isEmpty()) GTOverlay.Gate(record) else GTOverlay.Certificate(record)
    }

    Box(Modifier.fillMaxSize()) {
        when (val screen = state.screen) {
            GTScreen.Map -> {
                BackHandler { gate.run(onBack) }
                GradeTestMap(
                    progress = state.progress,
                    selected = state.selected,
                    onSelect = { state.selected = it },
                    onBack = { gate.run(onBack) },
                    onCertificates = { gate.run { state.screen = GTScreen.Certificates } },
                    onInfo = { gate.run { state.overlay = GTOverlay.Info } },
                    onAction = { n -> gate.run { open(n) } },
                    onLockedTap = { n ->
                        AppAnalytics.log(AppAnalytics.GRADE_TEST_LOCKED_TAP, "grade" to n)
                        state.selected = GradeTestContent.openingGrade(state.progress.highestPassed)
                    },
                )
            }
            GTScreen.Certificates -> {
                BackHandler { state.screen = GTScreen.Map }
                GradeTestCertificates(
                    progress = state.progress,
                    onBack = { gate.run { state.screen = GTScreen.Map } },
                    onOpen = { r -> gate.run { certificate(r) } },
                    onEditName = { gate.run { state.overlay = GTOverlay.Gate(null) } },
                )
            }
            is GTScreen.Start -> {
                BackHandler { state.screen = GTScreen.Map }
                var counting by remember(screen) { mutableStateOf(screen.countdown) }
                GradeTestStart(
                    gradeN = screen.grade,
                    onBack = { gate.run { state.screen = GTScreen.Map } },
                    onPractice = { gate.run { practice(screen.grade, 0, screen.copy(countdown = false)) } },
                    onGo = { gate.run { counting = true } },
                )
                if (counting) GTCountdown(GradeTestContent.grade(screen.grade)) { startTest(screen.grade) }
            }
            is GTScreen.Play -> GradeTestPlayer(
                gradeN = screen.grade,
                parts = screen.parts,
                practice = false,
                onQuit = { state.screen = GTScreen.Start(screen.grade) },
                onFinished = { answers, seconds ->
                    val scores = GradeTestStore.scores(screen.parts, answers)
                    state.progress = GradeTestStore.recordAttempt(prefs, screen.grade, screen.parts, answers, seconds)
                    val passed = GradeTestContent.isPass(scores)
                    AppAnalytics.log(
                        AppAnalytics.GRADE_TEST_FINISH,
                        "grade" to screen.grade, "pass" to passed, "right" to scores.sumOf { it.right }, "total" to scores.sumOf { it.total },
                    )
                    if (passed) state.selected = GradeTestContent.openingGrade(state.progress.highestPassed)
                    state.screen = GTScreen.Result(screen.grade, screen.parts, scores)
                },
            )
            is GTScreen.Practice -> GradeTestPlayer(
                gradeN = screen.grade,
                parts = listOf(screen.part),
                practice = true,
                onQuit = { state.screen = screen.back },
                onFinished = { answers, _ ->
                    val score = GradeTestStore.scores(listOf(screen.part), answers).first()
                    state.screen = screen.back
                    state.overlay = GTOverlay.PracticeDone(score.right, score.total)
                },
            )
            is GTScreen.Result -> GradeTestResult(
                gradeN = screen.grade,
                parts = screen.parts,
                scores = screen.scores,
                onCertificate = { state.progress.records[screen.grade]?.let { certificate(it) } },
                onBackToGrades = { state.screen = GTScreen.Map },
                onTryAgain = { state.screen = GTScreen.Start(screen.grade, countdown = true) },
                onPractise = { i -> practice(screen.grade, i, screen) },
                onLearn = onLearn,
            )
        }

        when (val o = state.overlay) {
            null -> Unit
            GTOverlay.Info -> {
                BackHandler { state.overlay = null }
                GTInfoDialog(onClose = { state.overlay = null })
            }
            is GTOverlay.Login -> {
                BackHandler { state.overlay = null }
                FreemiumLoginBottomSheet(
                    showContinueWithoutSaving = false,
                    skipParentalGate = true,
                    onLoginSuccess = {
                        if (onLoggedIn()) {
                            onSubscribed(); state.overlay = null; state.screen = GTScreen.Start(o.grade)
                        } else {
                            state.overlay = GTOverlay.Paywall(o.grade)
                        }
                    },
                    onDismiss = { state.overlay = null },
                )
            }
            is GTOverlay.Paywall -> {
                // The sheet has no Back of its own, so Back reached the map and left Grade Test; now it only closes the sheet (as on iOS).
                BackHandler { state.overlay = null }
                // Premium found a moment after a login (the store answers late): the test opens
                LaunchedEffect(isSubscribed) { if (isSubscribed) { state.overlay = null; state.screen = GTScreen.Start(o.grade) } }
                FreemiumPaywallBottomSheet(
                    paywallContext = PaywallContext.GRADE_TEST,
                    onSubscriptionActivated = { onSubscribed(); state.overlay = null; state.screen = GTScreen.Start(o.grade) },
                    onDismiss = { state.overlay = null },
                )
            }
            is GTOverlay.Gate -> AbParentalGate(
                onSuccess = { state.overlay = GTOverlay.Name(o.then) },
                onClose = { state.overlay = null },
            )
            is GTOverlay.Name -> GTNamePopup(
                initial = GradeTestStore.childName(prefs),
                onSave = { name ->
                    GradeTestStore.setChildName(prefs, name)
                    AppAnalytics.log(AppAnalytics.GRADE_TEST_NAME_SET)
                    state.overlay = o.then?.let { GTOverlay.Certificate(it) }
                },
                onClose = { state.overlay = null },
            )
            is GTOverlay.Certificate -> {
                val certName = GradeTestStore.childName(prefs).ifEmpty { o.previewName.orEmpty() }
                val shareText = GradeTestContent.shareText(
                    certName, gradeLabel(o.record.grade),
                    stringResource(R.string.grade_test_share_text), stringResource(R.string.grade_test_share_text_me),
                )
                GTCertificatePopup(
                    record = o.record,
                    name = certName,
                    onShare = { bitmap ->
                        AppAnalytics.log(AppAnalytics.GRADE_TEST_CERTIFICATE_SHARE, "grade" to o.record.grade)
                        context.findActivity()?.let { GTCertificatePainter.share(it, bitmap, o.record.grade, shareText) }
                    },
                    onSave = { bitmap ->
                        AppAnalytics.log(AppAnalytics.GRADE_TEST_CERTIFICATE_SAVE, "grade" to o.record.grade)
                        val saved = GTCertificatePainter.saveToPhotos(context, bitmap, o.record.grade)
                        if (saved) Toast.makeText(context, context.getString(R.string.grade_test_saved), Toast.LENGTH_SHORT).show()
                        // below Android 10 (or if the gallery refused): the share sheet, where "Save to gallery" apps are
                        else context.findActivity()?.let { GTCertificatePainter.share(it, bitmap, o.record.grade, shareText) }
                        saved
                    },
                    onClose = { state.overlay = null },
                )
            }
            is GTOverlay.PracticeDone -> {
                val s = LocalAbScale.current.factor
                GTPopup(tone = GTBlue, onDismiss = { state.overlay = null }, widthFraction = 0.42f) { guard ->
                    GTStarsRow(GradeTestContent.stars(o.right, o.total, GradeTestContent.partPassed(GTScore(o.right, o.total))), 30f * s)
                    AbShrinkText(
                        stringResource(R.string.grade_test_practice_done, o.right, o.total), abFixedStyle(20f * s), com.jigar.me.ui.view.ab.LocalAbColors.current.textPrimary,
                        Modifier.fillMaxWidth(), minScale = 0.6f, maxLines = 2, textAlign = TextAlign.Center,
                    )
                    AbButton(stringResource(R.string.close), tone = AbTone.Success, size = AbSize.Medium, fillWidth = true) { guard.run { state.overlay = null } }
                }
            }
        }
    }
}

/**
 * Debug previews (`--es ab_screen <name>`): `gradetest` (the map), `gradetest-start:N`, `gradetest-play:N`,
 * `gradetest-result:N:pass|fail`, `gradetest-cert:N` (the certificate popup with a sample name when none is set),
 * `gradetest-certs` (My certificates), `gradetest-name` (the child's-name popup over My certificates, as iOS).
 */
object GradeTestPreviews {
    fun handles(name: String): Boolean = name == "gradetest" || name.startsWith("gradetest-")

    @Composable
    fun Render(name: String) {
        val state: GradeTestState = viewModel()
        val prefs = LocalPreferencesHelper.current
        val parts = name.split(':')
        val n = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, GradeTestContent.GRADES) ?: 1
        remember(name) {
            state.progress = GradeTestStore.load(prefs)
            state.loaded = true
            state.opened = true
            state.selected = GradeTestContent.openingGrade(state.progress.highestPassed)
            when (parts[0]) {
                "gradetest-start" -> state.screen = GTScreen.Start(n)
                "gradetest-play" -> state.screen = GTScreen.Play(n, GradeTestContent.generate(n, GradeTestContent.newSeed()))
                "gradetest-result" -> {
                    val pass = parts.getOrNull(2) != "fail"
                    val ps = GradeTestContent.generate(n, 7)
                    val scores = ps.mapIndexed { i, p -> GTScore(if (pass) p.questions.size - (i % 2) else if (i == 0) 6 else 9, p.questions.size) }
                    state.screen = GTScreen.Result(n, ps, scores)
                }
                "gradetest-cert" -> {
                    val total = GradeTestContent.grade(n).parts.size * GradeTestContent.QUESTIONS_PER_PART
                    val record = state.progress.records[n] ?: GTRecord(n, total - 1, total, 2, System.currentTimeMillis())
                    state.screen = GTScreen.Certificates
                    state.overlay = GTOverlay.Certificate(record, previewName = "Aarav Patel")
                }
                "gradetest-certs" -> state.screen = GTScreen.Certificates
                "gradetest-info" -> state.overlay = GTOverlay.Info
                "gradetest-name" -> {
                    state.screen = GTScreen.Certificates
                    state.overlay = GTOverlay.Name(null)
                }
            }
            0
        }
        GradeTestFlow(state, isSubscribed = true, onSubscribed = {}, onBack = {}, onLearn = {})
    }
}
