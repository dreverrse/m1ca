package com.obsidian.browser.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AdBlockEngineTest {

    private lateinit var engine: AdBlockEngine

    @Before
    fun setUp() {
        engine = AdBlockEngine()
        engine.loadFromLines(
            sequenceOf(
                "# Comment",
                "doubleclick.net",
                "taboola.com",
                "facebook.net"
            )
        )
    }

    @Test
    fun blocksBuiltInSubdomainsAndCustomDomains() {
        assertTrue(engine.isBlocked("https://ad.g.doubleclick.net/pagead/ads", "example.com"))
        assertTrue(engine.isBlocked("https://cdn.taboola.com/feed.js", "news.id"))
        assertFalse(engine.isBlocked("https://en.wikipedia.org/wiki/Glass", "en.wikipedia.org"))

        engine.addCustomBlock("tracker.custom.id")
        assertTrue(engine.isBlocked("https://sub.tracker.custom.id/px.gif", "shop.id"))

        engine.allowDomain("taboola.com")
        assertFalse(engine.isBlocked("https://cdn.taboola.com/feed.js", "news.id"))
        engine.removeAllowedDomain("taboola.com")
        assertTrue(engine.isBlocked("https://cdn.taboola.com/feed.js", "news.id"))
    }

    @Test
    fun sanitizesTrackingParamsSafely() {
        val yt = UrlSanitizer.sanitize("https://www.youtube.com/watch?v=abc&t=90s&si=TRACK&utm_source=x")
        assertEquals("https://www.youtube.com/watch?v=abc&t=90s", yt.url)
        assertEquals(2, yt.strippedCount)

        val tweet = UrlSanitizer.sanitize("https://x.com/a/status/1?s=20&t=xyz")
        assertEquals("https://x.com/a/status/1", tweet.url)
        assertEquals(2, tweet.strippedCount)
    }

    @Test
    fun resolvesUrlsAndEnforcesHttpsOnly() {
        assertEquals(
            "https://example.com/path",
            UrlResolver.resolveInput("http://example.com/path", SearchEngine.DUCKDUCKGO, httpsOnly = true)
        )
        assertEquals(
            "http://192.168.1.1",
            UrlResolver.resolveInput("http://192.168.1.1", SearchEngine.DUCKDUCKGO, httpsOnly = true)
        )
        assertTrue(
            UrlResolver.resolveInput("javascript:alert(1)", SearchEngine.BRAVE, httpsOnly = true)
                .startsWith("https://search.brave.com/search?q=")
        )
    }
}
