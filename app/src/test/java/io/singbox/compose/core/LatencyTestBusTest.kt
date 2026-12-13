package io.singbox.compose.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LatencyTestBusTest {
    @Test
    fun recordsPerNodeErrorsAndCompletes() {
        LatencyTestBus.start(listOf("ok", "failed"))

        LatencyTestBus.update("ok", 42)
        LatencyTestBus.failNode("failed", "i/o timeout")

        val state = LatencyTestBus.state.value
        assertEquals(42, state.results["ok"])
        assertEquals("超时", state.errors["failed"])
        assertTrue(state.errors.isNotEmpty())
        assertFalse(state.running)
    }
}
