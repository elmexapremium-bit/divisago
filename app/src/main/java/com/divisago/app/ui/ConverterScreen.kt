package com.divisago.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.divisago.app.MainViewModel
import com.divisago.app.data.Calc
import com.divisago.app.data.Currencies
import java.time.DayOfWeek
import java.time.LocalDate

private enum class PickTarget { FROM, TO, FAVORITES }

@Composable
fun ConverterScreen(vm: MainViewModel) {
    val b = LocalBill.current
    var keypad by remember { mutableStateOf(vm.shot == "KEYPAD") }
    var pick by remember { mutableStateOf(if (vm.shot == "PICKER") PickTarget.FROM else null) }
    val f = vm.fmt
    val rates = vm.rates
    BackHandler(enabled = keypad) { vm.key("="); keypad = false }

    Column(Modifier.fillMaxSize()) {
        // ---------- cabecera ----------
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("DivisaGo", style = Type.title, color = b.ink)
                val status = when {
                    vm.refreshing -> "Actualizando…"
                    rates == null -> "Sin cotizaciones todavía"
                    vm.lastError != null -> "${vm.lastError} · ${f.dateTime(rates.fetchedAt)}"
                    else -> "Act. ${f.dateTime(rates.fetchedAt)}"
                }
                SerialText("Nº $status")
            }
            IconButton(onClick = { vm.share(vm.shareRatesText(), "Compartir cotizaciones") }) {
                Icon(Icons.Outlined.Share, "Compartir cotizaciones", tint = b.ink)
            }
            IconButton(onClick = { vm.refresh() }) {
                if (vm.refreshing) CircularProgressIndicator(Modifier.size(20.dp), color = b.ink, strokeWidth = 2.dp)
                else Icon(Icons.Outlined.Refresh, "Actualizar", tint = b.ink)
            }
        }

        // ---------- el billete ----------
        Banknote(
            vm = vm,
            onPickFrom = { pick = PickTarget.FROM },
            onPickTo = { pick = PickTarget.TO },
            onAmount = { keypad = !keypad },
            keypadOpen = keypad,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )

        AnimatedVisibility(
            visible = keypad,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Keypad(vm, onDone = { keypad = false }, decimalChar = f.decimalSeparator)
        }

        if (!keypad) {
            Favorites(vm, onEdit = { pick = PickTarget.FAVORITES })
        }
    }

    pick?.let { target ->
        CurrencyPicker(
            vm = vm,
            title = when (target) {
                PickTarget.FROM -> "Divisa de origen"
                PickTarget.TO -> "Divisa de destino"
                PickTarget.FAVORITES -> "Tus favoritas"
            },
            favoritesMode = target == PickTarget.FAVORITES,
            selected = when (target) {
                PickTarget.FROM -> vm.from
                PickTarget.TO -> vm.to
                PickTarget.FAVORITES -> null
            },
            onPick = { code ->
                when (target) {
                    PickTarget.FROM -> { vm.chooseFrom(code); pick = null }
                    PickTarget.TO -> { vm.chooseTo(code); pick = null }
                    PickTarget.FAVORITES -> vm.toggleFavorite(code)
                }
            },
            onDismiss = { pick = null },
        )
    }
}

@Composable
private fun Banknote(
    vm: MainViewModel,
    onPickFrom: () -> Unit,
    onPickTo: () -> Unit,
    onAmount: () -> Unit,
    keypadOpen: Boolean,
    modifier: Modifier = Modifier,
) {
    val b = LocalBill.current
    val f = vm.fmt
    val converted = vm.convert(vm.amount, vm.from, vm.to)
    val rate = vm.rateOf(vm.from, vm.to)

    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(b.card)
                .guilloche(b.line)
                .banknoteFrame(b.ink.copy(alpha = 0.35f))
                .padding(horizontal = 22.dp, vertical = 20.dp),
        ) {
            // fila de origen: el importe se escribe aquí
            MoneyRow(
                code = vm.from,
                text = f.expression(vm.expr),
                sub = vm.calcError ?: if (Calc.hasOperator(vm.expr)) "= ${f.money(vm.amount)}" else null,
                subIsError = vm.calcError != null,
                highlight = keypadOpen,
                onPick = onPickFrom,
                onAmount = onAmount,
            )
            // línea perforada con el sello de intercambio, como el troquel de un billete
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.weight(1f).height(1.dp).drawBehind {
                        drawLine(
                            b.ink.copy(alpha = 0.35f), Offset(0f, 0f), Offset(size.width, 0f),
                            strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        )
                    },
                )
                Spacer(Modifier.width(10.dp))
                Seal(onClick = { vm.swap() }, size = 44.dp) {
                    Icon(Icons.Outlined.SwapVert, "Intercambiar divisas", tint = if (b.dark) b.paper else b.card)
                }
            }
            MoneyRow(
                code = vm.to,
                text = converted?.let { f.money(it) } ?: "—",
                sub = null,
                subIsError = false,
                highlight = false,
                onPick = onPickTo,
                onAmount = { converted?.let { vm.swap(); vm.setAmountRaw(it) } },
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "1 ${vm.from} = ${rate?.let { f.rate(it) } ?: "—"} ${vm.to}",
                    color = b.text, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                val weekend = LocalDate.now().dayOfWeek.let { it == DayOfWeek.SATURDAY || it == DayOfWeek.SUNDAY }
                val badge = when {
                    vm.live != null -> "EN DIRECTO ${f.time(vm.liveAt)}"
                    weekend -> "FIN DE SEMANA"
                    vm.rates != null -> "TASA DEL ${f.isoDay(vm.rates!!.date)}"
                    else -> null
                }
                badge?.let {
                    Text(
                        it,
                        style = Type.serial,
                        color = if (vm.live != null) b.up else b.gold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background((if (vm.live != null) b.up else b.gold).copy(alpha = 0.12f))
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MoneyRow(
    code: String,
    text: String,
    sub: String?,
    subIsError: Boolean,
    highlight: Boolean,
    onPick: () -> Unit,
    onAmount: () -> Unit,
) {
    val b = LocalBill.current
    val info = Currencies.info(code)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onPick).padding(end = 6.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Flag(info.flag, 30.dp)
                Spacer(Modifier.width(8.dp))
                Text(info.code, style = Type.code, color = b.ink)
                Icon(Icons.Outlined.KeyboardArrowDown, "Cambiar divisa", tint = b.ink, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(
                info.name, color = b.textSoft, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (highlight) b.gold.copy(alpha = 0.10f) else androidx.compose.ui.graphics.Color.Transparent)
                .clickable(onClick = onAmount)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text,
                style = Type.amountBig.copy(fontSize = if (text.length > 16) 24.sp else if (text.length > 12) 28.sp else 34.sp),
                color = b.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (sub != null) {
            Text(sub, color = if (subIsError) b.seal else b.textSoft, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
private fun Keypad(vm: MainViewModel, onDone: () -> Unit, decimalChar: Char) {
    val b = LocalBill.current
    val haptic = LocalHapticFeedback.current
    val rows = listOf(
        listOf("C", "%", "⌫", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "−"),
        listOf("1", "2", "3", "+"),
        listOf("OK", "0", ".", "="),
    )
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    val isOp = k in listOf("÷", "×", "−", "+", "=")
                    val isFn = k in listOf("C", "%", "⌫", "OK")
                    val bg = when {
                        k == "=" -> b.ink
                        k == "OK" -> b.gold
                        isOp -> b.inkSoft
                        isFn -> b.line
                        else -> b.card
                    }
                    val fg = when {
                        k == "=" -> b.onInk
                        k == "OK" -> if (b.dark) b.paper else b.card
                        isOp -> b.ink
                        else -> b.text
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1.9f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(bg)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (k == "OK") { vm.key("="); onDone() } else vm.key(k)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (k == "⌫") {
                            Icon(Icons.AutoMirrored.Outlined.Backspace, "Borrar", tint = fg, modifier = Modifier.size(20.dp))
                        } else {
                            Text(
                                if (k == ".") decimalChar.toString() else k,
                                color = fg,
                                fontFamily = Type.serif,
                                fontSize = if (k == "OK") 15.sp else 22.sp,
                                fontWeight = if (isOp || k == "OK") FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Favorites(vm: MainViewModel, onEdit: () -> Unit) {
    val b = LocalBill.current
    val f = vm.fmt
    val haptic = LocalHapticFeedback.current
    val list = vm.favorites.filter { it != vm.from && (vm.rates?.values?.containsKey(it) ?: true) }

    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SectionLabel("Tus divisas") }
                IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, "Editar favoritas", tint = b.ink) }
            }
        }
        item {
            Hint(
                vm.hintVisible("fav"),
                "Toca una divisa para ponerla arriba; mantén pulsado para ponerla abajo.",
                onDismiss = { vm.dismissHint("fav") },
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        if (list.isEmpty()) {
            item {
                Text(
                    "Añade divisas favoritas con el lápiz para ver aquí cuánto vale tu importe en cada una.",
                    color = b.textSoft, fontSize = 14.sp, modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
        items(list, key = { it }) { code ->
            val info = Currencies.info(code)
            val value = vm.convert(vm.amount, vm.from, code)
            val unit = vm.rateOf(vm.from, code)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .combinedClickable(
                        onClick = { vm.chooseFrom(code) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            vm.chooseTo(code)
                        },
                    )
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Flag(info.flag, 38.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(code, style = Type.code.copy(fontSize = 14.sp), color = if (code == vm.to) b.gold else b.ink)
                        if (code == vm.to) {
                            Spacer(Modifier.width(6.dp))
                            Box(Modifier.size(6.dp).clip(CircleShape).background(b.gold))
                        }
                    }
                    Text(info.name, color = b.textSoft, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(value?.let { f.money(it) } ?: "—", style = Type.amount, color = b.text, maxLines = 1)
                    Text(
                        "1 ${vm.from} = ${unit?.let { f.rate(it) } ?: "—"}",
                        color = b.textSoft, fontSize = 11.sp, maxLines = 1,
                    )
                }
            }
            Box(Modifier.fillMaxWidth().padding(start = 54.dp).height(1.dp).background(b.line))
        }
    }
}
