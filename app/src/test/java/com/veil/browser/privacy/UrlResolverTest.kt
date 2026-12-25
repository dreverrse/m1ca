package com.veil.browser.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlResolverTest {

    @Test
    fun upgradesHttpToHttpsWhenHttpsOnlyEnabled() {
        val resolved = UrlResolver.resolveInput(
            rawInput = "http://example.com/news",
            searchEngine = SearchEngine.DUCKDUCKGO,
            httpsOnly = true
        )
        assertEquals("https://example.com/news", resolved)
    }

    @Test
    fun keepsHttpForLocalNetworkAndExplicitlyAllowedHosts() {
        val local = UrlResolver.resolveInput(
            rawInput = "http://192.168.1.1/admin",
            searchEngine = SearchEngine.DUCKDUCKGO,
            httpsOnly = true
        )
        assertEquals("http://192.168.1.1/admin", local)

        val allowed = UrlResolver.resolveInput(
            rawInput = "http://legacy.example.org",
            searchEngine = SearchEngine.DUCKDUCKGO,
            httpsOnly = true,
            allowedHttpHosts = setOf("legacy.example.org")
        )
        assertEquals("http://legacy.example.org", allowed)
        assertNull(UrlResolver.upgradeToHttpsIfNeeded("http://legacy.example.org", true, setOf("legacy.example.org")))
    }

    @Test
    fun resolvesBareDomainsToHttpsAndQueriesToSearchEngine() {
        assertEquals(
            "https://wikipedia.org",
            UrlResolver.resolveInput("wikipedia.org", SearchEngine.BRAVE, httpsOnly = true)
        )
        val search = UrlResolver.resolveInput("browser ringan android", SearchEngine.BRAVE, httpsOnly = true)
        assertTrue(search.startsWith("https://search.brave.com/search?q="))
    }

    @Test
    fun blocksDangerousSchemesFromOmnibox() {
        val js = UrlResolver.resolveInput("javascript:alert(1)", SearchEngine.DUCKDUCKGO, httpsOnly = true)
        assertTrue(js.startsWith("https://duckduckgo.com/?q="))

        val file = UrlResolver.resolveInput("file:///etc/hosts", SearchEngine.STARTPAGE, httpsOnly = true)
        assertTrue(file.startsWith("https://www.startpage.com/sp/search?query="))
    }
}
