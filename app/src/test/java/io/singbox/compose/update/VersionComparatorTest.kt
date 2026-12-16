package io.singbox.compose.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {
    @Test
    fun comparesNumericSegments() {
        assertTrue(VersionComparator.isNewer("1.14.10", "1.14.9"))
        assertTrue(VersionComparator.isNewer("2.0", "1.99.99"))
        assertTrue(VersionComparator.isNewer("0.1.63", "0.1.50"))
        assertFalse(VersionComparator.isNewer("1.14.9", "1.14.9"))
        assertFalse(VersionComparator.isNewer("1.14.8", "1.14.9"))
    }

    @Test
    fun ordersSkippedVersionsAndSelectsNewest() {
        val versions = listOf("0.1.58", "0.1.63", "0.1.60", "0.1.62")

        val newest = versions.maxWithOrNull { first, second ->
            VersionComparator.compare(first, second)
        }

        org.junit.Assert.assertEquals("0.1.63", newest)
        assertTrue(VersionComparator.compare("0.1.63", "0.1.62") > 0)
    }

    @Test
    fun stripsReleasePrefixAndSuffix() {
        assertTrue(VersionComparator.isNewer("v1.14.9", "v1.14.8"))
        assertFalse(VersionComparator.isNewer("1.14.9-beta.1", "1.14.9"))
    }
}
