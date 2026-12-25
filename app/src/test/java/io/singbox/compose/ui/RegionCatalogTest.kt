package io.singbox.compose.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RegionCatalogTest {
    @Test
    fun resolvesChineseEnglishCodesAndCities() {
        assertEquals("HK", RegionCatalog.resolve("Hong Kong | 01")?.code)
        assertEquals("HK", RegionCatalog.resolve("香港 01 · IPLC")?.code)
        assertEquals("HK", RegionCatalog.resolve("HKG-01")?.code)
        assertEquals("JP", RegionCatalog.resolve("东京 Hysteria2")?.code)
        assertEquals("JP", RegionCatalog.resolve("NRT-01")?.code)
        assertEquals("US", RegionCatalog.resolve("LAX 01")?.code)
        assertEquals("SG", RegionCatalog.resolve("SIN-02")?.code)
        assertEquals("ID", RegionCatalog.resolve("Indonesia 01")?.code)
        assertEquals("IT", RegionCatalog.resolve("IT-01")?.code)
        assertEquals("MX", RegionCatalog.resolve("🇲🇽 Mexico 01")?.code)
    }

    @Test
    fun avoidsMatchingCountryCodesInsideOrdinaryWords() {
        assertNull(RegionCatalog.resolve("No.1 高速节点"))
        assertNull(RegionCatalog.resolve("Plus 专线"))
        assertEquals("SG", RegionCatalog.resolve("Singapore Plus")?.code)
    }

    @Test
    fun exposesLocalizedDisplayNames() {
        assertEquals("香港", RegionCatalog.displayName("HK"))
        assertEquals("印度尼西亚", RegionCatalog.displayName("ID"))
        assertEquals("瑞士", RegionCatalog.displayName("CH"))
    }

    @Test
    fun everyCatalogRegionHasAPngOrCanvasFlag() {
        val pngFlagCodes = setOf(
            "HK", "JP", "SG", "US", "KR", "TW", "GB", "DE",
            "AU", "CA", "FR", "IN", "MY", "RU", "TR", "TH",
        )
        val missing = RegionCatalog.regions
            .map { it.code }
            .filterNot { it in pngFlagCodes || it in CanvasRegionFlagCodes }
        assertEquals(emptyList<String>(), missing)
    }
}
