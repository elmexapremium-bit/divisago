package com.divisago.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.divisago.app.MainViewModel
import com.divisago.app.Tab

@Composable
fun MainScreen(vm: MainViewModel) {
    val b = LocalBill.current
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(vm.message) {
        vm.message?.let {
            snack.showSnackbar(it)
            vm.message = null
        }
    }
    BackHandler(enabled = vm.tab != Tab.CONVERT && !vm.managing) { vm.tab = Tab.CONVERT }

    Box(Modifier.fillMaxSize().background(b.paper)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.weight(1f)) {
                if (vm.managing) {
                    ManageScreen(vm)
                } else {
                    AnimatedContent(
                        targetState = vm.tab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "tab",
                    ) { t ->
                        when (t) {
                            Tab.CONVERT -> ConverterScreen(vm)
                            Tab.CHART -> ChartScreen(vm)
                            Tab.NEWS -> NewsScreen(vm)
                            Tab.SETTINGS -> SettingsScreen(vm)
                        }
                    }
                }
            }
            if (!vm.managing) BottomBar(vm)
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 80.dp))
    }

    vm.appRelease?.let { r ->
        AlertDialog(
            onDismissRequest = { if (vm.appDownloadProgress == null) vm.dismissAppUpdate() },
            title = { Text("Nueva versión ${r.version}") },
            text = {
                Column {
                    Text(r.notes.ifBlank { "Hay una versión nueva de DivisaGo." })
                    vm.appDownloadProgress?.let { p ->
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth(), color = b.ink)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.installAppUpdate() }, enabled = vm.appDownloadProgress == null) { Text("Actualizar") }
            },
            dismissButton = {
                TextButton(onClick = { vm.dismissAppUpdate() }, enabled = vm.appDownloadProgress == null) { Text("Ahora no") }
            },
        )
    }
}

@Composable
private fun BottomBar(vm: MainViewModel) {
    val b = LocalBill.current
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (b.dark) b.card else b.ink)
            .border(1.dp, if (b.dark) b.line else b.ink, RoundedCornerShape(22.dp))
            .padding(6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TabButton(Icons.Outlined.CurrencyExchange, "Cambio", vm.tab == Tab.CONVERT) { vm.tab = Tab.CONVERT }
        TabButton(Icons.AutoMirrored.Outlined.ShowChart, "Gráfico", vm.tab == Tab.CHART) { vm.tab = Tab.CHART }
        TabButton(Icons.Outlined.Newspaper, "Noticias", vm.tab == Tab.NEWS) { vm.tab = Tab.NEWS }
        TabButton(Icons.Outlined.Tune, "Ajustes", vm.tab == Tab.SETTINGS) { vm.tab = Tab.SETTINGS }
    }
}

@Composable
private fun TabButton(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val b = LocalBill.current
    Row(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) b.gold else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = if (selected) 14.dp else 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (selected) (if (b.dark) b.paper else b.card) else if (b.dark) b.textSoft else b.onInk.copy(alpha = 0.75f)
        Icon(icon, label, tint = fg, modifier = Modifier.size(20.dp))
        if (selected) {
            Spacer(Modifier.size(6.dp))
            Text(label, color = fg, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}
