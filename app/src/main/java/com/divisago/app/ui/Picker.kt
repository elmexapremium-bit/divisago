package com.divisago.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.divisago.app.MainViewModel
import com.divisago.app.data.Currencies
import com.divisago.app.data.CurrencyInfo
import java.text.Normalizer

fun normalize(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

fun matches(info: CurrencyInfo, q: String): Boolean {
    if (q.isBlank()) return true
    val n = normalize(q.trim())
    return normalize(info.code).contains(n) || normalize(info.name).contains(n) || normalize(info.country).contains(n)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyPicker(
    vm: MainViewModel,
    title: String,
    favoritesMode: Boolean,
    selected: String?,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val b = LocalBill.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(false) }

    val activeSet = vm.active.toSet()
    val available = vm.available()
    val activeList = vm.active.filter { it in available }.map { Currencies.info(it) }.filter { matches(it, query) }
    val others = if (showAll || query.isNotBlank()) {
        available.filter { it !in activeSet }.map { Currencies.info(it) }
            .filter { matches(it, query) }.sortedBy { normalize(it.name) }
    } else emptyList()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = b.paper,
        dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f)) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = Type.title.copy(fontSize = 22.sp), color = b.ink, modifier = Modifier.weight(1f))
                IconButton(onClick = { vm.chooseGridPicker(!vm.gridPicker) }) {
                    Icon(
                        if (vm.gridPicker) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView,
                        if (vm.gridPicker) "Ver como lista" else "Ver como cuadrícula",
                        tint = b.ink,
                    )
                }
            }
            // buscador
            Row(
                Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(b.card)
                    .border(1.dp, b.line, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, null, tint = b.textSoft, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Buscar divisa o país (p. ej. Japón)", color = b.textSoft, fontSize = 15.sp)
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = b.text, fontSize = 15.sp),
                        cursorBrush = SolidColor(b.ink),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Mis divisas", !showAll, { showAll = false })
                Chip("Todas (${available.size})", showAll, { showAll = true })
            }
            if (favoritesMode) {
                Hint(
                    vm.hintVisible("pickfav"),
                    "Toca una divisa para añadirla a tus favoritas o quitarla.",
                    onDismiss = { vm.dismissHint("pickfav") },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            } else {
                Hint(
                    vm.hintVisible("pickstar"),
                    "La estrella marca las favoritas que ves bajo el conversor. Activa más divisas en Ajustes → Divisas.",
                    onDismiss = { vm.dismissHint("pickstar") },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            val sections = buildList {
                if (activeList.isNotEmpty()) add("Activas" to activeList)
                if (others.isNotEmpty()) add((if (showAll) "Resto de divisas" else "Más resultados") to others)
            }
            if (sections.isEmpty()) {
                Text(
                    "Sin resultados para \"$query\"",
                    color = b.textSoft, modifier = Modifier.padding(24.dp).fillMaxWidth(), textAlign = TextAlign.Center,
                )
            }

            if (vm.gridPicker) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(96.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    sections.forEach { (label, list) ->
                        item(span = { GridItemSpan(maxLineSpan) }) { SectionLabel(label) }
                        items(list, key = { "g" + label + it.code }) { info ->
                            val isSel = info.code == selected
                            val fav = info.code in vm.favorites
                            Column(
                                Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSel || (favoritesMode && fav)) b.inkSoft else b.card)
                                    .border(1.dp, if (isSel) b.ink else b.line, RoundedCornerShape(14.dp))
                                    .clickable { onPick(info.code) }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box {
                                    Flag(info.flag, 40.dp)
                                    if (fav) Icon(Icons.Outlined.Star, null, tint = b.gold, modifier = Modifier.size(14.dp).align(Alignment.TopEnd))
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(info.code, style = Type.code.copy(fontSize = 13.sp), color = b.ink)
                                Text(info.name, color = b.textSoft, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 8.dp, bottom = 24.dp)) {
                    sections.forEach { (label, list) ->
                        item(key = "h$label") { SectionLabel(label) }
                        items(list, key = { "l" + label + it.code }) { info ->
                            val isSel = info.code == selected
                            val fav = info.code in vm.favorites
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSel) b.inkSoft else androidx.compose.ui.graphics.Color.Transparent)
                                    .clickable { onPick(info.code) }
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Flag(info.flag, 36.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(info.code, style = Type.code.copy(fontSize = 14.sp), color = b.ink)
                                    Text(info.name, color = b.textSoft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { vm.toggleFavorite(info.code) }) {
                                    Icon(
                                        if (fav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                        if (fav) "Quitar de favoritas" else "Añadir a favoritas",
                                        tint = if (fav) b.gold else b.textSoft,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
