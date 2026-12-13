package io.singbox.compose.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.singbox.compose.data.RoutingMode
import io.singbox.compose.data.RoutingSettings
import io.singbox.compose.data.UiSnapshot

@Composable
fun RoutingScreen(
    snapshot: UiSnapshot,
    onMode: (RoutingMode) -> Unit,
    onBypassLan: (Boolean) -> Unit,
    onBlockQuic: (Boolean) -> Unit,
    onBlockAds: (Boolean) -> Unit,
    onGooglePlay: (Boolean) -> Unit,
    onChinaDomains: (Boolean) -> Unit,
    onChinaIp: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val routing = snapshot.routing
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        BrandHeader(
            title = "分流规则",
            eyebrow = "SMART ROUTING",
        )
        Spacer(Modifier.height(18.dp))
        RoutingModeCard(routing.mode, onMode)
        Spacer(Modifier.height(15.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionHeading("NekoBox 默认规则", AppSemanticColors.blue)
            StatusPill("默认全开", AppSemanticColors.sage)
        }
        Spacer(Modifier.height(9.dp))
        SectionCard {
            RuleRow(
                title = "局域网与本地域名",
                subtitle = "私有 IP、.local/.lan 等本地域名 · 直连",
                icon = Icons.Rounded.Wifi,
                color = AppSemanticColors.sage,
                checked = routing.bypassLan,
                enabled = true,
                onCheckedChange = onBypassLan,
            )
            RuleDivider()
            RuleRow(
                title = "阻止 QUIC",
                subtitle = "UDP 443 · 避免应用绕过代理",
                icon = Icons.Rounded.Block,
                color = AppSemanticColors.rose,
                checked = routing.blockQuic,
                enabled = routing.mode == RoutingMode.RULES,
                onCheckedChange = onBlockQuic,
            )
            RuleDivider()
            RuleRow(
                title = "屏蔽广告与跟踪",
                subtitle = "geosite:category-ads-all · 匹配即阻止",
                icon = Icons.Rounded.Public,
                color = AppSemanticColors.rose,
                checked = routing.blockAds,
                enabled = routing.mode == RoutingMode.RULES,
                onCheckedChange = onBlockAds,
            )
            RuleDivider()
            RuleRow(
                title = "Google Play 商店",
                subtitle = "googleapis.cn · 使用当前节点",
                icon = Icons.Rounded.Storefront,
                color = AppSemanticColors.blue,
                checked = routing.googlePlay,
                enabled = routing.mode == RoutingMode.RULES,
                onCheckedChange = onGooglePlay,
            )
            RuleDivider()
            RuleRow(
                title = "中国域名直连",
                subtitle = "geosite:cn · 不经过代理",
                icon = Icons.Rounded.Language,
                color = AppSemanticColors.blue,
                checked = routing.chinaDomains,
                enabled = routing.mode == RoutingMode.RULES,
                onCheckedChange = onChinaDomains,
            )
            RuleDivider()
            RuleRow(
                title = "中国 IP 直连",
                subtitle = "geoip:cn · 降低本地访问延迟",
                icon = Icons.Rounded.AccountTree,
                color = AppSemanticColors.sand,
                checked = routing.chinaIp,
                enabled = routing.mode == RoutingMode.RULES,
                onCheckedChange = onChinaIp,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "局域网与本地域名规则在全局模式下也优先直连。其他 SagerNet 规则集随 APP 离线初始化，并每 7 天尝试更新。",
            modifier = Modifier.padding(horizontal = 5.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = AppSemanticColors.subtle,
        )
    }
}

@Composable
private fun RoutingModeCard(mode: RoutingMode, onMode: (RoutingMode) -> Unit) {
    val modes = listOf(
        Triple(RoutingMode.RULES, "规则分流", "智能"),
        Triple(RoutingMode.GLOBAL, "全局代理", "全部代理"),
        Triple(RoutingMode.DIRECT, "直接连接", "不使用代理"),
    )
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            modes.forEach { (value, title, subtitle) ->
                val selected = mode == value
                val container by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    label = "routing mode color",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(container)
                        .clickable { onMode(value) }
                        .padding(vertical = 11.dp, horizontal = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        } else {
                            AppSemanticColors.subtle
                        },
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun RuleRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.48f)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(19.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 11.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = AppSemanticColors.muted,
                maxLines = 1,
            )
        }
        MorandiSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@Composable
private fun RuleDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(AppSemanticColors.line.copy(alpha = 0.7f)),
    )
}
