package com.jigar.me.ui.view.home.screens.reports.report

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbHeroBadge
import com.jigar.me.ui.view.ab.AbShapes
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.abBlended
import com.jigar.me.ui.view.ab.abChunkyFace
import com.jigar.me.ui.view.ab.abDarkened

/**
 * On top of a free parent's blurred report: "Your child's report is ready", in the History upgrade strip's gold style (gold
 * badge, gold strip on top, cream face), with "View plans", which opens the reports paywall sheet. iOS mirror: ReportLockCard.swift
 */
@Composable
fun ReportLockCard(onPlans: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val gold = Color(0xFFFFB800)
    val shape = RoundedCornerShape(AbShapes.lg * s)
    Box(
        modifier
            .padding(horizontal = 16.dp * s)
            .widthIn(max = 400.dp * s)
            .fillMaxWidth()
            .abChunkyFace(
                face = if (colors.isDark) Color(0xFF3A3216) else Color(0xFFFFF6D6),
                edge = gold.abDarkened(0.25f), stroke = null,
                cornerRadius = AbShapes.lg * s, edgeHeight = 5.dp * s,
            )
            .clip(shape)
            .border(2.5.dp, gold.copy(alpha = 0.9f), shape),
    ) {
        // the gold strip along the top
        Box(
            Modifier.fillMaxWidth().height(10.dp * s)
                .background(Brush.verticalGradient(listOf(gold.abBlended(Color.White, 0.25f), gold))),
        )
        Column(
            Modifier.fillMaxWidth().padding(start = 26.dp * s, end = 26.dp * s, top = 24.dp * s, bottom = 18.dp * s),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp * s),
        ) {
            AbHeroBadge(Icons.Rounded.WorkspacePremium, accent = gold, size = 58.dp * s)
            Text(
                stringResource(R.string.report_lock_title),
                style = AbTypography.fixed(20f * s, FontWeight.ExtraBold),
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.report_lock_subtitle),
                style = AbTypography.fixed(14f * s, FontWeight.SemiBold),
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
            AbButton(
                text = stringResource(R.string.view_plans),
                painterIcon = painterResource(R.drawable.crown),
                tone = AbTone.Warning,
                size = AbSize.Medium,
                modifier = Modifier.padding(top = 4.dp * s),
                onClick = onPlans,
            )
        }
    }
}
