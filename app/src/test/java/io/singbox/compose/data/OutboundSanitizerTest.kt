package io.singbox.compose.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutboundSanitizerTest {
    @Test
    fun rebuildsSupportedOutboundFromAllowedFieldsOnly() {
        val raw = JSONObject(
            """
            {
              "type": "vless",
              "tag": "Tokyo",
              "server": "example.com",
              "server_port": 443,
              "domain_strategy": "prefer_ipv4",
              "uuid": "00000000-0000-0000-0000-000000000000",
              "flow": "xtls-rprx-vision",
              "detour": "direct",
              "bind_interface": "wlan0",
              "tls": {
                "enabled": true,
                "server_name": "example.com",
                "certificate_path": "/data/data/io.singbox.compose/shared_prefs/singbox_compose.xml",
                "utls": { "enabled": true, "fingerprint": "chrome" },
                "reality": {
                  "enabled": true,
                  "public_key": "public-key",
                  "short_id": "01",
                  "private_key_path": "/secret"
                }
              },
              "transport": {
                "type": "ws",
                "path": "/ws",
                "headers": { "Host": "example.com" }
              }
            }
            """.trimIndent(),
        )

        val sanitized = OutboundSanitizer.sanitize(raw)
        val outbound = sanitized.outbound

        assertEquals(ProxyType.VLESS, sanitized.type)
        assertEquals("example.com", sanitized.host)
        assertEquals(443, sanitized.port)
        assertEquals("prefer_ipv4", sanitized.domainStrategy)
        assertFalse(outbound.has("domain_strategy"))
        assertEquals(
            "dns-bootstrap",
            outbound.getJSONObject("domain_resolver").getString("server"),
        )
        assertEquals(
            "prefer_ipv4",
            outbound.getJSONObject("domain_resolver").getString("strategy"),
        )
        assertEquals(
            "prefer_ipv4",
            OutboundSanitizer.sanitize(outbound).domainStrategy,
        )
        assertEquals("xtls-rprx-vision", outbound.getString("flow"))
        assertFalse(outbound.has("detour"))
        assertFalse(outbound.has("bind_interface"))
        val tls = outbound.getJSONObject("tls")
        assertFalse(tls.has("certificate_path"))
        assertEquals("chrome", tls.getJSONObject("utls").getString("fingerprint"))
        assertFalse(tls.getJSONObject("reality").has("private_key_path"))
        assertEquals("/ws", outbound.getJSONObject("transport").getString("path"))
    }

    @Test
    fun rejectsUnknownOrControlOutboundTypes() {
        val unknown = JSONObject(
            """{"type":"custom-control","server":"example.com","server_port":443}""",
        )
        val direct = JSONObject(
            """{"type":"direct","server":"example.com","server_port":443}""",
        )
        val removedWireGuard = JSONObject(
            """{"type":"wireguard","server":"example.com","server_port":51820,"private_key":"secret"}""",
        )

        assertTrue(runCatching { OutboundSanitizer.sanitize(unknown) }.isFailure)
        assertTrue(runCatching { OutboundSanitizer.sanitize(direct) }.isFailure)
        assertTrue(runCatching { OutboundSanitizer.sanitize(removedWireGuard) }.isFailure)
    }

    @Test
    fun stripsExternalPluginOptionsFromShadowsocks() {
        val raw = JSONObject(
            """
            {
              "type": "shadowsocks",
              "server": "example.com",
              "server_port": 8388,
              "method": "2022-blake3-aes-128-gcm",
              "password": "secret",
              "plugin": "../../payload",
              "plugin_opts": "anything"
            }
            """.trimIndent(),
        )

        val outbound = OutboundSanitizer.sanitize(raw).outbound

        assertEquals("secret", outbound.getString("password"))
        assertFalse(outbound.has("plugin"))
        assertFalse(outbound.has("plugin_opts"))
    }

    @Test
    fun keepsCurrentTuicOptionsAndDropsRemovedFields() {
        val raw = JSONObject(
            """
            {
              "type": "tuic",
              "server": "example.com",
              "server_port": 443,
              "uuid": "00000000-0000-0000-0000-000000000000",
              "password": "secret",
              "udp_over_stream": true,
              "zero_rtt_handshake": true,
              "reduce_rtt": true,
              "disable_sni": true,
              "tls": {
                "enabled": true,
                "disable_sni": true,
                "server_name": "example.com"
              }
            }
            """.trimIndent(),
        )

        val outbound = OutboundSanitizer.sanitize(raw).outbound

        assertTrue(outbound.getBoolean("udp_over_stream"))
        assertTrue(outbound.getBoolean("zero_rtt_handshake"))
        assertFalse(outbound.has("reduce_rtt"))
        assertFalse(outbound.has("disable_sni"))
        assertTrue(outbound.getJSONObject("tls").getBoolean("disable_sni"))
    }

    @Test
    fun cachedSanitizeReturnsIndependentMutableCopies() {
        val raw = """{"type":"socks","server":"cache.example.com","server_port":1080}"""
        val first = OutboundSanitizer.sanitizeCached(raw)
        first.outbound.put("tag", "first")
        val second = OutboundSanitizer.sanitizeCached(raw)

        assertFalse(second.outbound.has("tag"))
        assertEquals("socks", second.outbound.getString("type"))
        assertEquals(1080, second.outbound.getInt("server_port"))
    }
}
