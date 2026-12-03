package com.divisago.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin

/** Líneas onduladas entrelazadas (guilloché), el fondo típico de un billete. */
fun Modifier.guilloche(color: Color, lines: Int = 9, amplitude: Float = 0.10f): Modifier = drawBehind {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@drawBehind
    val stroke = Stroke(width = 1.dp.toPx())
    for (k in 0 until lines) {
        val phase = k * (2 * PI / lines)
        val baseY = h * (0.15f + 0.7f * k / (lines - 1).coerceAtLeast(1))
        val p = Path()
        val steps = 90
        for (s in 0..steps) {
            val x = w * s / steps
            val t = x / w * 4 * PI
            val y = baseY + (h * amplitude * sin(t + phase) * sin(t / 3 + phase / 2)).toFloat()
            if (s == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        drawPath(p, color, style = stroke)
    }
    // rosetón tenue en la esquina derecha
    val cx = w * 0.86f
    val cy = h * 0.5f
    val r = h * 0.42f
    for (k in 0 until 12) {
        val rr = r * (0.35f + 0.65f * k / 11f)
        val pr = Path()
        for (s in 0..120) {
            val a = 2 * PI * s / 120
            val wobble = 1 + 0.08 * sin(a * 8 + k)
            val x = cx + (rr * wobble * kotlin.math.cos(a)).toFloat()
            val y = cy + (rr * wobble * sin(a)).toFloat()
            if (s == 0) pr.moveTo(x, y) else pr.lineTo(x, y)
        }
        drawPath(pr, color.copy(alpha = color.alpha * 0.8f), style = stroke)
    }
}

/** Marco doble con esquinas, como el borde impreso de un billete. */
fun Modifier.banknoteFrame(color: Color, inset: Dp = 6.dp): Modifier = drawBehind {
    val i = inset.toPx()
    val c = 12.dp.toPx()
    val s = Stroke(width = 1.dp.toPx())
    drawRect(color, topLeft = Offset(i, i), size = androidx.compose.ui.geometry.Size(size.width - 2 * i, size.height - 2 * i), style = s)
    val j = i + 3.dp.toPx()
    drawRect(color.copy(alpha = color.alpha * 0.6f), topLeft = Offset(j, j), size = androidx.compose.ui.geometry.Size(size.width - 2 * j, size.height - 2 * j), style = s)
    // esquinas
    listOf(Offset(i, i), Offset(size.width - i, i), Offset(i, size.height - i), Offset(size.width - i, size.height - i)).forEach { o ->
        drawCircle(color, radius = c / 3, center = o)
        drawCircle(color, radius = c / 2, center = o, style = s)
    }
}

@Composable
fun SerialText(text: String, modifier: Modifier = Modifier, color: Color = LocalBill.current.textSoft) {
    Text(text.uppercase(), style = Type.serial, color = color, modifier = modifier)
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val b = LocalBill.current
    Row(modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("❦", color = b.gold, fontSize = 14.sp)
        Spacer(Modifier.width(8.dp))
        SerialText(text, color = b.ink)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f).size(height = 1.dp, width = 1.dp).background(b.line))
    }
}

/** Botón redondo tipo sello. */
@Composable
fun Seal(onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 52.dp, content: @Composable () -> Unit) {
    val b = LocalBill.current
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(b.gold)
            .border(BorderStroke(2.dp, b.card), CircleShape)
            .clickable(onClick = onClick)
            .drawBehind {
                drawCircle(b.card.copy(alpha = 0.55f), radius = this.size.minDimension / 2 - 5.dp.toPx(), style = Stroke(1.dp.toPx()))
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val b = LocalBill.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) b.ink else Color.Transparent,
        border = BorderStroke(1.dp, if (selected) b.ink else b.line.copy(alpha = 0.5f).compositeOver(b.textSoft.copy(alpha = 0.35f))),
        modifier = modifier,
    ) {
        Text(
            text,
            color = if (selected) b.onInk else b.text,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}

private fun Color.compositeOver(bg: Color): Color {
    val a = alpha + bg.alpha * (1 - alpha)
    if (a == 0f) return Color.Transparent
    return Color(
        (red * alpha + bg.red * bg.alpha * (1 - alpha)) / a,
        (green * alpha + bg.green * bg.alpha * (1 - alpha)) / a,
        (blue * alpha + bg.blue * bg.alpha * (1 - alpha)) / a,
        a,
    )
}

/** Consejo que se puede cerrar (y volver a mostrar desde Ajustes). */
@Composable
fun Hint(visible: Boolean, text: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(visible) }
    if (!shown) return
    val b = LocalBill.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(b.gold.copy(alpha = 0.14f))
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Outlined.Lightbulb, null, tint = b.gold, modifier = Modifier.size(18.dp))
        Text(text, color = b.text, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f))
        Box(
            Modifier.size(32.dp).clip(CircleShape).clickable { shown = false; onDismiss() },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.Close, "Cerrar consejo", tint = b.textSoft, modifier = Modifier.size(16.dp)) }
    }
}

@Composable
fun Flag(flag: String, size: Dp = 30.dp) {
    val b = LocalBill.current
    Box(
        Modifier.size(size).clip(CircleShape).background(b.inkSoft),
        contentAlignment = Alignment.Center,
    ) {
        Text(flag, fontSize = (size.value * 0.55f).sp, color = b.ink, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val b = LocalBill.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(b.card)
            .border(1.dp, b.line, RoundedCornerShape(18.dp)),
    ) { content() }
}
