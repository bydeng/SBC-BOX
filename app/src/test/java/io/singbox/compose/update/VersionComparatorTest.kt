package io.singbox.compose.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {
    @Test
    fun comparesNumericSegments() {
        assertTrue(VersionComparator.isNewer("1.14.10", "1.14.9"))
        assertTrue(VersionComparator.isNewer("2.0", "1.99.99"))
        assertFalse(VersionComparator.isNewer("1.14.9", "1.14.9"))
        assertFalse(VersionComparator.isNewer("1.14.8", "1.14.9"))
    }

    @Test
    fun stripsReleasePrefixAndSuffix() {
        assertTrue(VersionComparator.isNewer("v1.14.9", "v1.14.8"))
        assertFalse(VersionComparator.isNewer("1.14.9-beta.1", "1.14.9"))
    }
}
