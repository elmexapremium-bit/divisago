package com.divisago.app

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.divisago.app.data.Article
import com.divisago.app.data.Calc
import com.divisago.app.data.ChartRepo
import com.divisago.app.data.Currencies
import com.divisago.app.data.Formatter
import com.divisago.app.data.Ink
import com.divisago.app.data.Net
import com.divisago.app.data.NewsRepo
import com.divisago.app.data.NumberStyle
import com.divisago.app.data.Prefs
import com.divisago.app.data.Range
import com.divisago.app.data.Rates
import com.divisago.app.data.RatesRepo
import com.divisago.app.data.Series
import com.divisago.app.data.ThemeMode
import com.divisago.app.data.UpdateFreq
import com.divisago.app.update.AppRelease
import com.divisago.app.update.AppUpdater
import com.divisago.app.update.UpdateCheck
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class Tab { CONVERT, CHART, NEWS, SETTINGS }

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    private val prefs = Prefs(app)
    private val repo = RatesRepo(app)
    private val charts = ChartRepo(repo)

    // ---------- navegación ----------
    var tab by mutableStateOf(Tab.CONVERT)
    var managing by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)

    /** Pantalla pedida por las capturas de CI ("KEYPAD", "PICKER"…); se consume al abrirla. */
    var shot by mutableStateOf<String?>(null)

    fun openShot(s: String) {
        shot = s
        managing = s == "MANAGE"
        tab = when (s) {
            "CHART" -> Tab.CHART
            "NEWS" -> Tab.NEWS
            "SETTINGS", "MANAGE" -> Tab.SETTINGS
            else -> Tab.CONVERT
        }
    }

    // ---------- ajustes ----------
    var theme by mutableStateOf(prefs.theme); private set
    var ink by mutableStateOf(prefs.ink); private set
    var numberStyle by mutableStateOf(prefs.numberStyle); private set
    var decimals by mutableStateOf(prefs.decimals); private set
    var clock12 by mutableStateOf(prefs.clock12); private set
    var updateFreq by mutableStateOf(prefs.updateFreq); private set
    var wifiOnly by mutableStateOf(prefs.wifiOnly); private set
    var gridPicker by mutableStateOf(prefs.gridPicker); private set
    var autoCheckUpdates by mutableStateOf(prefs.autoCheckUpdates); private set

    private var fmtCache: Triple<NumberStyle, Int, Boolean>? = null
    private var fmtValue: Formatter? = null
    val fmt: Formatter
        get() {
            val k = Triple(numberStyle, decimals, clock12)
            if (k != fmtCache || fmtValue == null) { fmtCache = k; fmtValue = Formatter(numberStyle, decimals, clock12) }
            return fmtValue!!
        }

    // ---------- divisas ----------
    var rates by mutableStateOf<Rates?>(null); private set
    var refreshing by mutableStateOf(false); private set
    var lastError by mutableStateOf<String?>(null); private set
    var from by mutableStateOf(prefs.from); private set
    var to by mutableStateOf(prefs.to); private set
    var expr by mutableStateOf(prefs.amount); private set
    var live by mutableStateOf<Double?>(null); private set
    var liveAt by mutableStateOf(0L); private set
    val active = mutableStateListOf<String>().apply { addAll(prefs.active) }
    val favorites = mutableStateListOf<String>().apply { addAll(prefs.favorites) }

    // ---------- gráfico ----------
    var range by mutableStateOf(prefs.chartRange); private set
    var series by mutableStateOf<Series?>(null); private set
    var chartLoading by mutableStateOf(false); private set
    var chartError by mutableStateOf<String?>(null); private set
    private var chartKey = ""

    // ---------- noticias ----------
    var newsCode by mutableStateOf(prefs.from); private set
    var news by mutableStateOf<List<Article>>(emptyList()); private set
    var newsLoading by mutableStateOf(false); private set
    var newsError by mutableStateOf<String?>(null); private set
    private var newsLoadedFor = ""

    // ---------- actualizaciones de la app ----------
    var appRelease by mutableStateOf<AppRelease?>(null); private set
    var appDownloadProgress by mutableStateOf<Float?>(null); private set

    init {
        repo.loadCachedNames()
        rates = repo.loadCached()
        viewModelScope.launch { repo.fetchNamesIfMissing() }
        if (prefs.autoCheckUpdates) checkAppUpdate(silent = true)
    }

    /** Importe evaluado (lo que hay en la calculadora). */
    private val evaluated by derivedStateOf { Calc.eval(expr) }
    val amount: Double
        get() = (evaluated as? Calc.Result.Ok)?.value ?: 0.0

    val calcError: String?
        get() = (evaluated as? Calc.Result.Err)?.message

    /** Divisas disponibles (con cotización), en el orden de la lista activa y luego el resto A-Z. */
    fun available(): List<String> {
        val r = rates?.values
        return Currencies.all.filter { r == null || it in r }
    }

    fun rateOf(a: String, b: String): Double? {
        if (live != null && a == from && b == to) return live
        if (live != null && a == to && b == from) return 1.0 / live!!
        return rates?.rate(a, b)
    }

    fun convert(value: Double, a: String, b: String): Double? = rateOf(a, b)?.let { value * it }

    // ---------- actualización automática ----------
    private var autoJob: Job? = null

    fun onForeground() {
        autoJob?.cancel()
        autoJob = viewModelScope.launch {
            val f = updateFreq
            val stale = (rates?.fetchedAt ?: 0L) < System.currentTimeMillis() - 10 * 60_000
            if (f != UpdateFreq.OFF && (stale || f.minutes > 0)) refresh(silent = true)
            if (f.minutes <= 0) return@launch
            while (isActive) {
                delay(f.minutes * 60_000L)
                refresh(silent = true)
            }
        }
    }

    fun onBackground() {
        autoJob?.cancel()
    }

    fun refresh(silent: Boolean = false) {
        if (refreshing) return
        if (wifiOnly && !Net.onWifi(ctx)) {
            if (!silent) message = "Modo Wi-Fi: no se actualiza con datos móviles"
            lastError = "Solo Wi-Fi"
            return
        }
        viewModelScope.launch {
            refreshing = true
            try {
                rates = repo.fetch()
                lastError = null
                updateLive()
                if (!silent) message = "Cotizaciones actualizadas"
            } catch (e: Exception) {
                lastError = "Sin conexión"
                if (!silent) message = "No se pudo actualizar. Revisa la conexión."
            } finally {
                refreshing = false
            }
        }
    }

    private suspend fun updateLive() {
        val a = from; val b = to
        val v = repo.live(a, b)
        if (a == from && b == to) {
            live = v
            liveAt = if (v != null) System.currentTimeMillis() else 0L
        }
    }

    // ---------- conversor ----------
    fun chooseFrom(code: String) {
        if (code == to) { swap(); return }
        from = code; prefs.from = code
        live = null
        viewModelScope.launch { updateLive() }
    }

    fun chooseTo(code: String) {
        if (code == from) { swap(); return }
        to = code; prefs.to = code
        live = null
        viewModelScope.launch { updateLive() }
    }

    fun swap() {
        val a = from
        from = to; to = a
        prefs.from = from; prefs.to = to
        live = live?.let { 1.0 / it }
    }

    fun key(k: String) {
        var e = expr
        when (k) {
            "C" -> e = "0"
            "⌫" -> e = e.dropLast(1).ifEmpty { "0" }
            "=" -> {
                when (val r = Calc.eval(e)) {
                    is Calc.Result.Ok -> e = fmt.raw(r.value)
                    is Calc.Result.Err -> { message = r.message; return }
                }
            }
            "." -> {
                val lastNum = e.takeLastWhile { it.isDigit() || it == '.' }
                if (!lastNum.contains('.')) e = if (lastNum.isEmpty()) e + "0." else e + "."
            }
            "%" -> if (e.lastOrNull()?.isDigit() == true) e += "%"
            "+", "−", "×", "÷" -> {
                e = when {
                    e.isNotEmpty() && e.last() in Calc.OPS -> e.dropLast(1) + k
                    e.endsWith(".") -> e.dropLast(1) + k
                    else -> e + k
                }
            }
            else -> {   // dígito
                val lastNum = e.takeLastWhile { it.isDigit() || it == '.' }
                e = when {
                    e == "0" -> k
                    e.endsWith("%") -> "$e×$k"
                    lastNum == "0" -> e.dropLast(1) + k
                    lastNum.length >= 15 -> e
                    else -> e + k
                }
            }
        }
        expr = e
        prefs.amount = e
    }

    fun setAmountRaw(v: Double) {
        expr = fmt.raw(v); prefs.amount = expr
    }

    // ---------- listas ----------
    fun toggleFavorite(code: String) {
        if (code in favorites) favorites.remove(code) else favorites.add(code)
        prefs.favorites = favorites.toList()
    }

    fun setActive(code: String, on: Boolean) {
        if (on && code !in active) active.add(code)
        if (!on) {
            active.remove(code)
            favorites.remove(code)
            prefs.favorites = favorites.toList()
        }
        if (active.size < 2) {
            listOf("EUR", "USD").forEach { if (it !in active) active.add(it) }
        }
        prefs.active = active.toList()
    }

    fun moveActive(code: String, delta: Int) {
        val i = active.indexOf(code)
        val j = i + delta
        if (i < 0 || j < 0 || j >= active.size) return
        active.removeAt(i)
        active.add(j, code)
        prefs.active = active.toList()
    }

    fun sortActiveAlphabetically() {
        val sorted = active.sortedBy { Currencies.info(it).name.lowercase() }
        active.clear(); active.addAll(sorted)
        prefs.active = active.toList()
    }

    // ---------- gráfico ----------
    fun loadChart(force: Boolean = false) {
        val key = "$from-$to-$range"
        if (!force && key == chartKey && series != null) return
        chartKey = key
        viewModelScope.launch {
            chartLoading = true
            chartError = null
            try {
                val s = charts.load(from, to, range)
                if (key == chartKey) {
                    series = s
                    if (s.points.size < 2) chartError = "No hay datos para este par"
                }
            } catch (_: Exception) {
                if (key == chartKey) chartError = "No se pudo cargar el gráfico"
            } finally {
                if (key == chartKey) chartLoading = false
            }
        }
    }

    fun selectRange(r: Range) {
        range = r; prefs.chartRange = r
        loadChart()
    }

    // ---------- noticias ----------
    fun loadNews(code: String = newsCode, force: Boolean = false) {
        newsCode = code
        if (!force && newsLoadedFor == code && news.isNotEmpty()) return
        newsLoadedFor = code
        viewModelScope.launch {
            newsLoading = true
            newsError = null
            try {
                val list = NewsRepo.load(code)
                if (newsLoadedFor == code) news = list
            } catch (_: Exception) {
                if (newsLoadedFor == code) { news = emptyList(); newsError = "No se pudieron cargar las noticias" }
            } finally {
                if (newsLoadedFor == code) newsLoading = false
            }
        }
    }

    // ---------- ajustes ----------
    fun chooseTheme(v: ThemeMode) { theme = v; prefs.theme = v }
    fun chooseInk(v: Ink) { ink = v; prefs.ink = v }
    fun chooseNumberStyle(v: NumberStyle) { numberStyle = v; prefs.numberStyle = v }
    fun chooseDecimals(v: Int) { decimals = v; prefs.decimals = v }
    fun chooseClock12(v: Boolean) { clock12 = v; prefs.clock12 = v }
    fun chooseWifiOnly(v: Boolean) { wifiOnly = v; prefs.wifiOnly = v }
    fun chooseGridPicker(v: Boolean) { gridPicker = v; prefs.gridPicker = v }
    fun chooseAutoCheckUpdates(v: Boolean) { autoCheckUpdates = v; prefs.autoCheckUpdates = v }
    fun chooseUpdateFreq(v: UpdateFreq) { updateFreq = v; prefs.updateFreq = v; onForeground() }

    fun hintVisible(id: String) = !prefs.hintSeen(id)
    fun dismissHint(id: String) = prefs.setHintSeen(id)
    fun resetHints() { prefs.resetHints(); message = "Los consejos se mostrarán de nuevo" }

    // ---------- compartir ----------
    fun shareRatesText(): String {
        val f = fmt
        val sb = StringBuilder()
        val a = amount
        val main = convert(a, from, to)
        sb.append("${f.money(a)} $from = ${main?.let { f.money(it) } ?: "—"} $to\n")
        sb.append("1 $from = ${rateOf(from, to)?.let { f.rate(it) } ?: "—"} $to\n\n")
        favorites.filter { it != from }.forEach { c ->
            convert(a, from, c)?.let { sb.append("${f.money(a)} $from = ${f.money(it)} $c\n") }
        }
        rates?.let { sb.append("\nTasas del ${it.date} · enviado con DivisaGo") }
        return sb.toString()
    }

    fun share(text: String, title: String = "Compartir") {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        ctx.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    // ---------- actualizaciones de DivisaGo ----------
    fun checkAppUpdate(silent: Boolean = false) {
        viewModelScope.launch {
            when (val r = AppUpdater.check()) {
                is UpdateCheck.Available -> appRelease = r.release
                UpdateCheck.UpToDate -> if (!silent) message = "DivisaGo está al día"
                is UpdateCheck.Error -> if (!silent) message = r.message
            }
        }
    }

    fun dismissAppUpdate() { appRelease = null }

    fun installAppUpdate() {
        val release = appRelease ?: return
        if (appDownloadProgress != null) return
        viewModelScope.launch {
            try {
                appDownloadProgress = 0f
                val apk = AppUpdater.download(ctx, release) { p -> appDownloadProgress = p }
                if (!AppUpdater.install(ctx, apk)) {
                    message = "Permite instalar apps desde DivisaGo y vuelve a pulsar Actualizar"
                }
            } catch (e: Exception) {
                message = "No se pudo descargar la actualización"
            } finally {
                appDownloadProgress = null
            }
        }
    }
}
