package com.jigar.me.ui.view.home.screens.competition

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.only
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.foundation.layout.offset
import kotlinx.coroutines.delay
import com.jigar.me.ui.view.ab.AbFitToSpace
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Timer
import com.revenuecat.purchases.awaitGetProducts
import com.revenuecat.purchases.awaitPurchase
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbFlowLayout
import com.jigar.me.ui.view.ab.AbPickChip
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AppDirection
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.abFixedStyle
import com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper
import com.jigar.me.ui.view.home.screens.grade_test.GTGold
import com.jigar.me.ui.view.home.screens.grade_test.GTBlue
import com.jigar.me.ui.view.home.screens.grade_test.GTPopup
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.home.screens.grade_test.GTGreen
import com.jigar.me.ui.view.home.screens.grade_test.GTHeader
import com.jigar.me.ui.view.home.screens.grade_test.GTInk
import com.jigar.me.ui.view.home.screens.grade_test.GTNamePopup
import com.jigar.me.ui.view.home.screens.grade_test.GTPaletteFor
import com.jigar.me.ui.view.home.screens.grade_test.GTScene
import com.jigar.me.ui.view.home.screens.grade_test.GradeTestContent
import com.jigar.me.ui.view.home.screens.grade_test.GradeTestStore
import com.jigar.me.ui.view.home.screens.grade_test.rememberTapGate
import com.jigar.me.ui.view.home.common_ui.dialogs.FreemiumLoginBottomSheet
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date

/** Where the championship screen is. */
internal sealed class CPScreen {
    object Event : CPScreen()
    object Join : CPScreen()
    data class Play(val part: Int) : CPScreen()
    object Done : CPScreen()
    /** [fromMine]: opened from My championships (Back goes there). */
    data class Result(val result: CPResult, val fromMine: Boolean = false) : CPScreen()
    data class Review(val result: CPResult, val fromMine: Boolean = false) : CPScreen()
    object Mine : CPScreen()
}

private val GTInkSoft = Color(0xFF5F64A0)
private val GoldDeep = Color(0xFFE0A800)

/**
 * The Vedaavi Abacus Championship from Home (route `Competition`), as iOS CompetitionView: the event page, join, the part player,
 * "all parts sent" and the result with the certificate follow each other without new routes, on the Grade Test's crown world.
 * Login is needed to join (one entry per login). [preview]: debug previews only.
 */
@Composable
fun CompetitionRoute(
    onBack: () -> Unit, preview: String? = null,
    /** The practice popup's modules (owner 2027-01-01): "practice", "exercise", "exam", "ccm", "anzan". */
    onOpenPractice: (String) -> Unit = {},
    /** Abacus Practice opens by the server's menu row; without it (not loaded yet) that tile is left out, as on Home. */
    practiceReady: Boolean = true,
) {
    val context = LocalContext.current
    val prefs = LocalPreferencesHelper.current
    val scope = rememberCoroutineScope()
    val gate = rememberTapGate()
    val s = LocalAbScale.current.factor
    val events by CompetitionStore.events.collectAsState()
    // test logins (owner 2026-12-31): "Preview paper" plays any category's real paper now, without joining; nothing is saved
    val canPreview by CompetitionStore.canPreview.collectAsState()
    var paperPreview by remember { mutableStateOf<List<CPPart>?>(null) }
    var pickPreview by remember { mutableStateOf(false) }
    val event = CompetitionStore.homeEvent(events)

    var screen by remember { mutableStateOf<CPScreen>(CPScreen.Event) }
    // no background music while the paper is played; it plays again when the paper ends or is left (owner 2026-12-31). As iOS.
    val playing = screen is CPScreen.Play
    androidx.compose.runtime.DisposableEffect(playing) {
        if (playing) com.jigar.me.ui.view.home.screens.home.interator.BackgroundMusicController.hold(true)
        onDispose { if (playing) com.jigar.me.ui.view.home.screens.home.interator.BackgroundMusicController.hold(false) }
    }
    var loading by remember { mutableStateOf(preview == null) }
    var showLogin by remember { mutableStateOf(false) }
    var showName by remember { mutableStateOf(false) }
    var childName by remember { mutableStateOf(GradeTestStore.childName(prefs)) }
    var age by remember { mutableStateOf<Int?>(null) }
    var paper by remember { mutableStateOf<String?>(null) }
    var joining by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    var showCertificate by remember { mutableStateOf(false) }
    var previewPart by remember { mutableStateOf<CPPart?>(null) }
    // a part whose answers are still on this phone (no internet when it ended): "Send now" for the parent (owner 2026-12-28)
    var pending by remember { mutableStateOf<CPPending?>(null) }
    var sendingNow by remember { mutableStateOf(false) }
    // "Before you start" (owner 2026-12-28): internet, volume, the child alone (the parent ticks), before part 1
    var rulesFor by remember { mutableStateOf<Int?>(null) }
    // a paid championship (owner 2027-01-01): the fee popup, the fee's store product, the plans sheet. As iOS.
    var showFee by remember { mutableStateOf(false) }
    var showPractice by remember { mutableStateOf(false) }   // the practice popup (owner 2027-01-01)
    var paying by remember { mutableStateOf(false) }
    var checkingPayment by remember { mutableStateOf(false) }
    var feeProduct by remember { mutableStateOf<com.revenuecat.purchases.models.StoreProduct?>(null) }
    var showPlans by remember { mutableStateOf(false) }
    val customerInfo by com.jigar.me.utils.RevenueCatHelper.customerInfoFlow.collectAsState()
    val premium = remember(customerInfo) { com.jigar.me.utils.RevenueCatHelper.isSubscribed }
    // My championships (owner 2026-12-29): the child's past championships with a result, kept for ever
    var past by remember { mutableStateOf<List<CPPastEvent>>(emptyList()) }
    LaunchedEffect(screen, event?.id) {
        // checked again every few seconds: a part left running (a closed app) becomes ready when its clock ends; answers sent
        // meanwhile by the background job -> the event is loaded again (the next part, or waiting)
        while (true) {
            val now = event?.let { if (preview == null) CompetitionOutbox.readyFor(prefs, it.id) else null }
            if (pending != null && now == null) CompetitionStore.refresh(context, prefs, force = true)
            pending = now
            delay(4_000)
        }
    }
    // the page changes by itself when the contest starts, ends or the results come (no need to go back and in again)
    LaunchedEffect(event?.id, event?.stage) {
        val e = event ?: return@LaunchedEffect
        if (preview != null) return@LaunchedEffect
        val next = listOf(e.registrationOpensAt, e.contestStartsAt, e.contestEndsAt, e.resultsAt)
            .map { CompetitionRules.isoMs(it) }.filter { it > System.currentTimeMillis() }.minOrNull() ?: return@LaunchedEffect
        delay((next - System.currentTimeMillis() + 2_000).coerceAtLeast(1_000))
        CompetitionStore.refresh(context, prefs, force = true)
    }
    // an error message hides by itself
    LaunchedEffect(error) { if (error != null) { delay(4_000); error = null } }

    fun sendNow(p: CPPending) {
        if (sendingNow) return
        sendingNow = true
        scope.launch {
            val r = CompetitionOutbox.send(context, prefs, p, tries = 3)
            sendingNow = false
            pending = CompetitionOutbox.readyFor(prefs, p.eventId)
            if (r is CPCall.Ok) {
                android.widget.Toast.makeText(context, context.getString(R.string.competition_sent_ok), android.widget.Toast.LENGTH_SHORT).show()
                CompetitionStore.refresh(context, prefs, force = true)
            } else if (r is CPCall.Err) {
                error = cpErrorText(r.code)
                if (CompetitionOutbox.keeps(r.code)) CompetitionOutbox.scheduleBackground(context)
            }
        }
    }

    fun reload() {
        // My championships loads at the same time as the event, so its button shows with the page (owner 2027-01-01). As iOS.
        scope.launch {
            if (CompetitionStore.isLoggedIn(prefs)) (CompetitionStore.mine(context) as? CPCall.Ok)?.let { past = it.value.events }
        }
        scope.launch {
            CompetitionStore.refresh(context, prefs, force = true)
            loading = false
        }
    }

    fun show(text: Int) {
        error = text
        scope.launch { kotlinx.coroutines.delay(3000); if (error == text) error = null }
    }

    /** Join on a paid championship not paid yet: a payment made before (the app closed before it was confirmed) is found
     *  first; else the fee popup. As iOS. */
    fun paidJoin(ev: CPEvent) {
        if (checkingPayment || paying) return
        checkingPayment = true
        scope.launch {
            val r = CompetitionStore.claimPayment(context, ev.id)
            checkingPayment = false
            if (r is CPCall.Ok) { reload(); if (age == null) age = ev.myEntry?.age; screen = CPScreen.Join } else showFee = true
        }
    }

    /** The store purchase of the fee, then the server confirms it with RevenueCat (the store can take a few seconds). */
    fun payEntry(ev: CPEvent) {
        val product = feeProduct ?: return
        val activity = context as? android.app.Activity ?: return
        if (paying) return
        paying = true
        scope.launch {
            try {
                val result = com.revenuecat.purchases.Purchases.sharedInstance.awaitPurchase(
                    com.revenuecat.purchases.PurchaseParams.Builder(activity, product).build()
                )
                com.jigar.me.utils.RevenueCatHelper.update(result.customerInfo)
            } catch (e: com.revenuecat.purchases.PurchasesException) {
                paying = false
                if (e.error.code != com.revenuecat.purchases.PurchasesErrorCode.PurchaseCancelledError) show(R.string.competition_err_other)
                return@launch
            }
            repeat(8) { attempt ->
                if (CompetitionStore.claimPayment(context, ev.id) is CPCall.Ok) {
                    paying = false
                    showFee = false
                    reload()
                    if (age == null) age = ev.myEntry?.age
                    screen = CPScreen.Join
                    return@launch
                }
                if (attempt < 7) kotlinx.coroutines.delay(2000)
            }
            // paid, not confirmed yet: it stays with this login, the next Join finds it
            paying = false
            showFee = false
            show(R.string.competition_fee_pending)
        }
    }

    // the fee's local price from the store, for a paid championship still to pay (owner 2027-01-01)
    LaunchedEffect(event?.id, event?.entryProduct, event?.needsPayment) {
        val ev = event ?: return@LaunchedEffect
        val id = ev.entryProduct
        // the sample screens load the real price too (only reads the store; a purchase there is never confirmed)
        if (!ev.needsPayment || id == null || feeProduct?.id == id) return@LaunchedEffect
        feeProduct = runCatching {
            com.revenuecat.purchases.Purchases.sharedInstance.awaitGetProducts(listOf(id), com.revenuecat.purchases.ProductType.INAPP).firstOrNull()
        }.getOrNull()
    }

    LaunchedEffect(Unit) {
        if (preview != null) {
            val parts = preview.split(':')
            when (parts[0]) {
                "competition-event" -> { CompetitionStore.previewGuest = parts.getOrNull(1) == "guest"; CompetitionStore.setPreview(listOf(CPSamples.event(parts.getOrNull(1) ?: "register"))) }
                "competition-join" -> { CompetitionStore.setPreview(listOf(CPSamples.event("register"))); childName = "Aarav"; age = 9; paper = "B"; screen = CPScreen.Join }
                "competition-play" -> { CPSamples.previewMode = parts.getOrNull(2) ?: "both"; CPSamples.previewLayout = parts.getOrNull(3) ?: "vertical"; CompetitionStore.setPreview(listOf(CPSamples.event("playing"))); previewPart = CPSamples.part(parts.getOrNull(1) ?: "visual"); screen = CPScreen.Play(1) }
                "competition-done" -> { CompetitionStore.setPreview(listOf(CPSamples.event("done"))); screen = CPScreen.Done }
                "competition-result" -> { CompetitionStore.setPreview(listOf(CPSamples.event("results"))); screen = CPScreen.Result(CPSamples.result(parts.getOrNull(1) ?: "champion")) }
                "competition-mine" -> { CompetitionStore.setPreview(if (parts.getOrNull(1) == "none") emptyList() else listOf(CPSamples.event("register"))); past = CPSamples.mine(); screen = CPScreen.Mine }
                "competition-review" -> { CompetitionStore.setPreview(listOf(CPSamples.event("results"))); screen = CPScreen.Review(CPSamples.result("excellent")) }
            }
        } else reload()
    }

    fun join(e: CPEvent) {
        val a = age ?: return
        val p = paper ?: return
        if (childName.isEmpty() || joining) return
        joining = true
        scope.launch {
            val r = CompetitionStore.join(context, e.id, childName, a, p)
            joining = false
            when (r) {
                is CPCall.Ok -> {
                    CompetitionStore.replace(r.value.event)
                    if (GradeTestStore.childName(prefs).isEmpty()) GradeTestStore.setChildName(prefs, childName)
                    screen = CPScreen.Event
                }
                is CPCall.Err -> { if (r.code == "already_joined") { reload(); screen = CPScreen.Event }; show(cpErrorText(r.code)) }
            }
        }
    }

    var opening by remember { mutableStateOf(false) }
    // the result is fetched as soon as the page shows "See your result", so the tap opens it at once (owner 2026-12-31: on a
    // slow phone internet the tap seemed to do nothing for up to 5 s)
    var readyResult by remember { mutableStateOf<Pair<String, CPResult>?>(null) }
    LaunchedEffect(event?.id, event?.stage, event?.myEntry != null) {
        val ev = event ?: return@LaunchedEffect
        if (preview != null || ev.stage != "results" || ev.myEntry == null || readyResult?.first == ev.id) return@LaunchedEffect
        (CompetitionStore.result(context, ev.id) as? CPCall.Ok)?.let { readyResult = ev.id to it.value }
    }
    fun openResult(eventId: String, fromMine: Boolean = false) {
        // the debug previews' made-up championships are not on the server: a made-up result
        if (preview != null) { screen = CPScreen.Result(CPSamples.result(if (eventId == "m2") "excellent" else if (eventId == "m3") "very_good" else "champion"), fromMine); return }
        readyResult?.takeIf { it.first == eventId }?.let { screen = CPScreen.Result(it.second, fromMine); return }
        if (opening) return
        opening = true
        scope.launch {
            val r = CompetitionStore.result(context, eventId)
            opening = false
            when (r) {
                is CPCall.Ok -> { readyResult = eventId to r.value; screen = CPScreen.Result(r.value, fromMine) }
                is CPCall.Err -> show(cpErrorText(r.code))
            }
        }
    }
    val openMine: (() -> Unit)? = if (past.isNotEmpty()) ({ gate.run { screen = CPScreen.Mine } }) else null

    GTPaletteFor(GradeTestContent.grade(10)) {
        Box(Modifier.fillMaxSize()) {
            GTScene(GradeTestContent.grade(10), decorate = false)
            val e = event
            // My championships and an old result open even when no championship is on now
            val needsEvent = screen.let { it == CPScreen.Event || it == CPScreen.Join || it is CPScreen.Play || it == CPScreen.Done }
            if (e == null && needsEvent) {
                BackHandler { gate.run(onBack) }
                Column(Modifier.fillMaxSize()) {
                    GTHeader(stringResource(R.string.competition_title), onBack = { gate.run(onBack) }, trailing = { openMine?.let { MineButton(it) } })
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (loading) CircularProgressIndicator(color = GoldDeep)
                        else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
                            CPTrophy(64f)
                            Text(stringResource(R.string.competition_none), style = abFixedStyle(17f * s), color = GTInk, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 30.dp * s))
                        }
                    }
                }
            } else if (e == null) {
                when (val sc = screen) {
                    CPScreen.Mine -> MineScreen(past = past, onBack = { screen = CPScreen.Event }, onOpen = { id -> gate.run { openResult(id, fromMine = true) } })
                    is CPScreen.Result -> {
                        BackHandler { screen = CPScreen.Mine }
                        ResultPage(sc.result, onBack = { gate.run { screen = CPScreen.Mine } }, onCertificate = { gate.run { showCertificate = true } },
                            onAnswers = { gate.run { screen = CPScreen.Review(sc.result, sc.fromMine) } })
                    }
                    is CPScreen.Review -> {
                        BackHandler { screen = CPScreen.Result(sc.result, sc.fromMine) }
                        CompetitionReviewPage(sc.result, onBack = { gate.run { screen = CPScreen.Result(sc.result, sc.fromMine) } })
                    }
                    else -> Unit
                }
            } else when (val sc = screen) {
                CPScreen.Event -> {
                    BackHandler { gate.run(onBack) }
                    EventPage(e, loading, openMine, opening, pending, sendingNow, onSendNow = { pending?.let { p -> gate.run { sendNow(p) } } }, onBack = { gate.run(onBack) },
                        feePrice = feeProduct?.price?.formatted, payingBusy = checkingPayment || paying, onPaidJoin = { gate.run { paidJoin(e) } },
                        premium = premium, onPractice = { gate.run { showPractice = true } },
                        onPreview = if (canPreview && preview == null) { { gate.run { pickPreview = true } } } else null,
                        onJoin = { gate.run { if (age == null) age = e.myEntry?.age; screen = CPScreen.Join } },
                        onLogin = { gate.run { showLogin = true } },
                        // part 1 not started yet on this phone: the "Before you start" check first; a paper under way goes straight on
                        onPlay = { n -> gate.run { if (n == 1 && preview == null && CompetitionOutbox.get(prefs, e.id, 1) == null) rulesFor = n else screen = CPScreen.Play(n) } },
                        onResult = { gate.run { openResult(e.id) } })
                }
                CPScreen.Join -> {
                    BackHandler { screen = CPScreen.Event }
                    JoinPage(e, childName, age, paper, joining,
                        onBack = { gate.run { screen = CPScreen.Event } },
                        onName = { gate.run { showName = true } },
                        onAge = { a ->
                            age = a
                            if (paper != null && !CompetitionRules.allowed(a, paper!!, e.ageGroups, e.papers)) paper = null
                            if (paper == null) paper = CompetitionRules.lowestPaper(a, e.ageGroups)?.takeIf { it in e.papers }
                        },
                        onPaper = { paper = it },
                        onJoin = { gate.run { join(e) } })
                }
                is CPScreen.Play -> androidx.compose.runtime.key(sc.part) {
                    CompetitionPlayer(
                        event = e, partNumber = sc.part, partsCount = CompetitionRules.partsCount(e.myEntry?.paper ?: "A"),
                        previewPart = paperPreview?.let { list -> list.getOrNull(sc.part - 1)?.copy(part = sc.part, partsCount = list.size) }
                            ?: previewPart?.copy(part = sc.part),
                        onLeave = { paperPreview = null; reload(); screen = CPScreen.Event },
                        onSent = { next ->
                            when {
                                next != null -> screen = CPScreen.Play(next)
                                // a test login's preview: back to the event page, nothing saved
                                paperPreview != null -> { paperPreview = null; screen = CPScreen.Event }
                                else -> { reload(); screen = CPScreen.Done }
                            }
                        },
                    )
                }
                CPScreen.Done -> {
                    BackHandler { gate.run(onBack) }
                    DonePage(e, childName.ifEmpty { e.myEntry?.childName.orEmpty() }) { gate.run(onBack) }
                }
                CPScreen.Mine -> MineScreen(past = past, onBack = { screen = CPScreen.Event }, onOpen = { id -> gate.run { openResult(id, fromMine = true) } })
                is CPScreen.Result -> {
                    val back = if (sc.fromMine) CPScreen.Mine else CPScreen.Event
                    BackHandler { screen = back }
                    ResultPage(sc.result, onBack = { gate.run { screen = back } }, onCertificate = { gate.run { showCertificate = true } },
                        onAnswers = { gate.run { screen = CPScreen.Review(sc.result, sc.fromMine) } })
                }
                is CPScreen.Review -> {
                    BackHandler { screen = CPScreen.Result(sc.result, sc.fromMine) }
                    CompetitionReviewPage(sc.result, onBack = { gate.run { screen = CPScreen.Result(sc.result, sc.fromMine) } })
                }
            }

            val ev = e
            if (pickPreview && ev != null) {
                PreviewPickPopup(ev.papers, onClose = { pickPreview = false }) { paperId ->
                    scope.launch {
                        when (val r = CompetitionStore.previewPaper(context, ev.id, paperId)) {
                            is CPCall.Ok -> if (r.value.parts.isNotEmpty()) { pickPreview = false; paperPreview = r.value.parts; screen = CPScreen.Play(1) }
                            is CPCall.Err -> show(cpErrorText(r.code))
                        }
                    }
                }
            }
            if (showPractice) {
                PracticePopup(practiceReady, onPick = { key -> gate.run { showPractice = false; onOpenPractice(key) } },
                    onClose = { showPractice = false })
            }
            if (showFee && ev != null) {
                EntryFeePopup(feeProduct?.price?.formatted, paying, onPay = { payEntry(ev) },
                    onPlans = { showFee = false; showPlans = true }, onClose = { if (!paying) showFee = false })
            }
            if (showPlans) {
                // the plans: practise before the championship; a Yearly or Lifetime plan also joins a paid one (owner 2027-01-01)
                com.jigar.me.ui.view.home.common_ui.dialogs.FreemiumPaywallBottomSheet(
                    paywallContext = com.jigar.me.ui.view.home.common_ui.dialogs.PaywallContext.CHAMPIONSHIP,
                    onSubscriptionActivated = {
                        showPlans = false
                        reload()
                        // a paid championship not joined yet: the join page (the server checks the new plan with RevenueCat)
                        if (ev != null && ev.isPaid && ev.myEntry == null && (ev.stage == "register" || ev.stage == "contest")) screen = CPScreen.Join
                    },
                    onDismiss = { showPlans = false },
                )
            }
            rulesFor?.let { n ->
                BeforeStartPopup(onClose = { rulesFor = null }, onStart = { rulesFor = null; screen = CPScreen.Play(n) })
            }
            if (showName) {
                GTNamePopup(initial = childName, onSave = { name -> childName = name.trim(); showName = false }, onClose = { showName = false })
            }
            val sc = screen
            if (showCertificate && sc is CPScreen.Result) {
                CompetitionCertificatePopup(sc.result, onClose = { showCertificate = false })
            }
            if (showLogin) {
                BackHandler { showLogin = false }
                FreemiumLoginBottomSheet(
                    showContinueWithoutSaving = false,
                    skipParentalGate = true,
                    onLoginSuccess = { showLogin = false; reload() },
                    onDismiss = { showLogin = false },
                )
            }
            error?.let { text ->
                Box(Modifier.fillMaxSize().padding(bottom = 16.dp * s), contentAlignment = Alignment.BottomCenter) {
                    Text(stringResource(text), style = abFixedStyle(14f * s), color = Color.White,
                        modifier = Modifier.background(Color(0xFFE53935), RoundedCornerShape(50)).clip(RoundedCornerShape(50)).clickable { error = null }.padding(horizontal = 16.dp * s, vertical = 8.dp * s))
                }
            }
        }
    }
}

// ── pages ──

@Composable
internal fun Frame(title: String, onBack: () -> Unit, trailing: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}, content: @Composable () -> Unit) {
    val s = LocalAbScale.current.factor
    Column(Modifier.fillMaxSize()) {
        GTHeader(title, onBack = onBack, trailing = trailing)
        AppDirection {
            Box(
                Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime))
                    .padding(start = com.jigar.me.data.local.data.DeviceInfo.screenHorizontalPadding(), end = 16.dp * s, top = 8.dp * s, bottom = 8.dp * s),
            ) { content() }
        }
    }
}

@Composable
private fun EventPage(e: CPEvent, loading: Boolean, onMine: (() -> Unit)?, openingResult: Boolean, pending: CPPending?, sendingNow: Boolean, onSendNow: () -> Unit, onBack: () -> Unit,
    feePrice: String? = null, payingBusy: Boolean = false, onPaidJoin: () -> Unit = {}, premium: Boolean = false, onPractice: () -> Unit = {},
    onPreview: (() -> Unit)? = null, onJoin: () -> Unit, onLogin: () -> Unit, onPlay: (Int) -> Unit, onResult: () -> Unit) {
    val s = LocalAbScale.current.factor
    val prefs = LocalPreferencesHelper.current
    val insets = WindowInsets.safeDrawing.exclude(WindowInsets.ime)
    // the top bar and the event on the left; on the right, from the top of the screen to the bottom, how it works, the terms and
    // the one action as one group in the middle (owner 2026-12-31). As iOS.
    AppDirection {
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            GTHeader(stringResource(R.string.competition_title), onBack = onBack, trailing = { onMine?.let { MineButton(it) } })
            Box(
                Modifier.fillMaxSize()
                    .windowInsetsPadding(insets.only(androidx.compose.foundation.layout.WindowInsetsSides.Start + androidx.compose.foundation.layout.WindowInsetsSides.Vertical))
                    .padding(start = com.jigar.me.data.local.data.DeviceInfo.screenHorizontalPadding(), top = 8.dp * s, bottom = 8.dp * s),
            ) {
            // left: the event, its dates (with times), the child's entry and the categories (owner 2026-12-28: "page looks empty").
            // Full width; the categories card takes the height that is left, so nothing is cut and nothing shrinks
            // (owner 2026-12-31). As iOS.
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
                    CPTrophy(52f)
                    Column {
                        // "Championship Dec 2026" (owner 2026-12-29); the certificate keeps the full event name
                        // close together (owner 2026-12-31: "too much space between title and sub title"). As iOS.
                        AbShrinkText(cpTitle(e.contestEndsAt), abFixedStyle(19f * s), GTInk, Modifier.cpTrim(19f * s), minScale = 0.6f, maxLines = 2)
                        Spacer(Modifier.height(3.dp * s))
                        // free ("Free · a certificate…") or paid (no "free") (owner 2027-01-01). As iOS.
                        Text(stringResource(when {
                            e.isPaid && e.isTrial -> R.string.competition_paid_trial
                            e.isPaid -> R.string.competition_paid
                            e.isTrial -> R.string.competition_free_trial
                            else -> R.string.competition_free
                        }), Modifier.cpTrim(12.5f * s),
                            style = abFixedStyle(12.5f * s, FontWeight.Bold), color = GoldDeep)
                    }
                }
                Stages(e)
                e.myEntry?.let { EntryChip(it) }
                Card(Modifier.fillMaxWidth().weight(1f)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.competition_categories), style = abFixedStyle(14f * s), color = GTInk)
                        Spacer(Modifier.weight(1f).widthIn(min = 4.dp * s))
                        // practise before the championship (owner 2027-01-01): a pill on the title line, until the child has played
                        if (e.myEntry?.finished != true && e.stage in listOf("soon", "register", "contest")) PracticePill(onPractice)
                    }
                    // the tiles as tall as their content (owner 2027-01-01: no empty space at their top and bottom), all the same
                    // height, centred in the card; a short phone shrinks the whole row a little
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        AbFitToSpace(Modifier.fillMaxWidth(), stretchWidth = true) {
                            Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp * s)) {
                                e.papers.forEach { p -> CategoryTile(p, picked = e.myEntry?.paper == p, Modifier.weight(1f).fillMaxHeight()) }
                            }
                        }
                    }
                }
            }
            }
        }
        // right: the cards keep their own size (owner 2026-12-28: "make it wrap") and shrink a little together only if the room
        // is short; the group sits in the middle of the full height (owner 2026-12-31)
        AbFitToSpace(
            Modifier.fillMaxHeight()
                // only the screen's end edge: the start edge's room (the camera cutout) is the left side's (owner 2026-12-31:
                // "lots of space in center between 2 sections")
                .windowInsetsPadding(insets.only(androidx.compose.foundation.layout.WindowInsetsSides.End + androidx.compose.foundation.layout.WindowInsetsSides.Vertical))
                .padding(start = 14.dp * s, end = 16.dp * s, top = 8.dp * s, bottom = 8.dp * s).width(310.dp * s),
            alignment = Alignment.Center,
        ) {
                    // wider (owner 2026-12-31: "right side content width increase"). As iOS.
                    Column(Modifier.width(310.dp * s), verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
                        Card(Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.competition_how_title), style = abFixedStyle(14.5f * s), color = GTInk)
                            listOf(R.string.competition_how_1, R.string.competition_how_2, R.string.competition_how_3, R.string.competition_how_4).forEachIndexed { i, id ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp * s)) {
                                    Text("${i + 1}.", style = tight(abFixedStyle(12f * s)), color = Color(0xFF3F5CE0))
                                    Text(stringResource(id), style = tight(abFixedStyle(12f * s, FontWeight.SemiBold)), color = GTInk)
                                }
                            }
                        }
                        // the terms before playing, while the paper is still to be done and nothing waits to be sent
                        if (pending == null && e.myEntry?.finished != true && (e.stage == "register" || e.stage == "contest" || e.stage == "soon")) RulesCard()
                val stage = e.stage
                val entry = e.myEntry
                val button = @Composable { text: String, tone: AbTone, action: () -> Unit ->
                    AbButton(text, Modifier.fillMaxWidth(), tone = tone, size = AbSize.Medium, fillWidth = true, shine = true) { action() }
                }
                when {
                    // answers still on this phone come first: the parent sends them (the next part needs them on the server)
                    pending != null -> PendingCard(pending, sendingNow, onSendNow)
                    loading -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = GoldDeep) }
                    entry != null && stage == "results" ->
                        // a spinner on the button while the result comes (owner 2026-12-31)
                        AbButton(stringResource(R.string.competition_see_result), Modifier.fillMaxWidth(), tone = AbTone.Success, size = AbSize.Medium,
                            fillWidth = true, shine = true, loading = openingResult) { onResult() }
                    // finished or left: only waiting now (owner 2026-12-28: once done, never again; waiting, then the result)
                    entry != null && entry.finished -> ResultsWait(e, leftEarly = entry.partsDone < CompetitionRules.partsCount(entry.paper))
                    entry != null && stage == "contest" -> button(
                        if (entry.partsDone == 0) stringResource(R.string.competition_play) else stringResource(R.string.competition_play_part, entry.partsDone + 1),
                        AbTone.Success,
                    ) { onPlay(entry.partsDone + 1) }
                    entry != null && stage == "register" -> Note(stringResource(R.string.competition_joined_wait, CPDates.dayTime(e.contestStartsAt)))
                    entry != null -> Note(stringResource(R.string.competition_over_wait, CPDates.day(e.resultsAt)))
                    stage == "soon" -> Note(stringResource(R.string.competition_opens_on, CPDates.day(e.registrationOpensAt)))
                    stage == "register" || stage == "contest" ->
                        if (!CompetitionStore.isLoggedIn(prefs)) button(stringResource(R.string.competition_login_to_join), AbTone.Primary) { onLogin() }
                        else if (!e.isPaid) button(stringResource(R.string.competition_join_free), AbTone.Success) { onJoin() }
                        // "Join · ₹29": the fee first (owner 2027-01-01)
                        else if (e.needsPayment) AbButton(feePrice?.let { stringResource(R.string.competition_join_price, it) } ?: stringResource(R.string.competition_join_now),
                            Modifier.fillMaxWidth(), tone = AbTone.Success, size = AbSize.Medium, fillWidth = true, shine = true, loading = payingBusy) { onPaidJoin() }
                        // a Yearly / Lifetime member, or the fee already paid
                        else button(stringResource(R.string.competition_join_now), AbTone.Success) { onJoin() }
                    else -> Note(stringResource(R.string.competition_missed))
                }
                // test logins only (owner 2026-12-31)
                onPreview?.let { AbButton(stringResource(R.string.competition_preview), Modifier.fillMaxWidth(), tone = AbTone.Ghost, size = AbSize.Small, fillWidth = true) { it() } }
                    }
        }
    }
    }
}

/** Test logins: pick the category whose paper to play as a preview (owner 2026-12-31). */
@Composable
private fun PreviewPickPopup(papers: List<String>, onClose: () -> Unit, onPick: (String) -> Unit) {
    val s = LocalAbScale.current.factor
    BackHandler { onClose() }
    GTPopup(tone = GTBlue, onDismiss = onClose, widthFraction = 0.6f) { guard ->
        Text(stringResource(R.string.competition_preview), style = abFixedStyle(21f * s), color = LocalAbColors.current.textPrimary)
        Text(stringResource(R.string.competition_preview_info), style = tight(abFixedStyle(13f * s, FontWeight.SemiBold)), color = GTInkSoft, textAlign = TextAlign.Center)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp * s)) {
            papers.forEach { p ->
                Column(
                    Modifier.weight(1f)
                        .background(Color(0xFFFAF8FF), RoundedCornerShape(12.dp * s)).border(1.dp, Color(0xFFE6E0F8), RoundedCornerShape(12.dp * s))
                        .clip(RoundedCornerShape(12.dp * s)).clickable { guard.run { onPick(p) } }
                        .padding(vertical = 8.dp * s),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp * s),
                ) {
                    CPCategoryBadge(p, 34.dp * s)
                    Text(stringResource(CompetitionRules.categoryName(p)), style = abFixedStyle(12.5f * s), color = GTInk, maxLines = 1)
                }
            }
        }
        AbButton(stringResource(R.string.competition_back), Modifier.fillMaxWidth(), tone = AbTone.Ghost, size = AbSize.Medium, fillWidth = true) { guard.run { onClose() } }
    }
}

/** Join a paid championship (owner 2027-01-01): pay the entry fee for this one, or see the plans (Yearly and Lifetime join
 *  without paying). [price]: the store's local price of the fee (null while it loads, or when the store has no such product). As iOS. */
@Composable
private fun EntryFeePopup(price: String?, paying: Boolean, onPay: () -> Unit, onPlans: () -> Unit, onClose: () -> Unit) {
    val s = LocalAbScale.current.factor
    BackHandler { onClose() }
    GTPopup(tone = GTGold, onDismiss = onClose, widthFraction = 0.56f) { guard ->
        androidx.compose.material3.Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(28.dp * s), tint = GoldDeep)
        Text(stringResource(R.string.competition_fee_title), Modifier.cpTrim(21f * s), style = abFixedStyle(21f * s), color = LocalAbColors.current.textPrimary)
        if (price != null) {
            Text(stringResource(R.string.competition_fee_info, price), style = tight(abFixedStyle(13.5f * s, FontWeight.SemiBold)), color = GTInkSoft, textAlign = TextAlign.Center)
            AbButton(stringResource(R.string.competition_fee_pay, price), Modifier.fillMaxWidth(), tone = AbTone.Success, size = AbSize.Medium, fillWidth = true,
                shine = true, loading = paying) { onPay() }
        } else {
            Text(stringResource(R.string.competition_fee_unavailable), style = tight(abFixedStyle(13f * s, FontWeight.SemiBold)), color = CPWarn, textAlign = TextAlign.Center)
        }
        // or: a yearly plan includes every championship
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp * s)) {
            Box(Modifier.weight(1f).height(1.dp).background(Color(0xFFDDD5F5)))
            Text(stringResource(R.string.competition_fee_or), style = abFixedStyle(12f * s), color = GTInkSoft)
            Box(Modifier.weight(1f).height(1.dp).background(Color(0xFFDDD5F5)))
        }
        Row(
            Modifier.fillMaxWidth().background(Color(0xFFFFF8E1), RoundedCornerShape(14.dp * s)).border(1.5.dp, GTGold, RoundedCornerShape(14.dp * s))
                .padding(10.dp * s),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp * s),
        ) {
            androidx.compose.material3.Icon(Icons.Rounded.Star, null, Modifier.size(20.dp * s), tint = GTGold)
            Text(stringResource(R.string.competition_fee_yearly), Modifier.weight(1f), style = tight(abFixedStyle(12.5f * s, FontWeight.Bold)), color = GTInk)
            AbButton(stringResource(R.string.competition_fee_see_plans), tone = AbTone.Primary, size = AbSize.Small) { guard.run { onPlans() } }
        }
        AbButton(stringResource(R.string.competition_back), Modifier.fillMaxWidth(), tone = AbTone.Ghost, size = AbSize.Small, fillWidth = true, enabled = !paying) { guard.run { onClose() } }
    }
}

/** "Practice before the championship" (owner 2027-01-01): a pill on the Categories title line. Opens the practice popup (the
 *  modules with the same kinds of questions), the same for every child (owner 2027-01-01: no plans straight from here). As iOS. */
@Composable
private fun PracticePill(onTap: () -> Unit) {
    val s = LocalAbScale.current.factor
    val tint = GTBlue
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.background(Color(0xFFEEF1FF), shape).border(1.2.dp, tint.copy(alpha = 0.55f), shape)
            .clip(shape).clickable { onTap() }.padding(start = 4.dp * s, end = 10.dp * s, top = 4.dp * s, bottom = 4.dp * s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp * s),
    ) {
        Box(Modifier.size(20.dp * s).background(tint, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
            androidx.compose.material3.Icon(Icons.Rounded.DirectionsRun, null, Modifier.size(12.dp * s), tint = Color.White)
        }
        Text(stringResource(R.string.competition_practice_title), style = abFixedStyle(12f * s), color = GTInk, maxLines = 1)
        androidx.compose.material3.Icon(Icons.Rounded.ChevronRight, null, Modifier.size(14.dp * s), tint = tint)
    }
}

/**
 * The practice popup (owner 2027-01-01): Abacus Practice (step by step, final answer, formal exam), Exercise, Exam, Custom
 * Challenge and Speed & Anzan, the modules with the same kinds of questions as the championship. Each opens as from Home, and
 * the module's own free / premium rules decide what the child can use there. Closed by the round X on the top corner (owner
 * 2027-01-01: "instead of back give close icon on top right as badge"). As iOS CPPracticePopup.
 */
@Composable
private fun PracticePopup(practiceReady: Boolean, onPick: (String) -> Unit, onClose: () -> Unit) {
    val s = LocalAbScale.current.factor
    BackHandler { onClose() }
    data class Item(val key: String, val kind: com.jigar.me.ui.view.ab.AbMenuKind?, val title: Int)
    val items = listOfNotNull(
        if (practiceReady) Item("practice", com.jigar.me.ui.view.ab.AbMenuKind.Practice, R.string.menu_practice_title) else null,
        Item("exercise", com.jigar.me.ui.view.ab.AbMenuKind.Exercise, R.string.menu_exercise_title),
        Item("exam", com.jigar.me.ui.view.ab.AbMenuKind.Exam, R.string.menu_exam_title),
        Item("ccm", com.jigar.me.ui.view.ab.AbMenuKind.Challenge, R.string.menu_challenge_title),
        Item("anzan", null, R.string.level_name_speed_anzan),
    )
    com.jigar.me.ui.view.ab.AbPopupLayer(onScrimTap = onClose) { layerW, layerH, shown ->
        Box(Modifier.heightIn(max = layerH * 0.68f).padding(top = 14.dp * s, end = 14.dp * s)) {
            com.jigar.me.ui.view.ab.AbFitToSpace(alignment = Alignment.Center) {
                Box {
                    com.jigar.me.ui.view.ab.AbPopupCard(
                        width = minOf(layerW * 0.72f, 660.dp * s), shown = shown, tone = GTBlue, lightBorderAlpha = 0.55f,
                        padding = 14.dp * s, verticalArrangement = Arrangement.spacedBy(8.dp * s), horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(R.string.competition_practice_title), Modifier.cpTrim(18f * s), style = abFixedStyle(18f * s),
                            color = LocalAbColors.current.textPrimary)
                        Text(stringResource(R.string.competition_practice_pick), style = tight(abFixedStyle(13f * s, FontWeight.SemiBold)),
                            color = GTInkSoft, textAlign = TextAlign.Center)
                        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
                            items.forEach { item ->
                                // Speed & Anzan has no Home tile: the colours of its Level 3 card and its ⚡
                                val light = item.kind?.light ?: Color(0xFFAB47BC)
                                val deep = item.kind?.deep ?: Color(0xFF6A1B9A)
                                val shape = RoundedCornerShape(16.dp * s)
                                Column(
                                    Modifier.weight(1f).fillMaxHeight().background(light.copy(alpha = 0.14f), shape).border(1.5.dp, deep.copy(alpha = 0.35f), shape)
                                        .clip(shape).clickable { onPick(item.key) }.padding(vertical = 7.dp * s, horizontal = 4.dp * s),
                                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp * s),
                                ) {
                                    Box(
                                        Modifier.size(48.dp * s).background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(light, deep)), androidx.compose.foundation.shape.CircleShape)
                                            .border(2.5.dp * s, Color.White.copy(alpha = 0.95f), androidx.compose.foundation.shape.CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (item.kind != null) com.jigar.me.ui.view.ab.AbMenuIcon(item.kind, Modifier.size(32.dp * s))
                                        else Text("⚡", style = abFixedStyle(22f * s))
                                    }
                                    Text(stringResource(item.title), style = tight(abFixedStyle(12f * s)), color = GTInk, textAlign = TextAlign.Center,
                                        maxLines = 2)
                                }
                            }
                        }
                    }
                    // close: a round X on the top-right corner, as a badge
                    com.jigar.me.ui.view.ab.AbIconButton(Icons.Rounded.Close, Modifier.align(Alignment.TopEnd).offset(x = 14.dp * s, y = (-14).dp * s),
                        tone = com.jigar.me.ui.view.ab.AbTone.Primary, sound = com.jigar.me.ui.view.ab.AbSound.Back) { onClose() }
                }
            }
        }
    }
}

/** The "play to the end" rule's colour: a warning, apart from the blue checks. As iOS `CPColor.warn`. */
private val CPWarn = Color(0xFFE5533D)

/** "Before you start" on the event page: the terms, each with its icon (owner 2026-12-28). */
@Composable
private fun RulesCard() {
    val s = LocalAbScale.current.factor
    // stands out from the other cards (owner 2026-12-31: "before you start card should be focusable"): warm, with a gold edge
    Column(
        Modifier.fillMaxWidth().background(Color(0xFFFFF8E1), RoundedCornerShape(16.dp * s)).border(2.dp, GTGold, RoundedCornerShape(16.dp * s))
            .padding(12.dp * s),
        verticalArrangement = Arrangement.spacedBy(5.dp * s),
    ) {
        Text(stringResource(R.string.competition_rules_title), style = abFixedStyle(14.5f * s), color = GTInk)
        listOf(
            Icons.Rounded.Wifi to R.string.competition_rule_internet,
            Icons.Rounded.VolumeUp to R.string.competition_rule_volume,
            Icons.Rounded.Face to R.string.competition_rule_alone,
            // once started, played to the end; leaving closes the paper (owner 2026-12-31)
            Icons.Rounded.Lock to R.string.competition_rule_end,
        ).forEach { (icon, text) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp * s)) {
                Box(Modifier.size(22.dp * s).background(if (icon == Icons.Rounded.Lock) CPWarn else GTBlue, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(13.dp * s), tint = Color.White)
                }
                AbShrinkText(stringResource(text), tight(abFixedStyle(12.5f * s, FontWeight.Bold)), GTInk, minScale = 0.6f, maxLines = 1)
            }
        }
        // the most important rule in full words on the page too (owner 2026-12-31: "show all the important things")
        Text(stringResource(R.string.competition_rule_end_info), Modifier.padding(start = 30.dp * s),
            style = tight(abFixedStyle(11f * s, FontWeight.Bold)), color = CPWarn)
    }
}

/** The internet works (a network that can reach the internet). */
private fun cpOnline(context: android.content.Context): Boolean {
    val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/** The media volume (what reads the Listen questions) is up. */
private fun cpVolumeOn(context: android.content.Context): Boolean {
    val am = context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
    return am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) > 0
}

/**
 * "Before you start" (owner 2026-12-28): the internet and the volume are checked live (Start waits for both), and the parent
 * confirms the child will do the paper alone. Once started, the paper is played to the end.
 */
@Composable
private fun BeforeStartPopup(onClose: () -> Unit, onStart: () -> Unit) {
    val s = LocalAbScale.current.factor
    val context = LocalContext.current
    var online by remember { mutableStateOf(cpOnline(context)) }
    var volume by remember { mutableStateOf(cpVolumeOn(context)) }
    var alone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { online = cpOnline(context); volume = cpVolumeOn(context); delay(800) } }
    BackHandler { onClose() }
    // big: most of the screen (owner 2026-12-31: "too small popup, there is lots of space"). As iOS.
    GTPopup(tone = GTGold, onDismiss = onClose, widthFraction = 0.74f, maxWidth = 680.dp, maxHeightFraction = 0.94f) { guard ->
        Text(stringResource(R.string.competition_rules_title), style = abFixedStyle(24f * s), color = LocalAbColors.current.textPrimary)
        @Composable
        fun rule(icon: androidx.compose.ui.graphics.vector.ImageVector, title: Int, info: Int, ok: Boolean?, problem: Int?, tone: Color = GTBlue) {
            // a failing check stands out in red: it is why Start is not on yet (owner 2026-12-31: "highlight it")
            val bad = ok == false
            Row(
                Modifier.fillMaxWidth()
                    .background(if (bad) Color(0xFFFFEBEE) else Color.Transparent, RoundedCornerShape(12.dp * s))
                    .border(1.5.dp, if (bad) Color(0xFFE53935) else Color.Transparent, RoundedCornerShape(12.dp * s))
                    .padding(horizontal = 8.dp * s, vertical = 5.dp * s),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp * s),
            ) {
                Box(Modifier.size(36.dp * s).background(tone, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(21.dp * s), tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    // the title and its line close together (owner 2026-12-31). As iOS.
                    AbShrinkText(stringResource(title), abFixedStyle(16f * s), GTInk, Modifier.cpTrim(16f * s), minScale = 0.6f, maxLines = 1)
                    Spacer(Modifier.height(4.dp * s))
                    Text(if (ok == false && problem != null) stringResource(problem) else stringResource(info), Modifier.cpTrim(13.5f * s),
                        style = tight(abFixedStyle(13.5f * s, FontWeight.SemiBold)), color = if (ok == false) Color(0xFFD32F2F) else GTInkSoft)
                }
                if (ok != null) Icon(if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel, null, Modifier.size(26.dp * s), tint = if (ok) GTGreen else Color(0xFFE53935))
            }
        }
        rule(Icons.Rounded.Wifi, R.string.competition_rule_internet, R.string.competition_rule_internet_info, online, R.string.competition_rule_no_internet)
        rule(Icons.Rounded.VolumeUp, R.string.competition_rule_volume, R.string.competition_rule_volume_info, volume, R.string.competition_rule_muted)
        rule(Icons.Rounded.Face, R.string.competition_rule_alone, R.string.competition_rule_alone_info, null, null)
        // owner 2026-12-31: say it before the start: no pause, and leaving closes the paper for good
        rule(Icons.Rounded.Lock, R.string.competition_rule_end, R.string.competition_rule_end_info, null, null, CPWarn)
        // the parent confirms (a tick, like a checkbox)
        Row(
            Modifier.fillMaxWidth().background(if (alone) Color(0xFFEAFAF3) else Color(0xFFF6F4FF), RoundedCornerShape(12.dp * s))
                .border(1.5.dp, if (alone) GTGreen else Color(0xFFDDD5F5), RoundedCornerShape(12.dp * s))
                .clip(RoundedCornerShape(12.dp * s)).clickable { alone = !alone }.padding(horizontal = 12.dp * s, vertical = 10.dp * s),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp * s),
        ) {
            Icon(if (alone) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, null, Modifier.size(26.dp * s), tint = if (alone) GTGreen else GTInkSoft)
            Text(stringResource(R.string.competition_rule_confirm), style = tight(abFixedStyle(14.5f * s, FontWeight.Bold)), color = GTInk)
        }
        // why Start is not on yet, one thing at a time (owner 2026-12-31: "not getting clear idea why the button is disabled")
        val missing = when {
            !online -> R.string.competition_rule_no_internet
            !volume -> R.string.competition_rule_muted
            !alone -> R.string.competition_rule_tick
            else -> null
        }
        if (missing != null) {
            Text(stringResource(missing), Modifier.fillMaxWidth().cpTrim(14f * s), style = abFixedStyle(14f * s, FontWeight.Bold),
                color = Color(0xFFD32F2F), textAlign = TextAlign.Center)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
            AbButton(stringResource(R.string.competition_back), Modifier.weight(1f), tone = AbTone.Ghost, size = AbSize.Medium, fillWidth = true) { guard.run { onClose() } }
            AbButton(stringResource(R.string.competition_play), Modifier.weight(1f), tone = AbTone.Success, size = AbSize.Medium, fillWidth = true,
                enabled = online && volume && alone) { guard.run { onStart() } }
        }
    }
}

/** One category on the event page: its icon, name and what is in it; [picked] = the child's category. */
@Composable
private fun CategoryTile(p: String, picked: Boolean, modifier: Modifier) {
    val s = LocalAbScale.current.factor
    Column(
        modifier.background(if (picked) Color(0xFFEEF1FF) else Color(0xFFFAF8FF), RoundedCornerShape(12.dp * s))
            .border(if (picked) 2.dp else 1.dp, if (picked) Color(0xFF3F5CE0) else Color(0xFFE6E0F8), RoundedCornerShape(12.dp * s))
            .padding(horizontal = 6.dp * s, vertical = 8.dp * s),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // the whole row shrinks a little on a short phone (the Categories card): never cut, never "…" (owner 2026-12-31)
        Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp * s, Alignment.CenterVertically)) {
            CPCategoryBadge(p, 38.dp * s)
            Text(stringResource(CompetitionRules.categoryName(p)), Modifier.cpTrim(13f * s), style = abFixedStyle(13f * s), color = GTInk, maxLines = 1)
            Text(stringResource(CompetitionRules.categoryInfo(p)), style = tight(abFixedStyle(10.5f * s, FontWeight.SemiBold)),
                color = GTInkSoft, textAlign = TextAlign.Center, minLines = 2)
        }
    }
}

/** The category's own round badge (owner 2026-12-28: "add icons for championship type"): a colour and an icon per category,
 *  growing from a sprout (Starter) to a crown (Master). As iOS `CPCategoryBadge`. */
@Composable
internal fun CPCategoryBadge(p: String, size: androidx.compose.ui.unit.Dp) {
    val (icon, tone) = when (p) {
        "A" -> Icons.Rounded.Spa to Color(0xFF2FBF71)
        "B" -> Icons.Rounded.Explore to Color(0xFF3F8CF0)
        "C" -> Icons.Rounded.Star to Color(0xFFFF9F1C)
        "D" -> Icons.Rounded.RocketLaunch to Color(0xFF8E5CF7)
        else -> Icons.Rounded.WorkspacePremium to Color(0xFFE5A100)
    }
    Box(
        Modifier.size(size).background(tone.copy(alpha = 0.55f).compositeOver(Color(0xFF5A4A2A)), CircleShape)
            .padding(bottom = size * 0.07f).background(tone, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(size * 0.56f), tint = Color.White)
    }
}

@Composable
private fun JoinPage(
    e: CPEvent, name: String, age: Int?, paper: String?, joining: Boolean,
    onBack: () -> Unit, onName: () -> Unit, onAge: (Int) -> Unit, onPaper: (String) -> Unit, onJoin: () -> Unit,
) {
    val s = LocalAbScale.current.factor
    Frame(stringResource(R.string.competition_join_title), onBack) {
      Column(Modifier.fillMaxSize()) {
        // the form in the middle of the room between the top bar and the Join button (owner 2026-12-30)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp * s)) {
            Column(Modifier.width(260.dp * s), verticalArrangement = Arrangement.spacedBy(8.dp * s)) {
                Text(stringResource(R.string.competition_child_name), style = abFixedStyle(13f * s), color = GTInk)
                Row(
                    Modifier.fillMaxWidth().height(40.dp * s).background(Color.White, RoundedCornerShape(12.dp * s))
                        .border(1.5.dp, Color(0xFFC9D2FF), RoundedCornerShape(12.dp * s)).clip(RoundedCornerShape(12.dp * s)).clickable { onName() }.padding(horizontal = 12.dp * s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AbShrinkText(name.ifEmpty { stringResource(R.string.competition_tap_name) }, abFixedStyle(16f * s), if (name.isEmpty()) GTInkSoft else GTInk, Modifier.weight(1f), minScale = 0.6f, maxLines = 1)
                }
                Text(stringResource(R.string.competition_age), style = abFixedStyle(13f * s), color = GTInk)
                AbFlowLayout(spacing = 5.dp * s, rowSpacing = 5.dp * s) {
                    CompetitionRules.AGES.forEach { a ->
                        AbPickChip(label = "$a", selected = age == a, minWidth = 34.dp * s) { onAge(a) }
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp * s)) {
                e.papers.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp * s)) {
                        row.forEach { p ->
                            val open = age?.let { CompetitionRules.allowed(it, p, e.ageGroups, e.papers) } ?: true
                            CategoryCard(p, open, paper == p, Modifier.weight(1f)) { if (open) onPaper(p) }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                // the age line keeps its room before an age is picked, so the centred form never jumps
                val g = age?.let { CompetitionRules.ageGroup(it, e.ageGroups) }
                Text(
                    if (g == null) " " else stringResource(R.string.competition_age_rule, stringResource(R.string.competition_age_group, CompetitionRules.ageGroupNumbers(g.id)), stringResource(CompetitionRules.categoryName(g.minPaper))),
                    style = abFixedStyle(11.5f * s, FontWeight.SemiBold), color = GTInkSoft,
                )
            }
        }
        }
        // the Join button small, at the bottom right (owner 2026-12-28)
        AbButton(
            stringResource(if (joining) R.string.competition_joining else R.string.competition_join),
            Modifier.align(Alignment.End).width(190.dp * s),
            tone = AbTone.Success, size = AbSize.Medium, fillWidth = true,
            enabled = !joining && name.isNotEmpty() && age != null && paper != null,
        ) { onJoin() }
      }
    }
}

@Composable
private fun CategoryCard(p: String, open: Boolean, picked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val s = LocalAbScale.current.factor
    Column(
        modifier.heightIn(min = 48.dp * s)
            .background(if (picked) Color(0xFFEEF1FF) else Color.White, RoundedCornerShape(12.dp * s))
            .border(if (picked) 2.dp else 1.dp, if (picked) Color(0xFF3F5CE0) else Color(0xFFC9D2FF), RoundedCornerShape(12.dp * s))
            .clip(RoundedCornerShape(12.dp * s)).clickable(enabled = open) { onClick() }
            .padding(horizontal = 10.dp * s, vertical = 6.dp * s)
            .then(if (open) Modifier else Modifier.background(Color.Transparent)),
    ) {
        val a = if (open) 1f else 0.45f
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.padding(end = 8.dp * s).alpha(a)) { CPCategoryBadge(p, 26.dp * s) }
            Text(stringResource(CompetitionRules.categoryName(p)), style = abFixedStyle(14f * s), color = GTInk.copy(alpha = a))
            if (!open) Icon(Icons.Rounded.Lock, null, Modifier.padding(start = 4.dp).size(12.dp * s), tint = GTInk.copy(alpha = a))
            Spacer(Modifier.weight(1f))
            if (picked) Icon(Icons.Rounded.CheckCircle, null, Modifier.size(16.dp * s), tint = Color(0xFF3F5CE0))
        }
        AbShrinkText(stringResource(CompetitionRules.categoryInfo(p)), abFixedStyle(11f * s, FontWeight.SemiBold), GTInkSoft.copy(alpha = a), minScale = 0.7f, maxLines = 2)
    }
}

/** Answers of a part still on this phone: what happened, and "Send now" (owner 2026-12-28: the parent can always send them). */
@Composable
private fun PendingCard(p: CPPending, sending: Boolean, onSend: () -> Unit) {
    val s = LocalAbScale.current.factor
    Column(
        Modifier.fillMaxWidth().background(Color(0xFFFFF1F0), RoundedCornerShape(14.dp * s)).border(1.5.dp, Color(0xFFFF8A80), RoundedCornerShape(14.dp * s))
            .padding(10.dp * s),
        verticalArrangement = Arrangement.spacedBy(6.dp * s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp * s)) {
            Icon(Icons.Rounded.CloudOff, null, Modifier.size(18.dp * s), tint = Color(0xFFD32F2F))
            AbShrinkText(stringResource(R.string.competition_pending_title), tight(abFixedStyle(14f * s)), Color(0xFFB71C1C), minScale = 0.6f, maxLines = 1)
        }
        Text(stringResource(R.string.competition_pending_info, p.part), style = abFixedStyle(11.5f * s, FontWeight.SemiBold), color = GTInkSoft)
        AbButton(stringResource(if (sending) R.string.competition_sending else R.string.competition_send_now), Modifier.fillMaxWidth(),
            tone = AbTone.Success, size = AbSize.Medium, fillWidth = true, enabled = !sending) { onSend() }
    }
}

/** "Wait for the results announcement", the date and time, and what they will see then (finished popup and event page). */
@Composable
private fun ResultsWhen(e: CPEvent) {
    val s = LocalAbScale.current.factor
    Row(
        Modifier.fillMaxWidth().background(Color(0xFFFFF8E1), RoundedCornerShape(14.dp * s)).border(1.5.dp, GTGold, RoundedCornerShape(14.dp * s))
            .padding(horizontal = 12.dp * s, vertical = 9.dp * s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp * s),
    ) {
        Box(Modifier.size(34.dp * s).background(GTGold, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Schedule, null, Modifier.size(20.dp * s), tint = Color.White)
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp * s)) {
            AbShrinkText(stringResource(R.string.competition_done_wait), tight(abFixedStyle(12.5f * s, FontWeight.Bold)), GoldDeep, minScale = 0.6f, maxLines = 1)
            AbShrinkText(CPDates.dayTime(e.resultsAt), tight(abFixedStyle(17f * s)), GTInk, minScale = 0.6f, maxLines = 1)
            Text(stringResource(R.string.competition_done_then), style = tight(abFixedStyle(11.5f * s, FontWeight.SemiBold)), color = GTInkSoft)
        }
    }
}

/** The event page once the child finished or left: the results box, and why the rest can't be played if they left. */
@Composable
private fun ResultsWait(e: CPEvent, leftEarly: Boolean) {
    val s = LocalAbScale.current.factor
    Column(verticalArrangement = Arrangement.spacedBy(6.dp * s)) {
        if (leftEarly) Text(stringResource(R.string.competition_done_left), style = tight(abFixedStyle(11.5f * s, FontWeight.SemiBold)), color = GTInkSoft)
        ResultsWhen(e)
    }
}

/**
 * The paper is finished (owner 2026-12-28: "make it with good UI and content; tell them to wait for the results announcement"):
 * well done, every part is safe with us, WHEN the results come (date and time) and what they will see then.
 */
@Composable
private fun DonePage(e: CPEvent, name: String, onHome: () -> Unit) {
    val s = LocalAbScale.current.factor
    val entry = e.myEntry
    val parts = CompetitionRules.partsCount(entry?.paper ?: "A")
    LaunchedEffect(Unit) { com.jigar.me.ui.jetpack.utils.AudioPlayerManager.playSoundSparkle() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AppDirection {
            Row(
                Modifier.fillMaxWidth(0.74f)
                    .background(Color(0x55E5A100), RoundedCornerShape(26.dp * s)).padding(bottom = 5.dp * s)
                    .background(Color.White, RoundedCornerShape(26.dp * s)).border(2.dp, Color(0xFFFFD970), RoundedCornerShape(26.dp * s))
                    .padding(horizontal = 22.dp * s, vertical = 18.dp * s),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp * s),
            ) {
                // a gold trophy with a green tick: finished and sent
                Box(Modifier.size(104.dp * s)) {
                    Box(
                        Modifier.fillMaxSize().background(Color(0xFFB07800), RoundedCornerShape(50)).padding(bottom = 6.dp * s)
                            .background(GoldDeep, RoundedCornerShape(50)).border(3.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(50)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(58.dp * s), tint = Color.White) }
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(34.dp * s).background(GTGreen, RoundedCornerShape(50)).border(2.5.dp, Color.White, RoundedCornerShape(50)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Check, null, Modifier.size(22.dp * s), tint = Color.White) }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp * s)) {
                    AbShrinkText(stringResource(R.string.competition_done_hello, name), tight(abFixedStyle(24f * s)), GTInk, minScale = 0.6f, maxLines = 1)
                    val leftEarly = entry != null && entry.partsDone < parts
                    Text(if (leftEarly) stringResource(R.string.competition_done_left) else stringResource(R.string.competition_done_saved, parts),
                        style = tight(abFixedStyle(13.5f * s, FontWeight.Bold)), color = GTInkSoft)
                    ResultsWhen(e)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        entry?.let {
                            Row(
                                Modifier.background(Color(0xFFF3F0FF), RoundedCornerShape(50)).padding(start = 4.dp * s, end = 10.dp * s, top = 3.dp * s, bottom = 3.dp * s),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp * s),
                            ) {
                                CPCategoryBadge(it.paper, 24.dp * s)
                                Text("${stringResource(CompetitionRules.categoryName(it.paper))} · ${stringResource(R.string.competition_age_group, CompetitionRules.ageGroupNumbers(it.ageGroup))}",
                                    style = abFixedStyle(12f * s, FontWeight.Bold), color = GTInk, maxLines = 1)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        AbButton(stringResource(R.string.competition_back_home), tone = AbTone.Primary, size = AbSize.Medium) { onHome() }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultPage(r: CPResult, onBack: () -> Unit, onCertificate: () -> Unit, onAnswers: () -> Unit) {
    val s = LocalAbScale.current.factor
    val context = LocalContext.current
    val bitmap = remember(r) { CPCertificatePainter.render(context, r, CPCertificatePainter.texts(context, r)) }
    val insets = WindowInsets.safeDrawing.exclude(WindowInsets.ime)
    // the top bar and the certificate on the left; on the right, from the top of the screen to the bottom, the result and the
    // buttons as one group in the middle (owner 2027-01-01), like the event page. As iOS.
    AppDirection {
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            GTHeader(stringResource(R.string.competition_result_title), onBack = onBack)
            Box(
                Modifier.fillMaxSize()
                    .windowInsetsPadding(insets.only(androidx.compose.foundation.layout.WindowInsetsSides.Start + androidx.compose.foundation.layout.WindowInsetsSides.Vertical))
                    .padding(start = com.jigar.me.data.local.data.DeviceInfo.screenHorizontalPadding(), top = 8.dp * s, bottom = 8.dp * s),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.foundation.Image(
                    bitmap = bitmap.asImageBitmap(), contentDescription = null,
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f).clickable { onCertificate() },
                )
            }
        }
        // the column shrinks to the height when the answers button is there too (never grows)
        AbFitToSpace(
            Modifier.fillMaxHeight()
                .windowInsetsPadding(insets.only(androidx.compose.foundation.layout.WindowInsetsSides.End + androidx.compose.foundation.layout.WindowInsetsSides.Vertical))
                .padding(start = 14.dp * s, end = 16.dp * s, top = 8.dp * s, bottom = 8.dp * s).width(250.dp * s),
            alignment = Alignment.Center,
        ) {
            Column(Modifier.width(250.dp * s), verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
                AwardCard(r)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
                    Tile(Icons.Rounded.CheckCircle, GTGreen, stringResource(R.string.competition_right), "${r.right} / ${r.total}", Modifier.weight(1f))
                    Tile(Icons.Rounded.Schedule, Color(0xFF3F5CE0), stringResource(R.string.competition_time), CPDates.timeText(context, r.timeMs), Modifier.weight(1f))
                }
                AbButton(stringResource(R.string.competition_certificate), tone = AbTone.Primary, size = AbSize.Medium, fillWidth = true) { onCertificate() }
                // the answer review (owner 2026-12-29); an older server sends none
                if (r.review.isNotEmpty()) AbButton(stringResource(R.string.competition_see_answers), tone = AbTone.Secondary, size = AbSize.Medium, fillWidth = true) { onAnswers() }
            }
        }
    }
    }
}

// ── small parts ──

@Composable
internal fun CPTrophy(size: Float) {
    val s = LocalAbScale.current.factor
    Box(Modifier.size((size * s).dp).background(GTGold, RoundedCornerShape((size * 0.3f * s).dp)).border(2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape((size * 0.3f * s).dp)), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.EmojiEvents, null, Modifier.size((size * 0.6f * s).dp), tint = Color.White)
    }
}

@Composable
private fun Card(modifier: Modifier, content: @Composable () -> Unit) {
    val s = LocalAbScale.current.factor
    Column(
        modifier.background(Color.White.copy(alpha = 0.96f), RoundedCornerShape(16.dp * s)).border(1.dp, Color(0xFFDDD5F5), RoundedCornerShape(16.dp * s)).padding(12.dp * s),
        verticalArrangement = Arrangement.spacedBy(5.dp * s),
    ) { content() }
}

@Composable
private fun Note(text: String) {
    val s = LocalAbScale.current.factor
    Row(
        Modifier.background(Color(0xFFFFF8E1), RoundedCornerShape(12.dp * s)).border(1.5.dp, GTGold, RoundedCornerShape(12.dp * s)).padding(horizontal = 12.dp * s, vertical = 8.dp * s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp * s),
    ) {
        Icon(Icons.Rounded.Schedule, null, Modifier.size(18.dp * s), tint = GoldDeep)
        Text(text, style = abFixedStyle(13.5f * s), color = GTInk)
    }
}

/** The award in its colour (as on the certificate): a trophy badge, the award, the rank in the group. */
@Composable
private fun AwardCard(r: CPResult) {
    val s = LocalAbScale.current.factor
    val (main, dark) = CPCertificatePainter.tone(r.award)
    val pale = lerpColor(Color.White, main, 0.12f)
    val shape = RoundedCornerShape(18.dp * s)
    Row(
        Modifier.fillMaxWidth()
            .background(main.copy(alpha = 0.35f), shape).padding(bottom = 4.dp * s)
            .background(pale, shape).border(2.dp, main.copy(alpha = 0.6f), shape).padding(12.dp * s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp * s),
    ) {
        Box(Modifier.size(52.dp * s).background(main, RoundedCornerShape(50)).border(2.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(28.dp * s), tint = Color.White)
        }
        // owner 2026-12-28: "title is only Champion?" -> which championship (its month) over the award; lines close together
        Column(verticalArrangement = Arrangement.spacedBy((-3).dp * s)) {
            AbShrinkText(cpTitle(r.event.contestEndsAt), tight(abFixedStyle(12.5f * s, FontWeight.Bold)), dark.copy(alpha = 0.8f), minScale = 0.6f, maxLines = 1)
            AbShrinkText(stringResource(CompetitionRules.award(r.award)), tight(abFixedStyle(21f * s)), dark, minScale = 0.6f, maxLines = 1)
            // under the award: a podium child's result name, then the rank (only sent at 75%+ right, owner 2026-12-30)
            val gradeText = r.grade?.takeIf { CompetitionRules.isPodium(r.award) }?.let { stringResource(CompetitionRules.award(it)) }
            val rankText = r.rank?.takeIf { r.award != null }?.let { "${stringResource(R.string.competition_rank)} · ${stringResource(R.string.competition_rank_of, it, r.groupSize)}" }
            val under = listOfNotNull(gradeText, rankText).joinToString(" · ")
            if (under.isNotEmpty()) {
                AbShrinkText(under, tight(abFixedStyle(13f * s, FontWeight.Bold)), GTInkSoft, minScale = 0.6f, maxLines = 1)
            }
        }
    }
}

/** A small coloured tile: an icon in a circle, the value big, the label under it. */
@Composable
private fun Tile(icon: androidx.compose.ui.graphics.vector.ImageVector, tone: Color, label: String, value: String, modifier: Modifier) {
    val s = LocalAbScale.current.factor
    val shape = RoundedCornerShape(16.dp * s)
    Column(
        modifier.background(tone.copy(alpha = 0.3f), shape).padding(bottom = 4.dp * s)
            .background(Color.White, shape).border(2.dp, tone.copy(alpha = 0.45f), shape).padding(vertical = 10.dp * s, horizontal = 6.dp * s),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Box(Modifier.padding(bottom = 4.dp * s).size(28.dp * s).background(tone, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(16.dp * s), tint = Color.White)
        }
        // the value and its label close together (owner 2026-12-28, again)
        AbShrinkText(value, tight(abFixedStyle(17f * s)), GTInk, minScale = 0.5f, maxLines = 1)
        AbShrinkText(label, tight(abFixedStyle(11f * s, FontWeight.Bold)), GTInkSoft, Modifier.offset(y = (-3).dp * s), minScale = 0.6f, maxLines = 1)
    }
}

private fun lerpColor(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)

/** Baloo's own line box is ~1.6x the text: lines close together (the card's rows, owner 2026-12-28 "too much space"). */
/**
 * One line of Baloo without the empty band above and below it (the font's line box is ~1.6x the text): a quarter of the size is
 * cut from the top and the bottom of the space it takes; the text is drawn as before. As iOS `cpTight`.
 */
private fun Modifier.cpTrim(sizeSp: Float) = this.layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val t = (sizeSp * 0.25f).sp.roundToPx()
    layout(p.width, (p.height - 2 * t).coerceAtLeast(0)) { p.place(0, -t) }
}

private fun tight(style: androidx.compose.ui.text.TextStyle) = style.copy(
    lineHeight = style.fontSize * 1.1f,
    lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
        androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
    ),
)

@Composable
private fun Stat(label: String, value: String) {
    val s = LocalAbScale.current.factor
    Row(
        Modifier.fillMaxWidth().height(40.dp * s).background(Color.White, RoundedCornerShape(12.dp * s)).border(1.dp, Color(0xFFDDD5F5), RoundedCornerShape(12.dp * s)).padding(horizontal = 12.dp * s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = abFixedStyle(14f * s, FontWeight.Bold), color = GTInkSoft)
        Spacer(Modifier.weight(1f))
        AbShrinkText(value, abFixedStyle(16f * s), GTInk, minScale = 0.6f, maxLines = 1)
    }
}

/** Join → Contest → Results, the current one in green. */
@Composable
private fun Stages(e: CPEvent) {
    val s = LocalAbScale.current.factor
    val stage = e.stage
    // with times: a one-day event (like a trial) would show only the same day three times
    val boxes = listOf(
        StageInfo(stringResource(R.string.competition_stage_join), Icons.Rounded.PersonAdd, stringResource(R.string.competition_until, CPDates.dayTime(e.contestEndsAt)), stage == "register" || stage == "soon"),
        // the contest's start and end on two lines (owner 2027-01-01)
        StageInfo(stringResource(R.string.competition_stage_contest), Icons.Rounded.Timer, CPDates.range(e.contestStartsAt, e.contestEndsAt).replace(" – ", " –\n"), stage == "contest"),
        StageInfo(stringResource(R.string.competition_stage_results), Icons.Rounded.EmojiEvents, CPDates.dayTime(e.resultsAt), stage == "results" || stage == "closed"),
    )
    // every date in full, the same size in all three boxes (owner 2026-12-31 / 2027-01-01): the biggest size at which all fit is
    // used; each box is as wide as its longest line needs; each box as tall as its own text, the three centred on one line.
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val sizes = listOf(12.5f, 12f, 11.5f, 11f, 10.5f, 10f, 9.5f, 9f, 8.5f, 8f)
    val labelStyle = abFixedStyle(10f * s)
    val valueStyles = sizes.associateWith { abFixedStyle(it * s) }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val gapPx = with(density) { (6.dp * s).toPx() }
        val padPx = with(density) { (8.dp * s).toPx() * 2 + 2.dp.toPx() * 2 }
        val iconPx = with(density) { (16.dp * s).toPx() }
        val available = constraints.maxWidth.toFloat()
        fun natural(b: StageInfo, size: Float): Float {
            val label = measurer.measure(b.title.uppercase(), labelStyle, maxLines = 1).size.width + iconPx
            val value = b.value.split("\n").maxOf { measurer.measure(it, valueStyles.getValue(size), maxLines = 1).size.width }.toFloat()
            return maxOf(label, value) + padPx
        }
        val size = sizes
            .firstOrNull { v -> boxes.sumOf { natural(it, v).toDouble() } + gapPx * (boxes.size - 1) <= available } ?: 8f
        val widths = boxes.map { natural(it, size) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp * s), verticalAlignment = Alignment.CenterVertically) {
            boxes.forEachIndexed { i, b -> StageBox(b.title, b.icon, b.value, b.now, size, Modifier.weight(widths[i])) }
        }
    }
}

private data class StageInfo(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val value: String, val now: Boolean)

@Composable
private fun StageBox(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, now: Boolean, valueSize: Float, modifier: Modifier) {
    val s = LocalAbScale.current.factor
    val labelInk = if (now) Color(0xFF1E9E6E) else GTInkSoft
    // a small icon before the label (owner 2026-12-31), the label and the date close together. As iOS.
    Column(
        modifier.background(if (now) Color(0xFFEAFAF3) else Color.White, RoundedCornerShape(12.dp * s))
            .border(if (now) 2.dp else 1.dp, if (now) GTGreen else Color(0xFFDDD5F5), RoundedCornerShape(12.dp * s))
            .padding(horizontal = 8.dp * s, vertical = 8.dp * s),
        verticalArrangement = Arrangement.spacedBy(4.dp * s, Alignment.CenterVertically),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp * s)) {
            Icon(icon, null, Modifier.size(12.dp * s), tint = labelInk)
            Text(title.uppercase(), Modifier.cpTrim(10f * s), style = abFixedStyle(10f * s), color = labelInk, maxLines = 1)
        }
        // the size already fits; the shrink only guards a rounding pixel. A contest range has its own two lines.
        if ("\n" in value) value.split("\n").forEach { line ->
            AbShrinkText(line, abFixedStyle(valueSize * s), GTInk, Modifier.cpTrim(valueSize * s), minScale = 0.9f, maxLines = 1)
        } else AbShrinkText(value, abFixedStyle(valueSize * s), GTInk, Modifier.cpTrim(valueSize * s), minScale = 0.9f, maxLines = 1)
    }
}

@Composable
private fun EntryChip(entry: CPEntry) {
    val s = LocalAbScale.current.factor
    val text = "${entry.childName} · ${stringResource(CompetitionRules.categoryName(entry.paper))} · ${stringResource(R.string.competition_age_group, CompetitionRules.ageGroupNumbers(entry.ageGroup))}"
    Row(
        Modifier.height(30.dp * s).background(Color.White, RoundedCornerShape(50)).border(1.5.dp, GTGreen.copy(alpha = 0.6f), RoundedCornerShape(50)).padding(horizontal = 10.dp * s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp * s),
    ) {
        Icon(Icons.Rounded.CheckCircle, null, Modifier.size(16.dp * s), tint = GTGreen)
        AbShrinkText(text, abFixedStyle(13f * s), GTInk, minScale = 0.6f, maxLines = 1)
    }
}

/** Dates in the app language. */
internal object CPDates {
    private fun format(iso: String, skeleton: String): String {
        val ms = CompetitionRules.isoMs(iso)
        if (ms == 0L) return ""
        val locale = java.util.Locale.getDefault()
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton)
        return SimpleDateFormat(pattern, locale).format(Date(ms))
    }

    fun dayShort(iso: String) = format(iso, "EEEdMMM")
    fun day(iso: String) = format(iso, "EEEEdMMMM")
    fun dayTime(iso: String) = format(iso, "EEEdMMMjjmm")
    fun time(iso: String) = format(iso, "jjmm")
    fun monthYear(iso: String) = format(iso, "MMMyyyy")
    /** "Mon, Dec 28, 7:00 PM – 9:00 PM" on one day, else both days with times. */
    fun range(start: String, end: String): String =
        if (dayShort(start) == dayShort(end)) "${dayTime(start)} – ${time(end)}" else "${dayTime(start)} – ${dayTime(end)}"
    fun full(iso: String) = format(iso, "dMMMMyyyy")

    fun timeText(context: android.content.Context, ms: Int): String {
        val secs = Math.round(ms / 1000.0).toInt()
        return if (secs >= 60) context.getString(R.string.competition_time_min_s, secs / 60, secs % 60) else context.getString(R.string.competition_time_s, secs)
    }
}

/** Made-up data for the debug previews (`--es ab_screen competition-…`), as iOS CPSamples. */
internal object CPSamples {
    /** `competition-play:<kind>:keypad|abacus|both`: how the made-up event answers. */
    var previewMode = "both"
    /** `competition-play:<kind>:<mode>:horizontal`: sums in one row at the top. */
    var previewLayout = "vertical"
    private val groups = listOf(CPAgeGroup("4-6", 4, 6, "A"), CPAgeGroup("7-8", 7, 8, "A"), CPAgeGroup("9-10", 9, 10, "B"), CPAgeGroup("11-14", 11, 14, "C"))
    private fun iso(ms: Long) = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(Date(ms))

    fun event(state: String): CPEvent {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        var entry: CPEntry? = CPEntry("Aarav", 9, "9-10", "B", 0, false)
        val stage: String
        var offset = 0L
        when (state) {
            "soon" -> { stage = "soon"; entry = null; offset = 10 * day }
            "register", "guest", "paid", "member" -> { stage = "register"; entry = null; offset = 5 * day }
            "joined" -> { stage = "register"; offset = 5 * day }
            "contest" -> { stage = "contest"; entry = CPEntry("Aarav", 9, "9-10", "B", 1, false); offset = -day }
            "playing" -> { stage = "contest"; offset = -day }
            "done" -> { stage = "contest"; entry = CPEntry("Aarav", 9, "9-10", "B", 4, true); offset = -day }
            else -> { stage = "results"; entry = CPEntry("Aarav", 9, "9-10", "B", 4, true, 38, 40, 552_000, 1, "champion"); offset = -8 * day }
        }
        val starts = now + offset
        return CPEvent("00000000-0000-4000-8000-000000000001", "Vedaavi Abacus Championship — January 2027", stage, true, previewMode, previewLayout, CompetitionRules.PAPERS,
            iso(starts - 10 * day), iso(starts), iso(starts + 2 * day + 8 * 3_600_000L), iso(starts + 5 * day), groups, entry,
            // debug: "paid" = a paid championship still to pay, "member" = paid, the child is a Yearly member. As iOS.
            entryType = if (state == "paid" || state == "member") "paid" else "free",
            entryProduct = if (state == "paid" || state == "member") "championship.entry.tier2" else null,
            entryAccess = when (state) { "paid" -> "pay"; "member" -> "member"; else -> "free" })
    }

    fun part(kind: String): CPPart {
        fun q(type: String, n: List<Int?>, hide: Int? = null, minus: Boolean? = null, result: Int? = null, beads: Any? = null, ms: Int? = null, fb: Boolean? = null) =
            CPQuestion(type, n, hide, minus, result, beads, ms, fb)
        var partKind = "visual"
        var mode = "shown"
        val first = when (kind) {
            "missing" -> q("sum", listOf(45, null, -13, 67, -39), hide = 1, minus = false, result = 88)
            "beads" -> q("sum", listOf(23, 15, 31), beads = 0.0)
            "missingbeads" -> q("sum", listOf(23, null), hide = 1, minus = false, result = 58, beads = 0.0)
            "read" -> q("read", listOf(46))
            "set" -> q("set", listOf(38))
            "times" -> { partKind = "muldiv"; mode = "none"; q("times", listOf(47, 6)) }
            "fact" -> { partKind = "muldiv"; mode = "none"; q("divide", listOf(96, null), hide = 1, result = 12) }
            "flash" -> { partKind = "flash"; mode = "head"; q("flash", listOf(7, 3, 9, 2, 6), ms = 900) }
            "flashbeads" -> { partKind = "flash"; mode = "head"; q("flash", listOf(3, 6, 2, 8, 4), ms = 900, fb = true) }
            "listen" -> { partKind = "listen"; mode = "head"; q("listen", listOf(25, 48, 13, 36, 52)) }
            "mental" -> { partKind = "mental"; mode = "head"; q("sum", listOf(34, 25, -18)) }
            else -> q("sum", listOf(45, 28, -13, 67, -39))
        }
        val rest = (1 until 10).map { i -> q("sum", listOf(10 + i, 20 + i, -(5 + i))) }
        val now = System.currentTimeMillis()
        return CPPart(1, 4, iso(now), iso(now + 102_000), iso(now), partKind, mode, 180, listOf(first) + rest)
    }

    fun mine() = listOf(
        CPPastEvent("m1", "Vedaavi Abacus Championship — January 2027", false, iso(System.currentTimeMillis() - 86_400_000L), iso(System.currentTimeMillis()),
            "Aarav Shah", "B", "9-10", 38, 40, 552_000, 1, "champion", "superstar"),
        CPPastEvent("m2", "Vedaavi Abacus Championship — December 2026", false, iso(System.currentTimeMillis() - 34L * 86_400_000L), iso(System.currentTimeMillis() - 33L * 86_400_000L),
            "Aarav Shah", "B", "9-10", 31, 40, 610_000, 4, "excellent", "excellent"),
        CPPastEvent("m3", "Vedaavi Abacus Championship — November 2026", false, iso(System.currentTimeMillis() - 64L * 86_400_000L), iso(System.currentTimeMillis() - 63L * 86_400_000L),
            "Aarav Shah", "A", "9-10", 22, 30, 480_000, null, "very_good", "very_good"),
    )

    fun result(award: String) = CPResult(
        CPResultEvent("x", "Vedaavi Abacus Championship — January 2027", true, iso(System.currentTimeMillis())),
        "Aarav Shah", "B", "9-10", 38, 40, 552_000, if (CompetitionRules.isPodium(award)) 1 else null, award,
        grade = if (CompetitionRules.isPodium(award)) "superstar" else award, groupSize = 24, parts = emptyList(),
        review = listOf("visual", "mental", "muldiv", "flash").mapIndexed { pi, kind ->
            val sample = when (kind) { "visual" -> listOf("plain", "missing", "beads", "read", "missingbeads", "set"); "muldiv" -> listOf("times", "fact"); else -> listOf("plain") }
            CPReviewPart(kind, "none", true, pi != 3, false, 0, 60_000, (0 until 10).map { i ->
                val q = part(sample[i % sample.size]).questions[0].let { if (kind == "mental" || kind == "flash") it.copy(type = if (kind == "flash") "flash" else "sum") else it }
                val right = (i + pi) % 4 != 1
                val answer = when {
                    q.hide != null && q.type == "sum" -> (q.result ?: 0) - q.numbers.filterNotNull().sum()
                    q.hide != null -> q.values[0] / (q.result ?: 1)
                    q.type == "times" -> q.values[0] * q.values[1]
                    q.type == "read" || q.type == "set" -> q.values[0]
                    else -> q.values.sum()
                }
                CPReviewQuestion(q.type, q.numbers, q.hide, q.hideMinus, q.result, q.beads, q.ms, q.flashBeads, answer,
                    given = when { pi == 3 -> null; right -> "$answer"; i % 3 == 0 -> null; else -> "${answer + 1}" }, right = pi != 3 && right)
            }).let { it.copy(right = it.questions.count { q -> q.right }) }
        },
    )
}
