package com.jigar.me.ui.view.home.screens.worksheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.data.local.data.DeviceInfo
import com.jigar.me.ui.view.ab.AbBackground
import com.jigar.me.ui.view.ab.AbShapes
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.AbSound
import com.jigar.me.ui.view.ab.AbTheme
import com.jigar.me.ui.view.ab.AbTopBar
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.AbWorld
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.LtrIsland
import com.jigar.me.ui.view.ab.abDarkened
import com.jigar.me.ui.view.ab.abSquash
import com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper
import com.jigar.me.ui.view.home.theme.AppDimens

/*
 * The Worksheets home: 3 cards only (owner 2026-12-04): Addition & Subtraction, Multiplication, Division. Each card shows
 * a small real sheet made with its last filters; one tap opens the maker with a new sheet ready to print.
 * iOS mirror: Abacus/Main/Worksheets/WorksheetsHomeView.swift
 */
@Composable
fun WorksheetsHomeScreen(onBack: () -> Unit, onOpenCard: (WSCard) -> Unit) {
    AbTheme {
        val colors = LocalAbColors.current
        val s = LocalAbScale.current.factor
        Box(Modifier.fillMaxSize()) {
            AbBackground(AbWorld.Lagoon, Modifier.fillMaxSize())
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                AbTopBar(
                    title = stringResource(R.string.ws_title),
                    onBack = onBack,
                    modifier = Modifier.padding(start = DeviceInfo.screenHorizontalPadding(), end = AppDimens.Dimens16, top = DeviceInfo.screenTopPadding()),
                )
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    val hint = 26.dp * s
                    val tileH = minOf(maxHeight - hint - 24.dp * s, 420.dp * s)
                    val tileW = minOf((maxWidth - 22.dp * s * 2 - 32.dp * s) / 3, tileH * 0.82f)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp * s)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(22.dp * s)) {
                            WSCard.entries.forEach { card -> WorksheetCardTile(card, tileW, tileH) { onOpenCard(card) } }
                        }
                        Box(Modifier.height(hint), contentAlignment = Alignment.Center) {
                            AbShrinkText(
                                stringResource(R.string.ws_home_hint),
                                style = AbTypography.fixed(13f * s, FontWeight.SemiBold),
                                color = colors.textPrimary,
                                minScale = 0.7f,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** A card: a small real sheet on top, the card's sign and name below. */
@Composable
private fun WorksheetCardTile(card: WSCard, width: Dp, height: Dp, onClick: () -> Unit) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val context = LocalContext.current
    val prefs = LocalPreferencesHelper.current
    val configuration = LocalConfiguration.current
    val o = remember { WorksheetStore.options(prefs, card) }
    val prims = remember(o, configuration) { WorksheetPage.build(card, o, seed = 20261204, answers = false, text = WorksheetStore.text(context)).prims }
    val ratio = WorksheetPDF.ratio(o.paper)
    val label = 40.dp * s
    val pageH = height - label - 30.dp * s
    val pageW = minOf(width - 24.dp * s, pageH * ratio)
    val edge = 6.dp * s
    Column(
        Modifier
            .abSquash(
                face = colors.bgSecondary, edge = card.accent.abDarkened(0.2f), stroke = card.accent,
                cornerRadius = AbShapes.lg * s, edgeHeight = edge, sound = AbSound.Button, onClick = onClick,
            )
            .size(width, height - edge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp * s, Alignment.CenterVertically),
    ) {
        Box(Modifier.height(pageH - edge), contentAlignment = Alignment.Center) {
            val shape = RoundedCornerShape(4.dp * s)
            // the printed page reads left to right inside (its Arabic header aligns itself)
            LtrIsland {
                WorksheetPageCanvas(
                    prims,
                    Modifier
                        .size(pageW, pageW / ratio)
                        .shadow(3.dp * s, shape, ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.12f))
                        .clip(shape)
                        .border(1.dp, colors.outline, shape),
                )
            }
        }
        Row(
            Modifier.height(label).padding(horizontal = 6.dp * s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp * s),
        ) {
            Box(Modifier.size(32.dp * s).background(card.accent, CircleShape), contentAlignment = Alignment.Center) {
                Text(card.symbol, style = AbTypography.fixed(18f * s, FontWeight.Black), color = Color.White, maxLines = 1, softWrap = false)
            }
            AbShrinkText(
                stringResource(card.titleRes),
                style = AbTypography.fixed(15f * s, FontWeight.ExtraBold),
                color = colors.textPrimary,
                minScale = 0.6f,
                maxLines = 2,
                textAlign = TextAlign.Start,
                modifier = Modifier.widthIn(max = width - 32.dp * s - 8.dp * s - 12.dp * s - 12.dp * s),
            )
        }
    }
}
