package io.singbox.compose.ui

import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.ProxyType
import io.singbox.compose.data.RegionCatalog
import io.singbox.compose.data.UiSnapshot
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
        assertEquals("TW", RegionCatalog.resolve("Taiwan | 01")?.code)
        assertEquals("TW", RegionCatalog.resolve("🇨🇳 Taiwan | 01")?.code)
        assertEquals("CN", RegionCatalog.resolve("中国 01")?.code)
        assertEquals("CN", RegionCatalog.resolve("中國大陸 01")?.code)
        assertEquals("NL", RegionCatalog.resolve("荷兰 01")?.code)
        assertEquals("NL", RegionCatalog.resolve("荷蘭 01")?.code)
        assertEquals("IT", RegionCatalog.resolve("意大利 01")?.code)
        assertEquals("IT", RegionCatalog.resolve("義大利 01")?.code)
    }

    @Test
    fun avoidsMatchingCountryCodesInsideOrdinaryWords() {
        assertNull(RegionCatalog.resolve("No.1 高速节点"))
        assertNull(RegionCatalog.resolve("Plus 专线"))
        assertEquals("SG", RegionCatalog.resolve("Singapore Plus")?.code)
    }

    @Test
    fun treatsCn2AsNetworkTypeRatherThanChinaRegion() {
        assertEquals("US", RegionCatalog.resolve("DMIT-CN2-US")?.code)
        assertEquals("US", RegionCatalog.resolve("DMIT-CN2-GIA-US-01")?.code)
        assertEquals("US", RegionCatalog.resolve("🇺🇸 DMIT-CN2-US")?.code)
        assertEquals("HK", RegionCatalog.resolve("CN2-HK-01")?.code)
        assertNull(RegionCatalog.resolve("CN2-GIA"))
    }

    @Test
    fun exposesLocalizedDisplayNames() {
        assertEquals("香港", RegionCatalog.displayName("HK"))
        assertEquals("印度尼西亚", RegionCatalog.displayName("ID"))
        assertEquals("瑞士", RegionCatalog.displayName("CH"))
    }

    @Test
    fun everyCatalogRegionHasARenderedFlagResource() {
        val missing = RegionCatalog.regions
            .map { it.code }
            .filter { regionFlagResource(it) == null }
        assertEquals(emptyList<String>(), missing)
    }

    @Test
    fun groupsProfilesByCatalogOrderAndKeepsUnresolvedNodesInOther() {
        val profiles = listOf(
            profile("hk-1", "香港 01"),
            profile("other-1", "Plus 专线"),
            profile("jp-1", "东京 01"),
            profile("hk-2", "Hong Kong 02"),
            profile("other-2", "No.1 高速节点"),
        )

        val groups = RegionCatalog.regionGroups(profiles)

        assertEquals(listOf("HK", "JP", "OTHER"), groups.map { it.code })
        assertEquals(listOf("hk-1", "hk-2"), groups[0].profiles.map { it.id })
        assertEquals(listOf("other-1", "other-2"), groups[2].profiles.map { it.id })
        assertEquals("其他", groups[2].displayName)
        assertEquals("HK", RegionCatalog.normalizeCode(" hk "))
        assertEquals("OTHER", RegionCatalog.normalizeCode("other"))
        assertNull(RegionCatalog.normalizeCode("ZZ"))
    }

    @Test
    fun snapshotUsesRegionSelectionOnlyWhenRegionHasNodes() {
        val profiles = listOf(
            profile("hk-1", "香港 01"),
            profile("jp-1", "东京 01"),
        )
        val regionSelected = UiSnapshot(
            profiles = profiles,
            selectedProfileId = "hk-1",
            selectedRegionCode = "HK",
        )

        assertEquals("HK", regionSelected.selectedRegionGroup?.code)
        assertEquals("region:HK", regionSelected.selectedLineId)
        assertEquals("香港 · 自动选择", regionSelected.selectedLineName)

        val invalidRegion = regionSelected.copy(selectedRegionCode = "US")
        assertNull(invalidRegion.selectedRegionGroup)
        assertEquals("hk-1", invalidRegion.selectedLineId)
        assertEquals("香港 01", invalidRegion.selectedLineName)
    }

    private fun profile(id: String, name: String): ProxyProfile = ProxyProfile(
        id = id,
        name = name,
        type = ProxyType.SOCKS,
        host = "$id.example.com",
        port = 1080,
        outbound = """{"type":"socks","server":"$id.example.com","server_port":1080}""",
    )
}
