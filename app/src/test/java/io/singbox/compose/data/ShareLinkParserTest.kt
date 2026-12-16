package io.singbox.compose.data

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject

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

    @Test
    fun jsonSubscriptionCannotInjectUnlistedOutboundFields() {
        val profiles = ShareLinkParser.parseMany(
            """
            {
              "outbounds": [
                {"type":"direct","tag":"direct"},
                {
                  "type":"socks",
                  "tag":"Safe",
                  "server":"example.com",
                  "server_port":1080,
                  "detour":"direct",
                  "tls":{"enabled":true,"certificate_path":"/data/secret"}
                }
              ]
            }
            """.trimIndent(),
        )

        val outbound = JSONObject(profiles.single().outbound)
        assertFalse(outbound.has("detour"))
        assertFalse(outbound.has("tls"))
        assertEquals("proxy", outbound.getString("tag"))
    }

    @Test
    fun jsonSubscriptionMigratesLegacyDomainStrategy() {
        val profiles = ShareLinkParser.parseMany(
            """
            {
              "outbounds": [
                {
                  "type": "socks",
                  "tag": "Legacy",
                  "server": "example.com",
                  "server_port": 1080,
                  "domain_strategy": "ipv4_only"
                }
              ]
            }
            """.trimIndent(),
        )

        val outbound = JSONObject(profiles.single().outbound)
        assertFalse(outbound.has("domain_strategy"))
        assertEquals(
            "dns-bootstrap",
            outbound.getJSONObject("domain_resolver").getString("server"),
        )
        assertEquals(
            "ipv4_only",
            outbound.getJSONObject("domain_resolver").getString("strategy"),
        )
    }

    @Test
    fun parsesPlainHttpAndHttpsProxyLinksWithoutDroppingThemAsSubscriptions() {
        val profiles = ShareLinkParser.parseMany(
            listOf(
                "http://user:pass@proxy.example:8080#HTTP",
                "https://user:pass@secure-proxy.example#HTTPS",
            ).joinToString("\n"),
        )

        assertEquals(2, profiles.size)
        assertEquals(ProxyType.HTTP, profiles[0].type)
        assertEquals(8080, profiles[0].port)
        assertEquals(ProxyType.HTTP, profiles[1].type)
        assertEquals(443, profiles[1].port)
        assertTrue(ShareLinkParser.isHttpsProxyLink("https://user:pass@secure-proxy.example"))
        assertFalse(ShareLinkParser.isHttpsProxyLink("https://example.com/subscription/token"))
    }

    @Test
    fun preservesLiteralPlusCharactersInCredentialsAndNames() {
        val trojan = ShareLinkParser.parse(
            "trojan://p+word@example.com:443?security=tls&sni=example.com#A+B",
        )
        val trojanOutbound = JSONObject(trojan.outbound)

        assertEquals("p+word", trojanOutbound.getString("password"))
        assertEquals("A+B", trojan.name)

        val socks = ShareLinkParser.parse("socks://user:p%2Bword@example.com:1080#SOCKS")
        val socksOutbound = JSONObject(socks.outbound)
        assertEquals("p+word", socksOutbound.getString("password"))

        val percentLiteral = ShareLinkParser.parse(
            "trojan://p%252Bword@example.com:443?security=tls#Percent",
        )
        assertEquals(
            "p%2Bword",
            JSONObject(percentLiteral.outbound).getString("password"),
        )
    }
}
