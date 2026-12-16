package io.singbox.compose.ui

import io.singbox.compose.data.AppSettings
import io.singbox.compose.data.NodeSortOrder
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.ProxyType
import org.junit.Assert.assertEquals
import org.junit.Test

class NodeSortingTest {
    @Test
    fun defaultsToLatencySorting() {
        assertEquals(NodeSortOrder.LATENCY, AppSettings().nodeSortOrder)
    }

    @Test
    fun sortsLatencyAscendingWithUnmeasuredNodesLast() {
        val profiles = listOf(
            profile("slow", "Hong Kong C", 220),
            profile("unknown", "Japan Unknown"),
            profile("fast", "Japan Fast", 38),
            profile("same-b", "Hong Kong B", 100),
            profile("same-a", "Hong Kong A", 100),
        )

        val sorted = sortNodeProfiles(profiles, NodeSortOrder.LATENCY)

        assertEquals(
            listOf("fast", "same-a", "same-b", "slow", "unknown"),
            sorted.map { it.id },
        )
    }

    @Test
    fun sortsRegionInCatalogOrderThenByLatency() {
        val profiles = listOf(
            profile("us", "US West", 50),
            profile("unknown", "Moon Node", 20),
            profile("hk-slow", "Hong Kong 02", 120),
            profile("jp", "Tokyo 01", 70),
            profile("hk-fast", "香港 01", 80),
        )

        val sorted = sortNodeProfiles(profiles, NodeSortOrder.REGION)

        assertEquals(
            listOf("hk-fast", "hk-slow", "jp", "us", "unknown"),
            sorted.map { it.id },
        )
    }

    @Test
    fun sortsNamesCaseInsensitively() {
        val profiles = listOf(
            profile("zulu", "🇺🇸 Zulu", 20),
            profile("alpha", "alpha", 80),
            profile("beta", "Beta", 40),
        )

        val sorted = sortNodeProfiles(profiles, NodeSortOrder.NAME)

        assertEquals(
            listOf("alpha", "beta", "zulu"),
            sorted.map { it.id },
        )
    }

    private fun profile(
        id: String,
        name: String,
        latencyMs: Int? = null,
    ) = ProxyProfile(
        id = id,
        name = name,
        type = ProxyType.SOCKS,
        host = "$id.example.com",
        port = 1080,
        outbound = """{"type":"socks","server":"$id.example.com","server_port":1080}""",
        latencyMs = latencyMs,
    )
}
