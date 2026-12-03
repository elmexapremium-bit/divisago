package com.divisago.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.divisago.app.BuildConfig
import com.divisago.app.MainViewModel
import com.divisago.app.data.Ink
import com.divisago.app.data.NumberStyle
import com.divisago.app.data.ThemeMode
import com.divisago.app.data.UpdateFreq

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val b = LocalBill.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
    ) {
        Text("Ajustes", style = Type.title, color = b.ink, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
        SerialText("Sin anuncios · sin rastreadores · sin cuentas", modifier = Modifier.padding(start = 4.dp))

        SectionLabel("Apariencia")
        Card {
            Choice("Tema", ThemeMode.entries, vm.theme, { it.label }, vm::chooseTheme)
            Divider()
            Column(Modifier.padding(16.dp)) {
                Text("Color de la tinta", color = b.text, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Ink.entries.forEach { ink ->
                        val c = billOf(ink, b.dark).ink
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { vm.chooseInk(ink) }) {
                            Box(
                                Modifier.size(38.dp).clip(CircleShape).background(c),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (ink == vm.ink) Box(Modifier.size(12.dp).clip(CircleShape).background(b.gold))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(ink.label.substringBefore(' '), fontSize = 11.sp, color = b.textSoft)
                        }
                    }
                }
            }
        }

        SectionLabel("Números")
        Card {
            Choice("Formato", NumberStyle.entries, vm.numberStyle, { it.label }, vm::chooseNumberStyle)
            Divider()
            Choice(
                "Decimales",
                listOf(-1, 0, 1, 2, 3, 4, 5, 6),
                vm.decimals,
                { if (it < 0) "Auto" else it.toString() },
                vm::chooseDecimals,
            )
            Divider()
            Toggle("Reloj de 12 horas", "Muestra la hora como 5:30 p. m.", vm.clock12, vm::chooseClock12)
        }

        SectionLabel("Cotizaciones")
        Card {
            Choice("Actualizar", UpdateFreq.entries, vm.updateFreq, { it.label }, vm::chooseUpdateFreq)
            Divider()
            Toggle("Solo con Wi-Fi", "No gasta datos móviles al actualizar", vm.wifiOnly, vm::chooseWifiOnly)
            Divider()
            Link("Divisas", "Activa, desactiva y ordena tus divisas") { vm.managing = true }
        }

        SectionLabel("Consejos")
        Card {
            Link("Mostrar todos los consejos otra vez", "En el conversor, el selector, el gráfico y las noticias") { vm.resetHints() }
        }

        SectionLabel("DivisaGo")
        Card {
            Toggle("Buscar actualizaciones al abrir", "Te avisa cuando hay una versión nueva", vm.autoCheckUpdates, vm::chooseAutoCheckUpdates)
            Divider()
            Link("Buscar actualización ahora", "Versión ${BuildConfig.VERSION_NAME}") { vm.checkAppUpdate() }
            Divider()
            Link("Compartir cotizaciones", "Envía tu importe convertido a tus favoritas") {
                vm.share(vm.shareRatesText(), "Compartir cotizaciones")
            }
        }
        Text(
            "Datos: Exchange API de fawazahmed0 (diario), Yahoo Finance (en directo y gráficos), " +
                "Banco Central Europeo vía Frankfurter y Google Noticias. Las cotizaciones son orientativas.",
            color = b.textSoft, fontSize = 12.sp, lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(LocalBill.current.line))
}

@Composable
private fun <T> Choice(title: String, options: List<T>, value: T, label: (T) -> String, onPick: (T) -> Unit) {
    val b = LocalBill.current
    Column(Modifier.padding(vertical = 14.dp)) {
        Text(title, color = b.text, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            options.forEach { o -> Chip(label(o), o == value, { onPick(o) }) }
        }
    }
}

@Composable
private fun Toggle(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    val b = LocalBill.current
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!value) }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = b.text, fontWeight = FontWeight.Medium)
            Text(sub, color = b.textSoft, fontSize = 13.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = value,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = b.card, checkedTrackColor = b.ink,
                uncheckedThumbColor = b.textSoft, uncheckedTrackColor = b.paper, uncheckedBorderColor = b.textSoft,
            ),
        )
    }
}

@Composable
private fun Link(title: String, sub: String, onClick: () -> Unit) {
    val b = LocalBill.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = b.text, fontWeight = FontWeight.Medium)
            Text(sub, color = b.textSoft, fontSize = 13.sp)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = b.textSoft)
    }
}
