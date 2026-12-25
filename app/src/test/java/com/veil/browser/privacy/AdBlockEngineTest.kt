package com.veil.browser.privacy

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
                "# Comment line",
                "",
                "doubleclick.net",
                "googlesyndication.com",
                "taboola.com",
                "popads.net",
                "facebook.net"
            )
        )
    }

    @Test
    fun blocksExactAndSubdomainMatches() {
        assertTrue(engine.isBlocked("https://doubleclick.net/pixel.gif", "news.example.com"))
        assertTrue(engine.isBlocked("https://ad.g.doubleclick.net/pagead/ads", "news.example.com"))
        assertTrue(engine.isBlocked("https://cdn.taboola.com/libtrc/feed.js", "blog.id"))
        assertTrue(engine.isBlocked("https://connect.facebook.net/en_US/fbevents.js", "shop.co.id"))
    }

    @Test
    fun allowsNormalContentSites() {
        assertFalse(engine.isBlocked("https://en.wikipedia.org/wiki/Privacy", "en.wikipedia.org"))
        assertFalse(engine.isBlocked("https://duckduckgo.com/?q=kotlin", "duckduckgo.com"))
        assertFalse(engine.isBlocked("https://github.com/android", "github.com"))
        assertFalse(engine.isBlocked("data:text/html,<h1>Hi</h1>", null))
        assertFalse(engine.isBlocked("about:blank", null))
    }

    @Test
    fun blocksAdPrefixesAndHighConfidenceTrackers() {
        assertTrue(engine.isBlocked("https://analytics.somecompany.com/event", "somecompany.com"))
        assertTrue(engine.isBlocked("https://ads.randomsite.co.id/banner.png", "randomsite.co.id"))
        assertTrue(engine.isBlocked("https://example.com/gtag/js?id=G-123", "example.com"))
        assertTrue(engine.isBlocked("https://thirdparty.net/prebid.js", "mysite.com"))
    }

    @Test
    fun respectsCustomAllowlist() {
        assertTrue(engine.isBlocked("https://cdn.taboola.com/script.js", "example.com"))
        engine.allowDomain("taboola.com")
        assertFalse(engine.isBlocked("https://cdn.taboola.com/script.js", "example.com"))
    }

    @Test
    fun extractsHostCorrectly() {
        assertEquals("example.com", AdBlockEngine.extractHost("https://Example.COM:8443/path?a=1"))
        assertEquals("sub.site.id", AdBlockEngine.extractHost("http://user@sub.site.id/index.html"))
    }
}
