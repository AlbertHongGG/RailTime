package com.railtime.app.data.provider.tra

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TraStationCatalogTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun loadCatalog(): TraStationCatalog {
        val assetFile = File("src/main/assets/tra_stations.json")
        assertTrue("tra_stations.json should exist at ${assetFile.absolutePath}", assetFile.exists())
        return TraStationCatalog.fromJson(assetFile.readText(Charsets.UTF_8), json)
    }

    @Test
    fun `loads all exported TRA stations with non-empty regions and valid defaults`() {
        val catalog = loadCatalog()
        assertTrue(catalog.stations.size >= 240)
        assertTrue(catalog.stations.all { it.region.isNotBlank() })
        assertEquals("1000", catalog.defaultOrigin.code)
        assertEquals("4400", catalog.defaultDestination.code)
        assertNotNull(catalog.findByCode("1000"))
    }

    @Test
    fun `normalizes traditional tai character in search queries`() {
        val catalog = loadCatalog()
        val withSimple = catalog.search("台北")
        val withTrad = catalog.search("臺北")
        assertEquals(withSimple.map { it.code }, withTrad.map { it.code })
        assertTrue(withSimple.any { it.code == "1000" })
    }
}
