package com.m1ca.browser.data

import androidx.compose.runtime.Immutable
import com.m1ca.browser.nativecore.M1caRustCore
import com.m1ca.browser.privacy.RequestGate
import org.json.JSONObject
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

@Immutable
data class CityPreset(val name: String, val lat: Double, val lon: Double)

@Immutable
data class WeatherSnapshot(
    val city: String,
    val temperatureC: Int,
    val condition: String,
    val windKmh: Int,
    val isLive: Boolean,
    val weatherCode: Int = 1,
    val isDay: Boolean = true,
    val isAutoDetected: Boolean = true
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
 * Privacy-preserving auto-detect Weather (IP geolocation + Open-Meteo, zero GPS permission!)
 * and RSS feed parser.
 */
object LiveFeedsEngine {

    const val AUTO_CITY = "AUTO"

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
        )
    )

    /**
     * Auto-detects approximate city via lightweight HTTPS IP lookup (no GPS permission required!).
     */
    fun autoDetectCity(): CityPreset? {
        // Primary: ipwho.is (fast, free, HTTPS, no API key)
        runCatching {
            val raw = httpGet("https://ipwho.is/") ?: return@runCatching null
            val obj = JSONObject(raw)
            if (obj.optBoolean("success", true)) {
                val city = obj.optString("city", "").ifBlank { obj.optString("region", "") }.trim()
                val lat = obj.optDouble("latitude", Double.NaN)
                val lon = obj.optDouble("longitude", Double.NaN)
                if (city.isNotEmpty() && !lat.isNaN() && !lon.isNaN()) {
                    return CityPreset(city, lat, lon)
                }
            }
            null
        }
        // Fallback: geojs.io
        runCatching {
            val raw = httpGet("https://get.geojs.io/v1/ip/geo.json") ?: return@runCatching null
            val obj = JSONObject(raw)
            val city = obj.optString("city", "").ifBlank { obj.optString("region", "") }.trim()
            val lat = obj.optString("latitude", "").toDoubleOrNull()
            val lon = obj.optString("longitude", "").toDoubleOrNull()
            if (city.isNotEmpty() && lat != null && lon != null) return CityPreset(city, lat, lon)
            null
        }
        // Fallback: ipinfo.io — city/region plus "loc": "lat,lon"
        runCatching {
            val raw = httpGet("https://ipinfo.io/json") ?: return@runCatching null
            val obj = JSONObject(raw)
            val city = obj.optString("city", "").ifBlank { obj.optString("region", "") }.trim()
            val loc = obj.optString("loc", "").split(",")
            val lat = loc.getOrNull(0)?.toDoubleOrNull()
            val lon = loc.getOrNull(1)?.toDoubleOrNull()
            if (city.isNotEmpty() && lat != null && lon != null) return CityPreset(city, lat, lon)
            null
        }
        // Fallback: ipapi.co — numeric latitude/longitude
        runCatching {
            val raw = httpGet("https://ipapi.co/json/") ?: return@runCatching null
            val obj = JSONObject(raw)
            val city = obj.optString("city", "").ifBlank { obj.optString("region", "") }.trim()
            val lat = obj.optDouble("latitude", Double.NaN)
            val lon = obj.optDouble("longitude", Double.NaN)
            if (city.isNotEmpty() && !lat.isNaN() && !lon.isNaN()) return CityPreset(city, lat, lon)
            null
        }
        return null
    }

    fun fetchWeather(cityName: String): WeatherSnapshot {
        val wantAuto = cityName.isBlank() || cityName.equals(AUTO_CITY, true)
        val detected = if (wantAuto) autoDetectCity() else null
        val city = detected
            ?: CITY_PRESETS.firstOrNull { it.name.equals(cityName, true) }
            ?: CITY_PRESETS.first()

        val endpoint = String.format(
            Locale.ROOT,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code,wind_speed_10m,is_day&timezone=auto",
            city.lat,
            city.lon
        )
        return runCatching {
            val body = httpGet(endpoint) ?: return@runCatching fallbackWeather(city.name, detected != null)
            val current = JSONObject(body).getJSONObject("current")
            val temp = current.optDouble("temperature_2m", 29.0).toInt()
            val code = current.optInt("weather_code", 1)
            val wind = current.optDouble("wind_speed_10m", 8.0).toInt()
            val isDay = current.optInt("is_day", 1) == 1
            WeatherSnapshot(
                city = city.name,
                temperatureC = temp,
                condition = weatherCodeToLabel(code),
                windKmh = wind,
                isLive = true,
                weatherCode = code,
                isDay = isDay,
                isAutoDetected = detected != null
            )
        }.getOrElse { fallbackWeather(city.name, detected != null) }
    }

    fun fetchAiNews(maxItems: Int = 6): List<AiNewsItem> {
        val collected = mutableListOf<AiNewsItem>()
        for ((sourceName, feedUrl) in AI_RSS_FEEDS) {
            if (collected.size >= maxItems) break
            val xml = httpGet(feedUrl) ?: continue
            val parsed = parseFeedXml(xml, sourceName, maxPerFeed = 2)
            collected.addAll(parsed)
        }
        return if (collected.isNotEmpty()) collected.distinctBy { it.title }.take(maxItems) else FALLBACK_AI_NEWS
    }

    fun parseFeedXml(xml: String, sourceName: String, maxPerFeed: Int = 3): List<AiNewsItem> {
        // Native parser first: rejects DOCTYPE outright, no entity expansion surface.
        val native = M1caRustCore.parseFeed(xml, maxPerFeed)
        if (!native.isNullOrEmpty()) {
            return native.mapNotNull { (title, link, summary) ->
                val cleanTitle = title.trim()
                val cleanLink = link.trim()
                if (cleanTitle.isEmpty() || !cleanLink.startsWith("http")) return@mapNotNull null
                val cleanSummary = summary.trim().take(150).let { if (it.length >= 150) "$it…" else it }
                AiNewsItem(
                    title = cleanTitle,
                    source = sourceName,
                    url = cleanLink,
                    summary = cleanSummary.ifEmpty { "Read full report privately inside m1ca." },
                    tag = "AI News"
                )
            }
        }
        return runCatching {
            val dbf = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            }
            val doc = dbf.newDocumentBuilder().parse(InputSource(StringReader(xml)))
            val rssItems = doc.getElementsByTagName("item")
            val nodes = if (rssItems.length > 0) rssItems else doc.getElementsByTagName("entry")

            val results = mutableListOf<AiNewsItem>()
            for (i in 0 until nodes.length) {
                if (results.size >= maxPerFeed) break
                val elem = nodes.item(i) as? Element ?: continue
                val title = stripHtml(firstTagText(elem, "title")).trim()
                val link = extractLink(elem).trim()
                val rawDesc = firstTagText(elem, "description")
                    .ifBlank { firstTagText(elem, "summary") }
                    .ifBlank { firstTagText(elem, "content") }
                val cleanDesc = stripHtml(rawDesc).trim().take(150).let {
                    if (it.length >= 150) "$it…" else it
                }
                if (title.isNotEmpty() && link.startsWith("http")) {
                    results.add(
                        AiNewsItem(
                            title = title,
                            source = sourceName,
                            url = link,
                            summary = cleanDesc.ifEmpty { "Read full report privately inside m1ca." },
                            tag = "AI News"
                        )
                    )
                }
            }
            results
        }.getOrDefault(emptyList())
    }

    private fun firstTagText(parent: Element, tag: String): String {
        val list = parent.getElementsByTagName(tag)
        if (list.length == 0) return ""
        return list.item(0)?.textContent.orEmpty()
    }

    private fun extractLink(parent: Element): String {
        val list = parent.getElementsByTagName("link")
        for (i in 0 until list.length) {
            val el = list.item(i) as? Element ?: continue
            val href = el.getAttribute("href")
            if (!href.isNullOrBlank() && href.startsWith("http")) return href
            val text = el.textContent.orEmpty().trim()
            if (text.startsWith("http")) return text
        }
        return ""
    }

    private fun httpGet(urlStr: String): String? = runCatching {
        // Feed and weather requests are app-originated: they must pass the same
        // host allowlist and https-only rule as page traffic, not bypass it.
        val allowed = RequestGate.guardFeed(urlStr) ?: return@runCatching null
        val conn = (URL(allowed).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 7_000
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

    private fun fallbackWeather(city: String, isAuto: Boolean) = WeatherSnapshot(
        city = city,
        temperatureC = 29,
        condition = "Partly Cloudy",
        windKmh = 9,
        isLive = false,
        weatherCode = 2,
        isDay = true,
        isAutoDetected = isAuto
    )

    private fun weatherCodeToLabel(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly Cloudy"
        3 -> "Cloudy"
        45, 48 -> "Misty"
        51, 53, 55, 61, 63, 65 -> "Rain"
        80, 81, 82 -> "Showers"
        95, 96, 99 -> "Storm"
        else -> "Cloudy"
    }
}
