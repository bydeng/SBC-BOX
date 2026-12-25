package io.singbox.compose.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun preservesFavoriteWhenSubscriptionRotatesLinkParameters() {
        val group = SubscriptionGroup(
            id = "group-1",
            name = "机场",
            url = "https://example.com/sub",
        )
        val old = profile(
            id = "favorite-id",
            host = "edge.example.com",
            favorite = true,
            latency = 42,
            sourceUri = "vless://uuid@edge.example.com:443?token=old#Tokyo-01",
            name = "Tokyo 01",
        )
        val imported = profile(
            id = "new-id",
            host = "edge.example.com",
            sourceUri = "vless://uuid@edge.example.com:443?token=new#Tokyo-01",
            name = "Tokyo 01",
        )

        val merged = SubscriptionMerger.merge(
            currentProfiles = listOf(old),
            currentSubscriptions = listOf(group),
            importedProfiles = listOf(imported),
            draft = SubscriptionDraft(group.name, group.url),
            selectedProfileId = old.id,
            now = 1000,
        ).profiles.single()

        assertEquals("favorite-id", merged.id)
        assertTrue(merged.favorite)
        assertEquals(42, merged.latencyMs)
    }

    @Test
    fun removeDeletesSubscriptionProfilesAndKeepsUnrelatedSelection() {
        val groupA = SubscriptionGroup(id = "group-1", name = "A", url = "https://a.example/sub")
        val groupB = SubscriptionGroup(id = "group-2", name = "B", url = "https://b.example/sub")
        val selected = profile("b-1", "b.example.com", subscriptionId = groupB.id)
        val result = SubscriptionMerger.remove(
            currentProfiles = listOf(
                profile("a-1", "a1.example.com", subscriptionId = groupA.id),
                selected,
                profile("a-2", "a2.example.com", subscriptionId = groupA.id),
                profile("local", "local.example.com", subscriptionId = null),
            ),
            currentSubscriptions = listOf(groupA, groupB),
            subscriptionId = groupA.id,
            selectedProfileId = selected.id,
        )

        assertEquals(listOf("b-1", "local"), result.profiles.map { it.id })
        assertEquals(listOf(groupB), result.subscriptions)
        assertEquals("b-1", result.selectedProfileId)
    }

    @Test
    fun removeFallsBackToFirstRemainingProfileWhenSelectionWasDeleted() {
        val group = SubscriptionGroup(id = "group-1", name = "A", url = "https://a.example/sub")
        val local = profile("local", "local.example.com", subscriptionId = null)
        val result = SubscriptionMerger.remove(
            currentProfiles = listOf(
                profile("a-1", "a1.example.com"),
                local,
            ),
            currentSubscriptions = listOf(group),
            subscriptionId = group.id,
            selectedProfileId = "a-1",
        )

        assertEquals(listOf("local"), result.profiles.map { it.id })
        assertTrue(result.subscriptions.isEmpty())
        assertEquals("local", result.selectedProfileId)
    }

    @Test
    fun removeClearsSelectionWhenNoProfilesRemain() {
        val group = SubscriptionGroup(id = "group-1", name = "A", url = "https://a.example/sub")
        val result = SubscriptionMerger.remove(
            currentProfiles = listOf(profile("a-1", "a1.example.com")),
            currentSubscriptions = listOf(group),
            subscriptionId = group.id,
            selectedProfileId = "a-1",
        )

        assertTrue(result.profiles.isEmpty())
        assertTrue(result.subscriptions.isEmpty())
        assertNull(result.selectedProfileId)
    }

    private fun profile(
        id: String,
        host: String,
        favorite: Boolean = false,
        latency: Int? = null,
        sourceUri: String? = null,
        name: String = host,
        subscriptionId: String? = "group-1",
    ) = ProxyProfile(
        id = id,
        name = name,
        type = ProxyType.SOCKS,
        host = host,
        port = 1080,
        outbound = "{}",
        favorite = favorite,
        latencyMs = latency,
        sourceUri = sourceUri,
        subscriptionId = subscriptionId,
    )
}
