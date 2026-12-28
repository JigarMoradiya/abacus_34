package com.jigar.me.ui.view.home.screens.competition

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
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
    data class Result(val result: CPResult) : CPScreen()
}

private val GTInkSoft = Color(0xFF5F64A0)
private val GoldDeep = Color(0xFFE0A800)

/**
 * The Vedaavi Abacus Championship from Home (route `Competition`), as iOS CompetitionView: the event page, join, the part player,
 * "all parts sent" and the result with the certificate follow each other without new routes, on the Grade Test's crown world.
 * Login is needed to join (one entry per login). [preview]: debug previews only.
 */
@Composable
fun CompetitionRoute(onBack: () -> Unit, preview: String? = null) {
    val context = LocalContext.current
    val prefs = LocalPreferencesHelper.current
    val scope = rememberCoroutineScope()
    val gate = rememberTapGate()
    val s = LocalAbScale.current.factor
    val events by CompetitionStore.events.collectAsState()
    val event = CompetitionStore.homeEvent(events)

    var screen by remember { mutableStateOf<CPScreen>(CPScreen.Event) }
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

    fun reload() {
        scope.launch {
            CompetitionStore.refresh(context, prefs, force = true)
            loading = false
        }
    }

    fun show(text: Int) {
        error = text
        scope.launch { kotlinx.coroutines.delay(3000); if (error == text) error = null }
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

    fun openResult(e: CPEvent) {
        scope.launch {
            when (val r = CompetitionStore.result(context, e.id)) {
                is CPCall.Ok -> screen = CPScreen.Result(r.value)
                is CPCall.Err -> show(cpErrorText(r.code))
            }
        }
    }

    GTPaletteFor(GradeTestContent.grade(10)) {
        Box(Modifier.fillMaxSize()) {
            GTScene(GradeTestContent.grade(10), decorate = false)
            val e = event
            if (e == null) {
                BackHandler { gate.run(onBack) }
                Column(Modifier.fillMaxSize()) {
                    GTHeader(stringResource(R.string.competition_title), onBack = { gate.run(onBack) })
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (loading) CircularProgressIndicator(color = GoldDeep)
                        else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
                            CPTrophy(64f)
                            Text(stringResource(R.string.competition_none), style = abFixedStyle(17f * s), color = GTInk, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 30.dp * s))
                        }
                    }
                }
            } else when (val sc = screen) {
                CPScreen.Event -> {
                    BackHandler { gate.run(onBack) }
                    EventPage(e, loading, onBack = { gate.run(onBack) },
                        onJoin = { gate.run { if (age == null) age = e.myEntry?.age; screen = CPScreen.Join } },
                        onLogin = { gate.run { showLogin = true } },
                        onPlay = { n -> gate.run { screen = CPScreen.Play(n) } },
                        onResult = { gate.run { openResult(e) } })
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
                        previewPart = previewPart?.copy(part = sc.part),
                        onLeave = { reload(); screen = CPScreen.Event },
                        onSent = { next -> if (next != null) screen = CPScreen.Play(next) else { reload(); screen = CPScreen.Done } },
                    )
                }
                CPScreen.Done -> {
                    BackHandler { gate.run(onBack) }
                    DonePage(e, childName.ifEmpty { e.myEntry?.childName.orEmpty() }) { gate.run(onBack) }
                }
                is CPScreen.Result -> {
                    BackHandler { screen = CPScreen.Event }
                    ResultPage(sc.result, onBack = { gate.run { screen = CPScreen.Event } }, onCertificate = { gate.run { showCertificate = true } })
                }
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
                        modifier = Modifier.background(Color(0xFFE53935), RoundedCornerShape(50)).clickable { error = null }.padding(horizontal = 16.dp * s, vertical = 8.dp * s))
                }
            }
        }
    }
}

// ── pages ──

@Composable
private fun Frame(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    val s = LocalAbScale.current.factor
    Column(Modifier.fillMaxSize()) {
        GTHeader(title, onBack = onBack)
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
private fun EventPage(e: CPEvent, loading: Boolean, onBack: () -> Unit, onJoin: () -> Unit, onLogin: () -> Unit, onPlay: (Int) -> Unit, onResult: () -> Unit) {
    val s = LocalAbScale.current.factor
    val prefs = LocalPreferencesHelper.current
    Frame(stringResource(R.string.competition_title), onBack) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp * s)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
                    CPTrophy(52f)
                    Column {
                        AbShrinkText(e.name, abFixedStyle(19f * s), GTInk, minScale = 0.6f, maxLines = 2)
                        Text(stringResource(if (e.isTrial) R.string.competition_free_trial else R.string.competition_free), style = abFixedStyle(12.5f * s, FontWeight.Bold), color = GoldDeep)
                    }
                }
                Stages(e)
                e.myEntry?.let { EntryChip(it) }
                val stage = e.stage
                val entry = e.myEntry
                when {
                    loading -> CircularProgressIndicator(color = GoldDeep)
                    entry != null && stage == "results" -> AbButton(stringResource(R.string.competition_see_result), tone = AbTone.Success, size = AbSize.Large) { onResult() }
                    entry != null && entry.finished -> Note(stringResource(R.string.competition_all_sent_wait, CPDates.day(e.resultsAt)))
                    entry != null && stage == "contest" -> AbButton(
                        if (entry.partsDone == 0) stringResource(R.string.competition_play) else stringResource(R.string.competition_play_part, entry.partsDone + 1),
                        tone = AbTone.Success, size = AbSize.Large,
                    ) { onPlay(entry.partsDone + 1) }
                    entry != null && stage == "register" -> Note(stringResource(R.string.competition_joined_wait, CPDates.dayTime(e.contestStartsAt)))
                    entry != null -> Note(stringResource(R.string.competition_over_wait, CPDates.day(e.resultsAt)))
                    stage == "soon" -> Note(stringResource(R.string.competition_opens_on, CPDates.day(e.registrationOpensAt)))
                    stage == "register" || stage == "contest" ->
                        if (CompetitionStore.isLoggedIn(prefs)) AbButton(stringResource(R.string.competition_join_free), tone = AbTone.Success, size = AbSize.Large) { onJoin() }
                        else AbButton(stringResource(R.string.competition_login_to_join), tone = AbTone.Primary, size = AbSize.Large) { onLogin() }
                    else -> Note(stringResource(R.string.competition_missed))
                }
            }
            Card(Modifier.width(260.dp * s)) {
                Text(stringResource(R.string.competition_how_title), style = abFixedStyle(15f * s), color = GTInk)
                listOf(R.string.competition_how_1, R.string.competition_how_2, R.string.competition_how_3, R.string.competition_how_4).forEachIndexed { i, id ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp * s)) {
                        Text("${i + 1}.", style = abFixedStyle(12.5f * s), color = Color(0xFF3F5CE0))
                        Text(stringResource(id), style = abFixedStyle(12.5f * s, FontWeight.SemiBold), color = GTInk)
                    }
                }
            }
        }
    }
}

@Composable
private fun JoinPage(
    e: CPEvent, name: String, age: Int?, paper: String?, joining: Boolean,
    onBack: () -> Unit, onName: () -> Unit, onAge: (Int) -> Unit, onPaper: (String) -> Unit, onJoin: () -> Unit,
) {
    val s = LocalAbScale.current.factor
    Frame(stringResource(R.string.competition_join_title), onBack) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp * s)) {
            Column(Modifier.width(260.dp * s), verticalArrangement = Arrangement.spacedBy(8.dp * s)) {
                Text(stringResource(R.string.competition_child_name), style = abFixedStyle(13f * s), color = GTInk)
                Row(
                    Modifier.fillMaxWidth().height(40.dp * s).background(Color.White, RoundedCornerShape(12.dp * s))
                        .border(1.5.dp, Color(0xFFC9D2FF), RoundedCornerShape(12.dp * s)).clickable { onName() }.padding(horizontal = 12.dp * s),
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
                AbButton(
                    stringResource(if (joining) R.string.competition_joining else R.string.competition_join),
                    tone = AbTone.Success, size = AbSize.Medium, fillWidth = true,
                    enabled = !joining && name.isNotEmpty() && age != null && paper != null,
                ) { onJoin() }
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
                age?.let { a ->
                    CompetitionRules.ageGroup(a, e.ageGroups)?.let { g ->
                        Text(
                            stringResource(R.string.competition_age_rule, stringResource(R.string.competition_age_group, CompetitionRules.ageGroupNumbers(g.id)), stringResource(CompetitionRules.categoryName(g.minPaper))),
                            style = abFixedStyle(11.5f * s, FontWeight.SemiBold), color = GTInkSoft,
                        )
                    }
                }
            }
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
            .clickable(enabled = open) { onClick() }
            .padding(horizontal = 10.dp * s, vertical = 6.dp * s)
            .then(if (open) Modifier else Modifier.background(Color.Transparent)),
    ) {
        val a = if (open) 1f else 0.45f
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(CompetitionRules.categoryName(p)), style = abFixedStyle(14f * s), color = GTInk.copy(alpha = a))
            if (!open) Icon(Icons.Rounded.Lock, null, Modifier.padding(start = 4.dp).size(12.dp * s), tint = GTInk.copy(alpha = a))
            Spacer(Modifier.weight(1f))
            if (picked) Icon(Icons.Rounded.CheckCircle, null, Modifier.size(16.dp * s), tint = Color(0xFF3F5CE0))
        }
        AbShrinkText(stringResource(CompetitionRules.categoryInfo(p)), abFixedStyle(11f * s, FontWeight.SemiBold), GTInkSoft.copy(alpha = a), minScale = 0.7f, maxLines = 2)
    }
}

@Composable
private fun DonePage(e: CPEvent, name: String, onHome: () -> Unit) {
    val s = LocalAbScale.current.factor
    LaunchedEffect(Unit) { com.jigar.me.ui.jetpack.utils.AudioPlayerManager.playSoundSparkle() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AppDirection {
            Row(
                Modifier.background(Color.White.copy(alpha = 0.95f), RoundedCornerShape(24.dp * s)).padding(24.dp * s),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp * s),
            ) {
                Box(Modifier.size(90.dp * s).background(GTGreen, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.CheckCircle, null, Modifier.size(56.dp * s), tint = Color.White)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp * s)) {
                    Text(stringResource(R.string.competition_all_sent), style = abFixedStyle(26f * s), color = GTInk)
                    Text(stringResource(R.string.competition_all_sent_info, name, CPDates.day(e.resultsAt)), style = abFixedStyle(14f * s, FontWeight.Bold), color = GTInkSoft, modifier = Modifier.width(360.dp * s))
                    AbButton(stringResource(R.string.competition_back_home), tone = AbTone.Primary, size = AbSize.Medium) { onHome() }
                }
            }
        }
    }
}

@Composable
private fun ResultPage(r: CPResult, onBack: () -> Unit, onCertificate: () -> Unit) {
    val s = LocalAbScale.current.factor
    val context = LocalContext.current
    val bitmap = remember(r) { CPCertificatePainter.render(context, r, CPCertificatePainter.texts(context, r)) }
    Frame(stringResource(R.string.competition_result_title), onBack) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp * s), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.Image(
                bitmap = bitmap.asImageBitmap(), contentDescription = null,
                modifier = Modifier.weight(1f).fillMaxHeight(0.9f).clickable { onCertificate() },
            )
            Column(Modifier.width(250.dp * s), verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
                AwardCard(r)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
                    Tile(Icons.Rounded.CheckCircle, GTGreen, stringResource(R.string.competition_right), "${r.right} / ${r.total}", Modifier.weight(1f))
                    Tile(Icons.Rounded.Schedule, Color(0xFF3F5CE0), stringResource(R.string.competition_time), CPDates.timeText(context, r.timeMs), Modifier.weight(1f))
                }
                AbButton(stringResource(R.string.competition_certificate), tone = AbTone.Primary, size = AbSize.Medium, fillWidth = true) { onCertificate() }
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
        Column {
            AbShrinkText(stringResource(CompetitionRules.award(r.award)), tight(abFixedStyle(21f * s)), dark, minScale = 0.6f, maxLines = 1)
            if (r.award != null && r.rank != null) {
                AbShrinkText("${stringResource(R.string.competition_rank)} · ${stringResource(R.string.competition_rank_of, r.rank, r.groupSize)}", tight(abFixedStyle(13f * s, FontWeight.Bold)), GTInkSoft, minScale = 0.6f, maxLines = 1)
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
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp * s),
    ) {
        Box(Modifier.padding(bottom = 2.dp * s).size(28.dp * s).background(tone, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(16.dp * s), tint = Color.White)
        }
        AbShrinkText(value, tight(abFixedStyle(17f * s)), GTInk, minScale = 0.5f, maxLines = 1)
        AbShrinkText(label, tight(abFixedStyle(11f * s, FontWeight.Bold)), GTInkSoft, minScale = 0.6f, maxLines = 1)
    }
}

private fun lerpColor(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)

/** Baloo's own line box is ~1.6x the text: lines close together (the card's rows, owner 2026-12-28 "too much space"). */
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
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp * s)) {
        StageBox(stringResource(R.string.competition_stage_join), stringResource(R.string.competition_until, CPDates.dayShort(e.contestEndsAt)), stage == "register" || stage == "soon", Modifier.weight(1f))
        StageBox(stringResource(R.string.competition_stage_contest), "${CPDates.dayShort(e.contestStartsAt)} – ${CPDates.dayShort(e.contestEndsAt)}", stage == "contest", Modifier.weight(1f))
        StageBox(stringResource(R.string.competition_stage_results), CPDates.dayShort(e.resultsAt), stage == "results" || stage == "closed", Modifier.weight(1f))
    }
}

@Composable
private fun StageBox(title: String, value: String, now: Boolean, modifier: Modifier) {
    val s = LocalAbScale.current.factor
    Column(
        modifier.background(if (now) Color(0xFFEAFAF3) else Color.White, RoundedCornerShape(12.dp * s))
            .border(if (now) 2.dp else 1.dp, if (now) GTGreen else Color(0xFFDDD5F5), RoundedCornerShape(12.dp * s))
            .padding(horizontal = 8.dp * s, vertical = 6.dp * s),
    ) {
        Text(title.uppercase(), style = abFixedStyle(10f * s), color = if (now) Color(0xFF1E9E6E) else GTInkSoft, maxLines = 1)
        AbShrinkText(value, abFixedStyle(12.5f * s), GTInk, minScale = 0.6f, maxLines = 1)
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
            "register", "guest" -> { stage = "register"; entry = null; offset = 5 * day }
            "joined" -> { stage = "register"; offset = 5 * day }
            "contest" -> { stage = "contest"; entry = CPEntry("Aarav", 9, "9-10", "B", 1, false); offset = -day }
            "playing" -> { stage = "contest"; offset = -day }
            "done" -> { stage = "contest"; entry = CPEntry("Aarav", 9, "9-10", "B", 4, true); offset = -day }
            else -> { stage = "results"; entry = CPEntry("Aarav", 9, "9-10", "B", 4, true, 38, 40, 552_000, 1, "champion"); offset = -8 * day }
        }
        val starts = now + offset
        return CPEvent("00000000-0000-4000-8000-000000000001", "Vedaavi Abacus Championship — January 2027", stage, true, previewMode, previewLayout, CompetitionRules.PAPERS,
            iso(starts - 10 * day), iso(starts), iso(starts + 2 * day + 8 * 3_600_000L), iso(starts + 5 * day), groups, entry)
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

    fun result(award: String) = CPResult(
        CPResultEvent("x", "Vedaavi Abacus Championship — January 2027", true, iso(System.currentTimeMillis())),
        "Aarav Shah", "B", "9-10", 38, 40, 552_000, if (award == "participation") 9 else 1, award, 24, emptyList(),
    )
}
