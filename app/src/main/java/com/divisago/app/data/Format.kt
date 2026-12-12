package com.divisago.app.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10

enum class NumberStyle(val label: String, val group: Char?, val decimal: Char?) {
    SYSTEM("Sistema", null, null),
    DOT_COMMA("1.234,56", '.', ','),
    COMMA_DOT("1,234.56", ',', '.'),
    SPACE_COMMA("1 234,56", ' ', ','),
    APOS_DOT("1'234.56", '\'', '.'),
}

/** Formateo de cantidades y fechas según los ajustes. */
class Formatter(private val style: NumberStyle, private val decimals: Int, private val clock12: Boolean) {

    private val symbols: DecimalFormatSymbols = DecimalFormatSymbols(Locale.getDefault()).apply {
        style.group?.let { groupingSeparator = it }
        style.decimal?.let { decimalSeparator = it }
    }

    val decimalSeparator: Char get() = symbols.decimalSeparator

    /** decimals < 0 significa automático: 2 decimales, o más cifras para valores pequeños. */
    fun money(v: Double, forceDecimals: Int? = null): String {
        val d = forceDecimals ?: if (decimals >= 0) decimals else autoDecimals(v)
        val pattern = if (d > 0) "#,##0." + "0".repeat(d) else "#,##0"
        val df = DecimalFormat(pattern, symbols)
        df.roundingMode = RoundingMode.HALF_UP
        return df.format(BigDecimal.valueOf(v))
    }

    /** Para mostrar un tipo de cambio: siempre al menos 4 cifras significativas. */
    fun rate(v: Double): String {
        val d = if (v == 0.0) 2 else (4 - floor(log10(abs(v))).toInt()).coerceIn(2, 10)
        return money(v, d)
    }

    fun percent(v: Double): String {
        val s = money(abs(v), 2)
        return (if (v >= 0) "+" else "−") + s + " %"
    }

    private fun autoDecimals(v: Double): Int {
        val a = abs(v)
        if (a == 0.0 || a >= 1) return 2
        // 3 cifras significativas para importes pequeños (p. ej. 0,0000182 BTC)
        return (2 - floor(log10(a)).toInt()).coerceIn(2, 10)
    }

    /** Pasa la expresión interna (con '.') a la vista del usuario. */
    fun expression(expr: String): String {
        if (expr.isEmpty()) return "0"
        val sb = StringBuilder()
        var i = 0
        while (i < expr.length) {
            val c = expr[i]
            if (c.isDigit() || c == '.') {
                val start = i
                while (i < expr.length && (expr[i].isDigit() || expr[i] == '.')) i++
                sb.append(groupNumber(expr.substring(start, i)))
                continue
            }
            sb.append(' ').append(c).append(' ')
            i++
        }
        return sb.toString().replace("  ", " ").trim().replace(" %", "%")
    }

    private fun groupNumber(raw: String): String {
        val intPart = raw.substringBefore('.')
        val hasDot = raw.contains('.')
        val frac = raw.substringAfter('.', "")
        val grouped = intPart.ifEmpty { "0" }.reversed().chunked(3).joinToString(symbols.groupingSeparator.toString()).reversed()
        return if (hasDot) grouped + symbols.decimalSeparator + frac else grouped
    }

    fun time(ms: Long): String {
        val p = if (clock12) "h:mm a" else "HH:mm"
        return DateTimeFormatter.ofPattern(p, Locale("es", "ES")).format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))
    }

    fun dateTime(ms: Long): String {
        val z = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
        val today = LocalDate.now()
        val d = z.toLocalDate()
        val datePart = when (d) {
            today -> "hoy"
            today.minusDays(1) -> "ayer"
            else -> DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es", "ES")).format(z)
        }
        return "$datePart, ${time(ms)}"
    }

    fun date(ms: Long, withTime: Boolean): String {
        val z = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
        val d = DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es", "ES")).format(z)
        return if (withTime) "$d · ${time(ms)}" else d
    }

    /** "2026-12-02" → "2 DIC" (o tal cual si no se entiende). */
    fun isoDay(iso: String): String = try {
        DateTimeFormatter.ofPattern("d MMM", Locale("es", "ES")).format(LocalDate.parse(iso)).replace(".", "")
    } catch (_: Exception) { iso }

    /** Para el valor de la calculadora: número "crudo" con '.' y sin agrupar. */
    fun raw(v: Double): String {
        val bd = BigDecimal.valueOf(v).setScale(10, RoundingMode.HALF_UP).stripTrailingZeros()
        return bd.toPlainString()
    }
}
