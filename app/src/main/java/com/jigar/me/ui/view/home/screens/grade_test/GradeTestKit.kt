package com.jigar.me.ui.view.home.screens.grade_test

import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jigar.me.ui.view.ab.AbPopupCard
import com.jigar.me.ui.view.ab.AbPopupLayer
import com.jigar.me.ui.view.ab.AbShrinkText
import com.jigar.me.ui.view.ab.AbSound
import com.jigar.me.utils.extensions.findActivity
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.abFixedStyle
import com.jigar.me.ui.view.ab.abSquash
import com.jigar.me.ui.view.home.common_ui.dialogs.PopupTapGuard

/*
 * Small pieces the Grade Test screens share: the mockup frame (626 x 282 units scaled to the screen), pills, the chunky
 * buttons with a shine, a double-tap gate and the popup shell (full-screen scrim, at most ~65% of the height, taps ignored
 * for the first 0.6 s).
 */

/** One mockup unit in dp (the mockups are drawn in a 626 x 282 phone frame). */
@Stable
internal class GTUnits(val k: Float) {
    fun d(v: Float): Dp = (v * k).dp
    fun d(v: Int): Dp = (v * k).dp
    /** A text size in mockup px, fixed (not following the system font scale, like the kit's tiles). */
    @Composable
    fun text(size: Float, weight: FontWeight = FontWeight.ExtraBold): TextStyle = abFixedStyle(size * k, weight)
}

internal val LocalGTUnits = staticCompositionLocalOf { GTUnits(1f) }

/**
 * The mockup frame: the 626 x 282 design scaled to fit the space (never more than ~1.4 x the kit's own factor, the tablet
 * cap rule), centred. Children place themselves in mockup units (`LocalGTUnits.current.d(...)`).
 */
@Composable
internal fun GTDesignFrame(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val cap = 1.42f * LocalAbScale.current.factor
    // inside the camera cut-out (the world behind is drawn edge to edge by the caller)
    BoxWithConstraints(
        modifier.fillMaxSize().windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.safeDrawing.exclude(androidx.compose.foundation.layout.WindowInsets.ime)),
        contentAlignment = Alignment.Center,
    ) {
        val k = minOf(maxWidth.value / 626f, maxHeight.value / 282f, cap)
        CompositionLocalProvider(LocalGTUnits provides GTUnits(k)) {
            Box(Modifier.requiredSize((626 * k).dp, (282 * k).dp), content = content)
        }
    }
}

/** Places a child at ([x], [y]) mockup units inside a [GTDesignFrame]. */
internal fun Modifier.gtAt(u: GTUnits, x: Float, y: Float): Modifier =
    this.then(Modifier.padding(start = u.d(x), top = u.d(y)))

/** The white pill of the mockups (92% white, soft shadow). */
internal fun Modifier.gtPill(u: GTUnits, alpha: Float = 0.92f, color: Color = Color.White): Modifier = this
    .shadow(u.d(3f), RoundedCornerShape(50), ambientColor = GTInk.copy(alpha = 0.3f), spotColor = GTInk.copy(alpha = 0.3f))
    .background(color.copy(alpha = alpha), RoundedCornerShape(50))

/** The shine band itself, drawn by [GTChunkyButton] (its own infinite clock). */
private fun DrawScope.shineBand(t: Float) {
    // 0..0.6 of the beat: the band moves from -40% to 130% of the width; then it waits
    val p = (t / 0.6f).coerceAtMost(1f)
    val x = (-0.4f + 1.7f * p) * size.width
    val w = size.width * 0.3f
    withTransform({ translate(x, 0f); transform(androidx.compose.ui.graphics.Matrix().apply { values[4] = -0.36f }) }) {
        drawRect(Color.White.copy(alpha = 0.35f), Offset.Zero, Size(w, size.height))
    }
}

/**
 * The mockup's chunky button: [face] with an [edge] under it, squashes when pressed. [shine] adds the moving light band.
 * [height] / [textSize] in mockup units.
 */
@Composable
internal fun GTChunkyButton(
    text: String,
    face: Color,
    edge: Color?,
    ink: Color,
    height: Float,
    textSize: Float,
    modifier: Modifier = Modifier,
    corner: Float = 13f,
    edgeHeight: Float = 4f,
    shine: Boolean = false,
    border: Color? = null,
    enabled: Boolean = true,
    horizontalPadding: Float = 14f,
    sound: AbSound? = AbSound.Button,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val u = LocalGTUnits.current
    val t = if (shine) {
        val loop = rememberInfiniteTransition(label = "gtShine")
        val v by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "gtShineT")
        v
    } else 0f
    Row(
        modifier
            .abSquash(face = face, edge = edge, stroke = border, cornerRadius = u.d(corner), edgeHeight = u.d(edgeHeight), enabled = enabled, sound = sound, onClick = onClick)
            .heightIn(min = u.d(height - edgeHeight))
            .clip(RoundedCornerShape(u.d(corner)))
            .then(if (shine) Modifier.drawWithContent { drawContent(); shineBand(t) } else Modifier)
            .padding(horizontal = u.d(horizontalPadding)),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { leading(); Spacer(Modifier.width(u.d(6f))) }
        AbShrinkText(text, u.text(textSize), ink, minScale = 0.6f, maxLines = 1, textAlign = TextAlign.Center)
    }
}

/** Ignores a second tap that comes within [gapMs] of the last one (double taps never open two screens or two tries). */
@Stable
internal class GTTapGate(private val gapMs: Long = 700L) {
    private var last = 0L
    fun run(action: () -> Unit) {
        val now = SystemClock.uptimeMillis()
        if (now - last < gapMs) return
        last = now
        action()
    }
}

@Composable
internal fun rememberTapGate(): GTTapGate = remember { GTTapGate() }

/**
 * coerceIn that never throws: in a small window (split screen, pop-up view) an upper limit can fall below the lower one,
 * and coerceIn crashed the test screen. Then the upper limit wins.
 */
internal fun gtSafeClamp(value: Float, lo: Float, hi: Float): Float = if (lo > hi) hi else value.coerceIn(lo, hi)

/** A popup's own guard: taps in its first 0.6 s are ignored (PopupTapGuard). */
@Stable
internal class GTPopupGuard(private val shownAt: Long, private val clock: () -> Long = SystemClock::uptimeMillis) {
    private var lastRun = 0L
    fun run(action: () -> Unit) {
        val now = clock()
        if (!PopupTapGuard.allows(shownAt, now)) return
        // one action per tap: a quick second tap is ignored (a double tap on Share opened two share sheets on the Xiaomi)
        if (now - lastRun < 900) return
        lastRun = now
        action()
        // Share freezes the screen while it writes the picture; taps made meanwhile arrive after it, so wait from the end
        lastRun = clock()
    }
}

/**
 * A Grade Test popup: the kit's full-screen scrim and chunky card ([tone] rim), [widthFraction] of the screen (at most
 * [maxWidth]), content shrunk to fit ~65% of the height. Back / scrim tap call [onDismiss] (null = only its buttons close it).
 */
@Composable
internal fun GTPopup(
    tone: Color,
    onDismiss: (() -> Unit)?,
    widthFraction: Float = 0.5f,
    maxWidth: Dp = 460.dp,
    aboveKeyboard: Boolean = false,
    padding: Dp = 16.dp,
    spacing: Dp = 12.dp,
    /** The most of the screen's height the card may take (it shrinks to fit inside). */
    maxHeightFraction: Float = 0.68f,
    content: @Composable ColumnScope.(GTPopupGuard) -> Unit,
) {
    val s = LocalAbScale.current.factor
    val guard = remember { GTPopupGuard(SystemClock.uptimeMillis()) }
    if (aboveKeyboard) {
        // While this popup is open the window must not slide up for the keyboard (the app's default "pan" moved the whole screen
        // and, with the card's own lift, threw the card off the top; owner 2026-12-11 on the Xiaomi). "Resize" with the app's
        // edge-to-edge window only reports the keyboard, frame by frame, so the card alone moves, smoothly. Restored on close.
        val view = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.DisposableEffect(view) {
            val window = view.context.findActivity()?.window
            val old = window?.attributes?.softInputMode
            if (window != null && old != null) {
                window.setSoftInputMode(
                    (old and android.view.WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST.inv()) or
                        android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
                )
            }
            onDispose { if (window != null && old != null) window.setSoftInputMode(old) }
        }
    }
    AbPopupLayer(onScrimTap = onDismiss?.let { d -> { guard.run(d) } }, dismissOnScrimTap = onDismiss != null) { layerW, layerH, shown ->
        // [aboveKeyboard]: the card is centred in the room above the keyboard and slides with it, frame by frame; the screen
        // and the scrim behind stay full size (owner 2026-12-11: "keypad open should be overlay to screen", "not smooth")
        Box(
            if (aboveKeyboard) Modifier.fillMaxSize().windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.ime) else Modifier,
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.heightIn(max = layerH * maxHeightFraction)) {
                com.jigar.me.ui.view.ab.AbFitToSpace(alignment = Alignment.Center) {
                    AbPopupCard(
                        width = minOf(layerW * widthFraction, maxWidth * s),
                        shown = shown,
                        tone = tone,
                        lightBorderAlpha = 0.55f,
                        padding = padding * s,
                        verticalArrangement = Arrangement.spacedBy(spacing * s),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) { content(guard) }
                }
            }
        }
    }
}

/** A small round mockup pill with a coloured dot of text (count badges). */
@Composable
internal fun GTBadge(text: String, u: GTUnits, modifier: Modifier = Modifier) {
    Box(
        modifier
            .requiredSize(u.d(19f))
            .background(GTPink, RoundedCornerShape(50))
            .border(u.d(2f), Color.White, RoundedCornerShape(50)),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Text(text, style = u.text(11f), color = Color.White, maxLines = 1)
    }
}

/** A row that keeps [content] at its natural width, centred (helper for pills). */
@Composable
internal fun GTPillRow(
    u: GTUnits,
    modifier: Modifier = Modifier,
    height: Float = 34f,
    color: Color = LocalGTPalette.current.glass,
    alpha: Float = 0.92f,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier.height(u.d(height)).gtPill(u, alpha, color),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * The header of the Grade Test screens: the app's own top bar (AbTopBar: back button, blue title pill), placed with the same
 * insets and paddings as Worksheets (owner 2026-12-10: "back button header background make same as our other page"). It sits
 * outside the mockup frame; [trailing] uses mockup units at the kit's scale.
 */
@Composable
internal fun GTHeader(title: String, onBack: () -> Unit, trailing: @Composable RowScope.() -> Unit = {}) {
    val s = com.jigar.me.ui.view.ab.LocalAbScale.current.factor
    CompositionLocalProvider(LocalGTUnits provides GTUnits(s)) {
        com.jigar.me.ui.view.ab.AbTopBar(
            title = title,
            onBack = onBack,
            modifier = Modifier
                .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.safeDrawing.exclude(androidx.compose.foundation.layout.WindowInsets.ime))
                .padding(
                    start = com.jigar.me.data.local.data.DeviceInfo.screenHorizontalPadding(),
                    end = com.jigar.me.ui.view.home.theme.AppDimens.Dimens16,
                    top = com.jigar.me.data.local.data.DeviceInfo.screenTopPadding(),
                ),
            trailing = trailing,
        )
    }
}

/**
 * The question card shows the numbers (not the Listen speaker) while they are given: always for Flash, and for Listen
 * once the phone shows them because it has no speech engine (flashText is then set; with a voice it stays null).
 */
internal fun gtNumbersOnScreen(kind: GTKind, presenting: Boolean, flashText: String?): Boolean =
    presenting && (kind == GTKind.FLASH || (kind == GTKind.LISTEN && flashText != null))
