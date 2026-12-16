package io.singbox.compose.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ConnectionsStateTest {
    @Test
    fun resolvesCurrentNodeManualNodeAndDirectOutbound() {
        val profileNames = mapOf("node-us" to "洛杉矶 01")

        assertEquals(
            "新加坡 01",
            ConnectionLabels.nodeName(
                outbound = "proxy",
                chain = listOf("proxy"),
                activeNodeName = "新加坡 01",
                profileNamesByTag = profileNames,
            ),
        )
        assertEquals(
            "洛杉矶 01",
            ConnectionLabels.nodeName(
                outbound = "node-us",
                chain = listOf("node-us"),
                activeNodeName = "新加坡 01",
                profileNamesByTag = profileNames,
            ),
        )
        assertEquals(
            "直连",
            ConnectionLabels.nodeName(
                outbound = "direct",
                chain = emptyList(),
                activeNodeName = "新加坡 01",
                profileNamesByTag = profileNames,
            ),
        )
        assertEquals(
            "拦截",
            ConnectionLabels.nodeName(
                outbound = "block",
                chain = emptyList(),
                activeNodeName = "新加坡 01",
                profileNamesByTag = profileNames,
            ),
        )
    }

    @Test
    fun formatsConnectionTrafficBytes() {
        assertEquals("0 B", ConnectionLabels.formatBytes(0))
        assertEquals("512 B", ConnectionLabels.formatBytes(512))
        assertEquals("1.0 KB", ConnectionLabels.formatBytes(1024))
        assertEquals("1.5 MB", ConnectionLabels.formatBytes(1024L * 1024L * 3 / 2))
        assertEquals("2.0 GB", ConnectionLabels.formatBytes(2L * 1024L * 1024L * 1024L))
    }

    @Test
    fun snapshotGroupsActiveAndClosedTrafficSeparately() {
        val active = connection(
            id = "active",
            upload = 1200,
            download = 3400,
            connected = true,
        )
        val closed = connection(
            id = "closed",
            upload = 9000,
            download = 15000,
            connected = false,
        )
        val snapshot = ConnectionsSnapshot(listOf(active, closed))

        assertEquals(listOf(active), snapshot.activeConnections)
        assertEquals(listOf(closed), snapshot.closedConnections)
        assertEquals(1200L, snapshot.activeUploadBytes)
        assertEquals(3400L, snapshot.activeDownloadBytes)
    }

    @Test
    fun trackerMergesTrafficAndMovesClosedConnections() {
        val tracker = ConnectionEventTracker()
        tracker.upsert(connection("one", upload = 100, download = 200, connected = true))
        tracker.upsert(
            connection("one", upload = 80, download = 260, connected = true)
                .copy(createdAt = 99),
        )
        tracker.upsert(connection("two", upload = 10, download = 20, connected = true))

        var snapshot = tracker.snapshot()
        val merged = snapshot.first { it.id == "one" }
        assertEquals(100L, merged.uploadBytes)
        assertEquals(260L, merged.downloadBytes)
        assertEquals(20L, merged.createdAt)

        tracker.close(
            id = "one",
            closing = connection("one", upload = 120, download = 300, connected = false),
            closedAt = 500,
        )
        snapshot = tracker.snapshot()
        assertEquals(listOf("two"), snapshot.filter { it.connected }.map { it.id })
        val closed = snapshot.first { it.id == "one" }
        assertEquals(false, closed.connected)
        assertEquals(120L, closed.uploadBytes)
        assertEquals(300L, closed.downloadBytes)
        assertEquals(500L, closed.closedAt)

        tracker.resetActive()
        snapshot = tracker.snapshot()
        assertEquals(listOf("one"), snapshot.map { it.id })
        assertFalse(snapshot.single().connected)
    }

    @Test
    fun trackerKeepsOnlyTheNewestClosedConnections() {
        val tracker = ConnectionEventTracker(maxClosedConnections = 2)
        listOf("a", "b", "c").forEachIndexed { index, id ->
            tracker.upsert(connection(id, upload = 1, download = 1, connected = true))
            tracker.close(id, closedAt = (index + 1).toLong())
        }

        val closed = tracker.snapshot()
        assertEquals(listOf("c", "b"), closed.map { it.id })
    }

    private fun connection(
        id: String,
        upload: Long,
        download: Long,
        connected: Boolean,
    ): ConnectionInfo = ConnectionInfo(
        id = id,
        host = "$id.example.com",
        destination = "203.0.113.10:443",
        network = "tcp",
        protocol = "tls",
        nodeName = "新加坡 01",
        uploadBytes = upload,
        downloadBytes = download,
        createdAt = if (connected) 20 else 10,
        connected = connected,
        closedAt = if (connected) 0 else 30,
    )
}
