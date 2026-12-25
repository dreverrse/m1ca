package com.m1ca.browser.data

import androidx.compose.runtime.Immutable
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

@Immutable
data class CityPreset(val name: String, val lat: Double, val lon: Double)

@Immutable
data class WeatherSnapshot(
    val city: String,
    val temperatureC: Int,
    val condition: String,
    val windKmh: Int,
    val isLive: Boolean
)

@Immutable
data class AiNewsItem(
    val title: String,
    val source: String,
    val url: String,
    val summary: String,
    val tag: String = "AI"
)

/**
 * Privacy-preserving live Weather (Open-Meteo, zero API key, zero GPS permission!)
 * and live AI News RSS feed fetcher (public feeds, zero tracking).
 */
object LiveFeedsEngine {

    val CITY_PRESETS = listOf(
        CityPreset("Jakarta", -6.2088, 106.8456),
        CityPreset("Bandung", -6.9175, 107.6191),
        CityPreset("Surabaya", -7.2575, 112.7521),
        CityPreset("Yogyakarta", -7.7956, 110.3695),
        CityPreset("Bali", -8.6705, 115.2126),
        CityPreset("Medan", 3.5952, 98.6722),
        CityPreset("Singapore", 1.3521, 103.8198),
        CityPreset("Tokyo", 35.6762, 139.6503),
        CityPreset("London", 51.5074, -0.1278)
    )

    private val AI_RSS_FEEDS = listOf(
        "TechCrunch AI" to "https://techcrunch.com/category/artificial-intelligence/feed/",
        "MIT Tech Review" to "https://www.technologyreview.com/topic/artificial-intelligence/feed",
        "The Verge AI" to "https://www.theverge.com/rss/ai-artificial-intelligence/index.xml",
        "Hugging Face" to "https://huggingface.co/blog/feed.xml"
    )

    val FALLBACK_AI_NEWS = listOf(
        AiNewsItem(
            title = "On-Device Small Language Models Push Mobile AI Latency Under 50ms",
            source = "AI Research Pulse",
            url = "https://huggingface.co/blog",
            summary = "Quantized 3B–8B local models combined with Rust runtimes enable instant private summarization directly on Android devices.",
            tag = "On-Device AI"
        ),
        AiNewsItem(
            title = "Open-Weight Reasoning Models Rival Proprietary Cloud Systems",
            source = "Open AI Frontier",
            url = "https://www.technologyreview.com/topic/artificial-intelligence/",
            summary = "Developers increasingly combine private local browsing with open reasoning benchmarks for research and software engineering.",
            tag = "Models"
        ),
        AiNewsItem(
            title = "Autonomous Browser Agents Shift From Cloud Sandboxes to Local WebViews",
            source = "Agent Systems",
            url = "https://techcrunch.com/category/artificial-intelligence/",
            summary = "Running agentic extraction locally keeps cookies, tabs, and browsing history strictly inside the user's device.",
            tag = "AI Agents"
        ),
        AiNewsItem(
            title = "Privacy-First AI Search Engines Gain Traction Among Mobile Users",
            source = "Web Future",
            url = "https://search.brave.com",
            summary = "Independent search indexes and zero-telemetry browsers eliminate cross-site profiling without sacrificing speed.",
            tag = "Privacy"
        )
    )

    fun fetchWeather(cityName: String): WeatherSnapshot {
        val city = CITY_PRESETS.firstOrNull { it.name.equals(cityName, true) } ?: CITY_PRESETS.first()
        val endpoint = String.format(
            Locale.ROOT,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code,wind_speed_10m&timezone=auto",
            city.lat,
            city.lon
        )
        return runCatching {
            val body = httpGet(endpoint) ?: return@runCatching fallbackWeather(city.name)
            val current = JSONObject(body).getJSONObject("current")
            val temp = current.optDouble("temperature_2m", 29.0).toInt()
            val code = current.optInt("weather_code", 1)
            val wind = current.optDouble("wind_speed_10m", 8.0).toInt()
            WeatherSnapshot(
                city = city.name,
                temperatureC = temp,
                condition = weatherCodeToLabel(code),
                windKmh = wind,
                isLive = true
            )
        }.getOrElse { fallbackWeather(city.name) }
    }

    fun fetchAiNews(maxItems: Int = 8): List<AiNewsItem> {
        val collected = mutableListOf<AiNewsItem>()
        for ((sourceName, feedUrl) in AI_RSS_FEEDS) {
            if (collected.size >= maxItems) break
            val xml = httpGet(feedUrl) ?: continue
            val parsed = parseFeedXml(xml, sourceName, maxPerFeed = 3)
            collected.addAll(parsed)
        }
        return if (collected.isNotEmpty()) collected.distinctBy { it.title }.take(maxItems) else FALLBACK_AI_NEWS
    }

    fun parseFeedXml(xml: String, sourceName: String, maxPerFeed: Int = 3): List<AiNewsItem> {
        return runCatching {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            val results = mutableListOf<AiNewsItem>()
            var insideEntry = false
            var title = ""
            var link = ""
            var desc = ""
            var tagName = ""

            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT && results.size < maxPerFeed) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name.lowercase(Locale.ROOT)
                        if (name == "item" || name == "entry") {
                            insideEntry = true
                            title = ""
                            link = ""
                            desc = ""
                        } else if (insideEntry) {
                            tagName = name
                            if (name == "link") {
                                val href = parser.getAttributeValue(null, "href")
                                if (!href.isNullOrBlank()) link = href.trim()
                            }
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (insideEntry) {
                            val t = parser.text.orEmpty().trim()
                            if (t.isNotEmpty()) {
                                when (tagName) {
                                    "title" -> title += t
                                    "link" -> if (link.isEmpty()) link = t
                                    "description", "summary", "content" -> if (desc.length < 220) desc += t
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val name = parser.name.lowercase(Locale.ROOT)
                        if (name == "item" || name == "entry") {
                            insideEntry = false
                            val cleanTitle = stripHtml(title).trim()
                            val cleanDesc = stripHtml(desc).trim().take(150).let {
                                if (it.length >= 150) "$it…" else it
                            }
                            if (cleanTitle.isNotEmpty() && link.startsWith("http")) {
                                results.add(
                                    AiNewsItem(
                                        title = cleanTitle,
                                        source = sourceName,
                                        url = link,
                                        summary = cleanDesc.ifEmpty { "Read full AI report privately inside m1ca." },
                                        tag = "AI News"
                                    )
                                )
                            }
                        }
                        tagName = ""
                    }
                }
                event = parser.next()
            }
            results
        }.getOrDefault(emptyList())
    }

    private fun httpGet(urlStr: String): String? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", "Mozilla/5.0 (compatible; m1ca/1.0)")
            setRequestProperty("DNT", "1")
        }
        if (conn.responseCode in 200..299) {
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        } else null
    }.getOrNull()

    private fun stripHtml(raw: String): String =
        raw.replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")

    private fun fallbackWeather(city: String) = WeatherSnapshot(
        city = city,
        temperatureC = 29,
        condition = "Partly Cloudy",
        windKmh = 9,
        isLive = false
    )

    private fun weatherCodeToLabel(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Misty"
        51, 53, 55, 61, 63, 65 -> "Rain"
        80, 81, 82 -> "Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Cloudy"
    }
}
