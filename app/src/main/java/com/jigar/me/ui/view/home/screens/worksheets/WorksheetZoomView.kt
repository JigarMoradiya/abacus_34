package com.jigar.me.ui.view.home.screens.worksheets

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.tween
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pinch
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jigar.me.R
import com.jigar.me.ui.view.ab.AbIconButton
import com.jigar.me.ui.view.ab.AbTone
import com.jigar.me.ui.view.ab.AbTypography
import com.jigar.me.ui.view.ab.LocalAbColors
import com.jigar.me.ui.view.ab.LocalAbScale
import com.jigar.me.ui.view.ab.LtrIsland
import com.jigar.me.ui.view.ab.abFullScreenScrim
import com.jigar.me.ui.view.ab.abScrimEntrance
import com.jigar.me.ui.view.ab.rememberAbEntranceShown
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * The sheet full screen with pinch to zoom, drag to move and double tap to zoom (owner 2026-12-04). Every page of the
 * sheet (or of its answers) one under the other; it opens on the whole first page, which is also the smallest zoom, and
 * zooms to 5 times that. The pages are painted again at the zoomed size each frame (the same vector shapes as the PDF),
 * so the numbers stay sharp. The cross or a tap at the sides closes it.
 * iOS mirror: Abacus/Main/Worksheets/WorksheetZoomView.swift (PDFKit's viewer there) + the zoom overlay of WorksheetMakerView.swift
 */

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f
/** Space between two pages, in page units (794 x 1123 page). */
private const val PAGE_GAP = 24f

@Composable
fun WorksheetZoomViewer(pages: List<List<WSPrim>>, paper: WSPaper, onClose: () -> Unit) {
    val colors = LocalAbColors.current
    val s = LocalAbScale.current.factor
    val shown = rememberAbEntranceShown()
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .abScrimEntrance(shown)
                .abFullScreenScrim(colors.overlayScrim)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() },
        )
        LtrIsland {
            ZoomPages(pages, paper, Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 60.dp * s))
        }
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp * s)) {
            AbIconButton(Icons.Rounded.Close, Modifier.align(Alignment.TopEnd), tone = AbTone.Secondary, onClick = onClose)
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .heightIn(min = 32.dp * s)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 12.dp * s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp * s),
            ) {
                Icon(Icons.Rounded.Pinch, null, Modifier.size(15.dp * s), tint = Color.White)
                Text(stringResource(R.string.ws_pinch_to_zoom), style = AbTypography.fixed(13f * s, FontWeight.ExtraBold), color = Color.White, maxLines = 1)
            }
        }
    }
}

/**
 * Where the pages are: [zoom] 1 = the whole first page fits the viewer (x 0.97), [x]/[y] = the top-left corner of the
 * first page in the viewer, in pixels.
 */
private class ZoomState(val vw: Float, val vh: Float, val pw: Float, val ph: Float, val count: Int) {
    /** Pixels per page unit at zoom 1. */
    val fit = min(vw / pw, vh / ph) * 0.97f
    var zoom by mutableFloatStateOf(1f)
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)

    init {
        val (cx, cy) = clamped(1f, 0f, 0f)
        x = cx
        // the first page whole and centred
        y = max(0f, (vh - ph * fit) / 2)
        y = clamped(1f, cx, y).second
    }

    fun pageW(z: Float = zoom) = pw * fit * z
    fun pageH(z: Float = zoom) = ph * fit * z
    fun step(z: Float = zoom) = (ph + PAGE_GAP) * fit * z
    private fun contentH(z: Float) = (count * ph + (count - 1) * PAGE_GAP) * fit * z

    /** Smaller than the viewer: centred. Bigger: no empty space past its edges (but a page can sit in the middle). */
    fun clamped(z: Float, nx: Float, ny: Float): Pair<Float, Float> {
        val w = pageW(z)
        val cx = if (w <= vw) (vw - w) / 2 else nx.coerceIn(vw - w, 0f)
        val h = contentH(z)
        val m = max(0f, (vh - pageH(z)) / 2)
        val cy = if (h <= vh) (vh - h) / 2 else ny.coerceIn(vh - h - m, m)
        return cx to cy
    }

    /** Zoom by [factor] about [focus] (it stays under the fingers), then move by [pan]. */
    fun transform(factor: Float, focus: Offset, pan: Offset) {
        val z = (zoom * factor).coerceIn(1f, MAX_ZOOM)
        val f = z / zoom
        val (cx, cy) = clamped(z, focus.x - (focus.x - x) * f + pan.x, focus.y - (focus.y - y) * f + pan.y)
        zoom = z
        x = cx
        y = cy
    }

    /** Where zooming to [z] about [focus] ends (zoom, x, y). */
    fun target(z: Float, focus: Offset): Triple<Float, Float, Float> {
        val f = z / zoom
        val (cx, cy) = clamped(z, focus.x - (focus.x - x) * f, focus.y - (focus.y - y) * f)
        return Triple(z, cx, cy)
    }
}

@Composable
private fun ZoomPages(pages: List<List<WSPrim>>, paper: WSPaper, modifier: Modifier) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val watermark = remember { WorksheetPainter.watermark(context) }
    val logo = remember { WorksheetPainter.logo(context) }
    val scope = rememberCoroutineScope()
    val decay = rememberSplineBasedDecay<Float>()
    val (paperW, paperH) = WorksheetPDF.paperSize(paper)
    // the page is drawn in its paper's shape (A4 or Letter), page units scaled to fit inside
    val pw = WorksheetModel.pageW.toFloat()
    val ph = pw * paperH / paperW
    BoxWithConstraints(modifier.clipToBounds()) {
        val vw = constraints.maxWidth.toFloat()
        val vh = constraints.maxHeight.toFloat()
        if (vw <= 0f || vh <= 0f || pages.isEmpty()) return@BoxWithConstraints
        // the fit is made whenever the viewer gets its size (it opens on the whole first page, every time)
        val state = remember(vw, vh, pages.size, paper) { ZoomState(vw, vh, pw, ph, pages.size) }
        /** The running fling or double-tap zoom (a new touch stops it). */
        var motion by remember { mutableStateOf<Job?>(null) }
        val shadow = remember(density) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
                setShadowLayer(with(density) { 10.dp.toPx() }, 0f, with(density) { 3.dp.toPx() }, 0x40000000)
            }
        }

        fun animateTo(target: Triple<Float, Float, Float>) {
            motion?.cancel()
            val (z0, x0, y0) = Triple(state.zoom, state.x, state.y)
            motion = scope.launch {
                val t = Animatable(0f)
                t.animateTo(1f, tween(260)) {
                    state.zoom = z0 + (target.first - z0) * value
                    state.x = x0 + (target.second - x0) * value
                    state.y = y0 + (target.third - y0) * value
                }
            }
        }

        Canvas(
            Modifier
                .fillMaxSize()
                // double tap: zoom in there, or back to the whole page
                .pointerInput(state) {
                    detectTapGestures(onDoubleTap = { at ->
                        val z = if (state.zoom > 1.01f) 1f else DOUBLE_TAP_ZOOM
                        animateTo(state.target(z, at))
                    })
                }
                // pinch to zoom, drag to move, a flick keeps it going
                .pointerInput(state) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        motion?.cancel()
                        val tracker = VelocityTracker()
                        var trackedId: Any? = null
                        var pastSlop = false
                        var zoomSum = 1f
                        var panSum = Offset.Zero
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break
                            val zoomChange = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (!pastSlop) {
                                zoomSum *= zoomChange
                                panSum += pan
                                val zoomMotion = abs(1 - zoomSum) * event.calculateCentroidSize(useCurrent = false)
                                if (zoomMotion > viewConfiguration.touchSlop || panSum.getDistance() > viewConfiguration.touchSlop) pastSlop = true
                            }
                            if (pastSlop) {
                                state.transform(zoomChange, event.calculateCentroid(useCurrent = false), pan)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                            // the flick speed of one finger (a second finger starts it again)
                            val one = pressed.singleOrNull()
                            if (one == null || one.id != trackedId) {
                                tracker.resetTracking()
                                trackedId = one?.id
                            }
                            if (one != null) tracker.addPosition(one.uptimeMillis, one.position)
                        } while (true)
                        if (pastSlop && trackedId != null) {
                            val v = tracker.calculateVelocity()
                            if (abs(v.x) + abs(v.y) > 50f) {
                                motion = scope.launch {
                                    coroutineScope {
                                        launch {
                                            var last = 0f
                                            AnimationState(0f, v.x).animateDecay(decay) {
                                                val before = state.x
                                                state.transform(1f, Offset.Zero, Offset(value - last, 0f))
                                                last = value
                                                if (state.x == before) cancelAnimation()
                                            }
                                        }
                                        launch {
                                            var last = 0f
                                            AnimationState(0f, v.y).animateDecay(decay) {
                                                val before = state.y
                                                state.transform(1f, Offset.Zero, Offset(0f, value - last))
                                                last = value
                                                if (state.y == before) cancelAnimation()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
        ) {
            val w = state.pageW()
            val h = state.pageH()
            val step = state.step()
            drawIntoCanvas { canvas ->
                val c = canvas.nativeCanvas
                pages.forEachIndexed { i, prims ->
                    val top = state.y + i * step
                    // only the pages in sight are painted
                    if (top < size.height && top + h > 0f) {
                        c.drawRect(state.x, top, state.x + w, top + h, shadow)
                        c.save()
                        c.translate(state.x, top)
                        c.clipRect(0f, 0f, w, h)
                        WorksheetPainter.drawPage(c, prims, w, h, watermark, logo)
                        c.restore()
                    }
                }
            }
        }
    }
}
