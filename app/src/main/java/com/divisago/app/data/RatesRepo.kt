package com.divisago.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder

/** Cotizaciones con base EUR: "USD" -> 1.08 significa 1 EUR = 1.08 USD. */
data class Rates(
    val values: Map<String, Double>,
    val date: String,          // fecha de las tasas según la fuente (AAAA-MM-DD)
    val fetchedAt: Long,       // cuándo se descargaron (ms)
) {
    fun convert(amount: Double, from: String, to: String): Double? {
        val f = values[from] ?: return null
        val t = values[to] ?: return null
        if (f == 0.0) return null
        return amount * t / f
    }

    fun rate(from: String, to: String) = convert(1.0, from, to)
}

/**
 * Fuentes gratuitas y sin clave:
 *  - Tasas de +200 divisas, metales y cripto: fawazahmed0/exchange-api (jsDelivr + espejo).
 *  - Cotización en directo del par principal: Yahoo Finance.
 */
class RatesRepo(private val context: Context) {

    private val cacheFile = File(context.filesDir, "rates.json")
    private val namesFile = File(context.filesDir, "names.json")

    fun loadCached(): Rates? = try {
        if (!cacheFile.exists()) null else parse(cacheFile.readText(), cacheFile.lastModified())
    } catch (_: Exception) { null }

    fun loadCachedNames() {
        try {
            if (namesFile.exists()) Currencies.apiNames = parseNames(namesFile.readText())
        } catch (_: Exception) { }
    }

    suspend fun fetch(): Rates = withContext(Dispatchers.IO) {
        val urls = listOf(
            "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/eur.min.json",
            "https://latest.currency-api.pages.dev/v1/currencies/eur.min.json",
        )
        var last: Exception? = null
        for (u in urls) {
            try {
                val body = Net.get(u)
                val now = System.currentTimeMillis()
                val r = parse(body, now)
                cacheFile.writeText(body)
                return@withContext r
            } catch (e: Exception) { last = e }
        }
        throw last ?: IllegalStateException("sin datos")
    }

    suspend fun fetchNamesIfMissing() = withContext(Dispatchers.IO) {
        if (namesFile.exists() && Currencies.apiNames.isNotEmpty()) return@withContext
        val urls = listOf(
            "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies.min.json",
            "https://latest.currency-api.pages.dev/v1/currencies.min.json",
        )
        for (u in urls) {
            try {
                val body = Net.get(u)
                Currencies.apiNames = parseNames(body)
                namesFile.writeText(body)
                return@withContext
            } catch (_: Exception) { }
        }
    }

    private fun parse(body: String, fetchedAt: Long): Rates {
        val json = JSONObject(body)
        val eur = json.getJSONObject("eur")
        val map = HashMap<String, Double>(eur.length())
        val keys = eur.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = eur.optDouble(k, Double.NaN)
            if (!v.isNaN() && v > 0) map[k.uppercase()] = v
        }
        map["EUR"] = 1.0
        return Rates(map, json.optString("date"), fetchedAt)
    }

    private fun parseNames(body: String): Map<String, String> {
        val json = JSONObject(body)
        val out = HashMap<String, String>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = json.optString(k)
            if (v.isNotBlank()) out[k] = v
        }
        return out
    }

    /** Precio en directo de 1 [from] en [to] (Yahoo). Null si no hay. */
    suspend fun live(from: String, to: String): Double? = withContext(Dispatchers.IO) {
        if (from == to) return@withContext 1.0
        val sym = Yahoo.symbol(from, to) ?: return@withContext null
        try {
            val body = Net.get(
                "https://query1.finance.yahoo.com/v8/finance/chart/" +
                    URLEncoder.encode(sym.symbol, "UTF-8") + "?range=1d&interval=1d",
                10_000,
            )
            val meta = JSONObject(body).getJSONObject("chart").getJSONArray("result")
                .getJSONObject(0).getJSONObject("meta")
            val p = meta.optDouble("regularMarketPrice", Double.NaN)
            if (p.isNaN() || p <= 0) null else if (sym.inverted) 1.0 / p else p
        } catch (_: Exception) { null }
    }

    /** Para gráficos de respaldo: tasas de una fecha (AAAA-MM-DD) de la API de fawazahmed0. */
    suspend fun historicalSnapshots(dates: List<String>, from: String, to: String): List<Pair<String, Double>> =
        coroutineScope {
            dates.map { d ->
                async(Dispatchers.IO) {
                    val urls = listOf(
                        "https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@$d/v1/currencies/eur.min.json",
                        "https://$d.currency-api.pages.dev/v1/currencies/eur.min.json",
                    )
                    for (u in urls) {
                        try {
                            val r = parse(Net.get(u, 10_000), 0)
                            val v = r.rate(from, to)
                            if (v != null) return@async d to v
                        } catch (_: Exception) { }
                    }
                    null
                }
            }.awaitAll().filterNotNull()
        }
}

/** Traduce un par de divisas al símbolo de Yahoo Finance. */
object Yahoo {
    data class Sym(val symbol: String, val inverted: Boolean)

    private val yahooCrypto = setOf("BTC", "ETH", "USDT", "BNB", "SOL", "XRP", "ADA", "DOGE", "TRX",
        "DOT", "LTC", "AVAX", "LINK", "XLM", "BCH", "SHIB", "TON", "XMR", "ATOM", "USDC")

    fun symbol(from: String, to: String): Sym? {
        val fc = from in yahooCrypto
        val tc = to in yahooCrypto
        return when {
            fc && tc -> null
            fc -> Sym("$from-$to", false)
            tc -> Sym("$to-$from", true)
            else -> Sym("$from$to=X", false)
        }
    }
}
