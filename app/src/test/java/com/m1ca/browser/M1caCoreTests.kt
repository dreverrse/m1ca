package com.m1ca.browser

import com.m1ca.browser.ai.AiThemeEngine
import com.m1ca.browser.ai.AiThemeStore
import com.m1ca.browser.ai.M1caAiEngine
import com.m1ca.browser.data.BookmarkStore
import com.m1ca.browser.data.DownloadRecord
import com.m1ca.browser.data.DownloadStore
import com.m1ca.browser.data.KnowledgeCard
import com.m1ca.browser.data.KnowledgeStore
import com.m1ca.browser.data.LiveFeedsEngine
import com.m1ca.browser.download.TurboDownloadManager
import com.m1ca.browser.privacy.AdBlockEngine
import com.m1ca.browser.privacy.SearchEngine
import com.m1ca.browser.privacy.UrlResolver
import com.m1ca.browser.privacy.UrlSanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class M1caCoreTests {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun adBlockPersistenceSanitizerAndGoogleResolverWork() {
        val rulesFile = File(tempFolder.root, "adblock.json")
        val engine = AdBlockEngine()
        engine.attachRulesFile(rulesFile)
        engine.loadFromLines(sequenceOf("doubleclick.net", "taboola.com"))

        assertTrue(engine.isBlocked("https://ad.g.doubleclick.net/pagead/ads", "google.com"))
        engine.addCustomBlock("custom-tracker.id")
        engine.allowDomain("taboola.com")

        // Verify persisted custom rules survive reload
        val reloaded = AdBlockEngine()
        reloaded.attachRulesFile(rulesFile)
        reloaded.loadFromLines(sequenceOf("doubleclick.net", "taboola.com"))
        assertTrue(reloaded.isBlocked("https://px.custom-tracker.id/p.gif", "site.id"))
        assertFalse(reloaded.isBlocked("https://cdn.taboola.com/a.js", "site.id"))

        val clean = UrlSanitizer.sanitize("https://www.youtube.com/watch?v=123&t=42s&si=TRACK&utm_source=ig")
        assertEquals("https://www.youtube.com/watch?v=123&t=42s", clean.url)
        assertEquals(2, clean.strippedCount)

        val googleUrl = UrlResolver.resolveInput("rust android browser", SearchEngine.GOOGLE, httpsOnly = true)
        assertTrue(googleUrl.startsWith("https://www.google.com/search?q="))
    }

    @Test
    fun knowledgeCardsAntiClickbaitAndRssParserWork() {
        val bmFile = File(tempFolder.root, "bm.json")
        val bm = BookmarkStore(bmFile)
        assertTrue(bm.add("Google", "https://www.google.com"))
        assertFalse(bm.add("Home", "m1ca://home"))
        assertTrue(bm.upsert(oldUrl = null, title = "My Docs", rawUrl = "docs.rs", pinnedToHome = true))
        val savedDocs = bm.getAll().first { it.title == "My Docs" }
        assertEquals("https://docs.rs", savedDocs.url)
        assertTrue(savedDocs.pinnedToHome)
        // Edit existing bookmark and verify persistence across reload
        assertTrue(bm.upsert(oldUrl = savedDocs.url, title = "Rust Docs", rawUrl = "https://doc.rust-lang.org", pinnedToHome = true))
        bm.togglePin("https://doc.rust-lang.org")
        val reloadedBm = BookmarkStore(bmFile).getAll()
        assertEquals(2, reloadedBm.size)
        val edited = reloadedBm.first { it.url == "https://doc.rust-lang.org" }
        assertEquals("Rust Docs", edited.title)
        assertFalse(edited.pinnedToHome)

        val dl = DownloadStore(File(tempFolder.root, "dl.json"))
        dl.add(DownloadRecord(fileName = "m1ca.pdf", url = "https://example.com/m1ca.pdf", mimeType = "application/pdf", sizeBytes = 2048, status = "Queued"))
        assertEquals(1, dl.getAll().size)

        val ks = KnowledgeStore(File(tempFolder.root, "knowledge.json"))
        ks.saveCard(KnowledgeCard(title = "Rust JNI", url = "https://m1ca.app", directAnswer = "Rust runs natively.", bullets = listOf("Zero GC")))
        assertEquals(1, ks.getAll().size)

        val analysis = M1caAiEngine.analyzeArticle(
            "SHOCKING! You won't believe this viral benchmark!",
            listOf("Benchmarks confirm m1ca Rust core executes domain matching under 0.1ms on Android.")
        )
        assertTrue(analysis.clickbaitScore >= 50)
        assertTrue(analysis.directAnswer.contains("0.1ms"))

        val sampleRss = "<rss><channel><item><title>Local AI Milestone</title><link>https://example.com/ai</link><description>Fast <b>on-device</b> models.</description></item></channel></rss>"
        val parsed = LiveFeedsEngine.parseFeedXml(sampleRss, "TestFeed", 3)
        assertEquals(1, parsed.size)
        assertEquals("Local AI Milestone", parsed[0].title)

        // Verify IDM Multi-Thread Turbo Download segment splitting
        val segments = TurboDownloadManager.computeSegments(totalBytes = 10_000_000L, threadCount = 6)
        assertEquals(6, segments.size)
        assertEquals(0L, segments.first().start)
        assertEquals(9_999_999L, segments.last().end)
        for (i in 1 until segments.size) {
            assertEquals(segments[i - 1].end + 1L, segments[i].start)
        }
        assertEquals("1.0 MB", TurboDownloadManager.formatBytes(1024L * 1024L))
        assertEquals("2.0 MB/s", TurboDownloadManager.formatSpeed(2L * 1024L * 1024L))

        // Verify AI Theme Studio JSON parsing, local fallback, and persistence
        val aiJson = """```json
            {"name":"Tokyo Matcha","isDark":false,"canvas":"#F4F6F0","surface":"#FFFFFF","surfaceSecondary":"#E8EDE2","accent":"#4F772D","textPrimary":"#1A2416","textSecondary":"#5C6B54","dockSurface":"#FFFFFF","cornerRadiusDp":20,"fontStyle":"serif"}
            ```"""
        val parsedTheme = AiThemeEngine.parseAiThemeJson(aiJson, "matcha")
        assertTrue(parsedTheme != null)
        assertEquals("Tokyo Matcha", parsedTheme!!.name)
        assertEquals("#4F772D", parsedTheme.accentHex)
        assertEquals("serif", parsedTheme.fontStyle)
        assertEquals(20, parsedTheme.cornerRadiusDp)

        val localTheme = AiThemeEngine.generateLocalThemeFromPrompt("OLED dark lavender")
        assertTrue(localTheme.isDark)
        val themeStore = AiThemeStore(File(tempFolder.root, "themes.json"))
        themeStore.saveTheme(parsedTheme)
        themeStore.saveTheme(localTheme)
        assertEquals(2, AiThemeStore(File(tempFolder.root, "themes.json")).getAll().size)
    }
}
