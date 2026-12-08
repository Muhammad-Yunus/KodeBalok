package com.example.ui.workspace

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CatSetupHighlight
import com.example.ui.theme.PureWhite

/**
 * Pixel-accurate Blockly Classic ("Geras") path builders matching the Blockoli reference UI.
 * All dimensions are computed in pixels via [Density] so curves scale cleanly across densities.
 */
object BlocklyGerasPaths {

    fun notchDepthPx(density: Density): Float = with(density) { 4.5.dp.toPx() }
    fun notchOffsetPx(density: Density): Float = with(density) { 15.dp.toPx() }
    fun tabWidthPx(density: Density): Float = with(density) { 6.dp.toPx() }

    /**
     * Appends a female vertical stack notch going left-to-right at y = [baseY].
     */
    private fun Path.femaleStackNotchLTR(startX: Float, baseY: Float, d: Density) {
        val nw = with(d) { 15.dp.toPx() }
        val nd = with(d) { 4.5.dp.toPx() }
        val bevel = with(d) { 3.dp.toPx() }
        lineTo(startX, baseY)
        lineTo(startX + bevel, baseY + nd)
        lineTo(startX + nw - bevel, baseY + nd)
        lineTo(startX + nw, baseY)
    }

    /**
     * Appends a male vertical stack tab going right-to-left at y = [baseY].
     * (Sticks DOWN below [baseY] by notchDepth).
     */
    private fun Path.maleStackTabRTL(startX: Float, baseY: Float, d: Density) {
        val nw = with(d) { 15.dp.toPx() }
        val nd = with(d) { 4.5.dp.toPx() }
        val bevel = with(d) { 3.dp.toPx() }
        lineTo(startX + nw, baseY)
        lineTo(startX + nw - bevel, baseY + nd)
        lineTo(startX + bevel, baseY + nd)
        lineTo(startX, baseY)
    }

    /**
     * Appends the classic Blockly Geras puzzle tab going UP along a left edge at x = [edgeX],
     * protruding left by [tabW].
     */
    private fun Path.puzzleTabGoingUp(edgeX: Float, centerY: Float, tabW: Float, d: Density) {
        val neckHalf = with(d) { 3.2.dp.toPx() }
        val bulbSpan = with(d) { 6.2.dp.toPx() }
        val neckX = edgeX - tabW * 0.38f
        val tipX = edgeX - tabW * 1.15f
        lineTo(edgeX, centerY + neckHalf)
        lineTo(neckX, centerY + neckHalf)
        cubicTo(
            tipX, centerY + bulbSpan,
            tipX, centerY - bulbSpan,
            neckX, centerY - neckHalf,
        )
        lineTo(edgeX, centerY - neckHalf)
    }

    /**
     * Builds an Expression / Reporter block with the classic left-side jigsaw puzzle tab.
     */
    fun buildExpressionPath(width: Float, height: Float, d: Density): Path {
        val tabW = tabWidthPx(d)
        val r = with(d) { 4.dp.toPx() }
        val tabCenterY = minOf(height / 2f, with(d) { 16.dp.toPx() })

        return Path().apply {
            moveTo(tabW + r, 0f)
            lineTo(width - r, 0f)
            quadraticTo(width, 0f, width, r)
            lineTo(width, height - r)
            quadraticTo(width, height, width - r, height)
            lineTo(tabW + r, height)
            quadraticTo(tabW, height, tabW, height - r)
            puzzleTabGoingUp(tabW, tabCenterY, tabW, d)
            lineTo(tabW, r)
            quadraticTo(tabW, 0f, tabW + r, 0f)
            close()
        }
    }

    /**
     * Builds an inline female socket recess / shadow-chip cutout (matches empty sockets in
     * Print, =, If...return, Round, etc.). Left edge has the inward puzzle pocket going UP.
     */
    fun buildSocketCutoutPath(width: Float, height: Float, d: Density): Path {
        val tabW = tabWidthPx(d)
        val r = with(d) { 4.dp.toPx() }
        val tabCenterY = minOf(height / 2f, with(d) { 15.dp.toPx() })

        return Path().apply {
            moveTo(tabW + r, 0f)
            lineTo(width - r, 0f)
            quadraticTo(width, 0f, width, r)
            lineTo(width, height - r)
            quadraticTo(width, height, width - r, height)
            lineTo(tabW + r, height)
            quadraticTo(tabW, height, tabW, height - r)
            puzzleTabGoingUp(tabW, tabCenterY, tabW, d)
            lineTo(tabW, r)
            quadraticTo(tabW, 0f, tabW + r, 0f)
            close()
        }
    }

    /**
     * Appends an inward female puzzle socket going DOWN along the right edge at x = [edgeX],
     * protruding LEFT into the block by [tabW].
     */
    private fun Path.puzzleSocketGoingDown(edgeX: Float, centerY: Float, tabW: Float, d: Density) {
        val neckHalf = with(d) { 3.2.dp.toPx() }
        val bulbSpan = with(d) { 6.2.dp.toPx() }
        val neckX = edgeX - tabW * 0.38f
        val tipX = edgeX - tabW * 1.15f
        lineTo(edgeX, centerY - neckHalf)
        lineTo(neckX, centerY - neckHalf)
        cubicTo(
            tipX, centerY - bulbSpan,
            tipX, centerY + bulbSpan,
            neckX, centerY + neckHalf,
        )
        lineTo(edgeX, centerY + neckHalf)
    }

    /**
     * Builds the multi-row Text "Join" block with a left jigsaw tab and right-edge female puzzle sockets.
     */
    fun buildTextJoinPath(
        width: Float,
        rowHeights: List<Float>,
        hasRightSocket: List<Boolean>,
        d: Density,
    ): Path {
        val tabW = tabWidthPx(d)
        val r = with(d) { 4.dp.toPx() }
        val totalH = rowHeights.sum().coerceAtLeast(with(d) { 32.dp.toPx() })
        val leftTabCenterY = minOf(totalH / 2f, with(d) { 16.dp.toPx() })

        return Path().apply {
            moveTo(tabW + r, 0f)
            lineTo(width - r, 0f)
            quadraticTo(width, 0f, width, r)

            var yCursor = 0f
            rowHeights.forEachIndexed { idx, rh ->
                val centerY = yCursor + rh / 2f
                if (hasRightSocket.getOrElse(idx) { true }) {
                    puzzleSocketGoingDown(width, centerY, tabW, d)
                }
                yCursor += rh
            }

            lineTo(width, totalH - r)
            quadraticTo(width, totalH, width - r, totalH)
            lineTo(tabW + r, totalH)
            quadraticTo(tabW, totalH, tabW, totalH - r)
            puzzleTabGoingUp(tabW, leftTabCenterY, tabW, d)
            lineTo(tabW, r)
            quadraticTo(tabW, 0f, tabW + r, 0f)
            close()
        }
    }

    /**
     * Builds a Statement block path with optional top female notch, optional bottom male tab,
     * and optional rounded initializer left edge (for Start/Setup-style blocks like Traffic LED, LCD, Serial begin).
     */
    fun buildStatementPath(
        width: Float,
        height: Float,
        hasTopNotch: Boolean,
        hasBottomTab: Boolean,
        isInitializer: Boolean,
        d: Density,
    ): Path {
        val r = if (isInitializer) with(d) { 12.dp.toPx() } else with(d) { 4.dp.toPx() }
        val rRight = with(d) { 4.dp.toPx() }
        val notchX = notchOffsetPx(d)

        return Path().apply {
            moveTo(r, 0f)
            if (hasTopNotch) {
                femaleStackNotchLTR(notchX, 0f, d)
            }
            lineTo(width - rRight, 0f)
            quadraticTo(width, 0f, width, rRight)
            lineTo(width, height - rRight)
            quadraticTo(width, height, width - rRight, height)
            if (hasBottomTab) {
                maleStackTabRTL(notchX, height, d)
            }
            lineTo(r, height)
            quadraticTo(0f, height, 0f, height - r)
            lineTo(0f, r)
            quadraticTo(0f, 0f, r, 0f)
            close()
        }
    }

    /**
     * Unified continuous Path for the Blockoli "Run once : setup()" + "Run repeatedly : loop()" root hat block.
     */
    fun buildSetupLoopPath(
        topBarW: Float,
        topBarH: Float,
        setupMouthH: Float,
        midBarW: Float,
        midBarH: Float,
        loopMouthH: Float,
        bottomArmW: Float,
        bottomArmH: Float,
        spineW: Float,
        d: Density,
    ): Path {
        val outerR = with(d) { 4.dp.toPx() }
        val innerR = with(d) { 6.dp.toPx() }
        val hatDipY = with(d) { 9.dp.toPx() }
        val hatPeakY = with(d) { -10.dp.toPx() }
        val hatEndX = minOf(topBarW - with(d) { 24.dp.toPx() }, with(d) { 140.dp.toPx() })
        val notchStartX = spineW + with(d) { 15.dp.toPx() }

        val ySetupTop = topBarH
        val yMidTop = ySetupTop + setupMouthH
        val yLoopTop = yMidTop + midBarH
        val yBottomTop = yLoopTop + loopMouthH
        val yTotal = yBottomTop + bottomArmH

        return Path().apply {
            // Hat dome top
            moveTo(0f, hatDipY)
            quadraticTo(hatEndX * 0.45f, hatPeakY, hatEndX, hatDipY)
            lineTo(topBarW - outerR, hatDipY)
            quadraticTo(topBarW, hatDipY, topBarW, hatDipY + outerR)
            lineTo(topBarW, ySetupTop - outerR)
            quadraticTo(topBarW, ySetupTop, topBarW - outerR, ySetupTop)

            // Setup mouth ceiling (right to left, with female notch)
            maleStackTabRTL(notchStartX, ySetupTop, d)
            lineTo(spineW + innerR, ySetupTop)
            quadraticTo(spineW, ySetupTop, spineW, ySetupTop + innerR)

            // Setup mouth left spine down
            lineTo(spineW, yMidTop - innerR)
            quadraticTo(spineW, yMidTop, spineW + innerR, yMidTop)

            // Setup mouth floor (left to right) into middle Loop header bar
            lineTo(midBarW - outerR, yMidTop)
            quadraticTo(midBarW, yMidTop, midBarW, yMidTop + outerR)
            lineTo(midBarW, yLoopTop - outerR)
            quadraticTo(midBarW, yLoopTop, midBarW - outerR, yLoopTop)

            // Loop mouth ceiling (right to left, with female notch)
            maleStackTabRTL(notchStartX, yLoopTop, d)
            lineTo(spineW + innerR, yLoopTop)
            quadraticTo(spineW, yLoopTop, spineW, yLoopTop + innerR)

            // Loop mouth left spine down
            lineTo(spineW, yBottomTop - innerR)
            quadraticTo(spineW, yBottomTop, spineW + innerR, yBottomTop)

            // Bottom closing arm
            lineTo(bottomArmW - outerR, yBottomTop)
            quadraticTo(bottomArmW, yBottomTop, bottomArmW, yBottomTop + outerR)
            lineTo(bottomArmW, yTotal - outerR)
            quadraticTo(bottomArmW, yTotal, bottomArmW - outerR, yTotal)
            lineTo(outerR, yTotal)
            quadraticTo(0f, yTotal, 0f, yTotal - outerR)
            lineTo(0f, hatDipY)
            close()
        }
    }

    /**
     * Unified continuous Path for single or double-mouth C-blocks (If, If/Else, Repeat, While, Do/While, CountFor, Function).
     */
    fun buildCBlockPath(
        topBarW: Float,
        topBarH: Float,
        spineW: Float,
        primaryMouthH: Float,
        elseBarW: Float,
        elseBarH: Float,
        secondaryMouthH: Float,
        bottomArmW: Float,
        bottomArmH: Float,
        hasElse: Boolean,
        hasTopNotch: Boolean,
        hasBottomTab: Boolean,
        isHatDome: Boolean,
        d: Density,
    ): Path {
        val outerR = with(d) { 4.dp.toPx() }
        val innerR = with(d) { 6.dp.toPx() }
        val outerNotchX = notchOffsetPx(d)
        val innerNotchX = spineW + with(d) { 15.dp.toPx() }

        val hatDipY = if (isHatDome) with(d) { 9.dp.toPx() } else 0f
        val hatPeakY = with(d) { -10.dp.toPx() }
        val hatEndX = minOf(topBarW - with(d) { 24.dp.toPx() }, with(d) { 145.dp.toPx() })

        val yMouth1Top = topBarH
        val yMouth1Bottom = yMouth1Top + primaryMouthH
        val yMouth2Top = yMouth1Bottom + elseBarH
        val yBottomTop = if (hasElse) yMouth2Top + secondaryMouthH else yMouth1Bottom
        val yTotal = yBottomTop + bottomArmH

        return Path().apply {
            if (isHatDome) {
                moveTo(0f, hatDipY)
                quadraticTo(hatEndX * 0.45f, hatPeakY, hatEndX, hatDipY)
            } else {
                moveTo(outerR, 0f)
                if (hasTopNotch) {
                    femaleStackNotchLTR(outerNotchX, 0f, d)
                }
            }

            // Top bar right edge
            lineTo(topBarW - outerR, hatDipY)
            quadraticTo(topBarW, hatDipY, topBarW, hatDipY + outerR)
            lineTo(topBarW, yMouth1Top - outerR)
            quadraticTo(topBarW, yMouth1Top, topBarW - outerR, yMouth1Top)

            // Primary mouth ceiling (male tab pointing down for inner stacked blocks)
            maleStackTabRTL(innerNotchX, yMouth1Top, d)
            lineTo(spineW + innerR, yMouth1Top)
            quadraticTo(spineW, yMouth1Top, spineW, yMouth1Top + innerR)

            // Primary mouth left spine
            lineTo(spineW, yMouth1Bottom - innerR)
            quadraticTo(spineW, yMouth1Bottom, spineW + innerR, yMouth1Bottom)

            if (hasElse) {
                // Else bar
                lineTo(elseBarW - outerR, yMouth1Bottom)
                quadraticTo(elseBarW, yMouth1Bottom, elseBarW, yMouth1Bottom + outerR)
                lineTo(elseBarW, yMouth2Top - outerR)
                quadraticTo(elseBarW, yMouth2Top, elseBarW - outerR, yMouth2Top)

                // Secondary mouth ceiling
                maleStackTabRTL(innerNotchX, yMouth2Top, d)
                lineTo(spineW + innerR, yMouth2Top)
                quadraticTo(spineW, yMouth2Top, spineW, yMouth2Top + innerR)

                // Secondary mouth left spine
                lineTo(spineW, yBottomTop - innerR)
                quadraticTo(spineW, yBottomTop, spineW + innerR, yBottomTop)
            }

            // Bottom closing arm
            lineTo(bottomArmW - outerR, yBottomTop)
            quadraticTo(bottomArmW, yBottomTop, bottomArmW, yBottomTop + outerR)
            lineTo(bottomArmW, yTotal - outerR)
            quadraticTo(bottomArmW, yTotal, bottomArmW - outerR, yTotal)

            if (hasBottomTab) {
                maleStackTabRTL(outerNotchX, yTotal, d)
            }

            lineTo(outerR, yTotal)
            quadraticTo(0f, yTotal, 0f, yTotal - outerR)
            if (isHatDome) {
                lineTo(0f, hatDipY)
            } else {
                lineTo(0f, outerR)
                quadraticTo(0f, 0f, outerR, 0f)
            }
            close()
        }
    }

    /**
     * Draws a Blockly Geras path with crisp base fill, subtle plastic border/bevel,
     * and golden selection outline when [isSelected] is true.
     */
    fun DrawScope.drawGerasBlock(
        path: Path,
        fillColor: Color,
        isSelected: Boolean,
        bevelOffsetX: Float = 0.8.dp.toPx(),
    ) {
        drawPath(path = path, color = fillColor)
        if (isSelected) {
            drawPath(
                path = path,
                color = CatSetupHighlight,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        } else {
            // Subtle dark perimeter edge (Blockly Geras plastic edge)
            drawPath(
                path = path,
                color = Color.Black.copy(alpha = 0.16f),
                style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round),
            )
        }
        // Subtle top inner highlight line
        drawPath(
            path = path,
            color = PureWhite.copy(alpha = if (isSelected) 0.10f else 0.16f),
            style = Stroke(width = bevelOffsetX, join = StrokeJoin.Round),
        )
    }
}
