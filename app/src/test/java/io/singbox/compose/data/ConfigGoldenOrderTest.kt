package io.singbox.compose.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Structural baselines describe rule semantics and order without depending on
 * JSONObject key order or random Clash API port/secret values.
 */
class ConfigGoldenOrderTest {
    @Test
    fun defaultRulesAndDnsPreserveReviewedOrder() {
        val config = JSONObject(buildDeterministic())
        val route = config.getJSONObject("route")
        val dns = config.getJSONObject("dns")

        assertEquals(
            listOf(
                "sniff",
                "hijack-dns:port=53",
                "hijack-dns:protocol=dns",
                "reject:ipv6",
                "reject:ads",
                "direct:private-ip",
                "direct:local-domains",
                "direct:dns-private",
                "direct:218.1.244",
                "resolve:icmp",
                "direct:icmp",
                "direct:dns-ms-cn",
                "direct:szbdyd",
                "resolve:mixed-in",
                "reject:youtube-quic",
                "direct:custom-bilibili",
                "proxy:google-play",
                "proxy:dns-not-cn",
                "direct:cn-domain",
                "direct:cn-ip",
            ),
            route.getJSONArray("rules").objects().map(::routeRuleSignature),
        )
        assertEquals("proxy", route.getString("final"))

        assertEquals(
            listOf(
                "reject:HTTPS,SVCB",
                "route:dns-local:local-domains",
                "route:dns-remote:forced-remote",
                "route:dns-direct:szbdyd",
                "route:dns-direct:direct-rule-sets",
                "route:dns-remote:dns-fake-foreign",
                "evaluate:dns-remote",
                "route:dns-direct:cn-ip-response",
                "route:dns-fake:A,AAAA",
            ),
            dns.getJSONArray("rules").objects().map(::dnsRuleSignature),
        )
        assertEquals("dns-remote", dns.getString("final"))
    }

    @Test
    fun normalizedConfigIsStableAcrossBuilds() {
        val first = normalizeDynamic(JSONObject(buildDeterministic()))
        val second = normalizeDynamic(JSONObject(buildDeterministic()))

        assertEquals(canonical(first), canonical(second))
    }

    private fun buildDeterministic(): String = ConfigBuilder.buildWithRuntime(
        profile = profile(),
        routing = RoutingSettings(),
        customRules = listOf(
            CustomRouteRule(
                id = "builtin-bilibili",
                name = "哔哩哔哩",
                sourceUrl = RuleSources.bilibili,
                localPath = "files/builtin-bilibili.srs",
                format = RuleSetFormat.BINARY,
                targetProfileId = RouteTargetResolver.DIRECT_TARGET,
            ),
        ),
        runtimeValues = ConfigRuntimeValues(
            clashApiPort = 12345,
            clashApiSecret = "golden-secret",
        ),
    )

    private fun routeRuleSignature(rule: JSONObject): String {
        val tag = when (val raw = rule.opt("rule_set")) {
            is String -> raw
            is JSONArray -> raw.strings().singleOrNull()
            else -> null
        }
        tag?.let { tag ->
            if (tag == "ads") return "reject:ads"
            if (tag == "dns-private") return "direct:dns-private"
            if (tag == "dns-ms-cn") return "direct:dns-ms-cn"
            if (tag == "bilibili") return "direct:bilibili"
            if (tag == "custom-builtinbilibili") return "direct:custom-bilibili"
            if (tag == "cn-domain") return "direct:cn-domain"
            if (tag == "cn-ip") return "direct:cn-ip"
            if (tag == "dns-not-cn") return "proxy:dns-not-cn"
        }
        if (rule.optString("action") == "sniff") return "sniff"
        if (rule.optString("action") == "hijack-dns") {
            return if (rule.has("port")) "hijack-dns:port=53" else "hijack-dns:protocol=dns"
        }
        if (rule.optInt("ip_version") == 6) return "reject:ipv6"
        if (rule.optBoolean("ip_is_private")) return "direct:private-ip"
        if (rule.optJSONArray("domain_suffix")?.strings()?.contains("localhost") == true) {
            return "direct:local-domains"
        }
        if (rule.optJSONArray("ip_cidr")?.strings()?.contains("8.218.1.244/32") == true) {
            return "direct:218.1.244"
        }
        if (rule.optString("network") == "icmp") {
            return if (rule.optString("action") == "resolve") "resolve:icmp" else "direct:icmp"
        }
        if (rule.optJSONArray("domain_suffix")?.strings()?.contains("szbdyd.com") == true) {
            return "direct:szbdyd"
        }
        if (rule.optJSONArray("inbound")?.optString(0) == "mixed-in") {
            return "resolve:mixed-in"
        }
        if (rule.optString("type") == "logical") return "reject:youtube-quic"
        if (rule.optJSONArray("domain_suffix")?.strings()?.contains("gvt1.com") == true) {
            return "proxy:google-play"
        }
        return canonical(rule)
    }

    private fun dnsRuleSignature(rule: JSONObject): String {
        if (rule.optString("action") == "reject") {
            return "reject:${rule.getJSONArray("query_type").strings().joinToString(",")}"
        }
        if (rule.optString("action") == "evaluate") return "evaluate:${rule.optString("server")}"
        val server = rule.optString("server")
        if (rule.optBoolean("match_response")) return "route:$server:cn-ip-response"
        if (server == "dns-fake") {
            return "route:dns-fake:${rule.getJSONArray("query_type").strings().joinToString(",")}"
        }
        if (server == "dns-local") return "route:$server:local-domains"
        val suffixes = rule.optJSONArray("domain_suffix")?.strings().orEmpty()
        if ("browserleaks.com" in suffixes) return "route:$server:forced-remote"
        if ("szbdyd.com" in suffixes) return "route:$server:szbdyd"
        return when (val raw = rule.opt("rule_set")) {
            is String -> "route:$server:$raw"
            is JSONArray -> {
                val sets = raw.strings()
                if (sets.size > 1) "route:$server:direct-rule-sets"
                else "route:$server:${sets.joinToString(",")}"
            }
            else -> "route:$server:"
        }
    }

    private fun normalizeDynamic(config: JSONObject): JSONObject {
        val copy = JSONObject(config.toString())
        copy.getJSONObject("experimental")
            .getJSONObject("clash_api")
            .apply {
                put("external_controller", "127.0.0.1:<port>")
                put("secret", "<secret>")
            }
        return copy
    }

    private fun canonical(value: Any?): String = when (value) {
        is JSONObject -> value.keys().asSequence()
            .toList()
            .sorted()
            .joinToString(prefix = "{", postfix = "}") { key ->
                "${JSONObject.quote(key)}:${canonical(value.opt(key))}"
            }
        is JSONArray -> (0 until value.length())
            .joinToString(prefix = "[", postfix = "]") { index ->
                canonical(value.opt(index))
            }
        is String -> JSONObject.quote(value)
        else -> value?.toString() ?: "null"
    }

    private fun profile() = ProxyProfile(
        id = "golden-node",
        name = "Golden",
        type = ProxyType.SOCKS,
        host = "example.com",
        port = 1080,
        outbound = """{"type":"socks","server":"example.com","server_port":1080}""",
    )

    private fun JSONArray.objects(): List<JSONObject> =
        (0 until length()).map { index -> getJSONObject(index) }

    private fun JSONArray.strings(): List<String> =
        (0 until length()).map { index -> getString(index) }
}
