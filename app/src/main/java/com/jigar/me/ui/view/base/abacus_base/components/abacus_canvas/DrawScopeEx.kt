package com.jigar.me.ui.view.base.abacus_base.components.abacus_canvas

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import com.jigar.me.data.local.data.Movement
import com.jigar.me.data.local.data.RodMovement
import com.jigar.me.ui.view.base.abacus_base.AbacusCalculations
import com.jigar.me.ui.view.base.abacus_base.AbacusDimensionModel
import com.jigar.me.ui.view.base.abacus_base.AbacusTheme
import com.jigar.me.ui.view.base.abacus_base.ColorPresets
import com.jigar.me.ui.view.home.theme.AppDimens.Dimens1
import com.jigar.me.ui.view.home.theme.AppDimens.Dimens2
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.extensions.mixWith


// ─────────────────────────────────────────────────────────────
// Draw columns + beads inside Canvas
// ─────────────────────────────────────────────────────────────

fun DrawScope.drawAbacusColumns(
    screenType: String,
    selectedTheme: String,
    abacusData: AbacusCalculations,
    numberOfColumns: Int,
    dim: AbacusDimensionModel,
    geometry: AbacusCanvasGeometry,
    showHighlighter: Boolean,
    currentSpot: Int?,
    rodMovementByRod: Map<Int, RodMovement>,
    showDirectionHint: Boolean,
    beadPolygonGray: ImageBitmap,
    arrowUPBitmap: ImageBitmap,
    arrowDownBitmap: ImageBitmap,
    // The toy frame draws its own rods, beam and markers behind the beads, so the classic ones are skipped.
    toyFrame: Boolean = false,
    // 1 = the arrows keep their size; the first-launch tutorial animates it so the arrow on the next bead to swipe pulses
    arrowPulse: Float = 1f,
) {
    val preset = AbacusTheme.colorPreset(selectedTheme)
    val isPolygonTheme = selectedTheme.contains("poligon", ignoreCase = true)
    val isRainbow = selectedTheme.equals("poligon_rainbow", ignoreCase = true)
    val isDuoTone = selectedTheme.equals("poligon_duotone", ignoreCase = true)
    // Grade Test's wooden abacus: beads and rods coloured by rod place (ones, tens, hundreds), a solid wood beam
    val isGTWood = selectedTheme == AbacusTheme.GRADE_TEST_WOOD
    // Per-bead-position themes: color depends on idx (bead slot within the rod),
    // not on col (rod number) -- every rod shows the same sequence.
    val isCandy = selectedTheme.equals("poligon_candy", ignoreCase = true)
    val isHeavenEarth = selectedTheme.equals("poligon_heaven_earth", ignoreCase = true)

    // Bead-shape themes: same per-rod rainbow palette as poligon_rainbow, but each bead is
    // drawn as a hand-built vector shape (no bitmap mask) instead of the default hexagon.
    val isHexHorizontal = selectedTheme.equals("poligon_hex_horizontal", ignoreCase = true)
    val isRectangleBead = selectedTheme.equals("poligon_rectangle", ignoreCase = true)
    val isRealBead = selectedTheme.equals("poligon_real_bead", ignoreCase = true)
    val isCircleBead = selectedTheme.equals("poligon_circle", ignoreCase = true)
    val isShapeTheme = isHexHorizontal || isRectangleBead || isRealBead || isCircleBead

    val beadH = geometry.beadHeightPx
    val beamH = geometry.beamHeightPx
    val extra = geometry.extraSpacePx

    // Helper: Y of bead *top* for a given index (0..6)
    fun beadTopForIndex(idx: Int): Float {
        val tempSpace = if (idx == 7){ // patch
            0F
        }else{
            0.2F
        }
        return tempSpace + extra + beadH * idx + if (idx >= 2) beamH else 0f
    }

    // Beam band is between row 1 and row 2
    val beamBandTop = extra + beadH * 2        // bottom of row 1

    for (col in 0 until numberOfColumns) {
        val columnState = abacusData.abacusState[col]
        val isCentralColumn = (col == 6)
        val isRedDotColumn = if (screenType == AppConstants.AbacusScreen.screenTypeLevel1Learn || screenType == AppConstants.AbacusScreen.screenTypeLevel1Practice || screenType == AppConstants.AbacusScreen.screenTypeLevel2Learn || screenType == AppConstants.AbacusScreen.screenTypeLevel2LearnMeetFormula || screenType == AppConstants.AbacusScreen.screenTypeLevel2Practice) false else
                    col == numberOfColumns - 1 ||
                    col == numberOfColumns - 4 ||
                    col == numberOfColumns - 7 ||
                    col == numberOfColumns - 10 ||
                    col == numberOfColumns - 13

        val baseColor = when {
            // Real Bead cycles Candy colors by bead POSITION, not by rod, so a per-rod
            // rainbow tint on its rod line wouldn't match anything -- it keeps the
            // theme's own fixed (dusty mauve) chrome color instead, same as iOS.
            isRainbow || isHexHorizontal || isRectangleBead || isCircleBead -> ColorPresets.getMixColorListOfPoligon()[col]
            isDuoTone -> ColorPresets.getDuoToneColorList()[col % ColorPresets.getDuoToneColorList().size]
            isGTWood -> ColorPresets.gradeTestBeads[(numberOfColumns - 1 - col) % ColorPresets.gradeTestBeads.size]
            else -> preset.abacusTopGradient
        }
        val columnColor = if (isGTWood) ColorPresets.gradeTestRods[(numberOfColumns - 1 - col) % ColorPresets.gradeTestRods.size]
            else baseColor.mixWith(Color.White, 0.8f)
        val beamColor = if (isGTWood) ColorPresets.gradeTestWood else preset.abacusTopGradient.mixWith(Color.White, 0.8f)

        val xCenter = geometry.columnCentersX[col]
        val stickWidth = beamH / 2f

        // ───────── Stick (rod) ─────────
        val rectLeft = xCenter - stickWidth / 2f
        val rectTop = 0f
        val rectSize = Size(width = stickWidth, height = size.height)

        val alphaValue = when {
            showHighlighter && currentSpot == 1 -> Dimens1.value
            isCentralColumn -> Dimens1.value
            isGTWood -> 0.9f
            else -> 0.4f
        }

        if (!toyFrame) {
        // Shadow (draw first)
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.20f),
            topLeft = Offset(rectLeft + Dimens1.value, rectTop + Dimens1.value), // slight offset
            size = rectSize,
            cornerRadius = CornerRadius(0f, 0f)
        )

        // Main rect
        drawRoundRect(
            color = columnColor,
            topLeft = Offset(rectLeft, rectTop),
            size = rectSize,
            cornerRadius = CornerRadius(0f, 0f),
            alpha = alphaValue
        )
        }

        // Compute "active" mask (same as ColumnViewCompose)
        val arr = MutableList(columnState.size) { false }.also { mask ->
            if (columnState[1]) mask[1] = true
            for (i in 2 until columnState.size) {
                if (columnState[i]) mask[i] = true else break
            }
        }

        // ───────── Beam band + red dot (shared for the column) ─────────
        if (!toyFrame) run {
            val beamWidth = geometry.beadWidthPx + (geometry.columnSpacesPx * 2f)
            val beamLeft = xCenter - beamWidth / 2f
            val beamTop = beamBandTop + (beamH / 4f)
            val beamSize = Size(width = beamWidth, height = beamH / 2f)

            // Shadow (draw first)
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.20f),
                topLeft = Offset(x = beamLeft + Dimens1.value, y = beamTop + Dimens1.value),
                size = beamSize, cornerRadius = CornerRadius(0f, 0f))

            // Main beam
            drawRoundRect(
                color = beamColor,
                topLeft = Offset(x = beamLeft, y = beamTop),
                size = beamSize, cornerRadius = CornerRadius(0f, 0f))


            if (!showHighlighter || currentSpot != 1) { // hide dots when rods highlighter show
                if (isRedDotColumn) {
                    val dotRadius = if (isCentralColumn) beamH * 0.40f else beamH * 0.25f

                    drawCircle(
                        color = if (isCentralColumn) preset.buttonColor else preset.buttonColor,
                        radius = dotRadius,
                        center = Offset(x = xCenter, y = beamBandTop + (beamH / 2f))
                    )
                }
            }
        }

        if (!toyFrame && screenType != AppConstants.AbacusScreen.screenTypeExam && screenType != AppConstants.AbacusScreen.screenTypeExamResult && screenType != AppConstants.AbacusScreen.screenTypeLevel1Learn && screenType != AppConstants.AbacusScreen.screenTypeLevel1Practice && screenType != AppConstants.AbacusScreen.screenTypeLevel2Learn && screenType != AppConstants.AbacusScreen.screenTypeLevel2LearnMeetFormula && screenType != AppConstants.AbacusScreen.screenTypeLevel2Practice){
            val isFirstColumn = col == 0
            val isLastColumn = col == numberOfColumns - 1

            val firstCenter = geometry.columnCentersX.first()
            val lastCenter = geometry.columnCentersX.last()

            val beamWidthPerColumn = geometry.beadWidthPx + (geometry.columnSpacesPx * 2f)

            // Full beam boundaries
            val fullBeamLeft = firstCenter - beamWidthPerColumn / 2f
            val fullBeamRight = lastCenter + beamWidthPerColumn / 2f

            val capWidth = beamH * 0.6f
            val capHeight = beamH * 1.1f
            val radius = capHeight / 2f
            if (isFirstColumn) {
                // LEFT DOT
                val leftCapRect = Rect(
                    left = fullBeamLeft,
                    top = beamBandTop,
                    right = fullBeamLeft + capWidth,
                    bottom = beamBandTop + capHeight
                )

                val leftPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = leftCapRect,
                            topLeft = CornerRadius(0f, 0f),
                            bottomLeft = CornerRadius(0f, 0f),
                            topRight = CornerRadius(radius, radius),
                            bottomRight = CornerRadius(radius, radius)
                        )
                    )
                }

                drawPath(
                    path = leftPath,
                    color = preset.buttonColor
                )
            }

            // ✅ RIGHT MOST (only once)
            if (isLastColumn) {
                val rightCapRect = Rect(
                    left = fullBeamRight - capWidth,
                    top = beamBandTop,
                    right = fullBeamRight,
                    bottom = beamBandTop + capHeight
                )

                val rightPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = rightCapRect,
                            topLeft = CornerRadius(radius, radius),
                            bottomLeft = CornerRadius(radius, radius),
                            topRight = CornerRadius(0f, 0f),
                            bottomRight = CornerRadius(0f, 0f)
                        )
                    )
                }

                drawPath(
                    path = rightPath,
                    color = preset.buttonColor
                )
            }
        }

        // ───────── Per bead index (0..6) ─────────
        // Not every idx in 0..6 is actually drawn for a given value (columnState[idx] gates
        // it), and which ones are skipped shifts with the rod's value -- so a color keyed
        // directly off idx (e.g. idx % paletteSize) can land two DIFFERENT idx on the same
        // palette slot for one value and different slots for another, making two visibly
        // adjacent beads (e.g. the heaven bead and the 3rd earth bead) sometimes render the
        // same color. Keying off "visibleBeadRank" instead -- the bead's position among only
        // the beads actually drawn on this rod, top to bottom -- is stable and collision-free.
        var visibleBeadRank = 0
        if (!showHighlighter || currentSpot != 1) { // hide all beads when rods highlighter show
            columnState.indices.forEach { idx ->
                val beadTop = beadTopForIndex(idx)

                // ---------- Bead image ----------
                if (columnState[idx]) {
                    val beadIsActive = arr[idx]
                    val imageToDraw: ImageBitmap = beadPolygonGray

                    // Per-bead-position color override -- same on every rod, keyed by the
                    // bead's visible rank (0 = topmost drawn bead), not the raw idx.
                    val beadColor = when {
                        isCandy -> ColorPresets.getCandyColorList().let { it[visibleBeadRank % it.size] }
                        isHeavenEarth -> if (visibleBeadRank == 0) ColorPresets.heavenBeadColor else ColorPresets.earthBeadColor
                        // Real Bead cycles the same Candy palette by bead position, not by
                        // rod, so every rod shows the same 5-color sequence (matches iOS).
                        isRealBead -> ColorPresets.getCandyColorList().let { it[visibleBeadRank % it.size] }
                        else -> baseColor
                    }
                    visibleBeadRank++

                    val tintColor =
                        if (!isPolygonTheme) Color.White
                        else if (beadIsActive)
                            beadColor.mixWith(Color.White, 0.4f)   // active, brighter
                        else
                            beadColor.mixWith(Color.White, 0.9f)   // inactive, dimmer

                    if (isShapeTheme) {
                        val shapeType = when {
                            isHexHorizontal -> ShapeBeadType.HexHorizontal
                            isRectangleBead -> ShapeBeadType.Rectangle
                            isRealBead -> ShapeBeadType.RealBead
                            else -> ShapeBeadType.Circle
                        }
                        drawShapeBead(
                            shapeType = shapeType,
                            xCenter = xCenter,
                            beadTop = beadTop,
                            geometry = geometry,
                            baseColor = beadColor,
                            beadIsActive = beadIsActive
                        )
                    } else if (isPolygonTheme) {
                        drawIntoCanvas { canvas ->
                            // Dark mode brings its own gradient for counted and for resting beads of a solid colour
                            val darkTint = if (beadIsActive) preset.activeBeadColors else preset.inactiveBeadColors
                            // Grade Test's wooden abacus: a resting bead keeps its colour but clearly paler (Light) or darker (Dark)
                            // than a counted one (owner 2026-12-10 "abacus not clear visible" with the near-white rest; 2026-12-11
                            // "why bead value and non bead value colour same?"); the other themes are unchanged
                            val gtDark = isGTWood && com.jigar.me.ui.view.ab.AbThemeController.mode == com.jigar.me.ui.view.ab.AbThemeMode.Dark
                            // In Dark a resting bead is a clean light gray: the colour darkened with black looked muddy brown / maroon
                            // and ran into the rods (owner 2026-12-11 "bead dark color ... rods color, bead color mixing")
                            val topColor = darkTint?.first() ?: if (beadIsActive)
                                beadColor.mixWith(Color.White, 0.40f)
                            else if (gtDark)
                                Color(0xFF9A9AA0)
                            else
                                beadColor.mixWith(Color.White, if (isGTWood) 0.6f else 0.8f)

                            val bottomColor = darkTint?.last() ?: if (beadIsActive)
                                beadColor.mixWith(Color.White,0.10f)
                            else if (gtDark)
                                Color(0xFF84848A)
                            else
                                beadColor.mixWith(Color.White, if (isGTWood) 0.5f else 0.7f)

                            drawBeadWithGradientMask(
                                image = beadPolygonGray,      // or faceOpen / faceClose
                                xCenter = xCenter,
                                beadTop = beadTop,
                                geometry = geometry,
                                topColor = topColor,
                                bottomColor = bottomColor
                            )
                        }
                    } else {
                        drawImage(
                            image = imageToDraw,
                            srcOffset = IntOffset.Zero,
                            srcSize = IntSize(imageToDraw.width, imageToDraw.height),
                            dstOffset = IntOffset(
                                (xCenter - geometry.beadWidthPx / 2f).toInt(),
                                beadTop.toInt()
                            ),
                            dstSize = IntSize(
                                geometry.beadWidthPx.toInt(),
                                geometry.beadHeightPx.toInt()
                            ),
                            colorFilter = if (isPolygonTheme)
                                ColorFilter.tint(tintColor, BlendMode.SrcIn)
                            else null
                        )
                    }

                }

                // ───────── Arrows (direction hints) ─────────
                if (showDirectionHint) {
                    val movement = rodMovementByRod[col]?.movement
                    if (movement != null) {
                        val arrowColor = AbacusTheme.colorPreset(selectedTheme).arrowColor
                        drawArrowForBeadCanvas(
                            colCenterX = xCenter,
                            rowIndex = idx,
                            movement = movement,
                            geometry = geometry,
                            isPolygon = isPolygonTheme || isShapeTheme,
                            arrowColor = arrowColor,
                            arrowUp = arrowUPBitmap,
                            arrowDown = arrowDownBitmap,
                            // the Happy Bead has its face in the middle: the arrow goes to the left of it, with a little room before the tip
                            centerShiftPx = if (isRealBead) -geometry.beadWidthPx * 0.90f / 2f * 0.60f else 0f,
                            sizeScale = (if (isRealBead) 0.78f else 1f) * arrowPulse,
                        )
                    }
                }
            }
        }

    }

    // ───────── Decimal separator dots (between column 6 and column 7) ─────────
    // Marks the boundary between the integer rods and the decimal/remainder
    // rods so kids can see the two groups are separate. Uses the theme's own
    // accent color (same as the existing every-3rd-column grouping dots)
    // instead of a fixed white, so it stays visible against light themes too.
    if (numberOfColumns > 7 && (!showHighlighter || currentSpot != 1)) {
        val gapCenterX = (geometry.columnCentersX[6] + geometry.columnCentersX[7]) / 2f
        val dotRadius = geometry.beamHeightPx * 0.35f
        val dotGap = geometry.beamHeightPx * 1.6f
        val midY = size.height / 2f
        val dotColor = preset.buttonColor
        drawCircle(color = dotColor, radius = dotRadius, center = Offset(x = gapCenterX, y = midY - dotGap / 2f))
        drawCircle(color = dotColor, radius = dotRadius, center = Offset(x = gapCenterX, y = midY + dotGap / 2f))
    }
}

private fun DrawScope.drawBeadWithGradientMask(
    image: ImageBitmap,
    xCenter: Float,
    beadTop: Float,
    geometry: AbacusCanvasGeometry,
    topColor: Color,
    bottomColor: Color
) {
    val beadWidth = geometry.beadWidthPx
    val beadHeight = geometry.beadHeightPx
    val shadowPaint = Paint().apply {
        isAntiAlias = true
        alpha = (0.25f * 255).toInt() // same as 20% opacity
        colorFilter = android.graphics.PorterDuffColorFilter(
            android.graphics.Color.BLACK,
            PorterDuff.Mode.SRC_IN
        )
    }
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas

        val dstRectF = RectF(
            xCenter - beadWidth / 2f,
            beadTop,
            xCenter + beadWidth / 2f,
            beadTop + beadHeight
        )

        // =========================
        // 1. FAKE SHADOW (FAST)
        // =========================
        native.drawBitmap(
            image.asAndroidBitmap(),
            null,
            RectF(
                dstRectF.left + Dimens2.value,   // X offset
                dstRectF.top + Dimens2.value,    // Y offset
                dstRectF.right + Dimens2.value,
                dstRectF.bottom + Dimens2.value
            ),
            shadowPaint
        )

        // =========================
        // 🎯 2. MAIN LAYER
        // =========================
        val layerId = native.saveLayer(dstRectF, null)

        // 2️⃣ Draw main bead image
        native.drawBitmap(
            image.asAndroidBitmap(),
            null,
            dstRectF,
            null
        )

        // =========================
        // 🎨 3. GRADIENT MASK
        // =========================
        val shader = LinearGradient(
            0f,
            dstRectF.top,
            0f,
            dstRectF.bottom,
            topColor.toArgb(),
            bottomColor.toArgb(),
            Shader.TileMode.CLAMP
        )

        val paint = Paint().apply {
            isAntiAlias = true
            this.shader = shader
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        }

        native.drawRect(dstRectF, paint)

        // =========================
        // ✅ 4. RESTORE
        // =========================
        native.restoreToCount(layerId)
    }
}


// ─────────────────────────────────────────────────────────────
// Bead "shape" themes -- hand-drawn vector beads (no bitmap mask), each with
// its own gradient recipe. No stroke/border on any of these by design.
// ─────────────────────────────────────────────────────────────

enum class ShapeBeadType { HexHorizontal, Rectangle, RealBead, Circle }

private fun biconePath(cx: Float, cy: Float, hw: Float, hh: Float): Path = Path().apply {
    moveTo(cx - hw, cy)
    cubicTo(cx - hw * 0.767f, cy - hh * 0.625f, cx - hw * 0.5f, cy - hh, cx, cy - hh)
    cubicTo(cx + hw * 0.5f, cy - hh, cx + hw * 0.767f, cy - hh * 0.625f, cx + hw, cy)
    cubicTo(cx + hw * 0.767f, cy + hh * 0.625f, cx + hw * 0.5f, cy + hh, cx, cy + hh)
    cubicTo(cx - hw * 0.5f, cy + hh, cx - hw * 0.767f, cy + hh * 0.625f, cx - hw, cy)
    close()
}

private fun DrawScope.drawBeadFace(cx: Float, cy: Float, hw: Float, hh: Float, isActive: Boolean) {
    if (isActive) {
        val darkColor = Color(0xFF2A1600)
        val eyeR = hh * 0.19f
        val eyeDX = hw * 0.20f
        val eyeDY = -hh * 0.03f
        val leftEye = Offset(cx - eyeDX, cy + eyeDY)
        val rightEye = Offset(cx + eyeDX, cy + eyeDY)
        drawCircle(color = darkColor, radius = eyeR, center = leftEye)
        drawCircle(color = darkColor, radius = eyeR, center = rightEye)
        val shineR = eyeR * 0.35f
        drawCircle(color = Color.White, radius = shineR, center = Offset(leftEye.x + eyeR * 0.4f, leftEye.y - eyeR * 0.4f))
        drawCircle(color = Color.White, radius = shineR, center = Offset(rightEye.x + eyeR * 0.4f, rightEye.y - eyeR * 0.4f))

        val smile = Path().apply {
            moveTo(cx - hw * 0.333f, cy + hh * 0.375f)
            quadraticTo(cx, cy + hh * 0.9375f, cx + hw * 0.367f, cy + hh * 0.375f)
            quadraticTo(cx, cy + hh * 0.6875f, cx - hw * 0.333f, cy + hh * 0.375f)
            close()
        }
        drawPath(path = smile, color = darkColor)

        val cheekColor = Color(0xFFFF8FA3).copy(alpha = 0.55f)
        drawOval(
            color = cheekColor,
            topLeft = Offset(cx - hw * 0.608f, cy + hh * 0.1875f),
            size = Size(hw * 0.216f, hh * 0.25f)
        )
        drawOval(
            color = cheekColor,
            topLeft = Offset(cx + hw * 0.392f, cy + hh * 0.1875f),
            size = Size(hw * 0.216f, hh * 0.25f)
        )
    } else {
        val lineColor = Color(0xFF8A6A3A)
        val strokeStyle = Stroke(width = hh * 0.15f, cap = StrokeCap.Round)
        fun eyeArc(dxFraction: Float) {
            val p = Path().apply {
                moveTo(cx + dxFraction * hw - hw * 0.083f, cy - hh * 0.0625f)
                quadraticTo(cx + dxFraction * hw, cy + hh * 0.047f, cx + dxFraction * hw + hw * 0.083f, cy - hh * 0.0625f)
            }
            drawPath(path = p, color = lineColor, style = strokeStyle)
        }
        eyeArc(-0.20f)
        eyeArc(0.20f)
        val mouth = Path().apply {
            moveTo(cx - hw * 0.083f, cy + hh * 0.3125f)
            quadraticTo(cx, cy + hh * 0.39f, cx + hw * 0.083f, cy + hh * 0.3125f)
        }
        drawPath(path = mouth, color = lineColor, style = strokeStyle)
    }
}

// Not private: reused by the settings theme-picker swatch (ThemeSection.kt) to
// preview these shapes with a real, matching render instead of a generic icon.
fun DrawScope.drawShapeBead(
    shapeType: ShapeBeadType,
    xCenter: Float,
    beadTop: Float,
    geometry: AbacusCanvasGeometry,
    baseColor: Color,
    beadIsActive: Boolean
) {
    val fullW = geometry.beadWidthPx
    val fullH = geometry.beadHeightPx
    // Fill nearly the whole bead slot (matches the default hexagon theme, which uses
    // the full frame with no shrink) so stacked beads sit close together instead of
    // leaving a visible gap.
    val w = fullW * 0.90f
    val h = fullH * 0.94f
    val cy = beadTop + fullH / 2f
    val left = xCenter - w / 2f
    val top = cy - h / 2f
    val hw = w / 2f
    val hh = h / 2f

    when (shapeType) {
        ShapeBeadType.HexHorizontal -> {
            val topColor = if (beadIsActive) baseColor.mixWith(Color.White, 0.25f) else baseColor.mixWith(Color.White, 0.72f)
            val bottomColor = if (beadIsActive) baseColor.mixWith(Color.Black, 0.35f) else baseColor.mixWith(Color.White, 0.55f)
            val hexPath = Path().apply {
                moveTo(left, cy)
                lineTo(left + w * 0.25f, top)
                lineTo(left + w * 0.75f, top)
                lineTo(left + w, cy)
                lineTo(left + w * 0.75f, top + h)
                lineTo(left + w * 0.25f, top + h)
                close()
            }
            clipPath(hexPath) {
                drawRect(color = topColor, topLeft = Offset(left, top), size = Size(w, h / 2f))
                drawRect(color = bottomColor, topLeft = Offset(left, cy), size = Size(w, h / 2f))
            }
            drawOval(
                color = Color.White.copy(alpha = if (beadIsActive) 0.32f else 0.18f),
                topLeft = Offset(left + w * 0.14f, top + h * 0.08f),
                size = Size(w * 0.26f, h * 0.20f)
            )
        }

        ShapeBeadType.Rectangle -> {
            val fillColor = if (beadIsActive) baseColor else baseColor.mixWith(Color.White, 0.55f)
            val highlight = if (beadIsActive) fillColor.mixWith(Color.White, 0.78f) else fillColor.mixWith(Color.White, 0.5f)
            val shadow = if (beadIsActive) fillColor.mixWith(Color.Black, 0.62f) else fillColor.mixWith(Color.Black, 0.2f)
            val brush = Brush.radialGradient(
                colors = listOf(highlight, fillColor, shadow),
                center = Offset(left + w * 0.32f, top + h * 0.26f),
                radius = maxOf(w, h) * 0.8f
            )
            drawRoundRect(brush = brush, topLeft = Offset(left, top), size = Size(w, h), cornerRadius = CornerRadius(minOf(w, h) * 0.30f))
            drawOval(
                color = Color.White.copy(alpha = if (beadIsActive) 0.45f else 0.22f),
                topLeft = Offset(left + w * 0.12f, top + h * 0.08f),
                size = Size(w * 0.28f, h * 0.34f)
            )
        }

        ShapeBeadType.Circle -> {
            val fillColor = if (beadIsActive) baseColor else baseColor.mixWith(Color.White, 0.55f)
            val highlight = if (beadIsActive) fillColor.mixWith(Color.White, 0.70f) else fillColor.mixWith(Color.White, 0.45f)
            val shadow = if (beadIsActive) fillColor.mixWith(Color.Black, 0.55f) else fillColor.mixWith(Color.Black, 0.15f)
            val brush = Brush.radialGradient(
                colors = listOf(highlight, fillColor, shadow),
                center = Offset(left + w * 0.32f, top + h * 0.28f),
                radius = maxOf(w, h) * 0.85f
            )
            drawOval(brush = brush, topLeft = Offset(left, top), size = Size(w, h))
            drawOval(
                color = Color.White.copy(alpha = if (beadIsActive) 0.4f else 0.2f),
                topLeft = Offset(left + w * 0.12f, top + h * 0.10f),
                size = Size(w * 0.32f, h * 0.34f)
            )
        }

        ShapeBeadType.RealBead -> {
            val fillColor = if (beadIsActive) baseColor else baseColor.mixWith(Color.White, 0.62f)
            val highlight = if (beadIsActive) fillColor.mixWith(Color.White, 0.75f) else fillColor.mixWith(Color.White, 0.5f)
            val shadow = if (beadIsActive) fillColor.mixWith(Color.Black, 0.55f) else fillColor.mixWith(Color.Black, 0.1f)
            val cx = left + w / 2f
            val path = biconePath(cx, cy, hw, hh)
            val brush = Brush.radialGradient(
                colors = listOf(highlight, fillColor, shadow),
                center = Offset(cx - hw * 0.36f, cy - hh * 0.5f),
                radius = maxOf(w, h) * 0.95f
            )
            drawPath(path = path, brush = brush)
            drawBeadFace(cx = cx, cy = cy, hw = hw, hh = hh, isActive = beadIsActive)
        }
    }
}

fun drawableToImageBitmap(context: Context, resId: Int): ImageBitmap {
    val drawable = AppCompatResources.getDrawable(context, resId)!!

    val bmp = createBitmap(drawable.intrinsicWidth.takeIf { it > 0 } ?: 64, drawable.intrinsicHeight.takeIf { it > 0 } ?: 64)

    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)

    return bmp.asImageBitmap()
}


// ----------------------------------------------------------------------
// The tutorial's swipe hand: touches down below the FIRST bead that has to move, sweeps across it in the swipe direction, lifts off,
// rests, repeats. Drawn by its own top-layer canvas (see AbacusWithDecimalCanvas), so no bead or frame covers it.
// ----------------------------------------------------------------------
fun DrawScope.drawSwipeHandForBead(
    colCenterX: Float,
    movement: Movement,
    geometry: AbacusCanvasGeometry,
    painter: Painter,
    progress: Float,
) {
    // The swipe the hand shows. Several beads that move together are dragged by the one at the end of the group, so the hand swipes THAT bead:
    // up = the lowest bead of the group, down = the highest. `count` is how many beads move (and so how many rows the swipe covers).
    val startRow: Int
    val up: Boolean
    val count: Int
    when {
        movement.upperDown -> { startRow = 0; up = false; count = 1 }
        movement.upperUp -> { startRow = 1; up = true; count = 1 }
        movement.lowerDown > 0 -> { startRow = movement.lowerOldValue - movement.lowerDown + 2; up = false; count = movement.lowerDown }
        movement.lowerUp > 0 -> { startRow = movement.lowerOldValue + 2 + movement.lowerUp; up = true; count = movement.lowerUp }
        else -> return
    }
    val endRow = if (up) startRow - count else startRow + count

    val beadH = geometry.beadHeightPx
    val size = beadH * 0.9f
    // progress runs 0..1 through one swipe + the pause: touch down on one side of the bead, sweep across it to the other side, lift off, rest
    val move = ((progress - 0.14f) / 0.58f).coerceIn(0f, 1f)           // the sweep: 14% to 72% of the cycle
    val eased = move * move * (3f - 2f * move)                          // smooth start and end
    val fadeIn = (progress / 0.1f).coerceAtMost(1f)
    val fadeOut = 1f - ((progress - 0.82f) / 0.18f).coerceIn(0f, 1f)
    val press = 0.88f + 0.12f * (move * 6f).coerceAtMost(1f)           // pressed on the bead at first, then it moves
    // The fingertip starts on the bead's far edge (the bottom for an up swipe, a little inside it so the finger is on the bead) and ends at the far
    // edge of the row the swipe reaches: an up swipe of 3 beads runs from the bottom of the 3rd bead to the top of the 1st bead's new row.
    val startY = if (up) geometry.rowTop[startRow] + beadH * 0.95f else geometry.rowTop[startRow] + beadH * 0.05f
    val endY = if (up) geometry.rowTop[endRow] + beadH * 0.05f else geometry.rowTop[endRow] + beadH * 0.95f
    val handSize = size * 1.1f * press
    // the hand's body sits right of and below the fingertip, as before; the fingertip is the point that travels
    val tipX = colCenterX + size * 0.04f
    val tipY = startY + (endY - startY) * eased
    val left = tipX + size * 0.3f - handSize / 2f
    val top = tipY + size * 0.4f - handSize / 2f
    val alpha = fadeIn * fadeOut
    // a dark copy a little larger underneath is the outline, so the white hand reads on light beads too
    translate(left - handSize * 0.09f, top - handSize * 0.09f) {
        with(painter) { draw(size = Size(handSize * 1.18f, handSize * 1.18f), alpha = alpha * 0.8f, colorFilter = ColorFilter.tint(Color.Black)) }
    }
    translate(left, top) {
        with(painter) { draw(size = Size(handSize, handSize), alpha = alpha, colorFilter = ColorFilter.tint(Color.White)) }
    }
}

// ----------------------------------------------------------------------
// Draw arrows on Canvas (equivalent of ArrowForBeadFull, but for Canvas)
// ----------------------------------------------------------------------
fun DrawScope.drawArrowForBeadCanvas(
    colCenterX: Float,
    rowIndex: Int,
    movement: Movement,
    geometry: AbacusCanvasGeometry,
    isPolygon: Boolean,
    arrowColor: Color,
    arrowUp: ImageBitmap,
    arrowDown: ImageBitmap,
    centerShiftPx: Float = 0f,
    sizeScale: Float = 1f,
) {
    val arrowSize = (geometry.beadHeightPx * 0.70f * sizeScale).toInt()

    fun drawArrow(isUp: Boolean) {
        val img = if (isUp) arrowUp else arrowDown
        val centerY = geometry.rowTop[rowIndex] + geometry.beadHeightPx / 2f

        drawImage(
            image = img,
            dstOffset = IntOffset(
                (colCenterX + centerShiftPx - arrowSize / 2f).toInt(),
                (centerY - arrowSize / 2f).toInt()
            ),
            dstSize = IntSize(arrowSize, arrowSize),
            colorFilter = ColorFilter.tint(arrowColor)
        )
    }

    // -------------------- UPPER BEADS --------------------
    if (rowIndex == 0 && movement.upperDown) {
        drawArrow(false); return
    }
    if (rowIndex == 1 && movement.upperUp) {
        drawArrow(true); return
    }

    // -------------------- LOWER BEADS DOWN --------------------
    if (movement.lowerDown > 0) {
        val d = movement.lowerDown
        val old = movement.lowerOldValue
        val idx = rowIndex

        if (old >= d) {
            when (d) {
                1 -> if (idx == old + 1) drawArrow(false)
                2 -> if (idx in listOf(old, old + 1)) drawArrow(false)
                3 -> if (idx in listOf(old - 1, old, old + 1)) drawArrow(false)
                4 -> if (idx in 2..5) drawArrow(false)
            }
        }
        return
    }

    // -------------------- LOWER BEADS UP --------------------
    if (movement.lowerUp > 0) {
        val up = movement.lowerUp
        val old = movement.lowerOldValue
        val idx = rowIndex

        when (old) {
            0 -> if (idx in 3 until 3 + up) drawArrow(true)
            1 -> if (idx in 4 until 4 + up) drawArrow(true)
            2 -> if (idx in 5 until 5 + up) drawArrow(true)
            3 -> if (idx == 6) drawArrow(true)
        }
    }
}