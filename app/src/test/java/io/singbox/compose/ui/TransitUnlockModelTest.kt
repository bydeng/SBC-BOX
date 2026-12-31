package io.singbox.compose.ui

import io.singbox.compose.data.UnlockService
import io.singbox.compose.data.UnlockSessionState
import io.singbox.compose.data.UnlockState
import io.singbox.compose.data.UnlockTestResult
import io.singbox.compose.ui.transit.transitUnlockGroups
import io.singbox.compose.ui.transit.transitUnlockRightText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransitUnlockModelTest {
    @Test
    fun busySessionKeepsOriginalServiceOrderInOneGroup() {
        val state = UnlockSessionState(
            routeKey = "k",
            running = true,
            testing = UnlockService.entries.toSet(),
        )
        val groups = transitUnlockGroups(state)
        assertEquals(1, groups.size)
        assertEquals("", groups[0].first)
        assertEquals(UnlockService.entries.toList(), groups[0].second)
    }

    @Test
    fun completedSessionGroupsByResultAndHidesEmptyGroups() {
        val state = UnlockSessionState(
            routeKey = "k",
            results = mapOf(
                UnlockService.NETFLIX to result(UnlockService.NETFLIX, UnlockState.YES, region = "JP"),
                UnlockService.BILIBILI_MAINLAND to result(UnlockService.BILIBILI_MAINLAND, UnlockState.NO, note = "地区不符"),
                UnlockService.DISNEY_PLUS to result(UnlockService.DISNEY_PLUS, UnlockState.SOON),
                UnlockService.SPOTIFY to result(UnlockService.SPOTIFY, UnlockState.FAILED, note = "超时"),
            ),
        )
        val groups = transitUnlockGroups(state).toMap()
        assertEquals(listOf("可用", "存疑", "不可用", "待检测"), groups.keys.toList())
        assertEquals(listOf(UnlockService.NETFLIX), groups["可用"])
        assertEquals(listOf(UnlockService.DISNEY_PLUS), groups["存疑"])
        assertEquals(listOf(UnlockService.BILIBILI_MAINLAND, UnlockService.SPOTIFY), groups["不可用"])
        val pending = groups.getValue("待检测")
        assertEquals(UnlockService.entries.size - 4, pending.size)
        assertTrue(UnlockService.CHATGPT_WEB in pending)
    }

    @Test
    fun untestedSessionOnlyShowsPendingGroup() {
        val groups = transitUnlockGroups(UnlockSessionState(routeKey = "k"))
        assertEquals(listOf("待检测" to UnlockService.entries.toList()), groups)
    }

    @Test
    fun rightTextPrefersNoteForUnavailableAndRegionOtherwise() {
        val yes = UnlockTestResult(UnlockService.NETFLIX, UnlockState.YES, region = "JP")
        assertEquals("日本", transitUnlockRightText(yes, UnlockState.YES))
        val noNote = UnlockTestResult(
            UnlockService.BILIBILI_MAINLAND,
            UnlockState.NO,
            region = "HK",
            note = "地区不符",
        )
        assertEquals("地区不符", transitUnlockRightText(noNote, UnlockState.NO))
        val noRegionOnly = UnlockTestResult(
            UnlockService.BILIBILI_MAINLAND,
            UnlockState.NO,
            region = "HK",
            note = "不支持",
        )
        assertEquals("香港", transitUnlockRightText(noRegionOnly, UnlockState.NO))
        val risky = UnlockTestResult(UnlockService.DISNEY_PLUS, UnlockState.RISKY)
        assertEquals("存疑", transitUnlockRightText(risky, UnlockState.RISKY))
        val pending = UnlockTestResult(UnlockService.SPOTIFY, UnlockState.PENDING)
        assertEquals("待检测", transitUnlockRightText(pending, UnlockState.PENDING))
    }

    private fun result(
        service: UnlockService,
        state: UnlockState,
        region: String? = null,
        note: String? = null,
    ): UnlockTestResult = UnlockTestResult(
        service = service,
        state = state,
        region = region,
        note = note,
        checkedAt = 1L,
    )
}
