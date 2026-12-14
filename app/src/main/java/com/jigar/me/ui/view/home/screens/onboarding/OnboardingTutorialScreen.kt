package com.jigar.me.ui.view.home.screens.onboarding

import com.jigar.me.ui.view.ab.abDarkened
import com.jigar.me.ui.view.ab.abReadable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import com.jigar.me.ui.view.ab.AbTopBar
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.data.local.data.DeviceInfo
import com.jigar.me.data.local.data.ExamProvider.AbacusFormulaType
import com.jigar.me.data.local.data.RodMovement
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.ui.view.ab.AbBackground
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbFitToSpace
import com.jigar.me.ui.view.ab.AbHintCard
import com.jigar.me.ui.view.ab.AbHintKind
import com.jigar.me.ui.view.ab.AbHintTag
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.AbWorld
import com.jigar.me.ui.view.ab.AbacusFrameStyle
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.abFixedStyle
import com.jigar.me.ui.view.ab.hintInk
import com.jigar.me.ui.view.base.abacus_base.AbacusCalculations
import com.jigar.me.ui.view.base.abacus_base.components.abacus_canvas.AbacusWithDecimalCanvas
import com.jigar.me.ui.view.home.screens.levels.level2.l2ComputeMovement
import com.jigar.me.ui.view.home.theme.AppDimens
import com.jigar.me.utils.AppAnalytics
import com.jigar.me.utils.AppConstants
import kotlin.math.min
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft

/**
 * First launch: a 3-rod abacus, the mascot's speech bubble, step bubbles and two guided sums, then a page for the
 * parent (what the child will master) with the plans (free trial) on the same page. Shown once per install.
 * Mirrors the iOS `OnboardingTutorialView`.
 */
object OnboardingGate {
    const val KEY = "ab_onboarding_seen"

    /** Once to EVERY user, existing users included: only a device that already finished or skipped it is left out. */
    fun shouldShow(prefs: AppPreferencesHelper): Boolean = !prefs.getCustomParamBoolean(KEY, false)

    fun markSeen(prefs: AppPreferencesHelper) = prefs.setCustomParamBoolean(KEY, true)
}

/**
 * One guided step. The child makes `goal` on the abacus by swiping the beads (the arrows on the beads show the next swipe);
 * `afterTitle` / `afterBody` appear when it is made, and only then does Next unlock. Mirrors the iOS tutorial.
 */
private data class Page(
    @StringRes val title: Int,
    @StringRes val body: Int,
    val valueBefore: Int,
    val goal: Int,
    @StringRes val afterTitle: Int,
    @StringRes val afterBody: Int,
    val showFriendCard: Boolean = false,   // the Small Friend hint card, as in Level 2
    val via: Int? = null,                  // a stop on the way: the arrows (and the hand) first lead to this number, then to the goal
)

private val pages = listOf(
    Page(R.string.ob_page1_title, R.string.ob_play1_body, 0, 1, R.string.ob_play1_done_title, R.string.ob_play1_done_body),
    Page(R.string.ob_page2_title, R.string.ob_play2_body, 0, 3, R.string.ob_play2_done_title, R.string.ob_play2_done_body),
    Page(R.string.ob_page3_title, R.string.ob_play3_body, 0, 7, R.string.ob_play3_done_title, R.string.ob_play3_done_body),
    Page(R.string.ob_page4_title, R.string.ob_play4_body, 2, 3, R.string.ob_page4_after_title, R.string.ob_page4_after_body),
    Page(R.string.ob_page5_title, R.string.ob_play5_body, 4, 7, R.string.ob_page5_after_title, R.string.ob_page5_after_body, showFriendCard = true,
        via = 2),   // +3 = -2 +5: the lower beads go first (4 - 2 = 2), then the top bead comes down (2 + 5 = 7)
)

/** The iPad multiplier of `responsiveDimenstion`, so type grows the same way on tablets. */
private val responsive: Float get() = if (AppDimens.isLargeTablet) 1.7f else if (AppDimens.isTablet) 1.5f else 1f

/**
 * @param parentPage draws the last page: the page's own left column (`left`) plus the plans; `finish(subscribed)` ends the tutorial.
 */
@Composable
fun OnboardingTutorialScreen(
    selectedTheme: String,
    onFinish: (subscribed: Boolean) -> Unit,
    startPage: Int = 0,
    /** The plans page (the free trial) goes to everyone who is not subscribed; a subscriber or a user with a plan assigned by the
     *  admin ends the tutorial after the guided steps. Read when the last step is reached, so the store info has loaded. */
    showsPlans: () -> Boolean = { true },
    parentPage: @Composable (left: @Composable () -> Unit, footer: @Composable () -> Unit, finish: (Boolean) -> Unit) -> Unit,
) {
    val featureGroups = rememberFeatureGroups()
    val steps = pages.size + featureGroups.size      // the guided steps + the "What's inside" pages (the step bubbles)
    var index by remember { mutableIntStateOf(startPage.coerceIn(0, pages.size + featureGroups.size)) }
    val parentIndex = pages.size + featureGroups.size
    val onFeaturesPage = index >= pages.size && index < parentIndex     // after the guided steps: what is inside the app
    val onParentPage = index >= parentIndex                              // last: the plans

    LaunchedEffect(index) {
        AppAnalytics.log(
            AppAnalytics.TUTORIAL_STEP,
            "step" to (index + 1).coerceAtMost(parentIndex + 1), "total" to parentIndex + 1,
            "page" to if (onParentPage) "parent" else if (onFeaturesPage) "features" else "tutorial",
        )
    }
    BackHandler(enabled = index > 0) { index -= 1 }

    fun finish(subscribed: Boolean) {
        AppAnalytics.log(AppAnalytics.TUTORIAL_FINISHED, "subscribed" to subscribed)
        onFinish(subscribed)
    }

    Box(Modifier.fillMaxSize()) {
        AbBackground(AbWorld.Meadow, Modifier.fillMaxSize())
        if (onParentPage) {
            parentPage({ ParentLeft() }, { ParentFooter(onContinueFree = { finish(false) }) }, ::finish)
        } else if (onFeaturesPage) {
            FeaturesPage(
                index = index,
                steps = steps,
                group = featureGroups[(index - pages.size).coerceIn(0, featureGroups.size - 1)],
                nextText = if (index == parentIndex - 1) { if (showsPlans()) stringResource(R.string.ob_continue) else stringResource(R.string.ob_start_learning) } else stringResource(R.string.next),
                onPrevious = { index -= 1 },
                onNext = { if (index == parentIndex - 1 && !showsPlans()) finish(true) else index += 1 },
                onSkip = {
                    AppAnalytics.log(AppAnalytics.TUTORIAL_SKIPPED, "step" to index + 1)
                    if (showsPlans()) index = parentIndex else finish(true)
                },
            )
        } else {
            TutorialPage(
                selectedTheme = selectedTheme, index = index, steps = steps,
                nextText = stringResource(R.string.next),
                onPrevious = { if (index > 0) index -= 1 },
                onNext = { index += 1 },
                onSkip = {
                    AppAnalytics.log(AppAnalytics.TUTORIAL_SKIPPED, "step" to index + 1)
                    if (showsPlans()) index = parentIndex else finish(true)
                },
            )
        }
    }
}

/** Settings: every card of both "What's inside" pages in one horizontal list, to look at any time. */
@Composable
fun FeatureListScreen(onClose: () -> Unit) {
    val gap = AppDimens.Dimens8
    val unit = 165.dp * responsive   // one column; the Game Zone tile is three wide
    BackHandler(onBack = onClose)
    Box(Modifier.fillMaxSize()) {
        AbBackground(AbWorld.Meadow, Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            AbTopBar(
                title = stringResource(R.string.free_and_premium), onBack = onClose,
                modifier = Modifier.padding(start = DeviceInfo.screenHorizontalPadding(), end = AppDimens.Dimens16, top = DeviceInfo.screenTopPadding()),
            )
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .height(IntrinsicSize.Min)      // every card as tall as the tallest
                        .padding(start = DeviceInfo.screenHorizontalPadding(), end = DeviceInfo.screenHorizontalPadding() + AppDimens.Dimens24),   // room after the last card
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    val items = rememberFeatureGroups().flatMap { it.items }
                    val rows = rowKinds(items)
                    items.forEach { f ->
                        val span = if (f.games != null) f.span else 1   // in this list only the Game Zone tile is wider
                        val tile = Modifier.width(unit * span + gap * (span - 1)).fillMaxHeight()
                        if (f.games != null) GameZoneTile(f, tile) else FeatureTile(f, rows, tile)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Tutorial pages: step bubbles on top, mascot + speech bubble on the left, the 3-rod abacus (and hint card) on the right
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun TutorialPage(
    selectedTheme: String,
    index: Int,
    steps: Int,
    nextText: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val k = responsive
    val haptic = LocalHapticFeedback.current
    val page = pages[index]
    var done by remember(index) { mutableStateOf(false) }          // the goal is made (by the child, or by "Show me")
    var handReady by remember(index) { mutableStateOf(false) }     // a few seconds without a move: a hand shows the swipe
    var nextNudge by remember(index) { mutableStateOf(false) }     // the step is done but Next was not tapped for a few seconds: Next pulses
    var showMeReady by remember(index) { mutableStateOf(false) }   // a while without a move: the "Show me" fallback appears
    val title = stringResource(if (done) page.afterTitle else page.title)
    val body = stringResource(if (done) page.afterBody else page.body)

    val abCalc = remember { AbacusCalculations(3) }
    var rodMovement by remember { mutableStateOf<List<RodMovement>>(emptyList()) }
    var showArrows by remember { mutableStateOf(false) }
    // the number the beads show now, read from the beads so it follows every swipe
    val shown = abCalc.displayValue.toIntOrNull() ?: 0

    // a page starts from its own number whatever the child did on the page before
    LaunchedEffect(index) {
        abCalc.resetAbacusData()
        if (page.valueBefore > 0) abCalc.setAbacusValueFromString(page.valueBefore.toString())
    }
    // the step is done: if Next is not tapped within a few seconds it starts to pulse (on every step)
    LaunchedEffect(index, done) {
        nextNudge = false
        if (done) {
            delay(3500)
            nextNudge = true
        }
    }
    val nudge by rememberInfiniteTransition(label = "nextNudge").animateFloat(
        initialValue = 1f, targetValue = 1.16f,
        animationSpec = infiniteRepeatable(tween(550, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "nextNudgeScale",
    )
    val nextScale = if (nextNudge && done) nudge else 1f
    // after every move: the goal is made -> celebrate and unlock Next; otherwise point at the next swipe and wait for "Show me"
    LaunchedEffect(index, shown) {
        if (done) return@LaunchedEffect
        val value = abCalc.displayValue.toIntOrNull() ?: 0
        if (value == page.goal) {
            done = true
            showArrows = false
            rodMovement = emptyList()
            handReady = false
            showMeReady = false
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        } else {
            // 3 rods: the ones rod is the last one (index 2)
            // where the arrows lead next: a step with a stop on the way (4 + 3: first 4 - 2 = 2, then + 5) goes there first, from the start
            val target = if (page.via != null && value == page.valueBefore) page.via else page.goal
            rodMovement = listOf(RodMovement(2, l2ComputeMovement(value, target)))
            showArrows = true
            handReady = false
            showMeReady = false
            delay(5000)
            handReady = true      // a hand demonstrates the swipe on the first bead to move
            delay(4000)
            showMeReady = true    // and "Show me": the abacus makes the number itself
        }
    }

    // the buttons float over the bottom corners (not in a row of their own), so the abacus keeps its full height
    Box(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = AppDimens.Dimens16),
    ) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().padding(top = AppDimens.Dimens8 + 6.dp), contentAlignment = Alignment.Center) {   // a little air above the step row (as on iOS)
            StepBubbles(index, title, steps)
            Text(
                stringResource(R.string.tour_skip),
                Modifier
                    .align(Alignment.CenterEnd)
                    .clickable(remember { MutableInteractionSource() }, indication = null) { onSkip() }
                    .padding(AppDimens.Dimens8),
                style = AbTypography.fixed(14f * k, FontWeight.Bold), color = colors.textSecondary,
            )
        }
        Row(
            Modifier.weight(1f).fillMaxWidth().padding(vertical = AppDimens.Dimens12),
            horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The Previous button floats over the bottom-left corner: this group ends well above it (a clear gap, the mascot bobs a little). If the
            // bubble, "Show me" and the mascot are taller than the room (a short phone, a longer text in another language, a big system font)
            // the whole group shrinks to fit (AbFitToSpace), so the mascot never ends up behind the button.
            AbFitToSpace(Modifier.weight(0.45f).fillMaxHeight().padding(bottom = 52.dp * k), stretchWidth = true) {
                Column {
                    // "Show me" hangs just below the instruction bubble (an offset overlay, so nothing moves when it appears)
                    Box {
                        SpeechBubble(body)
                        if (showMeReady && !done) {
                            AbButton(
                                text = stringResource(R.string.ob_show_me), tone = AbTone.Warning, size = AbSize.Small, icon = Icons.Rounded.TouchApp,
                                minHeightOverride = 32f, horizontalPaddingOverride = 11f,
                                modifier = Modifier.align(Alignment.BottomEnd).offset(y = 40.dp),
                                onClick = { abCalc.setAbacusValueFromString(page.goal.toString()) },   // the change then unlocks Next like a real swipe
                            )
                        }
                    }
                    Spacer(Modifier.height(AppDimens.Dimens12))
                    Mascot(116.dp * k)
                }
            }
            Row(
                Modifier.weight(0.55f).fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens16, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // the child moves the beads (swipes); once the number is made they stay put
                Column(Modifier.fillMaxHeight().offset(x = (-24).dp * k), horizontalAlignment = Alignment.CenterHorizontally) {   // a little to the left
                NumberPlate(shown)   // above the abacus: the number the beads make
                Spacer(Modifier.height(AppDimens.Dimens8))   // a little air between the plate and the abacus
                // the abacus is narrower than its box (smaller beads): centred in it, so the number plate above sits over its middle
                Box(Modifier.weight(1f).aspectRatio(0.8f), contentAlignment = Alignment.TopCenter) {
                    AbacusWithDecimalCanvas(
                        selectedTheme = selectedTheme,
                        screenType = AppConstants.AbacusScreen.screenTypeLevel2Learn,   // no Reset / Next answer bar
                        // the bead-move sound follows the same Settings switch as every other abacus (default on); it was hard-coded off here
                        isBeadSoundOn = com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper.current.getCustomParamBoolean(AppConstants.Settings.Setting_sound, true),
                        isDisplayCurrentAbacusInput = false,
                        abacusData = abCalc,
                        numberOfColumns = 3,
                        rodMovement = rodMovement,
                        showDirectionHint = showArrows,
                        frameStyle = AbacusFrameStyle.Toy,
                        forceTouch = !done,
                        hintPulse = true,
                        hintHand = handReady && !done,
                        showRodNames = true,    // Hundreds / Tens / Ones under the rods, like the other abaci
                        beadScale = 0.88f,      // a little smaller so the number plate, the abacus and its names fit
                        onRodMovementChange = {},
                        onShowDirectionHintsChange = {},
                        onShowHighlighterChange = {},
                        onReset = {},
                        onNext = {},
                    )
                }
                }
                AnimatedVisibility(
                    visible = page.showFriendCard,
                    enter = scaleIn(initialScale = 0.6f) + fadeIn(),
                    exit = scaleOut(targetScale = 0.6f) + fadeOut(),
                ) {
                    val hintSize = (if (DeviceInfo.isLargeTablet) 24f else if (DeviceInfo.isTablet) 20f else 12f) * 1.3f
                    Box(Modifier.padding(horizontal = 22.dp * k).scale(1.3f)) {
                        AbHintCard {
                            AbHintTag(AbacusFormulaType.SMALL_FRIEND.description, AbHintKind.SmallFriend)
                            Text("+3=-2+5", style = abFixedStyle(hintSize, FontWeight.ExtraBold), color = colors.hintInk)
                        }
                    }
                }
            }
        }
    }
        // Previous bottom-left, Next bottom-right (the corners a thumb reaches). Next unlocks only when the child has made the number;
        // a while without a move brings "Show me" (the abacus does it) so nobody gets stuck.
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = AppDimens.Dimens8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (index > 0) {
                AbButton(
                    text = stringResource(R.string.ob_previous), tone = AbTone.Purple, size = AbSize.Small, icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    minHeightOverride = 32f, horizontalPaddingOverride = 11f, onClick = onPrevious,
                )
            } else Spacer(Modifier)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens8)) {
                // Next is always there so it is clear a button comes: dimmed until the number is made, then it lights up
                AbButton(
                    text = nextText, tone = AbTone.Primary, size = AbSize.Small, enabled = done,
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight, iconAtEnd = true,
                    minHeightOverride = 32f, horizontalPaddingOverride = 11f, onClick = { if (done) onNext() },
                    modifier = Modifier.graphicsLayer { scaleX = nextScale; scaleY = nextScale },
                )
            }
        }
    }
}

/**
 * One tile of a "What's inside" page: what is free and what Premium adds (owner 2026-12-14). [free] lists only what stays free forever
 * (null = nothing); day counts show only on Exercise, Exam and the games' easy level ("FREE FOR N DAYS", N = Firebase `freemium_days`),
 * and on Free Mode / Level 1 when Firebase `free_core_after_window` does not keep them free. [premium] null = everything free.
 * Matches the gates (FreemiumManager). Same as iOS.
 */
private data class Feature(
    val emoji: String, @StringRes val name: Int, @StringRes val note: Int, @StringRes val free: Int?, @StringRes val premium: Int?,
    @StringRes val firstDays: Int? = null,   // free only while the free days of a new install run (with no free days set: FREE)
    val showsDays: Boolean = false,          // [firstDays] shows as "FREE FOR N DAYS" (Exercise, Exam, games); otherwise not listed
    val span: Int = 1,                  // columns it covers (the Game Zone tile is three wide)
    val core: Boolean = false,          // [free] stays free only while free_core_after_window >= 2 (Free Mode, Level 1, 1 worksheet a day)
    val games: List<Int>? = null,       // the Game Zone tile lists its games (string ids)
    val homeTile: String? = null,       // shown only while this Home tile is in the Firebase display_menu (new features switched on there)
)
private data class FeatureGroup(@StringRes val title: Int, val items: List<Feature>)

/** The 20 games of the Math Game Zone, in the order of its home screen (names as string ids). */
private val gameNames = listOf(
    R.string.game_name_speed_compare, R.string.game_name_balloon_pop, R.string.game_name_true_or_false, R.string.game_name_math_bingo,
    R.string.game_name_missing_sign, R.string.game_name_equation_match, R.string.game_name_cross_math, R.string.game_name_target_number,
    R.string.game_name_number_path, R.string.game_name_math_pyramid, R.string.game_name_magic_square, R.string.game_name_number_merge,
    R.string.game_name_number_sequence, R.string.game_name_place_value, R.string.game_name_clock_master, R.string.game_name_number_detective,
    R.string.game_name_sudoku, R.string.game_name_calcudoku, R.string.game_name_kakuro, R.string.game_name_number_snake,
)

/** The app on three pages (kept in line with FreemiumManager, APP_FEATURES.md and the Game Zone roster). */
private val allFeatureGroups = listOf(
    FeatureGroup(R.string.ob_group_learn, listOf(
        Feature("🧮", R.string.ob_feat_free_mode, R.string.ob_feat_free_mode_note, R.string.ob_free_everything_always, null, core = true),
        Feature("🌱", R.string.ob_feat_path, R.string.ob_feat_path_note, R.string.ob_free_path, R.string.ob_prem_path, firstDays = R.string.ob_first_path, core = true),
        Feature("📚", R.string.ob_feat_practice, R.string.ob_feat_practice_note, R.string.ob_free_level1_all, R.string.ob_prem_practice, firstDays = R.string.ob_first_practice, core = true),
        Feature("✏️", R.string.ob_feat_exercise, R.string.ob_feat_exercise_note, null, R.string.ob_prem_exercise, firstDays = R.string.ob_free_exercise, showsDays = true),
        Feature("📝", R.string.ob_feat_exam, R.string.ob_feat_exam_note, null, R.string.ob_prem_exam, firstDays = R.string.ob_free_exam, showsDays = true),
    )),
    FeatureGroup(R.string.ob_group_challenge, listOf(
        Feature("🎯", R.string.ob_feat_ccm, R.string.ob_feat_ccm_note, null, R.string.ob_prem_ccm),
        Feature("🎮", R.string.ob_feat_games, R.string.ob_feat_games_note, null, R.string.ob_prem_games, firstDays = R.string.ob_free_games, showsDays = true, span = 3, games = gameNames),
        Feature("📊", R.string.ob_feat_progress, R.string.ob_feat_progress_note, R.string.ob_free_progress, R.string.ob_prem_progress),
    )),
    // Grade Test: grades 1-2 free forever, also in "nothing free" mode (gradeTestGate). Worksheets: 1 sheet a day after the free days
    // (none in "nothing free" mode), any number in them; more than 1 page needs Premium (WorksheetAllowance).
    FeatureGroup(R.string.ob_group_grade_worksheets, listOf(
        Feature("🏅", R.string.grade_test_title, R.string.ob_feat_grade_note, R.string.ob_free_grade, R.string.ob_prem_grade, span = 2,
            homeTile = com.jigar.me.utils.AppConstants.HomeClicks.Menu_Grade_Test),
        Feature("🖨️", R.string.ws_title, R.string.ob_feat_worksheets_note, R.string.ob_free_worksheets, R.string.ob_prem_worksheets,
            firstDays = R.string.ob_first_worksheets, span = 2, core = true, homeTile = com.jigar.me.utils.AppConstants.HomeClicks.Menu_Worksheets),
    )),
)

/** The pages for this phone: a tile of a new feature shows only while its Home tile is in the Firebase display_menu (empty pages drop). */
private fun featureGroups(displayMenu: String?): List<FeatureGroup> = allFeatureGroups.mapNotNull { group ->
    val items = group.items.filter { f -> f.homeTile?.let { com.jigar.me.ui.view.home.screens.home.HomeMenuOrder.isListed(it, displayMenu) } ?: true }
    if (items.isEmpty()) null else FeatureGroup(group.title, items)
}

/** The pages, made once per screen: a page never changes under the child while the Firebase list arrives. */
@Composable
private fun rememberFeatureGroups(): List<FeatureGroup> {
    val prefs = com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper.current
    return remember { featureGroups(prefs.getCustomParam(com.jigar.me.utils.AppConstants.RemoteConfig.displayMenuList, "")) }
}

@Composable
private fun FeaturesPage(index: Int, steps: Int, group: FeatureGroup, nextText: String, onPrevious: () -> Unit, onNext: () -> Unit, onSkip: () -> Unit) {
    val colors = LocalAbColors.current
    val k = responsive
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = AppDimens.Dimens16),
    ) {
        Box(Modifier.fillMaxWidth().padding(top = AppDimens.Dimens8 + 6.dp), contentAlignment = Alignment.Center) {   // a little air above the step row (as on iOS)
            StepBubbles(index, stringResource(group.title), steps)
            Text(
                stringResource(R.string.tour_skip),
                Modifier
                    .align(Alignment.CenterEnd)
                    .clickable(remember { MutableInteractionSource() }, indication = null) { onSkip() }
                    .padding(AppDimens.Dimens8),
                style = AbTypography.fixed(14f * k, FontWeight.Bold), color = colors.textSecondary,
            )
        }
        // The cards (all as tall as the tallest) sit centred in the room. A short screen, or a language with longer text, needs more
        // height than the room: the whole row then shrinks to fit it (AbFitToSpace), so every FREE / PREMIUM box stays on screen.
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = AppDimens.Dimens8)) {
            AbFitToSpace(Modifier.fillMaxSize(), stretchWidth = true) {
                val rows = rowKinds(group.items)
                val units = group.items.sumOf { it.span }   // a page with fewer than 5 columns of tiles keeps them centred (as on iOS)
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens8),
                ) {
                    if (units < 5) Spacer(Modifier.weight((5 - units) / 2f))
                    group.items.forEach {
                        if (it.games != null) GameZoneTile(it, Modifier.weight(it.span.toFloat()).fillMaxHeight())
                        else FeatureTile(it, rows, Modifier.weight(it.span.toFloat()).fillMaxHeight())
                    }
                    if (units < 5) Spacer(Modifier.weight((5 - units) / 2f))
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(bottom = AppDimens.Dimens12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AbButton(text = stringResource(R.string.ob_previous), tone = AbTone.Purple, size = AbSize.Small, icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                minHeightOverride = 32f, horizontalPaddingOverride = 11f, onClick = onPrevious)
            AbButton(text = nextText, tone = AbTone.Primary, size = AbSize.Small, icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight, iconAtEnd = true,
                minHeightOverride = 32f, horizontalPaddingOverride = 11f, onClick = onNext)
        }
    }
}

/**
 * [rows]: the boxes this page shows, in order (see [rowKinds]). A tile without one of them keeps an empty slot there, so every
 * green or blue / orange box sits on the same row as its neighbours'.
 */
@Composable
private fun FeatureTile(f: Feature, rows: List<PartKind>, modifier: Modifier) {
    val parts = infoParts(f).associateBy { it.kind }
    val colors = LocalAbColors.current
    val k = responsive
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .background(colors.bgSecondary, shape)
            .border(2.dp, colors.outline, shape)
            .padding(AppDimens.Dimens8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppDimens.Dimens4),
    ) {
        Text(f.emoji, fontSize = (30f * k).sp)
        Text(stringResource(f.name), style = AbTypography.fixed(15f * k, FontWeight.Black), color = colors.textPrimary, maxLines = 2, textAlign = TextAlign.Center)
        Text(
            stringResource(f.note), Modifier.heightIn(min = 46.dp * k),
            style = AbTypography.fixed(12f * k, FontWeight.SemiBold), color = colors.textSecondary, maxLines = 6, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.weight(1f))
        // the FREE (or FREE FOR N DAYS) and PREMIUM boxes, with a clear gap between them, each on its own row
        Column(verticalArrangement = Arrangement.spacedBy(AppDimens.Dimens8)) {
            // boxes sit at the bottom: a slot is kept only below a box (Free Mode: FREE, then an empty PREMIUM row), never above
            rows.dropWhile { parts[it] == null }.forEach { kind ->
                val p = parts[kind]
                if (p != null) InfoBox(p.label, p.text, p.tint) else Spacer(Modifier.height(INFO_BOX_MIN * k))
            }
        }
    }
}

/** The Math Game Zone tile: three columns wide, with every game named and the free / premium boxes side by side. */
@Composable
private fun GameZoneTile(f: Feature, modifier: Modifier) {
    val colors = LocalAbColors.current
    val k = responsive
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .background(colors.bgSecondary, shape)
            .border(2.dp, colors.outline, shape)
            .padding(AppDimens.Dimens8),
        verticalArrangement = Arrangement.spacedBy(AppDimens.Dimens4),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens8)) {
            Text(f.emoji, fontSize = (28f * k).sp)
            Column {
                Text(stringResource(f.name), style = AbTypography.fixed(15f * k, FontWeight.Black), color = colors.textPrimary, maxLines = 1)
                Text(stringResource(f.note), style = AbTypography.fixed(11f * k, FontWeight.SemiBold), color = colors.textSecondary, maxLines = 2)
            }
        }
        // every game, three to a row
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            (f.games ?: emptyList()).chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { name ->
                        // a longer name shrinks to fit its chip instead of being cut off
                        com.jigar.me.ui.view.ab.AbShrinkText(
                            text = stringResource(name),
                            modifier = Modifier.weight(1f).background(colors.brandPrimary.copy(alpha = 0.12f), CircleShape).padding(horizontal = 4.dp, vertical = 3.dp),
                            style = AbTypography.fixed(11f * k, FontWeight.Bold), color = colors.textPrimary, minScale = 0.65f, maxLines = 1, textAlign = TextAlign.Center,
                        )
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens8)) {
            infoParts(f).forEach { p -> Box(Modifier.weight(1f)) { InfoBox(p.label, p.text, p.tint) } }
        }
    }
}

private val INFO_BOX_MIN = 58.dp
private enum class PartKind { Free, Premium }
/** [inDays]: the Free part is only for the free days (FREE FOR N DAYS) instead of forever. */
private class PartIds(val kind: PartKind, val texts: List<Int>, val inDays: Boolean = false)   // texts: one per line
private class InfoPart(val kind: PartKind, val label: String, val text: String, val tint: Color)

/**
 * The boxes of a card (string ids only), from the same values the gates use:
 * - FREE: what stays free forever;
 * - or, on the same row, FREE FOR N DAYS (N = `freemium_days`): what only the free days of a new install give, shown for Exercise, Exam
 *   and the games. A tile never has both;
 * - PREMIUM.
 * No free days set (`freemium_days` 0): nothing ever locks, so the free-days part joins FREE. "Nothing free" mode
 * (`free_core_after_window` < 2): Free Mode and Level 1 are free only in the free days, the daily worksheet not at all.
 */
private fun partIds(f: Feature, days: Int, coreAfterWindow: Int): List<PartIds> {
    var free = listOfNotNull(f.free)
    var inDays = emptyList<Int>()
    if (days <= 0) {
        free = free + listOfNotNull(f.firstDays)
    } else {
        if (f.showsDays) inDays = listOfNotNull(f.firstDays)
        if (f.core && coreAfterWindow < 2) {
            if (f.homeTile != com.jigar.me.utils.AppConstants.HomeClicks.Menu_Worksheets) {
                // "Everything, always" reads "Everything" while it lasts only the free days
                val moved = if (f.free == R.string.ob_free_everything_always) R.string.ob_free_everything else f.free
                inDays = listOfNotNull(moved) + inDays
            }
            free = emptyList()
        }
    }
    val premium = f.premium ?: if (free.isEmpty()) R.string.ob_free_everything else null
    return buildList {
        if (free.isNotEmpty()) add(PartIds(PartKind.Free, free))
        else if (inDays.isNotEmpty()) add(PartIds(PartKind.Free, inDays, inDays = true))
        premium?.let { add(PartIds(PartKind.Premium, listOf(it))) }
    }
}

/** The boxes of a card with their words (app language) and colours: green FREE / blue FREE FOR N DAYS, orange PREMIUM. */
@Composable
private fun infoParts(f: Feature): List<InfoPart> {
    val colors = LocalAbColors.current
    val prefs = com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper.current
    val days = com.jigar.me.utils.FreemiumWindow.windowDays(prefs)
    return partIds(f, days, com.jigar.me.utils.FreemiumWindow.coreAfterWindow(prefs)).map { p ->
        val text = p.texts.map { stringResource(it) }.joinToString("\n")
        when {
            p.kind == PartKind.Premium -> InfoPart(p.kind, stringResource(R.string.ob_premium_label), text, colors.accentOrange.abReadable(4.5f))
            p.inDays -> InfoPart(
                p.kind,
                // "FREE FOR THE FIRST N DAYS" once the free days are over
                if (com.jigar.me.utils.FreemiumWindow.hasEnded) pluralStringResource(R.plurals.ob_free_first_days, days, days)
                else pluralStringResource(R.plurals.ob_free_for_days, days, days),
                text, colors.brandPrimary.abReadable(4.5f),
            )
            else -> InfoPart(p.kind, stringResource(R.string.ob_free_label), text, colors.accentGreen.abReadable(4.5f))
        }
    }
}

/** The box rows a page shows: every kind that one of its plain tiles has (the Game Zone tile lays its boxes side by side). */
@Composable
private fun rowKinds(items: List<Feature>): List<PartKind> {
    val prefs = com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper.current
    val days = com.jigar.me.utils.FreemiumWindow.windowDays(prefs)
    val core = com.jigar.me.utils.FreemiumWindow.coreAfterWindow(prefs)
    return PartKind.values().filter { kind -> items.any { f -> f.games == null && partIds(f, days, core).any { it.kind == kind } } }
}

/** A small coloured box: its label (FREE / FREE FOR N DAYS / PREMIUM) over what it covers. */
@Composable
private fun InfoBox(label: String, text: String, tint: Color) {
    val colors = LocalAbColors.current
    val k = responsive
    Column(
        Modifier.fillMaxWidth().heightIn(min = INFO_BOX_MIN * k).background(tint.copy(alpha = 0.14f), RoundedCornerShape(10.dp)).padding(AppDimens.Dimens4),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(label, style = AbTypography.fixed(10f * k, FontWeight.Black), color = tint)
        Text(text, style = AbTypography.fixed(12f * k, FontWeight.Bold), color = colors.textPrimary, maxLines = 3, textAlign = TextAlign.Center)
    }
}

/** The number the abacus shows, on a chunky plate under it, so a child links the beads to the digit. */
@Composable
private fun NumberPlate(value: Int) {
    val colors = LocalAbColors.current
    val k = responsive
    Box(Modifier.padding(top = AppDimens.Dimens4, bottom = 3.dp)) {
        Box(Modifier.matchParentSize().offset(y = 3.dp).background(colors.outline, CircleShape))   // the 3D edge
        // a fixed low plate, as tall as the iOS one (32): the text keeps its size and is centred, its line boxes may be taller than the card
        Box(
            Modifier
                .height(32.dp * k)
                .background(colors.bgSecondary, CircleShape)
                .border(2.dp, colors.outline, CircleShape)
                .padding(horizontal = 20.dp * k),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                Modifier.wrapContentHeight(align = Alignment.CenterVertically, unbounded = true),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens8),
            ) {
                Text(stringResource(R.string.ob_number_label), style = AbTypography.fixed(12f * k, FontWeight.Bold).copy(lineHeight = (14f * k).sp, lineHeightStyle = PLATE_LINES), color = colors.textSecondary)
                AnimatedContent(
                    targetState = value,
                    transitionSpec = { (scaleIn(initialScale = 0.6f) + fadeIn()) togetherWith (scaleOut(targetScale = 1.4f) + fadeOut()) },
                    label = "abacusNumber",
                ) { v ->
                    Text(v.toString(), style = AbTypography.fixed(30f * k, FontWeight.Black).copy(lineHeight = (21f * k).sp, lineHeightStyle = PLATE_LINES), color = colors.brandPrimary)
                }
            }
        }
    }
}

// Baloo's line boxes are tall: a tight, centred line keeps the number plate short without changing the text size
private val PLATE_LINES = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)

/** 1 ... N bubbles: done = green tick, current = big and gold, next = plain. */
@Composable
private fun StepBubbles(index: Int, title: String, steps: Int) {
    val colors = LocalAbColors.current
    val k = responsive
    Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens8), verticalAlignment = Alignment.CenterVertically) {
        (0 until steps).forEach { i ->      // the guided steps + the "What's inside" pages
            val current = i == index
            val done = i < index
            if (current) {
                // the CURRENT step opens into a gold pill that carries the step's title
                val dot = 28.dp * k
                Row(
                    Modifier
                        .drawBehind {
                            drawRoundRect(colors.accentOrange.copy(alpha = 0.35f), Offset(0f, 3.dp.toPx()), size, CornerRadius(size.height / 2f))
                        }
                        .background(Brush.verticalGradient(listOf(colors.accentYellow, colors.accentYellow.abDarkened(0.08f))), CircleShape)
                        .border(3.dp, colors.accentOrange, CircleShape)
                        .padding(start = 5.dp * k, end = 16.dp * k, top = 5.dp * k, bottom = 5.dp * k),
                    horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens8),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(dot).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", style = AbTypography.fixed(dot.value * 0.55f, FontWeight.ExtraBold), color = Color(0xFFB35A00))
                    }
                    AnimatedContent(targetState = title, label = "stepTitle") { t ->
                        Text(t, style = AbTypography.fixed(18f * k, FontWeight.Black), color = Color(0xFF5A3A00), maxLines = 1)
                    }
                }
            } else {
                val size = 26.dp * k
                Box(
                    Modifier
                        .size(size)
                        .background(if (done) colors.accentGreen else colors.bgSecondary, CircleShape)
                        .border(2.dp, colors.outline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) {
                        Icon(Icons.Rounded.Check, null, Modifier.size(size * 0.55f), tint = Color.White)
                    } else {
                        Text("${i + 1}", style = AbTypography.fixed(size.value * 0.5f, FontWeight.ExtraBold), color = colors.textSecondary)
                    }
                }
            }
        }
    }
}

/** The mascot floats gently; the speech bubble above it points at its head. */
@Composable
private fun Mascot(height: androidx.compose.ui.unit.Dp) {
    val transition = rememberInfiniteTransition(label = "mascot")
    val bob by transition.animateFloat(
        initialValue = -3f, targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "mascotBob",
    )
    Image(
        painter = painterResource(R.drawable._mascot_), contentDescription = null,
        modifier = Modifier.height(height).offset(y = bob.dp),
    )
}

/** A speech bubble with a 3D edge; its tail comes out of the bottom and points down at the mascot's head. */
@Composable
private fun SpeechBubble(body: String) {
    val colors = LocalAbColors.current
    val k = responsive
    val tailHeight = 16.dp * k
    val shape = remember(k) { SpeechBubbleShape(tailXDp = 58f * k, tailHeightDp = 16f * k) }
    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind {   // the 3D edge: the same outline, a little lower and darker
                val outline = shape.createOutline(size, layoutDirection, this) as Outline.Generic
                translate(top = 4.dp.toPx()) { drawPath(outline.path, colors.outline) }
            }
            .background(colors.bgSecondary, shape)
            .border(3.dp, colors.outline, shape)
            .padding(start = AppDimens.Dimens16, end = AppDimens.Dimens16, top = AppDimens.Dimens12, bottom = AppDimens.Dimens12 + tailHeight),
    ) {
        Text(body, style = AbTypography.fixed(21f * k, FontWeight.ExtraBold), color = colors.textPrimary)
    }
}

/** Rounded rectangle whose bottom edge carries a tail (centred [tailXDp] from the left) that leans slightly toward the left. */
private class SpeechBubbleShape(private val tailXDp: Float, private val tailHeightDp: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val d = density.density
        val tailH = tailHeightDp * d
        val tailW = 26f * d
        val bodyH = size.height - tailH
        val r = min(20f * d, bodyH / 2f)
        val left = tailXDp * d - tailW / 2f
        val right = left + tailW
        val path = Path().apply {
            moveTo(r, 0f)
            lineTo(size.width - r, 0f)
            arcTo(Rect(size.width - 2 * r, 0f, size.width, 2 * r), -90f, 90f, false)
            lineTo(size.width, bodyH - r)
            arcTo(Rect(size.width - 2 * r, bodyH - 2 * r, size.width, bodyH), 0f, 90f, false)
            lineTo(right, bodyH)
            lineTo(left + tailW * 0.25f, size.height)   // the tip
            lineTo(left, bodyH)
            lineTo(r, bodyH)
            arcTo(Rect(0f, bodyH - 2 * r, 2 * r, bodyH), 90f, 90f, false)
            lineTo(0f, r)
            arcTo(Rect(0f, 0f, 2 * r, 2 * r), 180f, 90f, false)
            close()
        }
        return Outline.Generic(path)
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Parent page, left column: what the child masters (the plans sit right beside it)
// ---------------------------------------------------------------------------------------------------------------------

/** The "why choose us" column: the mascot and title stay in place, everything under them scrolls. (What is free and what is
 *  premium is on the "What's inside" pages before this one.) */
@Composable
private fun ParentLeft() {
    val colors = LocalAbColors.current
    val k = responsive
    val prefs = com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper.current
    val days = com.jigar.me.utils.FreemiumWindow.windowDays(prefs)
    val windowActive = days > 0 && com.jigar.me.utils.FreemiumWindow.phase(prefs) == com.jigar.me.utils.FreemiumWindowLogic.Phase.ACTIVE   // an install with a free week
    // in the vertical middle; if it is too tall for the screen (a short phone, longer text) the whole column shrinks to fit, so no reason is left out
    AbFitToSpace(Modifier.fillMaxSize(), stretchWidth = true) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AppDimens.Dimens8)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens12)) {
                Image(painterResource(R.drawable._mascot_), null, Modifier.height(56.dp * k))
                Column(verticalArrangement = Arrangement.spacedBy((-5).dp * k)) {   // Baloo's line boxes are tall: the subtitle sits close under the title
                    Text(stringResource(R.string.ob_why_title), style = AbTypography.fixed(22f * k, FontWeight.Black), color = colors.textPrimary)
                    Text(stringResource(R.string.ob_why_subtitle), style = AbTypography.fixed(14f * k, FontWeight.SemiBold), color = colors.textSecondary)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(AppDimens.Dimens8)) {
                Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens8)) {
                    StatCard("🌱", "4", stringResource(R.string.ob_stat_learning_levels), Modifier.weight(1f))
                    StatCard("🧮", "8", stringResource(R.string.ob_stat_practice_levels), Modifier.weight(1f))
                    StatCard("🧠", "20", stringResource(R.string.ob_stat_brain_games), Modifier.weight(1f))
                }
                // the other parts of the app, so nothing is missing from the picture
                Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens8)) {
                    AlsoChip("✏️", stringResource(R.string.ob_feat_exercise))
                    AlsoChip("📝", stringResource(R.string.ob_feat_exam))
                    AlsoChip("🎯", stringResource(R.string.ob_feat_ccm))
                }
                Column(verticalArrangement = Arrangement.spacedBy(AppDimens.Dimens8)) {
                    ReasonRow(stringResource(R.string.ob_reason_1))
                    ReasonRow(stringResource(R.string.ob_reason_2))
                    ReasonRow(stringResource(R.string.ob_reason_3))
                    ReasonRow(stringResource(R.string.ob_reason_4))
                    ReasonRow(stringResource(R.string.ob_reason_5))
                }
                // Removed (owner): the "Free for N days, then ..." line under the reasons.
                // if (windowActive) {
                //     Text(
                //         if (com.jigar.me.utils.FreemiumWindow.coreAfterWindow(prefs) >= 2) "Free for $days days, then Free Mode and Level 1 stay free."
                //         else "Free for $days days, then pick a plan to keep going.",
                //         style = AbTypography.fixed(12f * k, FontWeight.SemiBold), color = colors.textSecondary,
                //     )
                // }
            }
        }
    }
}

/** At the bottom of the right side: the trust line and the way to carry on for free. */
@Composable
private fun ParentFooter(onContinueFree: () -> Unit) {
    val colors = LocalAbColors.current
    val k = responsive
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens12)) {
        Text(stringResource(R.string.ob_no_ads), style = AbTypography.fixed(12f * k, FontWeight.SemiBold), color = colors.textSecondary)
        Spacer(Modifier.weight(1f))
        AbButton(stringResource(R.string.ob_continue_free), tone = AbTone.Ghost, size = AbSize.Small, minHeightOverride = 32f, horizontalPaddingOverride = 11f, onClick = onContinueFree)
    }
}

/** A big number over its label. */
@Composable
private fun StatCard(emoji: String, number: String, label: String, modifier: Modifier) {
    val colors = LocalAbColors.current
    val k = responsive
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.background(colors.bgSecondary, shape).border(2.dp, colors.outline, shape).padding(horizontal = AppDimens.Dimens8, vertical = AppDimens.Dimens4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens4)) {
            Text(emoji, fontSize = (22f * k).sp)
            Text(number, style = AbTypography.fixed(28f * k, FontWeight.Black), color = colors.brandPrimary)
        }
        Text(label, style = AbTypography.fixed(12f * k, FontWeight.Bold), color = colors.textSecondary, maxLines = 1)
    }
}

/** A small pill: an emoji and a name. */
@Composable
private fun AlsoChip(emoji: String, name: String) {
    val colors = LocalAbColors.current
    val k = responsive
    Row(
        Modifier.background(colors.brandPrimary.copy(alpha = 0.12f), CircleShape).padding(horizontal = AppDimens.Dimens8, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens4),
    ) {
        Text(emoji, fontSize = (13f * k).sp)
        Text(name, style = AbTypography.fixed(12f * k, FontWeight.Bold), color = colors.textPrimary, maxLines = 1)
    }
}

@Composable
private fun ReasonRow(text: String) {
    val colors = LocalAbColors.current
    val k = responsive
    val lineHeight = 20f * k
    val tick = 18.dp * k
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(AppDimens.Dimens8)) {
        // the tick is centred on the FIRST line (a fixed line height), however many lines the text takes
        Icon(
            Icons.Rounded.CheckCircle, null,
            Modifier.padding(top = ((lineHeight.dp - tick) / 2)).size(tick), tint = colors.accentGreen.abReadable(4.5f),
        )
        Text(
            text,
            style = AbTypography.fixed(14f * k, FontWeight.SemiBold).copy(
                lineHeight = lineHeight.sp,
                lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                    androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.None,
                ),
            ),
            color = colors.textPrimary,
        )
    }
}
