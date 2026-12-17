package com.example.skupsie.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class QuoteCacheTest {
    @get:Rule val folder = TemporaryFolder()
    @Test fun roundTripAndCorruption() = runBlocking {
        val file = File(folder.root, "last_quote.json")
        val cache = FileQuoteCache(file)
        assertNull(cache.read())
        val q = Quote("Text", "Tekst", "Author")
        assertTrue(cache.write(q))
        assertEquals(q, cache.read())
        file.writeText("{broken")
        assertNull(cache.read())
        file.writeText("{}")
        assertNull(cache.read())
    }
}
