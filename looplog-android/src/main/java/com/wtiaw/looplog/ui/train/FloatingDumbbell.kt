package com.wtiaw.looplog.ui.train

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.wtiaw.looplog.designsystem.rememberSeamlessPulse

/** Vector artwork in a 160 × 128 viewport, no bitmap decode or network dependency. */
@Composable
internal fun FloatingDumbbell(modifier: Modifier) {
    val pulse by rememberSeamlessPulse(durationMillis = 4800, label = "DumbbellFloat")
    Canvas(modifier) {
        val lift = pulse
        val unit = minOf(size.width / 160f, size.height / 128f)
        translate(center.x, center.y) {
            scale(unit, unit, pivot = Offset.Zero) {
                val shadow = 46f - lift * 6
                drawOval(Color(0xFFAE511E).copy(alpha = .25f - lift * .09f),
                    Offset(-shadow, 52f), Size(shadow * 2, 10f))
                val glint = Color.White.copy(alpha = .62f + .38f * lift)
                for (spot in listOf(Offset(-49f, -39f), Offset(61f, 23f))) {
                    val ray = if (spot.x > 0) 7f - 2f * lift else 7f + 2f * lift
                    drawLine(glint, spot - Offset(0f, ray), spot + Offset(0f, ray), 3f, StrokeCap.Round)
                    drawLine(glint, spot - Offset(ray, 0f), spot + Offset(ray, 0f), 3f, StrokeCap.Round)
                }
                translate(-3f, 2f - lift * 6f) {
                    rotate(-29f + lift * 2f, Offset.Zero) {
                        val metal = Brush.verticalGradient(
                            listOf(Color(0xFF927552), Color(0xFFFFF3DD), Color(0xFFC5AE94), Color(0xFF806752)),
                            startY = -10f, endY = 10f,
                        )
                        fun plate(x: Float, r: Float) {
                            val rim = Brush.verticalGradient(
                                listOf(Color(0xFF262522), Color(0xFF716B64), Color(0xFF393733), Color(0xFF10100F)),
                                startY = -r, endY = r,
                            )
                            val face = Brush.verticalGradient(
                                listOf(Color(0xFF69615B), Color(0xFF312F2D), Color(0xFF1C1A19)),
                                startY = -r, endY = r,
                            )
                            drawRoundRect(rim, Offset(x - 28, -r), Size(41f, 2 * r), CornerRadius(14f, r))
                            drawOval(face, Offset(x - 13, -r), Size(26f, r * 2))
                            drawOval(Color(0x668F8882), Offset(x - 9, 5 - r), Size(18f, r * 2 - 10),
                                style = Stroke(1.2f))
                        }
                        plate(-44f, 28f)
                        plate(-26f, 37f)
                        drawRect(metal, Offset(-26f, -9f), Size(69f, 18f))
                        for (x in -20..16 step 3) {
                            drawLine(Color(0x3978654F), Offset(x.toFloat(), -8f), Offset(x.toFloat(), 8f), 1f)
                        }
                        plate(40f, 37f)
                        plate(58f, 28f)
                        drawRoundRect(metal, Offset(55f, -10f), Size(19f, 20f), CornerRadius(6f, 8f))
                        drawOval(Color(0xFFE9D4B7), Offset(68f, -10f), Size(9f, 20f))
                        drawOval(Color(0xFF63584D), Offset(70f, -6f), Size(5f, 12f))
                    }
                }
            }
        }
    }
}
