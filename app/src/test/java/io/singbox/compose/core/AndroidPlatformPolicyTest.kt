package io.singbox.compose.core

import org.junit.Assert.assertEquals
import org.junit.Test

class AndroidPlatformPolicyTest {
    @Test
    fun vpnAllowedPackagesNeverIncludeSelfOrBlankEntries() {
        assertEquals(
            listOf("com.example.a", "com.example.b"),
            resolveVpnAllowedPackages(
                listOf("com.example.a", "io.singbox.compose", " ", "com.example.b", "com.example.a"),
                "io.singbox.compose",
            ),
        )
        assertEquals(
            emptyList<String>(),
            resolveVpnAllowedPackages(listOf("io.singbox.compose"), "io.singbox.compose"),
        )
    }

    @Test
    fun vpnDisallowedPackagesNeverExcludeSelfOrBlankEntries() {
        assertEquals(
            listOf("com.example.a", "com.example.b"),
            resolveVpnDisallowedPackages(
                listOf("com.example.a", "io.singbox.compose", " ", "com.example.b", "com.example.a"),
                "io.singbox.compose",
            ),
        )
        assertEquals(
            emptyList<String>(),
            resolveVpnDisallowedPackages(listOf("io.singbox.compose"), "io.singbox.compose"),
        )
    }
}
