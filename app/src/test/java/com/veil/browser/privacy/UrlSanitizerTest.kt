package com.veil.browser.privacy

import org.junit.Assert.assertEquals
import org.junit.Test

class UrlSanitizerTest {

    @Test
    fun stripsCommonTrackingParamsAndPreservesContentParams() {
        val input = "https://example.com/article?id=42&utm_source=twitter&utm_medium=social&fbclid=ABC123&page=2#top"
        val res = UrlSanitizer.sanitize(input)
        assertEquals("https://example.com/article?id=42&page=2#top", res.url)
        assertEquals(3, res.strippedCount)
    }

    @Test
    fun removesQueryDelimiterWhenAllParamsAreTrackers() {
        val input = "https://news.id/read?gclid=xyz&utm_campaign=promo"
        val res = UrlSanitizer.sanitize(input)
        assertEquals("https://news.id/read", res.url)
        assertEquals(2, res.strippedCount)
    }

    @Test
    fun preservesYoutubeTimestampAndWordPressSearchQuery() {
        val yt = "https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=43s&si=TRACK123"
        val ytRes = UrlSanitizer.sanitize(yt)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=43s", ytRes.url)
        assertEquals(1, ytRes.strippedCount)

        val wp = "https://blog.example.org/?s=privacy&utm_source=rss"
        val wpRes = UrlSanitizer.sanitize(wp)
        assertEquals("https://blog.example.org/?s=privacy", wpRes.url)
        assertEquals(1, wpRes.strippedCount)
    }

    @Test
    fun stripsTwitterShareTrackingParams() {
        val tweet = "https://x.com/user/status/123456?s=20&t=abcDEF"
        val res = UrlSanitizer.sanitize(tweet)
        assertEquals("https://x.com/user/status/123456", res.url)
        assertEquals(2, res.strippedCount)
    }
}
