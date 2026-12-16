package io.singbox.compose.core

import org.junit.Assert.assertFalse
import org.junit.Test

class AndroidLocalDnsResolverTest {
    @Test
    fun usesLookupPathInsteadOfBrokenRawResponsePath() {
        val resolver = AndroidLocalDnsResolver { null }
        assertFalse(resolver.raw())
    }
}
