package com.jigar.me.ui.view.home.common_ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbDialog
import com.jigar.me.ui.view.ab.AbFlowLayout
import com.jigar.me.ui.view.ab.AbPickChip
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.home.common_ui.dialogs.PopupOnce
import kotlinx.coroutines.delay

/** How long the picked answer shows before the dialog closes. */
private const val CLOSE_PAUSE_MS = 450L

/** The answers, in the order shown (ids as InstallSourceManager.FOUND_VIA and the iPhone). */
private val FOUND_VIA_CHOICES = listOf(
    "youtube" to R.string.found_via_youtube,
    "instagram" to R.string.found_via_instagram,
    "facebook" to R.string.found_via_facebook,
    "google" to R.string.found_via_google,
    "friend" to R.string.found_via_friend,
    "school" to R.string.found_via_school,
    "other" to R.string.found_via_other,
)

/**
 * "How did you find this app?" — asked once on a new install that did not come from an ad link (InstallSourceManager).
 * One tap on an answer sends it and closes; Skip or Back close without an answer. Only the first tap after a short quiet
 * time counts (PopupOnce): a child tapping Home as it appears does not answer or skip it by accident. The picked chip
 * lights up and the dialog stays a moment before it closes, so a quick second tap lands on it, not on the Home tile below.
 * iOS mirror: FoundViaDialog.swift
 */
@Composable
fun FoundViaDialog(onAnswer: (String) -> Unit, onSkip: () -> Unit) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val once = remember { PopupOnce(System.currentTimeMillis()) }
    // the answer taken ("" = Skip); sent when the short pause is over
    var picked by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(picked) {
        val p = picked ?: return@LaunchedEffect
        delay(CLOSE_PAUSE_MS)
        if (p.isEmpty()) onSkip() else onAnswer(p)
    }
    val skip = { if (once.take(System.currentTimeMillis())) picked = "" }
    AbDialog(
        title = stringResource(R.string.found_via_title),
        icon = Icons.Rounded.Favorite,
        accent = colors.brandPrimary,
        onDismiss = skip,
        widthFraction = 0.66f,
        dismissOnScrimTap = false,
        footer = { AbButton(text = stringResource(R.string.found_via_skip), tone = AbTone.Ghost, size = AbSize.Small, onClick = skip) },
    ) {
        Text(
            stringResource(R.string.found_via_message),
            style = AbTypography.body(s),
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp * s),
        )
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            AbFlowLayout(spacing = 10.dp * s, rowSpacing = 10.dp * s) {
                FOUND_VIA_CHOICES.forEach { (id, label) ->
                    AbPickChip(label = stringResource(label), selected = picked == id, minWidth = 96.dp) { if (once.take(System.currentTimeMillis())) picked = id }
                }
            }
        }
    }
}
