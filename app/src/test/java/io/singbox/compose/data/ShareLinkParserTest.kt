package io.singbox.compose.data

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareLinkParserTest {
    @Test
    fun parsesVlessLink() {
        val profile = ShareLinkParser.parse(
            "vless://00000000-0000-0000-0000-000000000000@example.com:443" +
                "?security=tls&sni=example.com#Tokyo",
        )
        assertEquals(ProxyType.VLESS, profile.type)
        assertEquals("Tokyo", profile.name)
        assertEquals("example.com", profile.host)
        assertEquals(443, profile.port)
        assertTrue(profile.outbound.contains("\"tls\""))
    }

    @Test
    fun keepsSupportedNodesWhenSubscriptionContainsUnsupportedProtocol() {
        val content = listOf(
            "ssr://unsupported",
            "trojan://password@example.com:443#Valid",
        ).joinToString("\n")
        val encoded = Base64.getEncoder().encodeToString(content.toByteArray())

        val profiles = ShareLinkParser.parseMany(encoded)

        assertEquals(1, profiles.size)
        assertEquals("Valid", profiles.single().name)
    }
}
