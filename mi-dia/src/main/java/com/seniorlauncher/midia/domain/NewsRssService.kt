package com.seniorlauncher.midia.domain

import android.text.Html
import android.util.Log
import android.util.Xml
import com.seniorlauncher.midia.data.model.NewsHeadline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Obtiene unos pocos titulares claros y sin ruido de fuentes fiables en español (RTVE / 20minutos).
 */
object NewsRssService {

    private const val TAG = "NewsRssService"
    private const val FALLBACK_RSS_URL = "https://feeds.elpais.com/mrss-s/pages/ep/site/elpais.com/portada"

    suspend fun fetchHeadlines(
        primaryUrl: String,
        maxCount: Int = 5
    ): List<NewsHeadline> = withContext(Dispatchers.IO) {
        val urlsToTry = listOf(primaryUrl.trim(), FALLBACK_RSS_URL)
            .filter { it.isNotEmpty() }
            .distinct()

        for (feedUrl in urlsToTry) {
            try {
                val xml = downloadFeed(feedUrl) ?: continue
                val sourceName = inferSourceName(feedUrl)
                val parsed = parseRss(xml, sourceName, maxCount.coerceIn(3, 8))
                if (parsed.isNotEmpty()) {
                    return@withContext parsed
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error leyendo RSS $feedUrl", e)
            }
        }
        emptyList()
    }

    private fun downloadFeed(urlStr: String): String? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 12000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 MiDia-SeniorApp")
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun inferSourceName(url: String): String = when {
        url.contains("rtve", ignoreCase = true) -> "RTVE Noticias"
        url.contains("20minutos", ignoreCase = true) -> "20minutos"
        url.contains("efe", ignoreCase = true) -> "Agencia EFE"
        url.contains("elpais", ignoreCase = true) -> "El País"
        else -> "Noticias de hoy"
    }

    private fun parseRss(xml: String, source: String, maxCount: Int): List<NewsHeadline> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        val items = mutableListOf<NewsHeadline>()
        var insideItem = false
        var title = ""
        var description = ""
        var pubDate = ""
        var currentTag = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && items.size < maxCount) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.orEmpty().lowercase()
                    if (currentTag == "item" || currentTag == "entry") {
                        insideItem = true
                        title = ""
                        description = ""
                        pubDate = ""
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideItem) {
                        val text = parser.text.orEmpty()
                        when (currentTag) {
                            "title" -> title += text
                            "description", "summary" -> description += text
                            "pubdate", "updated" -> pubDate += text
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val name = parser.name.orEmpty().lowercase()
                    if (name == "item" || name == "entry") {
                        insideItem = false
                        val cleanTitle = cleanHtml(title)
                        val cleanSummary = cleanHtml(description)
                            .take(220)
                            .let { if (it.length >= 220) it.substringBeforeLast(" ") + "..." else it }

                        if (cleanTitle.length > 10) {
                            items.add(
                                NewsHeadline(
                                    id = "${items.size}_${cleanTitle.hashCode()}",
                                    title = cleanTitle,
                                    summary = if (cleanSummary == cleanTitle) "" else cleanSummary,
                                    source = source,
                                    publishedLabel = simplifyPubDate(pubDate)
                                )
                            )
                        }
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return items
    }

    private fun cleanHtml(raw: String): String {
        if (raw.isBlank()) return ""
        val decoded = Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString()
        return decoded
            .replace("\uFFFC", "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun simplifyPubDate(raw: String): String {
        val clean = raw.trim()
        if (clean.isEmpty()) return "Hoy"
        val timeMatch = Regex("\\b(\\d{2}:\\d{2})\\b").find(clean)
        return if (timeMatch != null) "Hoy · ${timeMatch.groupValues[1]}" else "Hoy"
    }
}
