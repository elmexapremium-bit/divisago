package com.divisago.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

enum class Range(val label: String, val long: String, val yahooRange: String, val interval: String, val days: Long) {
    D1("1d", "1 día", "1d", "5m", 1),
    D5("5d", "5 días", "5d", "30m", 5),
    M1("1m", "1 mes", "1mo", "1d", 31),
    M3("3m", "3 meses", "3mo", "1d", 92),
    M6("6m", "6 meses", "6mo", "1d", 183),
    Y1("1a", "1 año", "1y", "1d", 365),
    Y5("5a", "5 años", "5y", "1wk", 1826),
    MAX("máx", "Máximo", "max", "1mo", 9000),
}

data class Point(val t: Long, val v: Double)   // t en ms

data class Series(val points: List<Point>, val source: String, val intraday: Boolean)

/** Histórico para el gráfico: Yahoo → BCE (Frankfurter) → instantáneas diarias. */
class ChartRepo(private val rates: RatesRepo) {

    suspend fun load(from: String, to: String, range: Range): Series = withContext(Dispatchers.IO) {
        if (from == to) {
            val now = System.currentTimeMillis()
            return@withContext Series(listOf(Point(now - range.days * 86_400_000, 1.0), Point(now, 1.0)), "—", false)
        }
        yahoo(from, to, range)?.let { if (it.points.size >= 2) return@withContext it }
        if (range != Range.D1 && range != Range.D5) {
            frankfurter(from, to, range)?.let { if (it.points.size >= 2) return@withContext it }
        }
        snapshots(from, to, range)
    }

    private fun yahoo(from: String, to: String, range: Range): Series? = try {
        val sym = Yahoo.symbol(from, to) ?: return null
        val body = Net.get(
            "https://query1.finance.yahoo.com/v8/finance/chart/" + URLEncoder.encode(sym.symbol, "UTF-8") +
                "?range=${range.yahooRange}&interval=${range.interval}",
        )
        val res = JSONObject(body).getJSONObject("chart").getJSONArray("result").getJSONObject(0)
        val ts = res.getJSONArray("timestamp")
        val close = res.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0).getJSONArray("close")
        val pts = ArrayList<Point>(ts.length())
        for (i in 0 until ts.length()) {
            if (close.isNull(i)) continue
            val v = close.getDouble(i)
            if (v <= 0) continue
            pts += Point(ts.getLong(i) * 1000, if (sym.inverted) 1.0 / v else v)
        }
        Series(pts, "Yahoo Finance", range == Range.D1 || range == Range.D5)
    } catch (_: Exception) { null }

    private fun frankfurter(from: String, to: String, range: Range): Series? = try {
        if (from !in Currencies.ecb || to !in Currencies.ecb) {
            null
        } else {
            val start = if (range == Range.MAX) LocalDate.of(1999, 1, 4) else LocalDate.now().minusDays(range.days)
            val body = Net.get("https://api.frankfurter.dev/v1/${start}..?from=$from&to=$to")
            val r = JSONObject(body).getJSONObject("rates")
            val keys = r.keys().asSequence().sorted().toList()
            val pts = keys.mapNotNull { d ->
                val v = r.getJSONObject(d).optDouble(to, Double.NaN)
                if (v.isNaN()) null else Point(LocalDate.parse(d).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(), v)
            }
            Series(thin(pts, 400), "Banco Central Europeo", false)
        }
    } catch (_: Exception) { null }

    // Instantáneas diarias de fawazahmed0 (disponibles desde marzo de 2024): cualquier divisa o cripto.
    private suspend fun snapshots(from: String, to: String, range: Range): Series {
        val first = LocalDate.of(2024, 3, 2)
        val today = LocalDate.now()
        var start = today.minusDays(range.days.coerceAtLeast(2))
        if (start.isBefore(first)) start = first
        val total = java.time.temporal.ChronoUnit.DAYS.between(start, today).coerceAtLeast(1)
        val n = minOf(24L, total).toInt()
        val fmt = DateTimeFormatter.ISO_LOCAL_DATE
        val dates = (0..n).map { start.plusDays(total * it / n).format(fmt) }.distinct()
        val data = rates.historicalSnapshots(dates, from, to)
        val pts = data.map { (d, v) ->
            Point(LocalDate.parse(d).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(), v)
        }.sortedBy { it.t }
        return Series(pts, "Exchange API (diario)", false)
    }

    private fun thin(p: List<Point>, max: Int): List<Point> {
        if (p.size <= max) return p
        val step = p.size.toDouble() / max
        return (0 until max).map { p[(it * step).toInt()] } + p.last()
    }
}
