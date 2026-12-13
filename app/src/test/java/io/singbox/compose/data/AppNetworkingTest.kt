package io.singbox.compose.data

import io.singbox.compose.core.ConnectionStateBus
import java.net.URL
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNetworkingTest {
    @Test
    fun usesLocalProxyWhileConnected() {
        ConnectionStateBus.setConnected("Test")

        val connection = AppNetworking.openConnection(URL("https://api.github.com"))

        assertTrue(connection.usingProxy())
        connection.disconnect()
        ConnectionStateBus.setDisconnected()
    }

    @Test
    fun connectsDirectlyWhileDisconnected() {
        ConnectionStateBus.setDisconnected()

        val connection = AppNetworking.openConnection(URL("https://api.github.com"))

        assertFalse(connection.usingProxy())
        connection.disconnect()
    }

    @Test
    fun followsConfiguredMixedPort() {
        AppNetworking.setMixedProxyPort(7890)

        assertTrue(AppNetworking.currentMixedProxyPort() == 7890)

        AppNetworking.setMixedProxyPort(AppNetworking.DEFAULT_MIXED_PROXY_PORT)
    }
}
