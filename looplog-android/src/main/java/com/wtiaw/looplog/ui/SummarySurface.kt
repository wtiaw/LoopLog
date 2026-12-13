package com.wtiaw.looplog.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import com.wtiaw.looplog.designsystem.LoopLogTheme

internal enum class SummaryTone(val light: Color, val dark: Color, val ink: Color) {
    Mint(Color(0xFFA7E8CD), Color(0xFF254E40), Color(0xFF227257)),
    Lilac(Color(0xFFD4CBFF), Color(0xFF403559), Color(0xFF6D4CBA)),
    Honey(Color(0xFFFFDF92), Color(0xFF574224), Color(0xFF96601D)),
    Peach(Color(0xFFFFB88D), Color(0xFF5E392D), Color(0xFFAF421D)),
}

@Composable
internal fun SummarySurface(
    tone: SummaryTone,
    modifier: Modifier = Modifier,
    showWaves: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LoopLogTheme.colors
    val tint = if (palette.isDark) tone.dark else tone.light
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(tint.copy(alpha = .48f), tint))),
    ) {
        if (showWaves) {
            Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(30.dp)) {
                val w = size.width
                val h = size.height
                val wave = Path()
                val accent = if (palette.isDark) tone.light else tone.ink
                wave.moveTo(0f, h * .85f)
                wave.cubicTo(.35f * w, .15f * h, .46f * w, 1.5f * h, w, 0f)
                wave.lineTo(w, h)
                wave.lineTo(0f, h)
                wave.close()
                drawPath(wave, accent.copy(alpha = .13f))
                wave.reset()
                wave.moveTo(0f, h)
                wave.cubicTo(.37f * w, -.05f * h, .76f * w, 1.45f * h, w, .5f * h)
                wave.lineTo(w, h)
                wave.close()
                drawPath(wave, accent.copy(alpha = .15f))
            }
        }
        content()
    }
}
