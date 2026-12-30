package com.jigar.me.ui.view.ab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jigar.me.utils.extensions.openFeedbackMail
import com.jigar.me.utils.extensions.openURL

/**
 * Debug-only gallery of every kit component, reachable with
 * `adb shell am start -n <pkg>/com.jigar.me.ui.view.home.HomeActivity --es ab_screen kit [--ez ab_dark true]`.
 * Lets a component be checked in light and dark, on phone and tablet, without walking the app.
 */
object AbDebugScreens {
    @Composable
    fun Render(name: String, dark: Boolean) {
        AbTheme(forcing = if (dark) AbThemeMode.Dark else AbThemeMode.Light) {
            when (name) {
                "kit" -> AbKitGallery()
                // the abacus with the toy frame: a 13-rod practice abacus, a 7-rod exercise one, and Free Mode with the tags
                "toy" -> AbToyAbacusPreview(13, com.jigar.me.utils.AppConstants.AbacusScreen.screenTypeAbacusPractice, false)
                "toy7" -> AbToyAbacusPreview(7, com.jigar.me.utils.AppConstants.AbacusScreen.screenTypeExercise, false)
                "toyfree" -> AbToyAbacusPreview(13, com.jigar.me.utils.AppConstants.AbacusScreen.screenTypeFreeMode, true)
                "art" -> AbArtPreview()
                "board" -> AbBoardPreview()
                "paywall" -> AbPaywallPreview()
                // My Premium (2026-12-23), with `--es ab_sub_status renews|ends|lifetime|active` and `--ez ab_before_you_go true`
                "mypremium" -> com.jigar.me.ui.view.home.screens.subscriber.MyPremiumRoute(
                    prefs = com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper.current, onBackClick = {})
                "paywalloffer" -> AbPaywallPreview(timedOffer = true)
                "paywallbiggest" -> AbPaywallPreview(campaign = true)
                "purchasebiggest" -> AbPurchasePreview(campaign = true)
                "onboardingbiggest" -> AbOnboardingPreview(99, campaign = true)   // 99 = the last page (the plans), however many pages come before it
                "paywallbiggestlife" -> AbPaywallPreview(campaign = true, campaignLifetime = true)
                "purchasebiggestlife" -> AbPurchasePreview(campaign = true, campaignLifetime = true)
                "onboardingbiggestlife" -> AbOnboardingPreview(99, campaign = true, campaignLifetime = true)
                "purchase" -> AbPurchasePreview()
                "purchaseoffer" -> AbPurchasePreview(timedOffer = true)
                "paywallstore" -> AbPaywallPreview(storeOffer = 1)       // a Play Console discount offer on the lifetime plan (percentage)
                "paywallstore2" -> AbPaywallPreview(storeOffer = 2)      // ... an absolute amount off
                "purchasestore" -> AbPurchasePreview(storeOffer = 1)
                "purchasestore2" -> AbPurchasePreview(storeOffer = 2)
                "purchasebought" -> AbPurchaseBoughtPreview()
                "featurelist" -> com.jigar.me.ui.view.home.screens.onboarding.FeatureListScreen(onClose = {})
                "weekly" -> AbWeeklyPreview(true)
                "weekly2" -> AbWeeklyPreview(false)
                "gameresult" -> AbGameResultPreview(3)
                "characters" -> AbCharactersPreview(false)
                "characters2" -> AbCharactersPreview(true)
                "gameresult1" -> AbGameResultPreview(1)
                "account" -> AbAccountPreview()
                "reports" -> AbReportsPreview()
                "ccmresult" -> AbCcmResultPreview(true)
                "ccmwrong" -> AbCcmResultPreview(false)
                // dialogs and sheets that are otherwise reached through several taps (checked per language)
                // the "You finished Level 1!" card: free user / subscriber (stars come from the phone: l1_quiz_stars_1..5)
                "l1complete" -> Box(Modifier.fillMaxSize()) { AbBackground(AbWorld.Meadow); com.jigar.me.ui.view.home.screens.levels.LevelCompleteCard(com.jigar.me.ui.view.home.screens.levels.LevelCompleteKind.LEVEL1, "preview", {}, {}, previewSubscribed = false) }
                "l1completesub" -> Box(Modifier.fillMaxSize()) { AbBackground(AbWorld.Meadow); com.jigar.me.ui.view.home.screens.levels.LevelCompleteCard(com.jigar.me.ui.view.home.screens.levels.LevelCompleteKind.LEVEL1, "preview", {}, {}, previewSubscribed = true) }
                "l2freecomplete" -> Box(Modifier.fillMaxSize()) { AbBackground(AbWorld.Sunset); com.jigar.me.ui.view.home.screens.levels.LevelCompleteCard(com.jigar.me.ui.view.home.screens.levels.LevelCompleteKind.LEVEL2_FREE, "preview", {}, {}, previewSubscribed = false) }
                "l2donecomplete" -> Box(Modifier.fillMaxSize()) { AbBackground(AbWorld.Sunset); com.jigar.me.ui.view.home.screens.levels.LevelCompleteCard(com.jigar.me.ui.view.home.screens.levels.LevelCompleteKind.LEVEL2_DONE, "preview", {}, {}, previewSubscribed = true) }
                "parentgate" -> Box(Modifier.fillMaxSize()) { AbBackground(AbWorld.Meadow); AbParentalGate(onSuccess = {}, onClose = {}) }
                "review" -> Box(Modifier.fillMaxSize()) { AbBackground(AbWorld.Meadow); com.jigar.me.ui.view.home.common_ui.sheets.ReviewGateBottomSheet(visible = true, onDismiss = {}, onPositive = {}, onNegative = {}) }
                "review2" -> AbReviewFlowPreview()   // the day-2 popup with the real thumbs flow: up = Play Store, down = feedback page, send = mail
                "feedback" -> {   // sends the real mail, to see the draft
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    val prefs = com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper.current
                    com.jigar.me.ui.view.home.common_ui.sheets.ReviewFeedbackPage(visible = true, onClose = {}, onSubmit = { r, d -> ctx.openFeedbackMail(prefs, r.mailText, d) })
                }
                "comingsoon" -> Box(Modifier.fillMaxSize()) { AbBackground(AbWorld.Meadow); com.jigar.me.ui.view.home.screens.abacus_practice.set_list.ComingSoonSign(Modifier.fillMaxSize()) }
                "badges" -> Box(Modifier.fillMaxSize()) { AbBackground(AbWorld.Meadow); Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { com.jigar.me.ui.view.home.common_ui.MadeInIndiaBadge(); com.jigar.me.ui.view.home.common_ui.SafeAdFreeBadge() } }
                // the first-launch tutorial, page N of 6 (6 = the plans page): `--es ab_screen onboarding6`
                // worksheets: `worksheets`, `worksheetmaker:N`, `worksheetfilters:N`, `worksheetpreset:N`, `worksheetpresetfilters:N` (see WorksheetPreviews)
                else -> when {
                    name.startsWith("onboarding") -> AbOnboardingPreview(name.removePrefix("onboarding").toIntOrNull() ?: 1)
                    com.jigar.me.ui.view.home.screens.worksheets.WorksheetPreviews.handles(name) -> com.jigar.me.ui.view.home.screens.worksheets.WorksheetPreviews.Render(name)
                    // Grade Test: `gradetest`, `gradetest-start:N`, `gradetest-play:N`, `gradetest-result:N:pass|fail`, `gradetest-cert:N`, `gradetest-certs`
                    com.jigar.me.ui.view.home.screens.grade_test.GradeTestPreviews.handles(name) -> com.jigar.me.ui.view.home.screens.grade_test.GradeTestPreviews.Render(name)
                    // Championship: `competition-event:soon|register|guest|joined|contest|done|results`, `competition-join`,
                    // `competition-play:visual|missing|beads|missingbeads|read|set|times|fact|flash|flashbeads|listen|mental`,
                    // `competition-done`, `competition-result:champion|runner_up_1|perfect|superstar|outstanding|excellent|very_good|good_effort`
                    name.startsWith("competition-") -> com.jigar.me.ui.view.home.screens.competition.CompetitionRoute(onBack = {}, preview = name)
                    else -> AbKitGallery()
                }
            }
        }
    }
}

@Composable
fun AbKitGallery() {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    var on by remember { mutableStateOf(true) }
    var off by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        AbBackground(AbWorld.Meadow)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp * s),
        ) {
            AbTopBar(title = "Kit Gallery", onBack = {}) { AbChip("Step by step", AbTone.Primary) }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp * s), verticalAlignment = Alignment.CenterVertically) {
                AbButton("Primary", tone = AbTone.Primary, onClick = {})
                AbButton("Secondary", tone = AbTone.Secondary, onClick = {})
                AbButton("Success", tone = AbTone.Success, icon = Icons.Rounded.PlayArrow, onClick = {})
                AbButton("Warning", tone = AbTone.Warning, onClick = {})
                AbButton("Pink", tone = AbTone.Pink, onClick = {})
                AbButton("Purple", tone = AbTone.Purple, onClick = {})
                AbButton("Danger", tone = AbTone.Danger, onClick = {})
                AbButton("Ghost", tone = AbTone.Ghost, onClick = {})
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp * s), verticalAlignment = Alignment.CenterVertically) {
                AbButton("Compact", size = AbSize.Compact, onClick = {})
                AbButton("Small", size = AbSize.Small, onClick = {})
                AbButton("Medium", size = AbSize.Medium, onClick = {})
                AbButton("Large", size = AbSize.Large, icon = Icons.Rounded.PlayArrow, onClick = {})
                AbButton("Disabled", enabled = false, onClick = {})
                AbButton("Disabled", tone = AbTone.Success, enabled = false, onClick = {})
                AbIconButton(Icons.Rounded.Settings, onClick = {})
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp * s), verticalAlignment = Alignment.Top) {
                AbCard(Modifier.width(260.dp * s)) {
                    Text("Meet the Abacus", style = AbTypography.headline(s), color = colors.textPrimary)
                    Text("Baloo 2 body text on a kit card.", style = AbTypography.body(s), color = colors.textSecondary)
                    AbProgressBar(filled = 3, total = 10)
                }
                Column(Modifier.width(280.dp * s), verticalArrangement = Arrangement.spacedBy(8.dp * s)) {
                    AbToggle(isOn = on, label = "Display current number", onChange = { on = it })
                    AbToggle(isOn = off, label = "Dark mode", onChange = { off = it })
                    AbBeadStars(earned = 2)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp * s)) {
                        colors.placeValue.forEach { AbBead(it) }
                    }
                    AbCountPill("Question 3 of 10", onColor = false)
                }
                Text("Display\n0123456789\n12 + 34 = 46", style = AbTypography.number(s), color = colors.textPrimary)
            }
        }
    }
}


/** Debug preview of the abacus drawn with the toy frame. */
@Composable
private fun AbToyAbacusPreview(columns: Int, screenType: String, freeMode: Boolean) {
    val abacusData = remember { com.jigar.me.ui.view.base.abacus_base.AbacusCalculations(columns) }
    Box(Modifier.fillMaxSize()) {
        AbBackground(AbWorld.Meadow)
        Box(Modifier.fillMaxSize().padding(top = 110.dp, start = 40.dp), contentAlignment = Alignment.TopStart) {
            com.jigar.me.ui.view.base.abacus_base.components.abacus_canvas.AbacusWithDecimalCanvas(
                selectedTheme = "poligon_purple",
                screenType = screenType,
                isFreeModeOn = freeMode,
                isBeadSoundOn = false,
                isDisplayCurrentAbacusInput = true,
                abacusData = abacusData,
                numberOfColumns = columns,
                rodMovement = emptyList(),
                showDirectionHint = false,
                abacusType = "step_by_step_answer",
                frameStyle = AbacusFrameStyle.Toy,
                onRodMovementChange = {},
                onShowDirectionHintsChange = {},
                onShowHighlighterChange = {},
                onReset = {},
                onNext = {},
            )
        }
    }
}


/** Debug preview of the drawn artwork: menu tiles, level characters and the Exercise art. */
@Composable
private fun AbArtPreview() {
    val colors = LocalAbColors.current
    Box(Modifier.fillMaxSize()) {
        AbBackground(AbWorld.Meadow)
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AbMenuKind.entries.forEach { AbMenuTile(it, 150.dp) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (level in 1..10) Box(Modifier.width(90.dp).height(120.dp)) { AbCritterView(level) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                for (page in 0..2) Box(Modifier.width(220.dp).height(150.dp).background(colors.bgSecondary)) {
                    ExercisePageDecor(page); Box(Modifier.align(Alignment.Center)) { ExercisePageArt(page) }
                }
                for (page in 0..2) Box(Modifier.width(150.dp).height(150.dp).background(colors.bgSecondary)) { ExerciseQuestionDecor(page) }
            }
        }
    }
}

/** The day-2 review popup as it behaves on Home (debug only, `--es ab_screen review2`): thumb up opens the Play Store, thumb down opens
 *  the feedback page, back there returns to the popup, Send opens the mail draft. */
@Composable
private fun AbReviewFlowPreview() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper.current
    var showPopup by remember { mutableStateOf(true) }
    var showFeedback by remember { mutableStateOf(false) }
    var gateAction by remember { mutableStateOf<(() -> Unit)?>(null) }   // the grown-up question, like on Home
    Box(Modifier.fillMaxSize()) {
        AbBackground(AbWorld.Meadow)
        com.jigar.me.ui.view.home.common_ui.sheets.Day2ReviewGateBottomSheet(
            visible = showPopup,
            onDismiss = {},
            onLike = { gateAction = { ctx.openURL("https://play.google.com/store/apps/details?id=${ctx.packageName}") } },
            onDislike = { showPopup = false; showFeedback = true },
        )
        com.jigar.me.ui.view.home.common_ui.sheets.ReviewFeedbackPage(
            visible = showFeedback,
            onClose = { showFeedback = false; showPopup = true },
            onSubmit = { r, d -> gateAction = { ctx.openFeedbackMail(prefs, r.mailText, d) } },
        )
        if (gateAction != null) {
            com.jigar.me.ui.view.ab.AbParentalGate(onSuccess = { gateAction?.invoke(); gateAction = null }, onClose = { gateAction = null })
        }
    }
}
