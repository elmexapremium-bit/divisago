package com.divisago.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.divisago.app.MainViewModel
import com.divisago.app.data.Currencies

/** Activar/desactivar divisas y ordenar las activas. */
@Composable
fun ManageScreen(vm: MainViewModel) {
    val b = LocalBill.current
    var query by remember { mutableStateOf("") }
    var askSort by remember { mutableStateOf(false) }
    BackHandler { vm.managing = false }

    val available = vm.available()
    val active = vm.active.filter { it in available }.map { Currencies.info(it) }.filter { matches(it, query) }
    val inactive = available.filter { it !in vm.active }.map { Currencies.info(it) }
        .filter { matches(it, query) }.sortedBy { normalize(it.name) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.managing = false }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Volver", tint = b.ink) }
            Column(Modifier.weight(1f)) {
                Text("Divisas", style = Type.title, color = b.ink)
                SerialText("${vm.active.size} activas de ${available.size}")
            }
            IconButton(onClick = { askSort = true }) { Icon(Icons.Outlined.SortByAlpha, "Ordenar A–Z", tint = b.ink) }
        }
        Row(
            Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(b.card)
                .border(1.dp, b.line, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Search, null, tint = b.textSoft, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Buscar divisa o país", color = b.textSoft, fontSize = 15.sp)
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = TextStyle(color = b.text, fontSize = 15.sp), cursorBrush = SolidColor(b.ink),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 8.dp, bottom = 32.dp)) {
            item {
                Hint(
                    vm.hintVisible("manage"),
                    "Para que la lista sea corta, activa solo las divisas que uses. Con las flechas cambias el orden, que también se aplica al selector.",
                    onDismiss = { vm.dismissHint("manage") },
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            if (active.isNotEmpty()) item(key = "ha") { SectionLabel("Activas") }
            items(active, key = { "a" + it.code }) { info ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = true, onCheckedChange = { vm.setActive(info.code, false) },
                        colors = CheckboxDefaults.colors(checkedColor = b.ink, checkmarkColor = b.card),
                    )
                    Flag(info.flag, 32.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(info.code, style = Type.code.copy(fontSize = 14.sp), color = b.ink)
                        Text(info.name, color = b.textSoft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (query.isBlank()) {
                        IconButton(onClick = { vm.moveActive(info.code, -1) }) {
                            Icon(Icons.Outlined.KeyboardArrowUp, "Subir", tint = b.textSoft)
                        }
                        IconButton(onClick = { vm.moveActive(info.code, 1) }) {
                            Icon(Icons.Outlined.KeyboardArrowDown, "Bajar", tint = b.textSoft)
                        }
                    }
                }
            }
            if (inactive.isNotEmpty()) item(key = "hi") { SectionLabel("Inactivas") }
            items(inactive, key = { "i" + it.code }) { info ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = false, onCheckedChange = { vm.setActive(info.code, true) },
                        colors = CheckboxDefaults.colors(uncheckedColor = b.textSoft),
                    )
                    Flag(info.flag, 32.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(info.code, style = Type.code.copy(fontSize = 14.sp), color = b.textSoft)
                        Text(info.name, color = b.textSoft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    if (askSort) {
        AlertDialog(
            onDismissRequest = { askSort = false },
            title = { Text("¿Ordenar de la A a la Z?") },
            text = { Text("Se perderá el orden personalizado de tus divisas activas.") },
            confirmButton = { TextButton(onClick = { vm.sortActiveAlphabetically(); askSort = false }) { Text("Ordenar") } },
            dismissButton = { TextButton(onClick = { askSort = false }) { Text("Cancelar") } },
        )
    }
}
