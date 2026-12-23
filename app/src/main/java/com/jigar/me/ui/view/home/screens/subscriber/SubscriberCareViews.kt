package com.jigar.me.ui.view.home.screens.subscriber

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbConfirmDialog
import com.jigar.me.ui.view.ab.AbDialog
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.utils.subscriber.SubscriberCareLive
import java.util.Date

/**
 * Home's subscriber pieces (2026-12-23): the "Premium ends on X" chip (auto-renew off, paid days left; in the bottom-left slot like
 * the offer chip) with its dialog, the one-time "You're on the free version" message, and My Premium's "Before you go" sheet.
 * Same as iOS SubscriberCareViews.
 */
@Composable
fun PremiumEndsChip(endDate: Date, onClick: () -> Unit) {
    val colors = LocalAbColors.current
    val gold = Color(0xFFF5A623)
    val ink = if (colors.isDark) Color(0xFFFFCC80) else Color(0xFFB45309)
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .widthIn(max = (LocalConfiguration.current.screenWidthDp * 0.31f).dp)
            .background(gold.copy(alpha = if (colors.isDark) 0.22f else 0.14f), shape)
            .border(1.dp, gold.copy(alpha = if (colors.isDark) 0.7f else 0.5f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.WorkspacePremium, null, Modifier.size(14.dp), tint = gold)
        Column {
            Text(stringResource(R.string.sub_ends_chip, SubscriberCareLive.dateText(endDate)), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, style = AbTypography.fixed(11f, FontWeight.Bold))
            Text(stringResource(R.string.sub_keep_learning), color = ink.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = AbTypography.fixed(9f, FontWeight.SemiBold))
        }
    }
}

/** "Premium ends on X": Turn on renewal (the grown-up question, then the store page) or Not now (hidden for 3 days). */
@Composable
fun PremiumEndsDialog(endDate: Date, onTurnOn: () -> Unit, onNotNow: () -> Unit) {
    AbConfirmDialog(
        title = stringResource(R.string.sub_ends_chip, SubscriberCareLive.dateText(endDate)),
        message = stringResource(R.string.sub_ends_message),
        positiveText = stringResource(R.string.sub_turn_on),
        negativeText = stringResource(R.string.sub_not_now),
        icon = Icons.Rounded.WorkspacePremium,
        destructive = false,
        onNegative = onNotNow,
        onDismiss = onNotNow,
        onPositive = onTurnOn,
    )
}

/** Once, when this phone's store Premium has ended: what stays free, and See plans. */
@Composable
fun FreeVersionDialog(stillFree: List<Int>, onSeePlans: () -> Unit, onClose: () -> Unit) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    AbDialog(
        title = stringResource(R.string.sub_free_title),
        icon = Icons.Rounded.CardGiftcard,
        accent = colors.brandPrimary,
        onDismiss = onClose,
        widthFraction = 0.62f,
    ) {
        Text(stringResource(R.string.sub_free_lead), style = AbTypography.fixed(14f * s, FontWeight.SemiBold), color = colors.textSecondary)
        // two columns when the list is long, so it fits a landscape phone without scrolling
        val rows = if (stillFree.size > 2) stillFree.chunked(2) else stillFree.map { listOf(it) }
        Column(Modifier.fillMaxWidth().padding(top = 6.dp * s), verticalArrangement = Arrangement.spacedBy(6.dp * s)) {
            rows.forEach { pair ->
                Row(Modifier.fillMaxWidth()) {
                    pair.forEach { text ->
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp * s)) {
                            Icon(Icons.Rounded.CheckCircle, null, Modifier.size(15.dp * s), tint = colors.accentGreen)
                            Text(stringResource(text), style = AbTypography.fixed(14f * s, FontWeight.SemiBold), color = colors.textPrimary, maxLines = 2)
                        }
                    }
                    if (pair.size == 1 && stillFree.size > 2) Row(Modifier.weight(1f)) {}
                }
            }
        }
        // the buttons in a row under the text, like AbConfirmDialog (a footer would sit in the title row)
        Row(Modifier.fillMaxWidth().padding(top = 14.dp * s), horizontalArrangement = Arrangement.spacedBy(12.dp * s)) {
            AbButton(text = stringResource(R.string.sub_ok), modifier = Modifier.weight(1f), tone = AbTone.Ghost, size = AbSize.Medium,
                fillWidth = true, onClick = onClose)
            AbButton(text = stringResource(R.string.sub_see_plans), modifier = Modifier.weight(1f), tone = AbTone.Primary, size = AbSize.Medium,
                icon = Icons.Rounded.WorkspacePremium, fillWidth = true, onClick = onSeePlans)
        }
    }
}

/**
 * "Before you go" (My Premium's Manage subscription): what the child would lose, Keep Premium, Take a break (Google Play's pause, on
 * the same Play Store page) or on to the Play Store.
 */
@Composable
fun BeforeYouGoDialog(onKeep: () -> Unit, onTakeBreak: () -> Unit, onContinue: () -> Unit) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val losses = listOf(R.string.sub_loss_levels, R.string.sub_loss_practice, R.string.sub_loss_grade, R.string.sub_loss_games)
    AbDialog(
        title = stringResource(R.string.sub_before_title),
        icon = Icons.Rounded.Favorite,
        accent = colors.accentPink,
        onDismiss = onKeep,
        widthFraction = 0.72f,
    ) {
        Text(stringResource(R.string.sub_before_lead), style = AbTypography.fixed(14f * s, FontWeight.SemiBold), color = colors.textSecondary)
        Column(Modifier.fillMaxWidth().padding(top = 4.dp * s), verticalArrangement = Arrangement.spacedBy(5.dp * s)) {
            losses.forEach { text ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp * s)) {
                    Icon(Icons.Rounded.Lock, null, Modifier.size(13.dp * s), tint = colors.danger)
                    Text(stringResource(text), style = AbTypography.fixed(14f * s, FontWeight.SemiBold), color = colors.textPrimary)
                }
            }
        }
        Text(stringResource(R.string.sub_take_break_hint), style = AbTypography.fixed(12f * s, FontWeight.Medium), color = colors.textSecondary,
            modifier = Modifier.padding(top = 6.dp * s))
        // the buttons in a row under the text, like AbConfirmDialog (a footer would sit in the title row)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp * s), horizontalArrangement = Arrangement.spacedBy(10.dp * s)) {
            AbButton(text = stringResource(R.string.sub_continue_play), modifier = Modifier.weight(1f), tone = AbTone.Ghost, size = AbSize.Small,
                fillWidth = true, onClick = onContinue)
            AbButton(text = stringResource(R.string.sub_take_break), modifier = Modifier.weight(1f), tone = AbTone.Secondary, size = AbSize.Small,
                icon = Icons.Rounded.PauseCircle, fillWidth = true, onClick = onTakeBreak)
            AbButton(text = stringResource(R.string.sub_keep), modifier = Modifier.weight(1f), tone = AbTone.Success, size = AbSize.Small,
                icon = Icons.Rounded.WorkspacePremium, fillWidth = true, onClick = onKeep)
        }
    }
}
