package com.jigar.me.ui.view.home.screens.grade_test

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.jigar.me.ui.view.ab.AB_SF_TO_VECTOR
import com.jigar.me.ui.view.ab.AbMotion
import com.jigar.me.ui.view.ab.AbShapes
import com.jigar.me.ui.view.ab.AbSound
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.LtrIsland
import com.jigar.me.ui.view.ab.abChunkyFace
import com.jigar.me.ui.view.ab.abFixedStyle
import kotlinx.coroutines.delay

/*
 * The app's own small name keyboard for the Grade Test child's-name popup (owner 2026-12-11: the phone's keyboard took over
 * 60% of a landscape screen). It sits inside the popup card under the name field ("keypad inside dialog, keep this"), in the
 * app's own key style (white by day, dark gray in Dark, like the number keypad), keys in small letters. A-Z, ' and -, space,
 * delete, and a globe key that hands over to the phone's keyboard for names in other languages and scripts. The typing rules
 * are GTName.type. Mirrors iOS GradeTestKeyboard.swift.
 */

private val KeyPad = 9.dp
private val KeyGap = 6.dp

@Composable
internal fun GTLetterKeyboard(rowHeight: Dp, onKey: (GTNameKey) -> Unit) {
    val colors = LocalAbColors.current
    val panel = if (colors.isDark) Color(0xFF1C1C1E) else colors.surfaceTint.copy(alpha = 0.75f)
    LtrIsland {
        BoxWithConstraints(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(16.dp)).padding(KeyPad)) {
            val unit = (maxWidth - KeyGap * 9) / 10
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KeyGap), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) { "QWERTYUIOP".forEach { LetterKey(it, unit, rowHeight, onKey) } }
                Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) { "ASDFGHJKL".forEach { LetterKey(it, unit, rowHeight, onKey) } }
                Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                    GTKey(GTNameKey.Apostrophe, unit * 1.5f, rowHeight, special = true, onKey = onKey) { ink -> KeyGlyph("'", rowHeight, ink) }
                    "ZXCVBNM".forEach { LetterKey(it, unit, rowHeight, onKey) }
                    GTKey(GTNameKey.Delete, unit * 1.5f, rowHeight, special = true, onKey = onKey) { ink ->
                        Icon(Icons.AutoMirrored.Rounded.Backspace, null, Modifier.size(keySymbol(rowHeight)), tint = ink)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                    GTKey(GTNameKey.Globe, unit * 1.5f, rowHeight, special = true, onKey = onKey) { ink ->
                        Icon(Icons.Rounded.Language, null, Modifier.size(keySymbol(rowHeight)), tint = ink)
                    }
                    GTKey(GTNameKey.Space, unit * 7 + KeyGap * 7, rowHeight, special = false, onKey = onKey) { }
                    GTKey(GTNameKey.Hyphen, unit * 1.5f, rowHeight, special = true, onKey = onKey) { ink -> KeyGlyph("-", rowHeight, ink) }
                }
            }
        }
    }
}

private fun keySymbol(h: Dp): Dp = (minOf(h.value * 0.5f, 19f) * AB_SF_TO_VECTOR).dp

/** A letter key: labelled in small letters (owner 2026-12-11); the name still gets a capital at each word start (GTName.type). */
@Composable
private fun LetterKey(c: Char, w: Dp, h: Dp, onKey: (GTNameKey) -> Unit) {
    val label = c.lowercase()
    GTKey(GTNameKey.Letter(c), w, h, special = false, preview = label, onKey = onKey) { ink -> KeyGlyph(label, h, ink) }
}

/** Letters as big as the key allows (owner 2026-12-11: "letter text size to small"). */
@Composable
private fun KeyGlyph(text: String, h: Dp, ink: Color) {
    Text(
        text, style = abFixedStyle(minOf(h.value * 0.68f, 24f), FontWeight.ExtraBold), color = ink, maxLines = 1,
        modifier = Modifier.wrapContentHeight(Alignment.CenterVertically, unbounded = true),
    )
}

/**
 * One chunky key: white (letters) or soft lilac (the others) by day; the raised dark gray in Dark, like the keypad. A press
 * (owner 2026-12-11: "put some effect on keypad button click") sinks the key and lights it up purple, and a letter key shows
 * its letter big in a bubble above it, like a phone keyboard. The light stays a moment after a quick tap so it is always seen.
 * The click sound plays when the press begins, like every Ab button.
 */
@Composable
private fun GTKey(
    key: GTNameKey,
    w: Dp,
    h: Dp,
    special: Boolean,
    preview: String? = null,
    onKey: (GTNameKey) -> Unit,
    label: @Composable (ink: Color) -> Unit,
) {
    val dark = LocalAbColors.current.isDark
    val face = if (dark) Color(if (special) 0xFF48484A else 0xFF3A3A3C) else if (special) Color(0xFFDCDFF2) else Color.White
    val edge = if (dark) Color(0xFF0E0E10) else Color(if (special) 0xFFB5BBD8 else 0xFFC9CEE6)
    val ink = if (dark) Color(0xFFF2F2F7) else Color(0xFF1E2470)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var lit by remember { mutableStateOf(false) }
    LaunchedEffect(interaction) {
        interaction.interactions.collect { if (it is PressInteraction.Press) AbSound.Button.play() }
    }
    LaunchedEffect(pressed) {
        if (pressed) lit = true else { delay(140); lit = false }
    }
    val squash by animateFloatAsState(if (pressed) AbMotion.PRESS_SCALE else 1f, spring(dampingRatio = 0.7f), label = "gtKeySquash")
    Box(
        Modifier
            .zIndex(if (lit) 1f else 0f)
            .graphicsLayer { scaleX = squash; scaleY = squash }
            .clickable(interactionSource = interaction, indication = null) { onKey(key) }
            .abChunkyFace(
                face = if (lit) GTPurple else face,
                edge = if (lit) GTPurple.copy(red = GTPurple.red * 0.65f, green = GTPurple.green * 0.65f, blue = GTPurple.blue * 0.65f) else edge,
                stroke = if (lit || !dark) null else Color(0xFF5C5C61),
                cornerRadius = 8.dp, edgeHeight = 3.dp, pressed = pressed,
            )
            .width(w).height(h),
        contentAlignment = Alignment.Center,
    ) {
        label(if (lit) Color.White else ink)
        if (lit && preview != null) {
            // the bubble above the key; it takes no room in the layout
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .layout { measurable, _ ->
                        val p = measurable.measure(Constraints())
                        layout(0, 0) { p.place(-p.width / 2, -(p.height + 8.dp.roundToPx())) }
                    }
                    .width(maxOf(w * 1.3f, h * 1.1f)).height(h * 1.2f)
                    .background(GTPurple, RoundedCornerShape(10.dp))
                    .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                // Baloo's line box is taller than the bubble: measured unbounded and centred, or the letter is clipped away
                Text(
                    preview, style = abFixedStyle(minOf(h.value * 0.95f, 34f), FontWeight.ExtraBold), color = Color.White, maxLines = 1,
                    modifier = Modifier.wrapContentHeight(Alignment.CenterVertically, unbounded = true),
                )
            }
        }
    }
}

/**
 * The name as typed on the app's keyboard: looks like the kit's text field while it has focus, with a blinking caret at the
 * end. Never opens the phone's keyboard.
 */
@Composable
internal fun GTNameField(text: String, placeholder: String, modifier: Modifier = Modifier) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val shape = RoundedCornerShape(AbShapes.md * s)
    val blink by rememberInfiniteTransition(label = "gtCaret").animateFloat(
        1f, 0f, infiniteRepeatable(tween(550), RepeatMode.Reverse), label = "gtCaretAlpha",
    )
    val textStyle = AbTypography.body(s).copy(fontWeight = FontWeight.Bold)
    val caret: @Composable () -> Unit = {
        Box(Modifier.width(2.dp).height(20.dp * s).graphicsLayer { alpha = if (blink > 0.5f) 1f else 0f }.background(colors.brandPrimary, RoundedCornerShape(1.dp)))
    }
    val box: @Composable () -> Unit = {
        Row(
            modifier
                .heightIn(min = 44.dp * s)
                .background(colors.surfaceTint.copy(alpha = if (colors.isDark) 0.5f else 0.6f), shape)
                .border(3.dp, colors.brandPrimary, shape)
                .padding(horizontal = 14.dp * s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (text.isEmpty()) {
                caret()
                Text(placeholder, style = textStyle, color = colors.textSecondary.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                Text(text, style = textStyle, color = colors.textPrimary, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                caret()
            }
        }
    }
    if (text.isEmpty()) box() else LtrIsland { box() }
}
