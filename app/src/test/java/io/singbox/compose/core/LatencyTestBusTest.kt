package io.singbox.compose.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class LatencyTestBusTest {
    @Test
    fun recordsPerNodeErrorsAndCompletes() {
        val runId = LatencyTestBus.start(listOf("ok", "failed"))

        LatencyTestBus.update(runId, "ok", 42)
        LatencyTestBus.failNode(runId, "failed", "i/o timeout")

        val state = LatencyTestBus.state.value
        assertEquals(42, state.results["ok"])
        assertEquals("超时", state.errors["failed"])
        assertTrue(state.errors.isNotEmpty())
        assertFalse(state.running)
    }

    @Test
    fun ignoresResultsFromPreviousRunsAndUnknownNodes() {
        val firstRun = LatencyTestBus.start(listOf("old"))
        val secondRun = LatencyTestBus.start(listOf("current"))

        LatencyTestBus.update(firstRun, "old", 30)
        LatencyTestBus.failNode(firstRun, "current", "timeout")
        LatencyTestBus.update(secondRun, "unknown", 10)

        val state = LatencyTestBus.state.value
        assertTrue(state.results.isEmpty())
        assertTrue(state.errors.isEmpty())
        assertTrue(state.running)
        assertEquals("current", state.expectedProfileIds.single())
    }

    @Test
    fun concurrentResultsAreNotLost() {
        val ids = (1..200).map { "node-$it" }
        val runId = LatencyTestBus.start(ids)
        val workerCount = 16
        val ready = CountDownLatch(workerCount)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(workerCount)
        ids.forEachIndexed { index, id ->
            pool.execute {
                ready.countDown()
                start.await()
                LatencyTestBus.update(runId, id, index + 1)
            }
        }
        try {
            assertTrue(ready.await(5, TimeUnit.SECONDS))
            start.countDown()
            pool.shutdown()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        } finally {
            start.countDown()
            pool.shutdownNow()
        }

        val state = LatencyTestBus.state.value
        assertEquals(ids.size, state.results.size)
        assertTrue(state.errors.isEmpty())
        assertFalse(state.running)
    }
}
