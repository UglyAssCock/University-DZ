package com.universitydz.app

import com.universitydz.app.data.AppJson
import com.universitydz.app.data.Catalog
import com.universitydz.app.data.SearchIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {

    /** Same shape as the entries written by scripts/hunter.py. */
    private val json = """
        {"version": 1, "updated_at": "2026-01-01T03:10:00Z", "count": 1, "items": [{
          "id": "eaeef851d0b3d2e6", "domain": "MI", "level": "L1", "semester": "S1",
          "module": "Algèbre 1", "module_ar": "جبر 1", "category": "Examens",
          "title": "Examen final d'Algèbre 1", "university": null, "year": "2022-2023",
          "pages": 2, "size": 31484, "sha256": "ab", "url": "https://github.com/x.pdf",
          "source_url": "http://univ.dz/x.pdf", "added_at": "2026-01-01T03:09:00Z"
        }]}
    """

    @Test
    fun readsTheHunterFormat() {
        val item = AppJson.decodeFromString(Catalog.serializer(), json).items.single()
        assertEquals("جبر 1", item.moduleName(arabic = true))
        assertEquals("Algèbre 1", item.moduleName(arabic = false))
    }

    @Test
    fun readsTheInitialEmptyCatalog() {
        val empty = """{"version": 1, "updated_at": null, "count": 0, "items": []}"""
        assertTrue(AppJson.decodeFromString(Catalog.serializer(), empty).items.isEmpty())
    }

    @Test
    fun searchIgnoresAccentsAndWordOrder() {
        val index = SearchIndex(AppJson.decodeFromString(Catalog.serializer(), json).items)
        assertEquals(1, index.search("ALGEBRE examen").size)
        assertEquals(1, index.search("جبر").size)
        assertEquals(1, index.search("2022").size)
        assertEquals(0, index.search("analyse").size)
        assertEquals(0, index.search("  ").size)
    }
}
