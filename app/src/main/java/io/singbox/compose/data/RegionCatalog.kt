package io.singbox.compose.data

const val OTHER_REGION_CODE = "OTHER"
const val OTHER_REGION_NAME = "其他"

data class RegionInfo(
    val code: String,
    val displayName: String,
    val aliases: List<String>,
)

data class RegionGroup(
    val code: String,
    val displayName: String,
    val profiles: List<ProxyProfile>,
)

object RegionCatalog {
    val regions: List<RegionInfo> = listOf(
        region("HK", "香港", "香港", "港", "中国香港", "中國香港", "hong kong", "hongkong", "hkg", "xianggang"),
        region("MO", "澳门", "澳门", "澳門", "中国澳门", "中國澳門", "macao", "macau", "mo"),
        region("TW", "台湾", "台湾", "台灣", "台北", "臺北", "taiwan", "taipei", "twn", "tpe", "tw"),
        region("CN", "中国大陆", "中国", "中國", "中国大陆", "中國大陸", "大陆", "大陸", "中国内地", "中國內地", "中华人民共和国", "中華人民共和國", "china", "mainland china", "mainland", "prc", "cn", "chn", "beijing", "shanghai", "guangzhou", "shenzhen", "北京", "上海", "广州", "廣州", "深圳"),
        region("JP", "日本", "日本", "东京", "東京", "大阪", "japan", "nippon", "nihon", "tokyo", "osaka", "jpn", "jp", "nrt", "hnd", "kix", "dongjing", "daban"),
        region("SG", "新加坡", "新加坡", "狮城", "singapore", "sgp", "sg", "sin", "changi", "xinjiapo"),
        region("KR", "韩国", "韩国", "韓國", "首尔", "korea", "south korea", "seoul", "kor", "kr", "icn", "hanguo", "shouer"),
        region("US", "美国", "美国", "美國", "洛杉矶", "旧金山", "圣何塞", "西雅图", "纽约", "芝加哥", "united states", "usa", "america", "los angeles", "san francisco", "san jose", "seattle", "new york", "chicago", "dallas", "lax", "sfo", "sjc", "sea", "jfk", "ord", "dfw", "meiguo"),
        region("CA", "加拿大", "加拿大", "多伦多", "温哥华", "蒙特利尔", "canada", "toronto", "vancouver", "montreal", "can", "ca", "yyz", "yvr", "jianada"),
        region("GB", "英国", "英国", "英國", "伦敦", "united kingdom", "britain", "england", "london", "uk", "gb", "gbr", "lhr", "manchester", "yingguo", "lundun"),
        region("DE", "德国", "德国", "德國", "法兰克福", "柏林", "慕尼黑", "germany", "deutschland", "frankfurt", "berlin", "munich", "de", "deu", "fra", "muc", "deguo"),
        region("FR", "法国", "法国", "法國", "巴黎", "马赛", "france", "paris", "marseille", "fr", "fra", "cdg", "faguo", "bali"),
        region("NL", "荷兰", "荷兰", "荷蘭", "尼德兰", "尼德蘭", "阿姆斯特丹", "鹿特丹", "海牙", "netherlands", "holland", "nederland", "amsterdam", "rotterdam", "nl", "nld", "ams", "helan"),
        region("AU", "澳大利亚", "澳大利亚", "澳洲", "悉尼", "墨尔本", "australia", "sydney", "melbourne", "au", "aus", "syd", "mel", "aodaliya"),
        region("NZ", "新西兰", "新西兰", "紐西蘭", "奥克兰", "new zealand", "auckland", "nz", "nzl", "akl", "xinxilan"),
        region("IN", "印度", "印度", "孟买", "新德里", "india", "mumbai", "delhi", "new delhi", "in", "ind", "yindu"),
        region("MY", "马来西亚", "马来西亚", "馬來西亞", "吉隆坡", "malaysia", "kuala lumpur", "my", "mys", "kul", "malaixiya"),
        region("TH", "泰国", "泰国", "泰國", "曼谷", "thailand", "bangkok", "th", "tha", "bkk", "taiguo"),
        region("VN", "越南", "越南", "胡志明", "河内", "vietnam", "viet nam", "ho chi minh", "hanoi", "vn", "vnm", "sgn", "han", "yuenan"),
        region("PH", "菲律宾", "菲律宾", "菲律賓", "马尼拉", "philippines", "manila", "ph", "phl", "mnl", "feilvbin"),
        region("ID", "印度尼西亚", "印度尼西亚", "印尼", "雅加达", "泗水", "indonesia", "jakarta", "surabaya", "id", "idn", "cgk", "yindunixiya", "yinni"),
        region("ES", "西班牙", "西班牙", "马德里", "巴塞罗那", "spain", "madrid", "barcelona", "es", "esp", "xibanya"),
        region("PL", "波兰", "波兰", "波蘭", "华沙", "poland", "warsaw", "pl", "pol", "bolan"),
        region("RU", "俄罗斯", "俄罗斯", "俄羅斯", "莫斯科", "russia", "moscow", "ru", "rus", "dme", "svo", "eluosi"),
        region("TR", "土耳其", "土耳其", "伊斯坦布尔", "turkey", "turkiye", "istanbul", "tr", "tur", "ist", "tuerqi"),
        region("BR", "巴西", "巴西", "圣保罗", "里约", "brazil", "brasil", "sao paulo", "rio", "br", "bra", "gru", "baxi"),
        region("AR", "阿根廷", "阿根廷", "布宜诺斯艾利斯", "argentina", "buenos aires", "ar", "arg", "agenting"),
        region("CL", "智利", "智利", "圣地亚哥", "chile", "santiago", "cl", "chl", "zhili"),
        region("CO", "哥伦比亚", "哥伦比亚", "波哥大", "colombia", "bogota", "co", "col", "gelunbiya"),
        region("PE", "秘鲁", "秘鲁", "利马", "peru", "lima", "pe", "per", "bilu"),
        region("UY", "乌拉圭", "乌拉圭", "蒙得维的亚", "uruguay", "montevideo", "uy", "ury", "wulagui"),
        region("MX", "墨西哥", "墨西哥", "墨西哥城", "mexico", "mexico city", "mx", "mex", "moxige"),
        region("IT", "意大利", "意大利", "義大利", "义大利", "米兰", "米蘭", "罗马", "羅馬", "威尼斯", "佛罗伦萨", "佛羅倫薩", "都灵", "都靈", "italy", "italia", "italian", "milan", "milano", "rome", "roma", "venice", "venezia", "turin", "torino", "ita", "mil", "fco", "mxp", "yidali"),
        region("CH", "瑞士", "瑞士", "苏黎世", "日内瓦", "switzerland", "zurich", "geneva", "ch", "che", "zrh", "gva", "ruishi"),
        region("SE", "瑞典", "瑞典", "斯德哥尔摩", "sweden", "stockholm", "se", "swe", "arn", "ruidian"),
        region("FI", "芬兰", "芬兰", "芬蘭", "赫尔辛基", "finland", "helsinki", "fi", "fin", "hel", "fenlan"),
        region("NO", "挪威", "挪威", "奥斯陆", "norway", "norge", "oslo", "nor", "osl", "nuowei"),
        region("DK", "丹麦", "丹麦", "丹麥", "哥本哈根", "denmark", "danmark", "copenhagen", "dk", "dnk", "cph", "danmai"),
        region("IE", "爱尔兰", "爱尔兰", "愛爾蘭", "都柏林", "ireland", "dublin", "ie", "irl", "dub", "aierlan"),
        region("IS", "冰岛", "冰岛", "冰島", "雷克雅未克", "iceland", "reykjavik", "isl", "rey", "bingdao"),
        region("AT", "奥地利", "奥地利", "奧地利", "维也纳", "austria", "vienna", "aut", "vie", "aodili"),
        region("BE", "比利时", "比利时", "比利時", "布鲁塞尔", "belgium", "brussels", "bel", "bru", "bilishi"),
        region("PT", "葡萄牙", "葡萄牙", "里斯本", "portugal", "lisbon", "pt", "prt", "lis", "putaoya"),
        region("GR", "希腊", "希腊", "希臘", "雅典", "greece", "athens", "gr", "grc", "ath", "xila"),
        region("CZ", "捷克", "捷克", "布拉格", "czechia", "czech republic", "prague", "cz", "cze", "prg", "jieke"),
        region("HU", "匈牙利", "匈牙利", "布达佩斯", "hungary", "budapest", "hu", "hun", "bud", "xiongyali"),
        region("RO", "罗马尼亚", "罗马尼亚", "布加勒斯特", "romania", "bucharest", "ro", "rou", "otp", "luomaniya"),
        region("BG", "保加利亚", "保加利亚", "索非亚", "bulgaria", "sofia", "bg", "bgr", "sof", "baojialiya"),
        region("RS", "塞尔维亚", "塞尔维亚", "贝尔格莱德", "serbia", "belgrade", "rs", "srb", "beg", "saierweiya"),
        region("HR", "克罗地亚", "克罗地亚", "萨格勒布", "croatia", "zagreb", "hr", "hrv", "zag", "keluodiya"),
        region("LU", "卢森堡", "卢森堡", "luxembourg", "lu", "lux", "luxembourg city", "lusenbao"),
        region("CY", "塞浦路斯", "塞浦路斯", "cyprus", "nicosia", "cy", "cyp", "saipulusi"),
        region("UA", "乌克兰", "乌克兰", "烏克蘭", "基辅", "ukraine", "kyiv", "kiev", "ua", "ukr", "kbp", "wukelan"),
        region("KZ", "哈萨克斯坦", "哈萨克斯坦", "阿拉木图", "kazakhstan", "almaty", "kz", "kaz", "ala", "hasakesitan"),
        region("PK", "巴基斯坦", "巴基斯坦", "伊斯兰堡", "pakistan", "islamabad", "pk", "pak", "isb", "bajisitan"),
        region("BD", "孟加拉国", "孟加拉国", "孟加拉", "达卡", "bangladesh", "dhaka", "bd", "bgd", "dac", "mengjiala"),
        region("LK", "斯里兰卡", "斯里兰卡", "科伦坡", "sri lanka", "colombo", "lk", "lka", "cmb", "sililanka"),
        region("NP", "尼泊尔", "尼泊尔", "加德满都", "nepal", "kathmandu", "np", "npl", "ktm", "niboer"),
        region("KH", "柬埔寨", "柬埔寨", "金边", "cambodia", "phnom penh", "kh", "khm", "pnh", "jianpuzhai"),
        region("LA", "老挝", "老挝", "万象", "laos", "vientiane", "la", "lao", "vte", "laowo"),
        region("MM", "缅甸", "缅甸", "仰光", "myanmar", "burma", "yangon", "mm", "mmr", "rgn", "miandian"),
        region("MN", "蒙古", "蒙古", "蒙古国", "乌兰巴托", "mongolia", "ulaanbaatar", "mn", "mng", "uln", "menggu"),
        region("AE", "阿联酋", "阿联酋", "迪拜", "阿布扎比", "united arab emirates", "uae", "dubai", "abu dhabi", "ae", "are", "dxb", "auh", "alianqiu"),
        region("SA", "沙特阿拉伯", "沙特", "沙特阿拉伯", "利雅得", "saudi arabia", "riyadh", "sa", "sau", "ruh", "shate"),
        region("IL", "以色列", "以色列", "特拉维夫", "israel", "tel aviv", "il", "isr", "tlv", "yiselie"),
        region("EG", "埃及", "埃及", "开罗", "egypt", "cairo", "eg", "egy", "cai", "aiji"),
        region("ZA", "南非", "南非", "约翰内斯堡", "south africa", "johannesburg", "za", "zaf", "jnb", "nanfei"),
        region("MA", "摩洛哥", "摩洛哥", "卡萨布兰卡", "morocco", "casablanca", "ma", "mar", "cmn", "moluoge"),
        region("KE", "肯尼亚", "肯尼亚", "内罗毕", "kenya", "nairobi", "ke", "ken", "nbo", "kenniya"),
        region("NG", "尼日利亚", "尼日利亚", "拉各斯", "nigeria", "lagos", "ng", "nga", "los", "niriliya"),
        region("QA", "卡塔尔", "卡塔尔", "多哈", "qatar", "doha", "qa", "qat", "doh", "kataer"),
        region("KW", "科威特", "科威特", "kuwait", "kw", "kwt", "kwi", "keweite"),
        region("JO", "约旦", "约旦", "安曼", "jordan", "amman", "jo", "jor", "amm", "yuedan"),
        region("LB", "黎巴嫩", "黎巴嫩", "贝鲁特", "lebanon", "beirut", "lb", "lbn", "bey", "linanen"),
        region("IR", "伊朗", "伊朗", "德黑兰", "iran", "tehran", "ir", "irn", "ika", "yilang"),
    )

    private val byCode = regions.associateBy { it.code }

    fun normalizeCode(value: String?): String? {
        val normalized = value?.trim()?.uppercase().orEmpty()
        if (normalized == OTHER_REGION_CODE) return OTHER_REGION_CODE
        return normalized.takeIf { it in byCode }
    }

    fun regionGroups(profiles: List<ProxyProfile>): List<RegionGroup> {
        val grouped = LinkedHashMap<String, MutableList<ProxyProfile>>()
        profiles.forEach { profile ->
            val code = resolve(profile.name)?.code ?: OTHER_REGION_CODE
            grouped.getOrPut(code) { mutableListOf() }.add(profile)
        }
        val catalogGroups = regions.mapNotNull { info ->
            grouped.remove(info.code)?.let { members ->
                RegionGroup(info.code, info.displayName, members)
            }
        }
        val other = grouped.remove(OTHER_REGION_CODE)?.let { members ->
            RegionGroup(OTHER_REGION_CODE, OTHER_REGION_NAME, members)
        }
        return if (other == null) catalogGroups else catalogGroups + other
    }

    private val chineseAliases: List<Pair<String, RegionInfo>> = regions.flatMap { region ->
        region.aliases
            .filter { alias: String -> alias.any { it.code > 0x7f } }
            .map { alias: String -> Pair(alias, region) }
    }
    private val latinAliases: List<Pair<String, RegionInfo>> = regions.flatMap { region ->
        region.aliases
            .filter { alias: String -> alias.all { it in 'a'..'z' || it == ' ' } }
            .map { alias: String -> Pair(alias, region) }
    }
    private val wordPatterns: List<Pair<RegionInfo, Regex>> = latinAliases.map { (alias, region) ->
        region to Regex("(^|[^a-z])${Regex.escape(alias)}(?=$|[^a-z])")
    }
    private val ambiguousCodes = setOf("IT", "IS", "BE", "AT", "NO")
    private val codePatterns: List<Pair<RegionInfo, Regex>> = regions
        .filterNot { it.code in ambiguousCodes }
        .map { region ->
            region to Regex("(^|[^a-z])${region.code.lowercase()}(?=$|[^a-z])")
        }
    private val searchPatterns = codePatterns + wordPatterns
    private val uppercaseCodePatterns = listOf("IT", "IS", "BE", "AT", "NO").map { code ->
        code to Regex("(^|[^A-Za-z])${Regex.escape(code)}(?=$|[^A-Za-z])")
    }
    private val compactLatinAliases: List<Pair<String, RegionInfo>> = latinAliases
        .map { (alias, region) -> alias.replace(" ", "") to region }
        .filter { (alias, _) -> alias.length >= 5 }
        .distinctBy { it.first }

    fun resolve(value: String): RegionInfo? {
        // CN2 is a China Telecom transit network label, not a country marker;
        // names like DMIT-CN2-US must resolve by the trailing region code.
        val normalizedValue = cn2NetworkToken.replace(value, " ")
        val trimmed = normalizedValue.trim()
        if (trimmed.length == 2) {
            byCode[trimmed.uppercase()]?.let { return it }
        }
        uppercaseCodePatterns.firstOrNull { (_, pattern) ->
            pattern.containsMatchIn(normalizedValue)
        }?.let { (code, _) -> byCode[code]?.let { return it } }
        val lower = normalizedValue.lowercase()
            .replace('-', ' ')
            .replace('_', ' ')
            .replace('·', ' ')
            .replace('/', ' ')
        chineseAliases.firstOrNull { (alias, _) -> lower.contains(alias) }?.let {
            return it.second
        }
        searchPatterns.firstOrNull { (_, pattern) -> pattern.containsMatchIn(lower) }?.let {
            return it.first
        }
        val compact = lower.filter { it in 'a'..'z' || it.code in 0x4e00..0x9fff }
        compactLatinAliases.firstOrNull { (alias, _) -> compact.contains(alias) }?.let {
            return it.second
        }
        flagEmojiCode(normalizedValue)?.let { code -> byCode[code]?.let { return it } }
        return null
    }

    private val cn2NetworkToken = Regex("(?i)cn2")

    fun displayName(code: String?): String? = when (val normalized = normalizeCode(code)) {
        null -> null
        OTHER_REGION_CODE -> OTHER_REGION_NAME
        else -> byCode[normalized]?.displayName
    }
}

private fun region(code: String, displayName: String, vararg aliases: String) =
    RegionInfo(
        code = code,
        displayName = displayName,
        aliases = aliases.distinct(),
    )

private fun flagEmojiCode(value: String): String? {
    val trimmed = value.trimStart()
    if (trimmed.isEmpty()) return null
    val first = trimmed.codePointAt(0)
    val secondIndex = Character.charCount(first)
    if (first !in 0x1F1E6..0x1F1FF || secondIndex >= trimmed.length) return null
    val second = trimmed.codePointAt(secondIndex)
    if (second !in 0x1F1E6..0x1F1FF) return null
    return buildString(2) {
        append((first - 0x1F1E6 + 'A'.code).toChar())
        append((second - 0x1F1E6 + 'A'.code).toChar())
    }
}
