package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BlockoliDarkGreen
import com.example.ui.theme.BlockoliDoodleTint
import com.example.ui.theme.BlockoliGreen
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.PureWhite
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SplashBlueprintPattern(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val stroke = Stroke(width = 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val tint = BlockoliDoodleTint.copy(alpha = 0.28f)
        val cellW = 190f
        val cellH = 160f
        val cols = (size.width / cellW).toInt() + 2
        val rows = (size.height / cellH).toInt() + 2

        for (r in 0..rows) {
            for (c in 0..cols) {
                val cx = c * cellW + if (r % 2 == 1) cellW * 0.5f else 0f
                val cy = r * cellH
                val kind = (r * 3 + c) % 4
                rotate(degrees = -24f, pivot = Offset(cx, cy)) {
                    when (kind) {
                        0 -> {
                            // Gear icon
                            drawCircle(color = tint, radius = 26f, center = Offset(cx, cy), style = stroke)
                            drawCircle(color = tint, radius = 11f, center = Offset(cx, cy), style = stroke)
                            for (i in 0 until 8) {
                                val a = i * 45.0 * Math.PI / 180.0
                                val x1 = cx + (26f * cos(a)).toFloat()
                                val y1 = cy + (26f * sin(a)).toFloat()
                                val x2 = cx + (34f * cos(a)).toFloat()
                                val y2 = cy + (34f * sin(a)).toFloat()
                                drawLine(color = tint, start = Offset(x1, y1), end = Offset(x2, y2), strokeWidth = 5f)
                            }
                        }
                        1 -> {
                            // ESP32 dev board outline
                            drawRoundRect(
                                color = tint,
                                topLeft = Offset(cx - 32f, cy - 22f),
                                size = Size(64f, 44f),
                                cornerRadius = CornerRadius(6f, 6f),
                                style = stroke,
                            )
                            drawRect(
                                color = tint,
                                topLeft = Offset(cx - 12f, cy - 12f),
                                size = Size(24f, 24f),
                                style = stroke,
                            )
                            for (p in -2..2) {
                                drawCircle(color = tint, radius = 2.5f, center = Offset(cx + p * 11f, cy - 17f))
                                drawCircle(color = tint, radius = 2.5f, center = Offset(cx + p * 11f, cy + 17f))
                            }
                        }
                        2 -> {
                            // LED diode
                            drawArc(
                                color = tint,
                                startAngle = 180f,
                                sweepAngle = 180f,
                                useCenter = false,
                                topLeft = Offset(cx - 16f, cy - 22f),
                                size = Size(32f, 32f),
                                style = stroke,
                            )
                            drawLine(color = tint, start = Offset(cx - 16f, cy - 6f), end = Offset(cx - 16f, cy + 12f), strokeWidth = 2.5f)
                            drawLine(color = tint, start = Offset(cx + 16f, cy - 6f), end = Offset(cx + 16f, cy + 12f), strokeWidth = 2.5f)
                            drawLine(color = tint, start = Offset(cx - 20f, cy + 12f), end = Offset(cx + 20f, cy + 12f), strokeWidth = 2.5f)
                            drawLine(color = tint, start = Offset(cx - 7f, cy + 12f), end = Offset(cx - 7f, cy + 32f), strokeWidth = 2.5f)
                            drawLine(color = tint, start = Offset(cx + 7f, cy + 12f), end = Offset(cx + 7f, cy + 36f), strokeWidth = 2.5f)
                        }
                        else -> {
                            // Jumper ribbon + dot
                            for (l in -1..1) {
                                drawLine(
                                    color = tint,
                                    start = Offset(cx - 28f, cy + l * 9f),
                                    end = Offset(cx + 28f, cy + l * 9f),
                                    strokeWidth = 2.5f,
                                )
                            }
                            drawCircle(color = tint, radius = 6f, center = Offset(cx + 55f, cy - 25f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeLeftDoodles(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val lineTint = Color.White.copy(alpha = 0.42f)
        val stroke = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Ringed planet top-left
        val px = size.width * 0.25f
        val py = size.height * 0.18f
        drawCircle(color = lineTint, radius = 34f, center = Offset(px, py), style = stroke)
        rotate(degrees = -18f, pivot = Offset(px, py)) {
            drawOval(
                color = lineTint,
                topLeft = Offset(px - 62f, py - 12f),
                size = Size(124f, 24f),
                style = stroke,
            )
        }
        // Dashed rocket trail at bottom
        val path = Path().apply {
            moveTo(size.width * 0.18f, size.height * 0.92f)
            cubicTo(
                size.width * 0.35f, size.height * 0.80f,
                size.width * 0.55f, size.height * 0.95f,
                size.width * 0.72f, size.height * 0.85f,
            )
        }
        drawPath(
            path = path,
            color = lineTint,
            style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)),
        )
    }
}

@Composable
fun HomeRightDoodles(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val tint = Color(0xFFFAC6D4).copy(alpha = 0.60f)
        val stroke = Stroke(width = 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Ringed planet bottom right
        val px = size.width * 0.84f
        val py = size.height * 0.88f
        drawCircle(color = tint, radius = 32f, center = Offset(px, py), style = stroke)
        rotate(degrees = -18f, pivot = Offset(px, py)) {
            drawOval(
                color = tint,
                topLeft = Offset(px - 58f, py - 11f),
                size = Size(116f, 22f),
                style = stroke,
            )
        }
        // Cute robot head top-right
        val rx = size.width * 0.88f
        val ry = size.height * 0.30f
        rotate(degrees = 18f, pivot = Offset(rx, ry)) {
            drawRoundRect(
                color = tint,
                topLeft = Offset(rx - 22f, ry - 16f),
                size = Size(44f, 32f),
                cornerRadius = CornerRadius(8f, 8f),
                style = stroke,
            )
            drawCircle(color = tint, radius = 4f, center = Offset(rx - 8f, ry - 2f), style = stroke)
            drawCircle(color = tint, radius = 4f, center = Offset(rx + 8f, ry - 2f), style = stroke)
            drawLine(color = tint, start = Offset(rx, ry - 16f), end = Offset(rx, ry - 26f), strokeWidth = 2.5f)
            drawCircle(color = tint, radius = 3.5f, center = Offset(rx, ry - 28f), style = stroke)
        }
        // Rocket center-top
        val kx = size.width * 0.64f
        val ky = size.height * 0.33f
        rotate(degrees = 42f, pivot = Offset(kx, ky)) {
            val rocket = Path().apply {
                moveTo(kx, ky - 22f)
                quadraticTo(kx + 14f, ky, kx + 10f, ky + 16f)
                lineTo(kx - 10f, ky + 16f)
                quadraticTo(kx - 14f, ky, kx, ky - 22f)
                close()
            }
            drawPath(path = rocket, color = tint, style = stroke)
            drawCircle(color = tint, radius = 4.5f, center = Offset(kx, ky), style = stroke)
        }
    }
}

@Composable
fun BlockoliMascot(
    size: Dp = 148.dp,
    winking: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val outlineColor = Color(0xFF5E1736)
        val limeBlock = Color(0xFFFFA987)
        val limeShade = Color(0xFFF28466)
        val creamFace = Color(0xFFFFF7F4)
        val chipBlue = Color(0xFFEC4878)
        val strokeW = w * 0.032f

        // Playful legs
        drawLine(outlineColor, Offset(w * 0.40f, h * 0.78f), Offset(w * 0.36f, h * 0.91f), strokeW * 1.15f, StrokeCap.Round)
        drawLine(outlineColor, Offset(w * 0.56f, h * 0.78f), Offset(w * 0.62f, h * 0.89f), strokeW * 1.15f, StrokeCap.Round)

        // Left resting arm & right waving arm
        drawLine(outlineColor, Offset(w * 0.25f, h * 0.58f), Offset(w * 0.16f, h * 0.68f), strokeW * 1.15f, StrokeCap.Round)
        drawLine(outlineColor, Offset(w * 0.74f, h * 0.53f), Offset(w * 0.85f, h * 0.40f), strokeW * 1.15f, StrokeCap.Round)

        // Two interlocking puzzle-block studs on top
        val studW = w * 0.145f
        val studH = h * 0.105f
        val studTop = h * 0.175f
        listOf(w * 0.31f, w * 0.51f).forEach { sx ->
            drawRoundRect(
                color = limeBlock,
                topLeft = Offset(sx, studTop),
                size = Size(studW, studH),
                cornerRadius = CornerRadius(w * 0.035f, w * 0.035f),
            )
            drawRoundRect(
                color = outlineColor,
                topLeft = Offset(sx, studTop),
                size = Size(studW, studH),
                cornerRadius = CornerRadius(w * 0.035f, w * 0.035f),
                style = Stroke(width = strokeW, join = StrokeJoin.Round),
            )
            // Glossy highlight on stud
            drawLine(
                color = Color(0xFFFFDACB),
                start = Offset(sx + studW * 0.22f, studTop + studH * 0.30f),
                end = Offset(sx + studW * 0.76f, studTop + studH * 0.30f),
                strokeWidth = strokeW * 0.55f,
                cap = StrokeCap.Round,
            )
        }

        // Right-side jigsaw puzzle tab (3D cream depth edge)
        val bodyLeft = w * 0.24f
        val bodyTop = h * 0.27f
        val bodyW = w * 0.48f
        val bodyH = h * 0.52f
        val sideRight = bodyLeft + bodyW + w * 0.055f

        val tabPath = Path().apply {
            moveTo(bodyLeft + bodyW * 0.85f, bodyTop + h * 0.03f)
            lineTo(sideRight, bodyTop + h * 0.05f)
            lineTo(sideRight, bodyTop + bodyH * 0.34f)
            cubicTo(
                sideRight + w * 0.085f, bodyTop + bodyH * 0.28f,
                sideRight + w * 0.095f, bodyTop + bodyH * 0.56f,
                sideRight, bodyTop + bodyH * 0.50f,
            )
            lineTo(sideRight, bodyTop + bodyH * 0.92f)
            lineTo(bodyLeft + bodyW * 0.85f, bodyTop + bodyH * 0.98f)
            close()
        }
        drawPath(tabPath, creamFace)
        drawPath(tabPath, outlineColor, style = Stroke(width = strokeW, join = StrokeJoin.Round))

        // Main interlocking block body
        drawRoundRect(
            color = limeBlock,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(w * 0.095f, w * 0.095f),
        )
        // Subtle right inner shade
        drawRoundRect(
            color = limeShade,
            topLeft = Offset(bodyLeft + bodyW * 0.78f, bodyTop + strokeW * 0.5f),
            size = Size(bodyW * 0.20f, bodyH - strokeW),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(w * 0.095f, w * 0.095f),
            style = Stroke(width = strokeW, join = StrokeJoin.Round),
        )

        // Cream visor face screen
        val visorLeft = bodyLeft + bodyW * 0.12f
        val visorTop = bodyTop + bodyH * 0.15f
        val visorW = bodyW * 0.76f
        val visorH = bodyH * 0.45f
        drawRoundRect(
            color = creamFace,
            topLeft = Offset(visorLeft, visorTop),
            size = Size(visorW, visorH),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(visorLeft, visorTop),
            size = Size(visorW, visorH),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = Stroke(width = strokeW * 0.82f, join = StrokeJoin.Round),
        )

        // Eyes inside visor
        val eyeY = visorTop + visorH * 0.42f
        val leftEyeX = visorLeft + visorW * 0.28f
        val rightEyeX = visorLeft + visorW * 0.72f
        drawCircle(color = Color(0xFF2D0D1B), radius = w * 0.030f, center = Offset(leftEyeX, eyeY))
        drawCircle(color = PureWhite, radius = w * 0.010f, center = Offset(leftEyeX - w * 0.009f, eyeY - w * 0.009f))
        if (winking) {
            val winkPath = Path().apply {
                moveTo(rightEyeX + w * 0.032f, eyeY - w * 0.025f)
                lineTo(rightEyeX - w * 0.022f, eyeY)
                lineTo(rightEyeX + w * 0.032f, eyeY + w * 0.025f)
            }
            drawPath(
                path = winkPath,
                color = Color(0xFF2D0D1B),
                style = Stroke(width = strokeW * 0.75f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        } else {
            drawCircle(color = Color(0xFF2D0D1B), radius = w * 0.030f, center = Offset(rightEyeX, eyeY))
            drawCircle(color = PureWhite, radius = w * 0.010f, center = Offset(rightEyeX - w * 0.009f, eyeY - w * 0.009f))
        }

        // Rosy cheeks
        val cheekColor = Color(0xFFF472B6)
        drawOval(
            color = cheekColor,
            topLeft = Offset(visorLeft + visorW * 0.12f, visorTop + visorH * 0.58f),
            size = Size(w * 0.068f, h * 0.038f),
        )
        drawOval(
            color = cheekColor,
            topLeft = Offset(visorLeft + visorW * 0.70f, visorTop + visorH * 0.58f),
            size = Size(w * 0.068f, h * 0.038f),
        )

        // Smile
        val smileCx = visorLeft + visorW * 0.50f
        val smileY = visorTop + visorH * 0.62f
        val smilePath = Path().apply {
            moveTo(smileCx - w * 0.038f, smileY)
            quadraticTo(smileCx, smileY + h * 0.042f, smileCx + w * 0.038f, smileY)
        }
        drawPath(
            path = smilePath,
            color = Color(0xFF2D0D1B),
            style = Stroke(width = strokeW * 0.72f, cap = StrokeCap.Round),
        )

        // Lower ESP32 blue microchip badge on chest
        val chipCx = bodyLeft + bodyW * 0.50f
        val chipCy = bodyTop + bodyH * 0.80f
        val chipSize = w * 0.095f
        for (p in -1..1) {
            val offset = p * chipSize * 0.28f
            drawLine(outlineColor, Offset(chipCx + offset, chipCy - chipSize * 0.75f), Offset(chipCx + offset, chipCy + chipSize * 0.75f), strokeW * 0.48f)
            drawLine(outlineColor, Offset(chipCx - chipSize * 0.75f, chipCy + offset), Offset(chipCx + chipSize * 0.75f, chipCy + offset), strokeW * 0.48f)
        }
        drawRoundRect(
            color = chipBlue,
            topLeft = Offset(chipCx - chipSize * 0.5f, chipCy - chipSize * 0.5f),
            size = Size(chipSize, chipSize),
            cornerRadius = CornerRadius(w * 0.02f, w * 0.02f),
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(chipCx - chipSize * 0.5f, chipCy - chipSize * 0.5f),
            size = Size(chipSize, chipSize),
            cornerRadius = CornerRadius(w * 0.02f, w * 0.02f),
            style = Stroke(width = strokeW * 0.65f),
        )
    }
}

@Composable
fun BlockoliSplashBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        // Mascot peeking above the sign
        BlockoliMascot(
            size = 136.dp,
            winking = false,
            modifier = Modifier.offset(y = (-54).dp),
        )
        // Shield/speech card behind pixel title
        Canvas(
            modifier = Modifier
                .size(width = 250.dp, height = 104.dp)
                .offset(y = 26.dp),
        ) {
            val shield = Path().apply {
                moveTo(18f, 8f)
                lineTo(size.width - 18f, 8f)
                lineTo(size.width - 4f, size.height * 0.58f)
                lineTo(size.width * 0.56f, size.height - 6f)
                lineTo(size.width * 0.45f, size.height + 10f)
                lineTo(size.width * 0.36f, size.height - 6f)
                lineTo(4f, size.height * 0.58f)
                close()
            }
            drawPath(path = shield, color = Color(0xFFFFE4D6))
            drawPath(
                path = shield,
                color = Color.White,
                style = Stroke(width = 6f, join = StrokeJoin.Round),
            )
        }
        // Bold layered 3D BLOCKOLI CODING title
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset(y = 24.dp),
        ) {
            Box {
                Text(
                    text = "KODEBALOK",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 27.sp,
                    letterSpacing = 1.2.sp,
                    color = BlockoliDarkGreen,
                    modifier = Modifier.offset(x = 2.dp, y = 3.dp),
                )
                Text(
                    text = "KODEBALOK",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 27.sp,
                    letterSpacing = 1.2.sp,
                    color = BlockoliGreen,
                )
            }
            Box(modifier = Modifier.offset(y = (-4).dp)) {
                Text(
                    text = "CODING",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 26.sp,
                    letterSpacing = 2.sp,
                    color = BlockoliDarkGreen,
                    modifier = Modifier.offset(x = 2.dp, y = 3.dp),
                )
                Text(
                    text = "CODING",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 26.sp,
                    letterSpacing = 2.sp,
                    color = BlockoliGreen,
                )
            }
        }
    }
}
