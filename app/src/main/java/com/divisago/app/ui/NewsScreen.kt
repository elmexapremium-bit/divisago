package com.divisago.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.divisago.app.MainViewModel
import com.divisago.app.data.Currencies

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NewsScreen(vm: MainViewModel) {
    val b = LocalBill.current
    val ctx = LocalContext.current
    val f = vm.fmt
    val selected = remember { mutableStateListOf<String>() }
    var info by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.loadNews() }
    LaunchedEffect(vm.newsCode) { selected.clear() }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (selected.isEmpty()) "Noticias" else "${selected.size} seleccionadas",
                    style = Type.title, color = b.ink,
                )
                SerialText("Google Noticias · en español")
            }
            if (selected.isNotEmpty()) {
                IconButton(onClick = {
                    val text = vm.news.filter { it.link in selected }.joinToString("\n\n") { "${it.title}\n${it.link}" }
                    vm.share(text, "Compartir noticias")
                }) { Icon(Icons.Outlined.Share, "Compartir", tint = b.ink) }
                IconButton(onClick = { selected.clear() }) { Icon(Icons.Outlined.Close, "Cerrar selección", tint = b.ink) }
            } else {
                IconButton(onClick = { info = true }) { Icon(Icons.Outlined.Info, "Sobre las noticias", tint = b.ink) }
                IconButton(onClick = { vm.loadNews(force = true) }) { Icon(Icons.Outlined.Refresh, "Recargar", tint = b.ink) }
            }
        }

        // divisa de las noticias: las del par y las favoritas
        val codes = (listOf(vm.from, vm.to) + vm.favorites).distinct()
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            codes.forEach { c -> Chip("${Currencies.info(c).flag} $c", c == vm.newsCode, { vm.loadNews(c) }) }
        }

        when {
            vm.newsLoading && vm.news.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = b.ink)
                    Spacer(Modifier.height(10.dp))
                    Text("Cargando noticias…", color = b.textSoft)
                }
            }
            vm.newsError != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                    Text("No se pudieron cargar las noticias", style = Type.amount, color = b.text)
                    Text("Revisa la conexión e inténtalo de nuevo.", color = b.textSoft)
                    Spacer(Modifier.height(12.dp))
                    Chip("Reintentar", true, { vm.loadNews(force = true) })
                }
            }
            vm.news.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No hay noticias de esta divisa ahora mismo.", color = b.textSoft)
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Hint(
                        vm.hintVisible("news"),
                        "Toca una noticia para abrirla. Mantén pulsado para seleccionar varias y compartirlas.",
                        onDismiss = { vm.dismissHint("news") },
                    )
                }
                items(vm.news, key = { it.link }) { a ->
                    val isSel = a.link in selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isSel) b.inkSoft else b.card)
                            .border(1.dp, if (isSel) b.ink else b.line, RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClick = {
                                    if (selected.isNotEmpty()) {
                                        if (isSel) selected.remove(a.link) else selected.add(a.link)
                                    } else {
                                        try {
                                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(a.link)))
                                        } catch (_: Exception) { vm.message = "No hay navegador para abrir el enlace" }
                                    }
                                },
                                onLongClick = { if (isSel) selected.remove(a.link) else selected.add(a.link) },
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(Modifier.width(3.dp).height(42.dp).clip(RoundedCornerShape(2.dp)).background(b.gold))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                a.title, color = b.text, fontFamily = Type.serif, fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp, lineHeight = 21.sp, maxLines = 4, overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(6.dp))
                            val date = if (a.published > 0) f.dateTime(a.published) else ""
                            SerialText(listOf(a.source, date).filter { it.isNotBlank() }.joinToString(" · "))
                        }
                        if (isSel) {
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Outlined.CheckCircle, null, tint = b.ink, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        }
    }

    if (info) {
        AlertDialog(
            onDismissRequest = { info = false },
            confirmButton = { TextButton(onClick = { info = false }) { Text("Vale") } },
            title = { Text("Sobre las noticias") },
            text = {
                Text(
                    "Los titulares se buscan automáticamente en Google Noticias, en español, " +
                        "según la divisa elegida. Pueden incluir noticias poco relacionadas o antiguas.",
                )
            },
        )
    }
}
