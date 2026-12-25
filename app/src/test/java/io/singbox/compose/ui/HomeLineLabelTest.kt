package io.singbox.compose.ui

import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.ProxyType
import io.singbox.compose.data.SubscriptionGroup
import io.singbox.compose.data.UiSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeLineLabelTest {
    @Test
    fun manualProfileUsesOwningSubscriptionName() {
        val group = SubscriptionGroup(id = "sub-1", name = "常用机场", url = "https://a.example/sub")
        val snapshot = UiSnapshot(subscriptions = listOf(group))
        val profile = profile("p-1", subscriptionId = group.id)

        assertEquals("常用机场", currentLineSourceGroup(snapshot, profile))
    }

    @Test
    fun localProfileUsesLocalGroupAndIgnoresAggregateAllNodesGroup() {
        val snapshot = UiSnapshot(
            subscriptions = listOf(
                SubscriptionGroup(id = "all", name = "全部节点", url = "https://all.example/sub"),
            ),
        )
        val profile = profile("p-1", subscriptionId = null)

        assertEquals("本地节点", currentLineSourceGroup(snapshot, profile))
    }

    @Test
    fun missingSubscriptionFallsBackToLocalGroup() {
        val snapshot = UiSnapshot(subscriptions = emptyList())
        val profile = profile("p-1", subscriptionId = "missing")

        assertEquals("本地节点", currentLineSourceGroup(snapshot, profile))
    }

    private fun profile(id: String, subscriptionId: String?): ProxyProfile = ProxyProfile(
        id = id,
        name = "香港 01",
        type = ProxyType.SOCKS,
        host = "hk.example.com",
        port = 1080,
        outbound = "{}",
        subscriptionId = subscriptionId,
    )
}
