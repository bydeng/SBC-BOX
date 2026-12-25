package io.singbox.compose.data

import io.singbox.compose.core.ConnectionStateBus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnlockTestServiceTest {
    @After
    fun resetConnectionState() {
        ConnectionStateBus.setDisconnected()
    }

    @Test
    fun exposesMhBoxUnlockCatalog() {
        val services = UnlockService.entries
        assertEquals(13, services.size)
        assertEquals(13, services.map { it.id }.distinct().size)
        val names = services.map { it.displayName }
        assertTrue("ChatGPT Web" in names)
        assertTrue("Claude" in names)
        assertTrue("Gemini" in names)
        assertTrue("Muse AI" in names)
        assertTrue("Bahamut Anime" in names)
        assertTrue("哔哩哔哩大陆" in names)
        assertTrue("哔哩哔哩港澳台" in names)
        assertTrue("YouTube Premium" in names)
        assertTrue("Netflix" in names)
        assertTrue("Disney+" in names)
        assertTrue("Prime Video" in names)
        assertTrue("Spotify" in names)
        assertTrue("TikTok" in names)
    }

    @Test
    fun refusesToCheckWithoutActiveVpn() = runBlocking {
        ConnectionStateBus.setDisconnected()
        val result = UnlockTestService.check(UnlockService.NETFLIX)
        assertEquals(UnlockState.FAILED, result.state)
        assertEquals("请先连接", result.note)
    }

    @Test
    fun normalizesAndMapsRegionCodes() {
        assertEquals("USA", normalizeRegionCode(" usa "))
        assertEquals("US", unlockRegionAlpha2("usa"))
        assertEquals("JP", unlockRegionAlpha2("jpn"))
        assertEquals("HK", unlockRegionAlpha2("HKG"))
        assertEquals("CN", unlockRegionAlpha2("CHN"))
        assertNull(normalizeRegionCode("not-a-code"))
        assertNull(unlockRegionAlpha2("ZZZ"))
    }

    @Test
    fun sessionCountsGroupResultStates() {
        val results = listOf(
            UnlockTestResult(UnlockService.NETFLIX, UnlockState.YES),
            UnlockTestResult(UnlockService.DISNEY_PLUS, UnlockState.RISKY),
            UnlockTestResult(UnlockService.CLAUDE, UnlockState.SOON),
            UnlockTestResult(UnlockService.GEMINI, UnlockState.NO),
            UnlockTestResult(UnlockService.SPOTIFY, UnlockState.FAILED),
            UnlockTestResult(UnlockService.TIKTOK, UnlockState.PENDING),
        ).associateBy(UnlockTestResult::service)
        val state = UnlockSessionState(
            routeKey = "route",
            results = results,
            testing = setOf(UnlockService.BAHAMUT_ANIME),
        )
        assertEquals(1, state.supportedCount)
        assertEquals(2, state.ambiguousCount)
        assertEquals(2, state.unsupportedCount)
        assertTrue(state.isBusy)
        assertTrue(state.isTesting(UnlockService.BAHAMUT_ANIME))
        assertEquals(UnlockState.PENDING, state.resultOf(UnlockService.YOUTUBE_PREMIUM).state)
    }
}
