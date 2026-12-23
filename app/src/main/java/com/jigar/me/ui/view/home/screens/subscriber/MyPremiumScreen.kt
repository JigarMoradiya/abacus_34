package com.jigar.me.ui.view.home.screens.subscriber

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.jigar.me.R
import com.jigar.me.data.local.data.DeviceInfo
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.ui.view.ab.AbBackground
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbCard
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AbTopBar
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.AbWorld
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.home.theme.AppDimens
import com.jigar.me.utils.RevenueCatHelper
import com.jigar.me.utils.subscriber.PremiumStatus
import com.jigar.me.utils.subscriber.SubscriberCareLive

/** What Premium gives the child (owner 2026-12-23: practice, exams, exercise and Custom Challenge together; Math Game Zone named). */
internal val premiumBenefits: List<Pair<ImageVector, Int>> = listOf(
    Icons.Rounded.Map to R.string.sub_benefit_levels,
    Icons.Rounded.GridView to R.string.sub_benefit_practice,
    Icons.Rounded.EmojiEvents to R.string.sub_benefit_grade,
    Icons.Rounded.SportsEsports to R.string.sub_benefit_games,
    Icons.Rounded.BarChart to R.string.sub_benefit_report,
)

/**
 * "My Premium" (2026-12-23): the Parent page's Subscription row for a Premium parent. The plan and when it renews (or ends), what
 * Premium gives the child, and Manage subscription (the Parent page already asked the grown-up question): a "Before you go" sheet
 * that reminds the parent what the child would lose, Take a break (Google Play's pause), or on to the Play Store's subscription page.
 * Free parents still get the plans screen. Same as iOS MyPremiumView.
 */
@Composable
fun MyPremiumRoute(prefs: AppPreferencesHelper, onBackClick: () -> Unit) {
    val context = LocalContext.current
    val info by RevenueCatHelper.customerInfoFlow.collectAsState()
    // the Play Store page may have turned auto-renew on or off: a new customer from RevenueCat redraws the status
    val status = remember(info) { SubscriberCareLive.status(prefs) }
    var showBeforeYouGo by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (com.jigar.me.BuildConfig.DEBUG && SubscriberCareLive.debugBeforeYouGo) showBeforeYouGo = true
    }
    val openStore = {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, SubscriberCareLive.managementUrl.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        Unit
    }

    Box(Modifier.fillMaxSize()) {
        AbBackground(AbWorld.Lagoon, Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            AbTopBar(
                title = stringResource(R.string.sub_my_premium),
                onBack = onBackClick,
                modifier = Modifier.padding(start = DeviceInfo.screenHorizontalPadding(), end = AppDimens.Dimens16, top = DeviceInfo.screenTopPadding()),
            )
            val s = LocalAbScale.current.factor
            Row(
                Modifier.fillMaxWidth().padding(start = DeviceInfo.screenHorizontalPadding(), end = AppDimens.Dimens16).padding(top = 14.dp * s),
                horizontalArrangement = Arrangement.spacedBy(16.dp * s),
            ) {
                PlanCard(status, Modifier.weight(1f)) { showBeforeYouGo = true }
                BenefitsCard(Modifier.weight(1f))
            }
        }
        if (showBeforeYouGo) {
            BeforeYouGoDialog(
                onKeep = { showBeforeYouGo = false },
                onTakeBreak = { showBeforeYouGo = false; openStore() },
                onContinue = { showBeforeYouGo = false; openStore() },
            )
        }
    }
}

@Composable
private fun PlanCard(status: PremiumStatus, modifier: Modifier, onManage: () -> Unit) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val gold = Color(0xFFF5A623)
    val shape = RoundedCornerShape(20.dp * s)
    val title = when (status) {
        is PremiumStatus.Renews -> stringResource(SubscriberCareLive.planTitleRes(status.kind))
        is PremiumStatus.Ends -> stringResource(SubscriberCareLive.planTitleRes(status.kind))
        PremiumStatus.Lifetime -> stringResource(R.string.sub_plan_lifetime)
        else -> stringResource(R.string.sub_premium)
    }
    val line = when (status) {
        is PremiumStatus.Renews -> stringResource(R.string.sub_renews_on, SubscriberCareLive.dateText(status.date))
        is PremiumStatus.Ends -> stringResource(R.string.sub_ends_on, SubscriberCareLive.dateText(status.date))
        PremiumStatus.Lifetime -> stringResource(R.string.sub_lifetime_line)
        else -> stringResource(R.string.sub_active_line)
    }
    val canManage = status is PremiumStatus.Renews || status is PremiumStatus.Ends
    Column(
        modifier
            // a solid card with a light gold tint (a see-through tint looked muddy over the sky background)
            .background(colors.bgSecondary, shape)
            .background(gold.copy(alpha = if (colors.isDark) 0.16f else 0.10f), shape)
            .border(2.dp, gold.copy(alpha = if (colors.isDark) 0.55f else 0.45f), shape)
            .padding(16.dp * s),
        verticalArrangement = Arrangement.spacedBy(6.dp * s),
    ) {
        Icon(Icons.Rounded.WorkspacePremium, null, Modifier.size(30.dp * s), tint = gold)
        Text(title, style = AbTypography.fixed(22f * s, FontWeight.ExtraBold), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(line, style = AbTypography.fixed(15f * s, FontWeight.SemiBold), color = if (status is PremiumStatus.Ends) colors.danger else colors.textSecondary)
        if (canManage) {
            AbButton(
                text = stringResource(R.string.sub_manage), tone = AbTone.Primary, size = AbSize.Small, icon = Icons.Rounded.Settings,
                fillWidth = true, modifier = Modifier.padding(top = 8.dp * s), onClick = onManage,
            )
        }
    }
}

@Composable
private fun BenefitsCard(modifier: Modifier) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val tones = listOf(colors.brandPrimary, colors.accentPurple, Color(0xFFE0A100), colors.accentPink, colors.accentGreen)
    AbCard(modifier) {
        Text(stringResource(R.string.sub_your_child_has), style = AbTypography.fixed(16f * s, FontWeight.ExtraBold), color = colors.textPrimary,
            modifier = Modifier.padding(bottom = 4.dp * s))
        Column(verticalArrangement = Arrangement.spacedBy(7.dp * s)) {
            premiumBenefits.forEachIndexed { index, (icon, text) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
                    Box(Modifier.size(26.dp * s).background(tones[index % tones.size], CircleShape), contentAlignment = Alignment.Center) {
                        Icon(icon, null, Modifier.size(15.dp * s), tint = Color.White)
                    }
                    Text(stringResource(text), style = AbTypography.fixed(13.5f * s, FontWeight.SemiBold), color = colors.textPrimary)
                }
            }
        }
    }
}
