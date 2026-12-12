package com.divisago.app.data

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.net.URLEncoder
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

data class Article(
    val title: String,
    val link: String,
    val source: String,
    val published: Long,   // ms, 0 si no se sabe
)

/** Noticias por divisa desde Google Noticias (RSS público), en español. */
object NewsRepo {

    suspend fun load(code: String): List<Article> = withContext(Dispatchers.IO) {
        val info = Currencies.info(code)
        val query = when (info.kind) {
            Kind.CRYPTO -> "${info.name} precio"
            Kind.METAL -> "precio del ${info.name.substringBefore(" (").lowercase()}"
            Kind.FIAT -> "\"${info.name}\" OR \"$code\" divisa"
        }
        val url = "https://news.google.com/rss/search?q=" + URLEncoder.encode(query, "UTF-8") +
            "&hl=es&gl=ES&ceid=ES:es"
        parse(Net.get(url)).distinctBy { it.link }.distinctBy { it.title.lowercase() }
            .sortedByDescending { it.published }
    }

    private fun parse(xml: String): List<Article> {
        val p = Xml.newPullParser()
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        p.setInput(xml.reader())
        val out = ArrayList<Article>()
        var inItem = false
        var title = ""; var link = ""; var source = ""; var date = ""
        var tag: String? = null
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    tag = p.name
                    if (tag == "item") { inItem = true; title = ""; link = ""; source = ""; date = "" }
                }
                XmlPullParser.TEXT -> if (inItem) {
                    val t = p.text ?: ""
                    when (tag) {
                        "title" -> title += t
                        "link" -> link += t
                        "source" -> source += t
                        "pubDate" -> date += t
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (p.name == "item") {
                        inItem = false
                        var cleanTitle = title.trim()
                        val src = source.trim()
                        if (src.isNotEmpty() && cleanTitle.endsWith(" - $src")) {
                            cleanTitle = cleanTitle.removeSuffix(" - $src")
                        }
                        if (cleanTitle.isNotEmpty() && link.isNotBlank()) {
                            out += Article(cleanTitle, link.trim(), src, parseDate(date.trim()))
                        }
                    }
                    tag = null
                }
            }
            ev = p.next()
        }
        return out
    }

    private fun parseDate(s: String): Long = try {
        ZonedDateTime.parse(s, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
    } catch (_: Exception) { 0L }
}
