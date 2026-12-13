package io.singbox.compose.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionMergerTest {
    @Test
    fun removesStaleSubscriptionNodesAndPreservesMetadata() {
        val old = profile("old-id", "old.example.com", favorite = true, latency = 88)
        val stale = profile("stale-id", "stale.example.com")
        val group = SubscriptionGroup(
            id = "group-1",
            name = "Old",
            url = "https://example.com/sub",
        )
        val imported = profile("new-id", "old.example.com")

        val result = SubscriptionMerger.merge(
            currentProfiles = listOf(old, stale),
            currentSubscriptions = listOf(group),
            importedProfiles = listOf(imported),
            draft = SubscriptionDraft("New", group.url),
            selectedProfileId = old.id,
            now = 1000,
        )

        assertEquals(1, result.profiles.size)
        val merged = result.profiles.single()
        assertEquals("old-id", merged.id)
        assertTrue(merged.favorite)
        assertEquals(88, merged.latencyMs)
        assertEquals("group-1", merged.subscriptionId)
        assertTrue(result.profiles.none { it.host == "stale.example.com" })
        assertEquals("New", result.subscription.name)
    }

    private fun profile(
        id: String,
        host: String,
        favorite: Boolean = false,
        latency: Int? = null,
    ) = ProxyProfile(
        id = id,
        name = host,
        type = ProxyType.SOCKS,
        host = host,
        port = 1080,
        outbound = "{}",
        favorite = favorite,
        latencyMs = latency,
        subscriptionId = "group-1",
    )
}
