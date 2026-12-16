package io.singbox.compose.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.singbox.compose.R
import io.singbox.compose.core.VpnConnectionState
import io.singbox.compose.core.VpnStatus
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.RoutingMode
import io.singbox.compose.data.UiSnapshot
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    snapshot: UiSnapshot,
    connection: VpnConnectionState,
    onToggleConnection: () -> Unit,
    onOpenNodes: () -> Unit,
    onOpenRouting: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onFavorite: (String, Boolean) -> Unit,
    onUpdateSubscription: (String) -> Unit,
) {
    val selected = snapshot.selectedProfile
    val favorites = snapshot.profiles.filter { it.favorite && it.id != selected?.id }
    val activeSubscription = selected?.subscriptionId
        ?.let { id -> snapshot.subscriptions.firstOrNull { it.id == id } }
        ?: snapshot.subscriptions.maxByOrNull { it.updatedAt }
    val semantic = AppSemanticColors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 24.dp),
    ) {
        Spacer(Modifier.height(9.dp))
        Row(
            modifier = Modifier.fillMaxWidth().height(36.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "SBC-BOX",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(13.dp))
                    .clickable(enabled = activeSubscription != null) {
                        activeSubscription?.let { onUpdateSubscription(it.id) }
                    },
                shape = RoundedCornerShape(13.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, semantic.line.copy(alpha = 0.85f)),
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Rounded.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        "更新订阅",
                        style = MaterialTheme.typography.labelLarge,
                        color = semantic.muted,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        ConnectionHero(
            connection = connection,
            selected = selected,
            onToggle = onToggleConnection,
        )

        Spacer(Modifier.height(13.dp))
        CurrentLineCard(
            profile = selected,
            routingMode = snapshot.routing.mode,
            onOpenNodes = onOpenNodes,
            onOpenRouting = onOpenRouting,
        )

        Spacer(Modifier.height(16.dp))
        SectionLabel(
            text = "常用节点",
            modifier = Modifier.padding(horizontal = 4.dp),
            trailing = {
                TextButton(onClick = onOpenNodes) {
                    Text("管理", color = MaterialTheme.colorScheme.primary)
                }
            },
        )
        Spacer(Modifier.height(3.dp))
        if (favorites.isEmpty()) {
            GroupedCard {
                Text(
                    "收藏其他节点后，可在这里快速切换。",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = semantic.muted,
                )
            }
        } else {
            GroupedCard {
                favorites.forEachIndexed { index, profile ->
                    if (index > 0) CompactDivider()
                    NodeCard(
                        profile = profile,
                        selected = false,
                        onClick = { onSelectProfile(profile.id) },
                        onFavorite = { onFavorite(profile.id, !profile.favorite) },
                        onMore = onOpenNodes,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectionHero(
    connection: VpnConnectionState,
    selected: ProxyProfile?,
    onToggle: () -> Unit,
) {
    val semantic = AppSemanticColors
    val dark = LocalIsDarkTheme.current
    val connected = connection.status == VpnStatus.CONNECTED
    val statusText = when (connection.status) {
        VpnStatus.CONNECTED -> "已连接"
        VpnStatus.CONNECTING -> "正在连接"
        VpnStatus.ERROR -> "连接失败"
        VpnStatus.DISCONNECTED -> "未连接"
    }
    val statusColor = when (connection.status) {
        VpnStatus.CONNECTED -> if (LocalIsDarkTheme.current) {
            MaterialTheme.colorScheme.primary
        } else {
            Color(0xFF315443)
        }
        VpnStatus.CONNECTING -> semantic.blue
        VpnStatus.ERROR -> semantic.rose
        VpnStatus.DISCONNECTED -> semantic.muted
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(connection.status, connection.startedAt) {
        while (connection.status == VpnStatus.CONNECTED) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val elapsed = if (connected && connection.startedAt > 0) {
        ((now - connection.startedAt) / 1_000).coerceAtLeast(0)
    } else {
        0L
    }
    val detail = when {
        connected -> formatElapsed(elapsed)
        connection.message.isNotBlank() -> connection.message
        connection.status == VpnStatus.CONNECTING -> selected?.name.orEmpty()
        else -> "轻触电源按钮开始连接"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(31.dp))
            .background(
                Brush.linearGradient(listOf(semantic.heroStart, semantic.heroEnd)),
            )
            .border(
                1.dp,
                if (dark) Color.White.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                RoundedCornerShape(31.dp),
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(172.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(162.dp)
                    .clip(CircleShape)
                    .background(
                        if (dark) semantic.sage.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.20f),
                    )
                    .border(1.dp, semantic.sage.copy(alpha = if (dark) 0.24f else 0.15f), CircleShape),
            )
            Box(
                Modifier
                    .size(132.dp)
                    .clip(CircleShape)
                    .background(
                        if (dark) semantic.sage.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.28f),
                    )
                    .border(1.dp, semantic.sage.copy(alpha = 0.13f), CircleShape),
            )
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            if (connected) {
                                if (dark) {
                                    listOf(Color(0xFF83AECB), Color(0xFF3B6683))
                                } else {
                                    listOf(Color(0xFF628D78), Color(0xFF345F4E))
                                }
                            } else {
                                listOf(semantic.warmGray, semantic.muted)
                            },
                        ),
                    )
                    .clickable(onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.PowerSettingsNew,
                    contentDescription = if (connected || connection.status == VpnStatus.CONNECTING) {
                        "断开连接"
                    } else {
                        "连接"
                    },
                    tint = Color.White,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Text(
            statusText,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = statusColor,
        )
        Text(
            detail,
            modifier = Modifier.padding(top = 2.dp),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (connected) 12.sp else 11.sp,
                letterSpacing = 0.sp,
            ),
            color = if (connection.status == VpnStatus.ERROR) semantic.rose else semantic.muted,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(11.dp))
        TrafficPanel()
    }
}

@Composable
private fun TrafficPanel() {
    val traffic by io.singbox.compose.core.ConnectionStateBus.traffic.collectAsStateWithLifecycle()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(
                if (LocalIsDarkTheme.current) {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                } else {
                    Color.White.copy(alpha = 0.56f)
                },
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrafficValue(
            icon = Icons.Rounded.ArrowUpward,
            value = formatRate(traffic.uplink),
            label = "上传",
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .size(width = 1.dp, height = 24.dp)
                .background(AppSemanticColors.sage.copy(alpha = 0.18f)),
        )
        TrafficValue(
            icon = Icons.Rounded.ArrowDownward,
            value = formatRate(traffic.downlink),
            label = "下载",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TrafficValue(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = AppSemanticColors.sage,
            modifier = Modifier.size(15.dp),
        )
        Column(modifier = Modifier.padding(start = 6.dp)) {
            Text(
                value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    letterSpacing = 0.sp,
                ),
                color = AppSemanticColors.muted,
            )
        }
    }
}

@Composable
private fun CurrentLineCard(
    profile: ProxyProfile?,
    routingMode: RoutingMode,
    onOpenNodes: () -> Unit,
    onOpenRouting: () -> Unit,
) {
    val semantic = AppSemanticColors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(23.dp))
            .clickable(onClick = onOpenNodes),
        shape = RoundedCornerShape(23.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        tonalElevation = 0.dp,
        border = if (LocalIsDarkTheme.current) {
            BorderStroke(1.dp, semantic.line.copy(alpha = 0.55f))
        } else {
            null
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RegionBadge(profile?.name.orEmpty(), 42.dp, 15.dp, 21.sp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 11.dp),
            ) {
                Text(
                    profile?.listDisplayName().orEmpty().ifBlank { "尚未选择节点" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (profile != null) {
                    Text(
                        buildString {
                            append(profile.type.label)
                            profile.latencyMs?.let { append(" · $it ms") }
                        },
                        modifier = Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = semantic.muted,
                        letterSpacing = 0.sp,
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenRouting),
                shape = RoundedCornerShape(10.dp),
                color = semantic.blueSoft,
                tonalElevation = 0.dp,
            ) {
                Text(
                    when (routingMode) {
                        RoutingMode.RULES -> "规则分流"
                        RoutingMode.GLOBAL -> "全局代理"
                        RoutingMode.DIRECT -> "直接连接"
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = semantic.blue,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Icon(
                Icons.Rounded.ArrowForwardIos,
                contentDescription = null,
                modifier = Modifier
                    .padding(start = 5.dp)
                    .size(15.dp),
                tint = semantic.subtle,
            )
        }
    }
}

@Composable
internal fun CompactDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(AppSemanticColors.line.copy(alpha = 0.55f)),
    )
}

@Composable
internal fun RegionBadge(name: String, size: androidx.compose.ui.unit.Dp = 38.dp, corner: androidx.compose.ui.unit.Dp = 13.dp, fontSize: androidx.compose.ui.unit.TextUnit = 14.sp) {
    val flagRes = regionFlagResource(name)
    val flag = regionFlag(name)
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (flagRes != null) {
            Image(
                painterResource(flagRes),
                contentDescription = null,
                modifier = Modifier.size(size),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                flag ?: regionCode(name),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = if (flag != null) (size.value * 0.46f).sp else fontSize,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.sp,
                ),
                color = if (flag != null) Color.Unspecified else AppSemanticColors.muted,
            )
        }
    }
}

private fun regionCode(value: String): String {
    return recognizedRegionCode(value)
        ?: value.trim().take(2).uppercase().ifBlank { "—" }
}

private fun regionFlag(value: String): String? {
    val trimmed = value.trimStart()
    if (trimmed.isNotEmpty()) {
        val first = trimmed.codePointAt(0)
        val secondIndex = Character.charCount(first)
        if (first in 0x1F1E6..0x1F1FF && secondIndex < trimmed.length) {
            val second = trimmed.codePointAt(secondIndex)
            if (second in 0x1F1E6..0x1F1FF) {
                return String(Character.toChars(first)) + String(Character.toChars(second))
            }
        }
    }
    val code = recognizedRegionCode(value) ?: return null
    return flagOf(code[0], code[1])
}

private fun regionFlagResource(value: String): Int? = when (recognizedRegionCode(value)) {
    "HK" -> R.drawable.ic_flag_hk
    "JP" -> R.drawable.ic_flag_jp
    "SG" -> R.drawable.ic_flag_sg
    "US" -> R.drawable.ic_flag_us
    "KR" -> R.drawable.ic_flag_kr
    "TW" -> R.drawable.ic_flag_tw
    "GB" -> R.drawable.ic_flag_gb
    "DE" -> R.drawable.ic_flag_de
    "AU" -> R.drawable.ic_flag_au
    "CA" -> R.drawable.ic_flag_ca
    "FR" -> R.drawable.ic_flag_fr
    "IN" -> R.drawable.ic_flag_in
    "MY" -> R.drawable.ic_flag_my
    "NL" -> R.drawable.ic_flag_nl
    "RU" -> R.drawable.ic_flag_ru
    "TR" -> R.drawable.ic_flag_tr
    "BR" -> R.drawable.ic_flag_br
    "CN" -> R.drawable.ic_flag_cn
    "MO" -> R.drawable.ic_flag_mo
    "TH" -> R.drawable.ic_flag_th
    "PH" -> R.drawable.ic_flag_ph
    "ES" -> R.drawable.ic_flag_es
    "PL" -> R.drawable.ic_flag_pl
    "VN" -> R.drawable.ic_flag_vn
    else -> null
}

private fun recognizedRegionCode(value: String): String? {
    val lower = value.lowercase()
    fun token(code: String): Boolean =
        Regex("(^|[^a-z])${Regex.escape(code)}([^a-z]|$)").containsMatchIn(lower)
    return when {
        "香港" in value || "hong kong" in lower || token("hk") -> "HK"
        "东京" in value || "大阪" in value || "日本" in value || "japan" in lower || "tokyo" in lower || "osaka" in lower || token("jp") -> "JP"
        "新加坡" in value || "singapore" in lower || token("sg") -> "SG"
        "美国" in value || "洛杉矶" in value || "西雅图" in value || "united states" in lower || "los angeles" in lower || "seattle" in lower || token("us") -> "US"
        "台湾" in value || "台北" in value || "taiwan" in lower || "taipei" in lower || token("tw") -> "TW"
        "韩国" in value || "首尔" in value || "korea" in lower || "seoul" in lower || token("kr") -> "KR"
        "英国" in value || "伦敦" in value || "united kingdom" in lower || "london" in lower || token("uk") || token("gb") -> "GB"
        "德国" in value || "法兰克福" in value || "germany" in lower || "frankfurt" in lower || token("de") -> "DE"
        "法国" in value || "巴黎" in value || "france" in lower || "paris" in lower || token("fr") -> "FR"
        "加拿大" in value || "多伦多" in value || "canada" in lower || "toronto" in lower || token("ca") -> "CA"
        "澳大利亚" in value || "悉尼" in value || "australia" in lower || "sydney" in lower || token("au") -> "AU"
        "越南" in value || "vietnam" in lower || token("vn") -> "VN"
        "印度" in value || "india" in lower || "mumbai" in lower || token("in") -> "IN"
        "荷兰" in value || "netherlands" in lower || "amsterdam" in lower || token("nl") -> "NL"
        "俄罗斯" in value || "russia" in lower || "moscow" in lower || token("ru") -> "RU"
        "土耳其" in value || "turkey" in lower || "istanbul" in lower || token("tr") -> "TR"
        "巴西" in value || "brazil" in lower || token("br") -> "BR"
        "马来西亚" in value || "malaysia" in lower || "kuala lumpur" in lower || token("my") -> "MY"
        "中国" in value || "china" in lower || "beijing" in lower || "shanghai" in lower || token("cn") -> "CN"
        "澳门" in value || "macao" in lower || "macau" in lower || token("mo") -> "MO"
        "泰国" in value || "thailand" in lower || "bangkok" in lower || token("th") -> "TH"
        "菲律宾" in value || "philippines" in lower || "manila" in lower || token("ph") -> "PH"
        "西班牙" in value || "spain" in lower || "madrid" in lower || token("es") -> "ES"
        "波兰" in value || "poland" in lower || "warsaw" in lower || token("pl") -> "PL"
        else -> null
    }
}

private fun flagOf(first: Char, second: Char): String {
    fun indicator(letter: Char): String =
        String(Character.toChars(0x1F1E6 + (letter.uppercaseChar() - 'A')))
    return indicator(first) + indicator(second)
}

private fun ProxyProfile.listDisplayName(): String {
    var value = name.trim()
    while (value.isNotEmpty()) {
        val first = value.codePointAt(0)
        if (first !in 0x1F1E6..0x1F1FF) break
        value = value.substring(Character.charCount(first)).trimStart()
    }
    return value.ifBlank { name }
}

private fun formatElapsed(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = seconds % 3600 / 60
    val remaining = seconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, remaining)
}
