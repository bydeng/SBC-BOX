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
        assertEquals(2, state.totalCount)
        assertEquals(2, state.completedCount)
        assertEquals(1, state.successCount)
        assertEquals(1, state.failedCount)
        assertEquals(1f, state.progress)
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
        assertEquals(ids.size, state.completedCount)
        assertEquals(1f, state.progress)
    }

    @Test
    fun reportsLiveProgressWhileNodesAreStillPending() {
        val runId = LatencyTestBus.start(listOf("fast", "slow", "down"))

        LatencyTestBus.update(runId, "fast", 35)
        var state = LatencyTestBus.state.value
        assertEquals(1, state.completedCount)
        assertEquals(3, state.totalCount)
        assertEquals(1, state.successCount)
        assertEquals(0, state.failedCount)
        assertTrue(state.running)

        LatencyTestBus.failNode(runId, "down", "deadline exceeded")
        state = LatencyTestBus.state.value
        assertEquals(2, state.completedCount)
        assertEquals(1, state.failedCount)
        assertEquals(2f / 3f, state.progress, 0.0001f)
        assertTrue(state.running)
    }

    @Test
    fun batchedResultsPublishOnceAndPreserveSuccessAndErrors() {
        val runId = LatencyTestBus.start(listOf("fast", "slow", "down"))

        LatencyTestBus.updateBatch(
            runId = runId,
            results = mapOf("fast" to 35, "slow" to 120),
            errors = mapOf("down" to "i/o timeout"),
        )

        val state = LatencyTestBus.state.value
        assertEquals(35, state.results["fast"])
        assertEquals(120, state.results["slow"])
        assertEquals("超时", state.errors["down"])
        assertEquals(3, state.completedCount)
        assertEquals(2, state.successCount)
        assertEquals(1, state.failedCount)
        assertFalse(state.running)
    }
}
