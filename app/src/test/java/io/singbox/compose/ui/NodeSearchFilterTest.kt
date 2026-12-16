package io.singbox.compose.ui

import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.ProxyType
import org.junit.Assert.assertEquals
import org.junit.Test

class NodeSearchFilterTest {
    private val profiles = listOf(
        profile("hk-en-1", "Hong Kong | 01", ProxyType.TROJAN),
        profile("hk-cn-1", "香港 01 · IPLC", ProxyType.TROJAN),
        profile("hk-en-2", "Hong Kong | 02", ProxyType.TROJAN),
        profile("jp-1", "Tokyo | 01", ProxyType.HYSTERIA2),
        profile("sg-1", "Singapore | 01", ProxyType.TROJAN),
        profile("other", "Plus 专线", ProxyType.VLESS),
    )

    @Test
    fun regionAliasesReturnEveryNodeInThatRegion() {
        val expected = listOf("hk-en-1", "hk-cn-1", "hk-en-2")
        assertEquals(expected, ids("香港"))
        assertEquals(expected, ids("HK"))
        assertEquals(expected, ids("Hong Kong"))
        assertEquals(expected, ids("HKG"))
        assertEquals(expected, ids("xianggang"))
        assertEquals(listOf("jp-1"), ids("日本"))
        assertEquals(listOf("jp-1"), ids("JP"))
        assertEquals(listOf("jp-1"), ids("Japan"))
        assertEquals(listOf("sg-1"), ids("Singapore"))
        assertEquals(listOf("sg-1"), ids("SG"))
    }

    @Test
    fun regionAliasCanBeCombinedWithNodeNumberOrKeyword() {
        assertEquals(listOf("hk-en-1", "hk-cn-1"), ids("香港 01"))
        assertEquals(listOf("hk-en-1", "hk-cn-1"), ids("HK 01"))
        assertEquals(listOf("hk-en-2"), ids("HKG-02"))
        assertEquals(listOf("other"), ids("Plus 专线"))
    }

    private fun ids(query: String): List<String> =
        filterNodeSearchResults(profiles, query).map { it.id }

    private fun profile(id: String, name: String, type: ProxyType) = ProxyProfile(
        id = id,
        name = name,
        type = type,
        host = "$id.example.com",
        port = 443,
        outbound = "{}",
    )
}
