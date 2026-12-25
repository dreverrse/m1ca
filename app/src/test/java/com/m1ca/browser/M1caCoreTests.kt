package com.m1ca.browser

import com.m1ca.browser.ai.M1caAiEngine
import com.m1ca.browser.data.BookmarkStore
import com.m1ca.browser.data.DownloadRecord
import com.m1ca.browser.data.DownloadStore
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
    fun adBlockSanitizerAndGoogleResolverWork() {
        val engine = AdBlockEngine()
        engine.loadFromLines(sequenceOf("doubleclick.net", "taboola.com"))
        assertTrue(engine.isBlocked("https://ad.g.doubleclick.net/pagead/ads", "google.com"))
        assertFalse(engine.isBlocked("https://www.google.com/search?q=m1ca", "www.google.com"))

        engine.addCustomBlock("custom-tracker.id")
        assertTrue(engine.isBlocked("https://px.custom-tracker.id/p.gif", "site.id"))

        val clean = UrlSanitizer.sanitize("https://www.youtube.com/watch?v=123&t=42s&si=TRACK&utm_source=ig")
        assertEquals("https://www.youtube.com/watch?v=123&t=42s", clean.url)
        assertEquals(2, clean.strippedCount)

        val googleUrl = UrlResolver.resolveInput("rust android browser", SearchEngine.GOOGLE, httpsOnly = true)
        assertTrue(googleUrl.startsWith("https://www.google.com/search?q="))

        val upgraded = UrlResolver.resolveInput("http://example.com/test", SearchEngine.GOOGLE, httpsOnly = true)
        assertEquals("https://example.com/test", upgraded)
    }

    @Test
    fun storesAndPageXRayAiWork() {
        val bm = BookmarkStore(File(tempFolder.root, "bm.json"))
        assertTrue(bm.add("Google", "https://www.google.com"))
        assertFalse(bm.add("Home", "m1ca://home"))
        assertTrue(bm.isBookmarked("https://www.google.com"))

        val dl = DownloadStore(File(tempFolder.root, "dl.json"))
        dl.add(DownloadRecord(fileName = "m1ca.pdf", url = "https://example.com/m1ca.pdf", mimeType = "application/pdf", sizeBytes = 2048, status = "Queued"))
        assertEquals(1, dl.getAll().size)

        val rawJson = "\"{\\\"title\\\":\\\"m1ca Docs\\\",\\\"url\\\":\\\"https://m1ca.app\\\",\\\"headings\\\":[\\\"Rust Engine\\\"],\\\"paragraphs\\\":[\\\"m1ca runs a lightweight Rust native engine for blazing fast ad blocking and local summarization without cloud tracking.\\\"],\\\"links\\\":8,\\\"scripts\\\":3,\\\"images\\\":4,\\\"iframes\\\":0,\\\"storageKeys\\\":1}\""
        val snap = M1caAiEngine.parseSnapshotJson(rawJson, "Fallback", "https://fallback")
        assertEquals("m1ca Docs", snap.title)
        assertEquals(3, snap.scriptCount)
        assertEquals(4, snap.imageCount)
        assertEquals(1, snap.storageKeyCount)

        val sum = M1caAiEngine.summarizePage(snap)
        assertTrue(sum.tldr.contains("Rust native engine"))

        val brief = M1caAiEngine.buildResearchBrief("Rust JNI", SearchEngine.GOOGLE)
        assertTrue(brief.sources.any { it.provider == "Google" })
    }
}
