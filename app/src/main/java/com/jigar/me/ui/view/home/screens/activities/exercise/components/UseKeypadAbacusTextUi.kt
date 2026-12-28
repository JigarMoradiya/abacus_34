package com.jigar.me.ui.view.home.screens.activities.exercise.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AB_SF_TO_VECTOR
import com.jigar.me.ui.view.ab.AbMenuIcon
import com.jigar.me.ui.view.ab.AbMenuKind
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.abBlended
import com.jigar.me.ui.view.ab.abDarkened
import kotlin.math.max

@Composable
fun UseWhichHandTextUi(highlightColor: Color,
                       modifier: Modifier = Modifier,
                       /** Another marked line (the championship's "Use the abacus or the keypad", owner 2026-12-28). */
                       textRes: Int = R.string.exercise_use_keypad_or_abacus,) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor

    // the preset's button colour is a deep or pastel tone made for the light page. On the dark page it becomes a bright, saturated
    // version of the same hue, so the two words still read as a highlight (not as plain white text).
    val shown = if (colors.isDark) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(highlightColor.toArgb(), hsv)
        if (hsv[1] < 0.08f) hsv[0] = 45f            // a grey preset has no hue: use gold
        hsv[1] = maxOf(hsv[1], 0.6f); hsv[2] = 1f
        Color(android.graphics.Color.HSVToColor(hsv))
    } else highlightColor
    val template = stringResource(textRes)   // the two highlighted parts sit between <b> and </b>
    val annotatedText = remember(shown, s, template) {
        buildAnnotatedString {
            val highlight = SpanStyle(fontWeight = FontWeight.Bold, color = shown, fontSize = (13f * s).sp)
            var rest = template
            while (true) {
                val open = rest.indexOf("<b>")
                val close = rest.indexOf("</b>")
                if (open < 0 || close < open) { append(rest); break }
                append(rest.substring(0, open))
                withStyle(highlight) { append(rest.substring(open + 3, close)) }
                rest = rest.substring(close + 4)
            }
        }
    }

    Text(
        text = annotatedText,
        style = AbTypography.fixed(12f * s, FontWeight.SemiBold),
        color = colors.textPrimary,
        textAlign = TextAlign.Center,
        modifier = modifier
    )
}

/** "Keypad  or  abacus": two round badges, the two ways to give an answer. */
@Composable
fun ExerciseHintBadges(
    size: Dp,
    modifier: Modifier = Modifier,
    /** The abacus badge first (the championship's "Use the abacus or the keypad", owner 2026-12-28); Exercise and CCM keep keypad first. */
    abacusFirst: Boolean = false,
    /** Only the keypad badge (a championship set to "Keypad only", owner 2026-12-28). */
    keypadOnly: Boolean = false,
) {
    val colors = LocalAbColors.current
    val keypad = @Composable {
        HintBadge(colors.brandPrimary, size) {
            Icon(Icons.Filled.Apps, null, Modifier.size(size * 0.46f * AB_SF_TO_VECTOR), tint = Color.White)
        }
    }
    val abacus = @Composable {
        HintBadge(colors.accentOrange, size) {
            AbMenuIcon(AbMenuKind.FreeMode, Modifier.size(size * 0.74f))
        }
    }
    if (keypadOnly) { Box(modifier) { keypad() }; return }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(size * 0.22f), verticalAlignment = Alignment.CenterVertically) {
        if (abacusFirst) abacus() else keypad()
        Text(stringResource(R.string.or), style = AbTypography.fixed(size.value * 0.42f, FontWeight.ExtraBold), color = colors.textSecondary)
        if (abacusFirst) keypad() else abacus()
    }
}

@Composable
private fun HintBadge(tone: Color, size: Dp, content: @Composable () -> Unit) {
    Box(Modifier.padding(bottom = size * 0.06f).size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val d = this.size.minDimension
            val centre = Offset(this.size.width / 2f, this.size.height / 2f)
            drawCircle(tone.abDarkened(0.3f), d / 2f, centre + Offset(0f, d * 0.06f))
            drawCircle(Brush.verticalGradient(listOf(tone.abBlended(Color.White, 0.25f), tone)), d / 2f, centre)
            val ring = max(2.dp.toPx(), d * 0.06f)
            drawCircle(Color.White.copy(alpha = 0.9f), d / 2f - ring / 2f, centre, style = Stroke(ring))
        }
        content()
    }
}
