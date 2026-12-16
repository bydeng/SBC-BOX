package io.singbox.compose.data

object RuleSources {
    const val META_RULES_COMMIT = "417f5fadc68c7655c32f026d2b11526437eb3799"
    const val QICHIYUHUB_RULE_COMMIT = "0ab739e77758cfafb8a146e7afcd99cb7e146dd7"

    private const val ROOT =
        "https://raw.githubusercontent.com/MetaCubeX/meta-rules-dat/$META_RULES_COMMIT"
    private const val QICHIYUHUB_ROOT =
        "https://raw.githubusercontent.com/qichiyuhub/rule/$QICHIYUHUB_RULE_COMMIT"

    val ads = url("geo/geosite/category-ads-all.srs")
    val chinaDomains = url("geo/geosite/cn.srs")
    val chinaIp = url("geo/geoip/cn.srs")
    val ai = url("geo/geosite/category-ai-!cn.srs")
    val bilibili = url("geo/geosite/bilibili.srs")
    val youtube = url("geo/geosite/youtube.srs")
    val telegram = url("geo/geoip/telegram.srs")
    val google = url("geo/geosite/google.srs")
    val github = url("geo/geosite/github.srs")
    val onedrive = url("geo/geosite/onedrive.srs")
    val microsoft = url("geo/geosite/microsoft.srs")
    val apple = url("geo/geosite/apple.srs")
    val telegramDomain = url("geo/geosite/telegram.srs")
    val steam = url("geo/geosite/steam.srs")
    val privateDomains = url("geo/geosite/private.srs")
    val microsoftCn = url("geo/geosite/microsoft@cn.srs")
    val appleCn = url("geo/geosite/apple@cn.srs")
    val steamCn = url("geo/geosite/steam@cn.srs")
    val geolocationNotCn = url("geo/geosite/geolocation-!cn.srs")
    val fakeIpFilterCn = "$QICHIYUHUB_ROOT/rules/fakeipfilter-cn.json"
    val fakeIpFilterNotCn = "$QICHIYUHUB_ROOT/rules/fakeipfilter-!cn.json"

    fun url(path: String): String = "$ROOT/${path.trimStart('/')}"
}
