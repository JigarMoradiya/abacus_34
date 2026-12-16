package com.jigar.me.ui.view.home.screens.grade_test

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbButton
import com.jigar.me.ui.view.ab.AbDialog
import com.jigar.me.ui.view.ab.AbSize
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale

/**
 * The ⓘ popup of the Grade Test map (owner 2026-12-16): why the Grade Test helps (practice for real abacus grade exams and
 * competitions) and the certificate's terms (the child solves it alone; an app certificate for encouragement, not from any
 * government, board, school or official body; not a recognised qualification). The two parts side by side, so the whole
 * text fits a landscape phone without scrolling. The same terms are on the website's Terms page. iOS: GradeTestInfoDialog.swift.
 * Owner 2026-12-16: the text is black (near-white in dark mode) and the key words of each line, marked **…** in every
 * language's string, are bold in the app blue (gtHighlight).
 */
@Composable
internal fun GTInfoDialog(onClose: () -> Unit) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    AbDialog(
        title = stringResource(R.string.grade_test_info_title),
        icon = Icons.Rounded.Info,
        onDismiss = onClose,
        widthFraction = 0.9f,
        footer = { AbButton(text = stringResource(R.string.close), tone = AbTone.Purple, size = AbSize.Small, onClick = onClose) },
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp * s), horizontalArrangement = Arrangement.spacedBy(16.dp * s)) {
            InfoSection(
                Modifier.weight(1f), R.string.grade_test_info_why_title, Icons.Rounded.Star, colors.brandPrimary,
                listOf(R.string.grade_test_info_why_1, R.string.grade_test_info_why_2, R.string.grade_test_info_why_3, R.string.grade_test_info_why_4),
            )
            InfoSection(
                Modifier.weight(1f), R.string.grade_test_info_cert_title, Icons.Rounded.WorkspacePremium, Color(0xFFE0A800),
                listOf(R.string.grade_test_info_cert_1, R.string.grade_test_info_cert_2, R.string.grade_test_info_cert_3, R.string.grade_test_info_cert_4),
            )
        }
    }
}

@Composable
private fun InfoSection(modifier: Modifier, title: Int, icon: ImageVector, tone: Color, rows: List<Int>) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp * s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(15.dp * s), tint = tone)
            Box(Modifier.size(6.dp * s))
            Text(stringResource(title), style = AbTypography.fixed(15f * s, FontWeight.ExtraBold), color = colors.textPrimary)
        }
        rows.forEach { row ->
            Row {
                // the dot sits on the middle of the first line (12.5 text in a 1.6 line box)
                Box(Modifier.padding(top = 7.dp * s).size(6.dp * s).background(tone, CircleShape))
                Box(Modifier.size(7.dp * s))
                Text(
                    gtHighlight(stringResource(row), SpanStyle(color = colors.brandPrimary, fontWeight = FontWeight.ExtraBold)),
                    style = AbTypography.fixed(12.5f * s, FontWeight.SemiBold),
                    color = if (colors.isDark) colors.textPrimary else Color.Black,
                )
            }
        }
    }
}

/** The parts between ** markers get [style]; the markers are never shown. A marker without its partner: plain text, markers dropped. */
internal fun gtHighlight(text: String, style: SpanStyle): AnnotatedString {
    val parts = text.split("**")
    if (parts.size % 2 == 0) return AnnotatedString(parts.joinToString(""))
    return buildAnnotatedString {
        parts.forEachIndexed { i, part -> if (i % 2 == 1) withStyle(style) { append(part) } else append(part) }
    }
}
