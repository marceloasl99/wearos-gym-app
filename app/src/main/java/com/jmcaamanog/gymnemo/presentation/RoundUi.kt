package com.jmcaamanog.gymnemo.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val Green = Color(0xFF39FF14)
internal val Gray = Color(0xFF9AA0A6)
internal val Red = Color(0xFFFF2D55)
internal val Amber = Color(0xFFFFC107)
internal val Dark = Color(0xFF2A2D33)

/** Diâmetro lógico da tela. Todas as posições das telas são calculadas para este círculo. */
internal const val SCREEN = 225

/**
 * Faz a tela ter sempre [SCREEN] dp de diâmetro, em qualquer relógio e com qualquer tamanho de
 * fonte do sistema. Assim um layout que cabe no círculo aqui cabe em todos os aparelhos.
 */
@Composable
internal fun RoundScreen(content: @Composable BoxScope.() -> Unit) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        val diameterPx = minOf(constraints.maxWidth, constraints.maxHeight)
        CompositionLocalProvider(LocalDensity provides Density(diameterPx / SCREEN.toFloat(), 1f)) {
            Box(Modifier.size(SCREEN.dp), content = content)
        }
    }
}

/** Faixa horizontal centralizada, começando em [y] e com altura [h]. */
@Composable
internal fun BoxScope.At(y: Int, h: Int, w: Int = SCREEN, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier.align(Alignment.TopCenter).offset(y = y.dp).size(w.dp, h.dp),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
internal fun Label(
    text: String,
    size: Int,
    color: Color = Color.White,
    bold: Boolean = true,
    modifier: Modifier = Modifier
) {
    Text(
        text,
        modifier = modifier,
        color = color,
        fontSize = size.sp,
        lineHeight = (size * 1.15f).sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false
    )
}

/** Botão em pílula com o tamanho exato pedido (sem a margem invisível de 48dp do Material). */
@Composable
internal fun Pill(
    text: String,
    w: Int,
    h: Int,
    onClick: () -> Unit,
    background: Color = Dark,
    color: Color = Color.White,
    fontSize: Int = 12
) {
    Box(
        modifier = Modifier
            .size(w.dp, h.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Label(text, fontSize, color)
    }
}

/** Botão redondo de pausa / retomar, com o ícone desenhado. */
@Composable
internal fun PauseButton(paused: Boolean, diameter: Int, onClick: () -> Unit) {
    val tint = if (paused) Color.Black else Color.White
    Box(
        modifier = Modifier
            .size(diameter.dp)
            .clip(CircleShape)
            .background(if (paused) Amber else Dark)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (paused) "Retomar" else "Pausar" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(16.dp)) {
            if (paused) {
                val triangle = Path().apply {
                    moveTo(size.width * 0.2f, 0f)
                    lineTo(size.width, size.height / 2)
                    lineTo(size.width * 0.2f, size.height)
                    close()
                }
                drawPath(triangle, tint)
            } else {
                val bar = Size(size.width * 0.3f, size.height)
                val radius = CornerRadius(2.dp.toPx())
                drawRoundRect(tint, Offset(size.width * 0.08f, 0f), bar, radius)
                drawRoundRect(tint, Offset(size.width * 0.62f, 0f), bar, radius)
            }
        }
    }
}

/** Anel na borda da tela mostrando quanto falta para a meta de descanso. */
@Composable
internal fun ProgressRing(progress: Float, color: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val stroke = 4.dp.toPx()
        val inset = 3.dp.toPx() + stroke / 2
        val topLeft = Offset(inset, inset)
        val arc = Size(size.width - inset * 2, size.height - inset * 2)
        drawArc(Dark, 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
        drawArc(
            color, -90f, 360f * progress.coerceIn(0f, 1f), false, topLeft, arc,
            style = Stroke(stroke, cap = StrokeCap.Round)
        )
    }
}

/** Quatro tracinhos na borda, indicando que há telas ao arrastar para os quatro lados. */
@Composable
internal fun EdgeHints() {
    Canvas(Modifier.fillMaxSize()) {
        val long = 14.dp.toPx()
        val thick = 2.5.dp.toPx()
        val inset = 11.dp.toPx()
        val color = Gray.copy(alpha = 0.55f)
        val radius = CornerRadius(thick / 2)
        val across = Size(long, thick)
        val along = Size(thick, long)
        val midX = (size.width - long) / 2
        val midY = (size.height - long) / 2
        drawRoundRect(color, Offset(midX, inset), across, radius)
        drawRoundRect(color, Offset(midX, size.height - inset - thick), across, radius)
        drawRoundRect(color, Offset(inset, midY), along, radius)
        drawRoundRect(color, Offset(size.width - inset - thick, midY), along, radius)
    }
}

/** Gráfico simples das últimas leituras de batimento. */
@Composable
internal fun HeartChart(samples: List<Int>, modifier: Modifier) {
    Canvas(modifier) {
        if (samples.size < 2) return@Canvas
        val low = samples.min()
        val range = (samples.max() - low).coerceAtLeast(10)
        val step = size.width / (samples.size - 1)
        val path = Path()
        samples.forEachIndexed { i, bpm ->
            val x = i * step
            val y = size.height * (1f - (bpm - low) / range.toFloat())
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, Red, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}

internal fun formatTime(totalSeconds: Int): String {
    val hours = totalSeconds / 3600
    val minutes = totalSeconds / 60 % 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%02d:%02d".format(minutes, seconds)
}
