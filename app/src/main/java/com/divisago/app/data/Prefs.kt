package com.divisago.app.data

import android.content.Context

enum class ThemeMode(val label: String) { SYSTEM("Sistema"), LIGHT("Papel"), DARK("Noche") }

enum class Ink(val label: String) { GREEN("Verde DivisaGo"), BLUE("Azul noche"), WINE("Burdeos libra"), GRAPHITE("Grafito") }

enum class UpdateFreq(val label: String, val minutes: Int) {
    OPEN("Al abrir la app", 0),
    M1("Cada minuto", 1),
    M5("Cada 5 min", 5),
    M15("Cada 15 min", 15),
    M30("Cada 30 min", 30),
    OFF("Solo a mano", -1),
}

/** Ajustes y estado guardado (SharedPreferences: simple y sin dependencias). */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("divisago", Context.MODE_PRIVATE)

    private fun list(key: String, def: List<String>): List<String> =
        sp.getString(key, null)?.split(',')?.filter { it.isNotBlank() } ?: def

    private fun putList(key: String, v: List<String>) = sp.edit().putString(key, v.joinToString(",")).apply()

    var active: List<String>
        get() = list("active", Currencies.defaultActive)
        set(v) = putList("active", v)

    var favorites: List<String>
        get() = list("favorites", Currencies.defaultFavorites)
        set(v) = putList("favorites", v)

    var from: String
        get() = sp.getString("from", "EUR")!!
        set(v) = sp.edit().putString("from", v).apply()

    var to: String
        get() = sp.getString("to", "USD")!!
        set(v) = sp.edit().putString("to", v).apply()

    var amount: String
        get() = sp.getString("amount", "1")!!
        set(v) = sp.edit().putString("amount", v).apply()

    var theme: ThemeMode
        get() = enumOr(sp.getString("theme", null), ThemeMode.SYSTEM)
        set(v) = sp.edit().putString("theme", v.name).apply()

    var ink: Ink
        get() = enumOr(sp.getString("ink", null), Ink.GREEN)
        set(v) = sp.edit().putString("ink", v.name).apply()

    var numberStyle: NumberStyle
        get() = enumOr(sp.getString("numfmt", null), NumberStyle.SYSTEM)
        set(v) = sp.edit().putString("numfmt", v.name).apply()

    /** -1 = automático */
    var decimals: Int
        get() = sp.getInt("decimals", -1)
        set(v) = sp.edit().putInt("decimals", v).apply()

    var clock12: Boolean
        get() = sp.getBoolean("clock12", false)
        set(v) = sp.edit().putBoolean("clock12", v).apply()

    var updateFreq: UpdateFreq
        get() = enumOr(sp.getString("freq", null), UpdateFreq.M5)
        set(v) = sp.edit().putString("freq", v.name).apply()

    var wifiOnly: Boolean
        get() = sp.getBoolean("wifiOnly", false)
        set(v) = sp.edit().putBoolean("wifiOnly", v).apply()

    var gridPicker: Boolean
        get() = sp.getBoolean("grid", false)
        set(v) = sp.edit().putBoolean("grid", v).apply()

    var chartRange: Range
        get() = enumOr(sp.getString("range", null), Range.M1)
        set(v) = sp.edit().putString("range", v.name).apply()

    var autoCheckUpdates: Boolean
        get() = sp.getBoolean("autoUpdate", true)
        set(v) = sp.edit().putBoolean("autoUpdate", v).apply()

    fun hintSeen(id: String) = sp.getBoolean("hint_$id", false)
    fun setHintSeen(id: String) = sp.edit().putBoolean("hint_$id", true).apply()
    fun resetHints() {
        val e = sp.edit()
        sp.all.keys.filter { it.startsWith("hint_") }.forEach { e.remove(it) }
        e.apply()
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, def: T): T =
        name?.let { n -> enumValues<T>().firstOrNull { it.name == n } } ?: def
}
