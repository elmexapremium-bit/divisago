package com.divisago.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.divisago.app.MainViewModel
import com.divisago.app.data.Currencies
import com.divisago.app.data.Range

@Composable
fun ChartScreen(vm: MainViewModel) {
    val b = LocalBill.current
    val f = vm.fmt
    LaunchedEffect(vm.from, vm.to, vm.range) { vm.loadChart() }

    val s = vm.series
    val pts = s?.points.orEmpty()
    var sel by remember(s) { mutableStateOf<Int?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Gráfico", style = Type.title, color = b.ink)
                SerialText("${Currencies.info(vm.from).name} → ${Currencies.info(vm.to).name}")
            }
            IconButton(onClick = { vm.swap() }) { Icon(Icons.Outlined.SwapHoriz, "Invertir par", tint = b.ink) }
            IconButton(onClick = { vm.loadChart(force = true) }) { Icon(Icons.Outlined.Refresh, "Recargar", tint = b.ink) }
        }

        // cifra principal y variación
        val last = pts.lastOrNull()?.v
        val first = pts.firstOrNull()?.v
        val shown = sel?.let { pts.getOrNull(it) }
        val change = if (last != null && first != null && first != 0.0) (last - first) / first * 100 else null
        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${Currencies.info(vm.from).flag} 1 ${vm.from} = ", color = b.textSoft, fontSize = 15.sp)
                Text(
                    (shown?.v ?: vm.rateOf(vm.from, vm.to) ?: last)?.let { f.rate(it) } ?: "—",
                    style = Type.amountBig, color = b.text,
                )
                Text(" ${vm.to}", style = Type.code, color = b.ink, modifier = Modifier.padding(bottom = 6.dp))
            }
            if (shown != null) {
                SerialText(f.date(shown.t, s?.intraday == true))
            } else if (change != null) {
                Text(
                    "${f.percent(change)} en ${vm.range.long.lowercase()}",
                    color = if (change >= 0) b.up else b.seal, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                )
            }
        }

        // rangos
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Range.entries.forEach { r -> Chip(r.label, r == vm.range, { vm.selectRange(r) }) }
        }

        // lienzo
        Box(
            Modifier
                .padding(16.dp)
                .fillMaxWidth()
                .height(300.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(b.card)
                .guilloche(b.line.copy(alpha = b.line.alpha * 0.6f), lines = 6, amplitude = 0.05f),
            contentAlignment = Alignment.Center,
        ) {
            when {
                vm.chartLoading && pts.isEmpty() -> CircularProgressIndicator(color = b.ink)
                vm.chartError != null && pts.size < 2 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(vm.chartError ?: "", color = b.textSoft)
                    Spacer(Modifier.height(8.dp))
                    Chip("Reintentar", true, { vm.loadChart(force = true) })
                }
                pts.size >= 2 -> {
                    LineChart(
                        values = pts.map { it.v },
                        selected = sel,
                        onSelect = { sel = it },
                        color = if ((change ?: 0.0) >= 0) b.up else b.seal,
                        modifier = Modifier.fillMaxSize().padding(top = 28.dp, bottom = 22.dp, start = 10.dp, end = 10.dp),
                    )
                    val min = pts.minOf { it.v }
                    val max = pts.maxOf { it.v }
                    Text("máx ${f.rate(max)}", style = Type.serial, color = b.textSoft, modifier = Modifier.align(Alignment.TopStart).padding(10.dp))
                    Text("mín ${f.rate(min)}", style = Type.serial, color = b.textSoft, modifier = Modifier.align(Alignment.BottomStart).padding(10.dp))
                    Text("desde " + f.date(pts.first().t, s?.intraday == true), style = Type.serial, color = b.textSoft, modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp))
                    if (vm.chartLoading) {
                        CircularProgressIndicator(Modifier.align(Alignment.TopEnd).padding(10.dp).size(16.dp), color = b.ink, strokeWidth = 2.dp)
                    }
                }
                else -> Text("Sin datos", color = b.textSoft)
            }
        }

        Hint(
            vm.hintVisible("chart"),
            "Desliza el dedo por el gráfico para ver el valor de cada día. Mantén pulsado para volver al valor actual.",
            onDismiss = { vm.dismissHint("chart") },
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        // datos rápidos
        if (pts.size >= 2) {
            val min = pts.minOf { it.v }
            val max = pts.maxOf { it.v }
            val avg = pts.sumOf { it.v } / pts.size
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat("Apertura", f.rate(pts.first().v), Modifier.weight(1f))
                Stat("Mínimo", f.rate(min), Modifier.weight(1f))
                Stat("Máximo", f.rate(max), Modifier.weight(1f))
                Stat("Media", f.rate(avg), Modifier.weight(1f))
            }
            SerialText(
                "Fuente: ${s?.source ?: "—"}",
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    val b = LocalBill.current
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(b.inkSoft).padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SerialText(label, color = b.ink)
        Spacer(Modifier.height(2.dp))
        Text(value, color = b.text, fontFamily = Type.serif, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
private fun LineChart(
    values: List<Double>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val b = LocalBill.current
    val min = values.min()
    val max = values.max()
    val span = (max - min).takeIf { it > 0 } ?: 1.0

    fun indexAt(x: Float, width: Float): Int =
        ((x / width) * (values.size - 1)).toInt().coerceIn(0, values.size - 1)

    Canvas(
        modifier
            .pointerInput(values) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> onSelect(indexAt(o.x, size.width.toFloat())) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onSelect(indexAt(change.position.x, size.width.toFloat()))
                    },
                )
            }
            .pointerInput(values) {
                detectTapGestures(
                    onTap = { o -> onSelect(indexAt(o.x, size.width.toFloat())) },
                    onLongPress = { onSelect(null) },
                )
            },
    ) {
        val w = size.width
        val h = size.height
        fun pos(i: Int) = Offset(
            w * i / (values.size - 1),
            (h - (values[i] - min) / span * h).toFloat(),
        )
        // líneas guía
        for (k in 0..3) {
            val y = h * k / 3
            drawLine(b.line, Offset(0f, y), Offset(w, y), strokeWidth = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)))
        }
        val line = Path()
        val fill = Path()
        values.indices.forEach { i ->
            val p = pos(i)
            if (i == 0) { line.moveTo(p.x, p.y); fill.moveTo(p.x, h); fill.lineTo(p.x, p.y) } else { line.lineTo(p.x, p.y); fill.lineTo(p.x, p.y) }
        }
        fill.lineTo(w, h)
        fill.close()
        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0.0f))))
        drawPath(line, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

        selected?.let { i ->
            val p = pos(i.coerceIn(0, values.size - 1))
            drawLine(b.gold, Offset(p.x, 0f), Offset(p.x, h), strokeWidth = 1.5.dp.toPx())
            drawCircle(b.card, radius = 7.dp.toPx(), center = p)
            drawCircle(b.gold, radius = 5.dp.toPx(), center = p)
        }
    }
}
