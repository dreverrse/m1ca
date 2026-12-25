package com.veil.browser.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BookmarkStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun addRemoveAndPersistLocally() {
        val file = File(tempFolder.root, "bookmarks.json")
        val store = BookmarkStore(file)

        assertTrue(store.add("Wikipedia", "https://en.wikipedia.org"))
        assertTrue(store.add("DuckDuckGo", "https://duckduckgo.com"))
        assertFalse(store.add("Home", "veil://home"))

        assertTrue(store.isBookmarked("https://en.wikipedia.org"))
        assertEquals(2, store.getAll().size)
        assertEquals("DuckDuckGo", store.getAll()[0].title)

        // Reload from disk with a fresh instance
        val reloaded = BookmarkStore(file)
        assertEquals(2, reloaded.getAll().size)

        assertTrue(reloaded.remove("https://duckduckgo.com"))
        assertEquals(1, reloaded.getAll().size)
        assertFalse(reloaded.isBookmarked("https://duckduckgo.com"))

        reloaded.clearAll()
        assertTrue(reloaded.getAll().isEmpty())
    }
}
