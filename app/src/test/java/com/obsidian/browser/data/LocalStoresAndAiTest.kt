package com.obsidian.browser.data

import com.obsidian.browser.ai.ObsidianAiEngine
import com.obsidian.browser.privacy.SearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LocalStoresAndAiTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun bookmarkAndDownloadStoresPersistLocally() {
        val bmStore = BookmarkStore(File(tempFolder.root, "bm.json"))
        assertTrue(bmStore.add("Wikipedia", "https://en.wikipedia.org"))
        assertFalse(bmStore.add("Home", "obsidian://home"))
        assertEquals(1, bmStore.getAll().size)
        assertTrue(bmStore.isBookmarked("https://en.wikipedia.org"))

        val dlStore = DownloadStore(File(tempFolder.root, "dl.json"))
        dlStore.add(DownloadRecord(fileName = "paper.pdf", url = "https://example.com/paper.pdf", mimeType = "application/pdf", sizeBytes = 4096, status = "Queued"))
        assertEquals(1, dlStore.getAll().size)
        assertEquals("paper.pdf", dlStore.getAll()[0].fileName)
    }

    @Test
    fun aiEngineParsesSnapshotSummarizesAndBuildsResearchBrief() {
        val raw = "\"{\\\"title\\\":\\\"Privacy Guide\\\",\\\"url\\\":\\\"https://example.org/privacy\\\",\\\"headings\\\":[\\\"Zero Telemetry\\\"],\\\"paragraphs\\\":[\\\"Zero telemetry browsers protect your browsing habits by blocking third-party trackers before network requests leave your device.\\\",\\\"HTTPS-Only mode ensures every connection is encrypted end to end and warns when servers lack valid TLS certificates.\\\"],\\\"links\\\":12}\""
        val snap = ObsidianAiEngine.parseSnapshotJson(raw, "Fallback", "https://fallback")
        assertEquals("Privacy Guide", snap.title)
        assertEquals(2, snap.paragraphs.size)
        assertEquals(12, snap.linkCount)

        val summary = ObsidianAiEngine.summarizePage(snap)
        assertTrue(summary.tldr.contains("Zero telemetry"))
        assertTrue(summary.keyPoints.isNotEmpty())

        val reply = ObsidianAiEngine.generateLocalChatReply("Audit privacy status", snap, 42, 7, SearchEngine.DUCKDUCKGO)
        assertTrue(reply.text.contains("42"))
        assertTrue(reply.text.contains("7"))

        val brief = ObsidianAiEngine.buildResearchBrief("Zero Knowledge", SearchEngine.BRAVE)
        assertEquals(4, brief.sources.size)
        assertTrue(brief.sources.first().url.contains("search.brave.com"))
    }
}
