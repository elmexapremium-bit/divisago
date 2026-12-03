package com.divisago.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.divisago.app.data.Ink

/** Paleta "billete de banco": papel, tinta, oro y sello. */
@Immutable
data class Bill(
    val dark: Boolean,
    val paper: Color,      // fondo
    val card: Color,       // billete / tarjetas
    val ink: Color,        // tinta principal
    val inkSoft: Color,
    val onInk: Color,      // texto sobre tinta
    val gold: Color,
    val seal: Color,       // rojo del sello (bajadas, errores)
    val up: Color,         // subidas
    val text: Color,
    val textSoft: Color,
    val line: Color,       // guilloché y separadores
)

val LocalBill = staticCompositionLocalOf { billOf(Ink.GREEN, false) }

fun billOf(ink: Ink, dark: Boolean): Bill {
    val (inkLight, inkDark) = when (ink) {
        Ink.GREEN -> Color(0xFF13675A) to Color(0xFF7DD3BE)
        Ink.BLUE -> Color(0xFF172B5D) to Color(0xFF9DB9E8)
        Ink.WINE -> Color(0xFF6E1F2E) to Color(0xFFE6A5B0)
        Ink.GRAPHITE -> Color(0xFF2F2E2B) to Color(0xFFD8D3C3)
    }
    return if (!dark) {
        Bill(
            dark = false,
            paper = Color(0xFFF1EBDA),
            card = Color(0xFFFBF7EC),
            ink = inkLight,
            inkSoft = inkLight.copy(alpha = 0.10f),
            onInk = Color(0xFFFBF7EC),
            gold = Color(0xFFB5832F),
            seal = Color(0xFFA63A2B),
            up = Color(0xFF2E7D4F),
            text = Color(0xFF1E1D1A),
            textSoft = Color(0xFF6B665A),
            line = inkLight.copy(alpha = 0.13f),
        )
    } else {
        Bill(
            dark = true,
            paper = Color(0xFF0F1517),
            card = Color(0xFF172023),
            ink = inkDark,
            inkSoft = inkDark.copy(alpha = 0.13f),
            onInk = Color(0xFF0F1517),
            gold = Color(0xFFD9AE5C),
            seal = Color(0xFFE07A64),
            up = Color(0xFF7FD19B),
            text = Color(0xFFEDE6D2),
            textSoft = Color(0xFF9C9786),
            line = inkDark.copy(alpha = 0.14f),
        )
    }
}

/** Números con serifa, como los de un billete; códigos en monoespaciada, como un número de serie. */
object Type {
    val serif = FontFamily.Serif
    val mono = FontFamily.Monospace

    val amountBig = TextStyle(fontFamily = serif, fontWeight = FontWeight.Bold, fontSize = 34.sp, letterSpacing = (-0.5).sp)
    val amount = TextStyle(fontFamily = serif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
    val title = TextStyle(fontFamily = serif, fontWeight = FontWeight.Bold, fontSize = 26.sp)
    val code = TextStyle(fontFamily = mono, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 2.sp)
    val serial = TextStyle(fontFamily = mono, fontSize = 11.sp, letterSpacing = 1.5.sp)
}

@Composable
fun DivisaGoTheme(ink: Ink, dark: Boolean, content: @Composable () -> Unit) {
    val b = billOf(ink, dark)
    val scheme = if (dark) {
        darkColorScheme(
            primary = b.ink, onPrimary = b.onInk, secondary = b.gold, background = b.paper,
            surface = b.card, onSurface = b.text, onBackground = b.text, surfaceVariant = b.card,
            onSurfaceVariant = b.textSoft, error = b.seal, outline = b.line,
            surfaceContainer = b.card, surfaceContainerHigh = b.card, surfaceContainerLow = b.paper,
        )
    } else {
        lightColorScheme(
            primary = b.ink, onPrimary = b.onInk, secondary = b.gold, background = b.paper,
            surface = b.card, onSurface = b.text, onBackground = b.text, surfaceVariant = b.card,
            onSurfaceVariant = b.textSoft, error = b.seal, outline = b.line,
            surfaceContainer = b.card, surfaceContainerHigh = b.card, surfaceContainerLow = b.paper,
        )
    }
    CompositionLocalProvider(LocalBill provides b) {
        MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
    }
}
