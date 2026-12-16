package io.singbox.compose.data

object RuleSources {
    const val META_RULES_COMMIT = "417f5fadc68c7655c32f026d2b11526437eb3799"

    private const val ROOT =
        "https://raw.githubusercontent.com/MetaCubeX/meta-rules-dat/$META_RULES_COMMIT"

    val ads = url("geo/geosite/category-ads-all.srs")
    val chinaDomains = url("geo/geosite/cn.srs")
    val chinaIp = url("geo/geoip/cn.srs")
    val ai = url("geo/geosite/category-ai-!cn.srs")
    val youtube = url("geo/geosite/youtube.srs")
    val telegram = url("geo/geoip/telegram.srs")

    fun url(path: String): String = "$ROOT/${path.trimStart('/')}"
}
