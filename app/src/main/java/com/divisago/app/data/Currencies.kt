package com.divisago.app.data

import java.util.Locale

enum class Kind { FIAT, METAL, CRYPTO }

data class CurrencyInfo(
    val code: String,      // en mayúsculas, p. ej. "EUR"
    val name: String,      // en español
    val flag: String,      // emoji
    val kind: Kind,
    val country: String = "",   // país en español, para buscar ("Japón" → JPY)
)

/** Catálogo de divisas: banderas, nombres en español y tipo. */
object Currencies {

    // Divisa → país (para la bandera). Las que comparten varios países usan un globo.
    private val countryOf: Map<String, String> = """
        AED AE,AFN AF,ALL AL,AMD AM,ANG CW,AOA AO,ARS AR,AUD AU,AWG AW,AZN AZ,BAM BA,BBD BB,BDT BD,BGN BG,
        BHD BH,BIF BI,BMD BM,BND BN,BOB BO,BRL BR,BSD BS,BTN BT,BWP BW,BYN BY,BZD BZ,CAD CA,CDF CD,CHF CH,
        CLP CL,CNY CN,COP CO,CRC CR,CUC CU,CUP CU,CVE CV,CZK CZ,DJF DJ,DKK DK,DOP DO,DZD DZ,EGP EG,ERN ER,
        ETB ET,EUR EU,FJD FJ,FKP FK,FOK FO,GBP GB,GEL GE,GGP GG,GHS GH,GIP GI,GMD GM,GNF GN,GTQ GT,GYD GY,
        HKD HK,HNL HN,HRK HR,HTG HT,HUF HU,IDR ID,ILS IL,IMP IM,INR IN,IQD IQ,IRR IR,ISK IS,JEP JE,JMD JM,
        JOD JO,JPY JP,KES KE,KGS KG,KHR KH,KID KI,KMF KM,KPW KP,KRW KR,KWD KW,KYD KY,KZT KZ,LAK LA,LBP LB,
        LKR LK,LRD LR,LSL LS,LYD LY,MAD MA,MDL MD,MGA MG,MKD MK,MMK MM,MNT MN,MOP MO,MRU MR,MUR MU,MVR MV,
        MWK MW,MXN MX,MYR MY,MZN MZ,NAD NA,NGN NG,NIO NI,NOK NO,NPR NP,NZD NZ,OMR OM,PAB PA,PEN PE,PGK PG,
        PHP PH,PKR PK,PLN PL,PYG PY,QAR QA,RON RO,RSD RS,RUB RU,RWF RW,SAR SA,SBD SB,SCR SC,SDG SD,SEK SE,
        SGD SG,SHP SH,SLE SL,SOS SO,SRD SR,SSP SS,STN ST,SVC SV,SYP SY,SZL SZ,THB TH,TJS TJ,TMT TM,TND TN,
        TOP TO,TRY TR,TTD TT,TVD TV,TWD TW,TZS TZ,UAH UA,UGX UG,USD US,UYU UY,UZS UZ,VES VE,VND VN,VUV VU,
        WST WS,XAF 🌍,XOF 🌍,XCD 🌎,XPF PF,YER YE,ZAR ZA,ZMW ZM,ZWG ZW,ZWL ZW
    """.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        .associate { val p = it.split(' '); p[0] to p[1] }

    private val metals = linkedMapOf(
        "XAU" to "Oro (onza troy)",
        "XAG" to "Plata (onza troy)",
        "XPT" to "Platino (onza troy)",
        "XPD" to "Paladio (onza troy)",
    )

    private val cryptos = linkedMapOf(
        "BTC" to "Bitcoin", "ETH" to "Ethereum", "USDT" to "Tether", "USDC" to "USD Coin",
        "BNB" to "BNB", "SOL" to "Solana", "XRP" to "XRP", "ADA" to "Cardano",
        "DOGE" to "Dogecoin", "TRX" to "TRON", "DOT" to "Polkadot", "LTC" to "Litecoin",
        "AVAX" to "Avalanche", "LINK" to "Chainlink", "XLM" to "Stellar", "BCH" to "Bitcoin Cash",
        "SHIB" to "Shiba Inu", "TON" to "Toncoin", "XMR" to "Monero", "ATOM" to "Cosmos",
    )

    private val es = Locale("es", "ES")

    /** Nombres en inglés que llegan de la API, por si Java no conoce la divisa. */
    var apiNames: Map<String, String> = emptyMap()
        set(v) { field = v; cache.clear() }

    private val cache = java.util.concurrent.ConcurrentHashMap<String, CurrencyInfo>()

    fun isKnown(code: String) = code in countryOf || code in metals || code in cryptos

    fun info(code: String): CurrencyInfo = cache.getOrPut(code.uppercase()) { build(code.uppercase()) }

    private fun build(c: String): CurrencyInfo {
        metals[c]?.let { return CurrencyInfo(c, it, "🪙", Kind.METAL) }
        cryptos[c]?.let { return CurrencyInfo(c, it, "₿", Kind.CRYPTO) }
        val country = countryOf[c]
        val flag = when {
            country == null -> "🏳"
            country.length == 2 && country[0].isLetter() -> flagEmoji(country)
            else -> country
        }
        val countryName = when {
            c == "EUR" -> "Unión Europea Eurozona España Francia Alemania Italia Portugal"
            country != null && country.length == 2 && country[0].isLetter() ->
                Locale("", country).getDisplayCountry(es)
            c == "XAF" -> "África Central Camerún Gabón Chad Congo"
            c == "XOF" -> "África Occidental Senegal Costa de Marfil Mali"
            c == "XCD" -> "Caribe Oriental Antigua Granada Dominica"
            else -> ""
        }
        return CurrencyInfo(c, spanishName(c), flag, Kind.FIAT, countryName)
    }

    private fun spanishName(code: String): String {
        val javaName = try {
            java.util.Currency.getInstance(code).getDisplayName(es)
        } catch (_: Exception) { null }
        val name = javaName?.takeIf { it != code } ?: apiNames[code.lowercase()] ?: code
        return name.replaceFirstChar { it.titlecase(es) }
    }

    private fun flagEmoji(country: String): String {
        val base = 0x1F1E6 - 'A'.code
        val sb = StringBuilder()
        for (ch in country.uppercase()) sb.appendCodePoint(base + ch.code)
        return sb.toString()
    }

    /** Todas las divisas que muestra la app (filtradas luego por las que tienen cotización). */
    val all: List<String> by lazy {
        (countryOf.keys + metals.keys + cryptos.keys).distinct()
    }

    val defaultActive = listOf(
        "EUR", "USD", "GBP", "JPY", "CHF", "CNY", "MXN", "ARS", "COP", "CLP",
        "PEN", "BRL", "CAD", "AUD", "MAD", "BTC", "XAU", "XAG",
    )
    val defaultFavorites = listOf("USD", "EUR", "GBP", "MXN", "BTC", "XAU")

    /** Las que se pueden pedir a Yahoo como par "AAABBB=X" (y BTC-xxx, ETH-xxx). */
    fun isFiatOrMetal(code: String) = info(code).kind != Kind.CRYPTO

    // Fuentes del BCE (Frankfurter) para los gráficos de respaldo.
    val ecb = setOf(
        "EUR", "USD", "JPY", "BGN", "CZK", "DKK", "GBP", "HUF", "PLN", "RON", "SEK", "CHF", "ISK",
        "NOK", "TRY", "AUD", "BRL", "CAD", "CNY", "HKD", "IDR", "ILS", "INR", "KRW", "MXN", "MYR",
        "NZD", "PHP", "SGD", "THB", "ZAR",
    )
}
