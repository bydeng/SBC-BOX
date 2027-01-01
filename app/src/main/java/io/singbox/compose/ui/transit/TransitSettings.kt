package io.singbox.compose.ui.transit

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.singbox.compose.R
import io.singbox.compose.data.RuntimeMode
import io.singbox.compose.data.ThemeMode
import io.singbox.compose.data.ThemeStyle
import io.singbox.compose.data.TunImplementation
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.ui.AppSemanticColors
import io.singbox.compose.ui.MorandiSwitch
import io.singbox.compose.ui.appProxySummary

/**
 * 「线路」风格的设置页：Material 3 分组圆角卡片 + 32dp 轻底托单色图标。
 */
@Composable
internal fun TransitSettingsBody(
    snapshot: UiSnapshot,
    appVersion: String,
    kernelVersion: String,
    kernelRunning: Boolean,
    dnsSummary: String,
    onTheme: (ThemeMode) -> Unit,
    onOpenStyleDialog: () -> Unit,
    onOpenApps: () -> Unit,
    onRuntimeModeDialog: () -> Unit,
    onTunDialog: () -> Unit,
    onIpv6: (Boolean) -> Unit,
    onAllowLan: (Boolean) -> Unit,
    onDnsDialog: () -> Unit,
    onProxyPortDialog: () -> Unit,
    onWifiDialog: () -> Unit,
    onClearCacheDialog: () -> Unit,
    onCheckUpdate: () -> Unit,
    onRestartConnection: () -> Unit,
    onAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = AppSemanticColors
    val settings = snapshot.settings

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp)
                .heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "设置",
                style = TransitType.PageTitle,
                color = semantic.ink,
                maxLines = 1,
            )
        }

        TransitSettingsSection(title = "连接方式")
        TransitCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            TransitSettingRow(
                iconRes = R.drawable.ic_rocket,
                title = "运行模式",
                value = if (settings.runtimeMode == RuntimeMode.VPN) "VPN" else "仅代理",
                onClick = onRuntimeModeDialog,
            )
            TransitGroupDivider()
            TransitSettingRow(
                iconRes = R.drawable.ic_network,
                title = "TUN 模式",
                value = when (settings.tunImplementation) {
                    TunImplementation.GVISOR -> "gVisor"
                    TunImplementation.SYSTEM -> "System"
                    TunImplementation.MIXED -> "Mixed"
                },
                onClick = onTunDialog,
            )
            TransitGroupDivider()
            TransitSettingRow(
                iconRes = R.drawable.ic_app_proxy,
                title = "应用代理",
                value = appProxySummary(snapshot),
                onClick = onOpenApps,
            )
            TransitGroupDivider()
            TransitSettingRow(
                iconRes = R.drawable.ic_globe,
                title = "IPv6",
                trailing = {
                    MorandiSwitch(checked = settings.ipv6Enabled, onCheckedChange = onIpv6)
                },
            )
            TransitGroupDivider()
            TransitSettingRow(
                iconRes = R.drawable.ic_wifi,
                title = "允许局域网访问",
                trailing = {
                    MorandiSwitch(
                        checked = settings.allowLan,
                        onCheckedChange = { enabled -> onAllowLan(enabled) },
                    )
                },
            )
        }

        TransitSettingsSection(title = "网络")
        TransitCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            TransitSettingRow(
                iconRes = R.drawable.ic_ip,
                title = "DNS",
                value = dnsSummary,
                onClick = onDnsDialog,
            )
            TransitGroupDivider()
            TransitSettingRow(
                iconRes = R.drawable.ic_speed,
                title = "代理端口",
                value = settings.proxyPort.toString(),
                onClick = onProxyPortDialog,
            )
            TransitGroupDivider()
            TransitSettingRow(
                iconRes = R.drawable.ic_wifi,
                title = "Wi-Fi 自动断开",
                value = if (settings.blockedWifiSsids.isEmpty()) {
                    "未设置"
                } else {
                    "已设置 ${settings.blockedWifiSsids.size} 个"
                },
                onClick = onWifiDialog,
            )
            TransitGroupDivider()
            TransitSettingRow(
                iconRes = R.drawable.ic_cache,
                title = "清理缓存",
                value = "DNS · FakeIP",
                onClick = onClearCacheDialog,
            )
        }

        TransitSettingsSection(title = "外观")
        TransitCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            TransitSettingRow(
                iconRes = R.drawable.ic_drop,
                title = "界面风格",
                value = when (settings.themeStyle) {
                    ThemeStyle.MORANDI -> "Morandi"
                    ThemeStyle.SEA_GLASS -> "海盐"
                    ThemeStyle.HANDMADE -> "手作"
                    ThemeStyle.TRANSIT -> "线路"
                },
                onClick = onOpenStyleDialog,
            )
            TransitSegmented(
                options = listOf(
                    ThemeMode.SYSTEM to "跟随系统",
                    ThemeMode.LIGHT to "浅色",
                    ThemeMode.DARK to "深色",
                ),
                selected = settings.themeMode,
                onSelect = onTheme,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 12.dp),
            )
        }

        TransitSettingsSection(title = "版本")
        TransitCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            TransitSettingRow(
                iconRes = R.drawable.ic_rocket,
                title = "SBC-BOX",
                subtitle = "版本 $appVersion",
                trailing = {
                    TransitTextButton(text = "检查更新", onClick = onCheckUpdate)
                },
            )
            TransitGroupDivider()
            TransitSettingRow(
                iconRes = R.drawable.ic_sync,
                title = "sing-box 内核",
                subtitle = "v$kernelVersion · ${if (kernelRunning) "运行中" else "未运行"}",
                subtitleColor = if (kernelRunning) semantic.ok else semantic.ink2,
                trailing = {
                    TransitTextButton(
                        text = "重启",
                        onClick = onRestartConnection,
                        enabled = kernelRunning,
                    )
                },
            )
            TransitGroupDivider()
            TransitSettingRow(
                iconRes = R.drawable.ic_globe,
                title = "关于",
                onClick = onAbout,
            )
        }
    }
}

@Composable
private fun TransitSettingsSection(title: String) {
    val semantic = AppSemanticColors
    Spacer(Modifier.height(10.dp))
    Text(
        text = title,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
        style = TransitType.SectionTitle,
        color = semantic.ink2,
        maxLines = 1,
    )
}

@Composable
private fun TransitGroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 58.dp),
        color = AppSemanticColors.lineSoft,
        thickness = 1.dp,
    )
}

@Composable
private fun TransitSettingRow(
    @DrawableRes iconRes: Int,
    title: String,
    value: String? = null,
    subtitle: String? = null,
    subtitleColor: Color? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val semantic = AppSemanticColors
    val trailingContent: (@Composable RowScope.() -> Unit)? = when {
        trailing != null -> trailing
        onClick != null -> {
            {
                Icon(
                    painterResource(R.drawable.ic_arrow_forward),
                    contentDescription = null,
                    tint = semantic.iconMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        else -> null
    }
    TransitRow(
        title = title,
        subtitle = subtitle ?: value,
        subtitleColor = subtitleColor,
        leading = {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(semantic.surface2),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(iconRes),
                    contentDescription = null,
                    tint = semantic.ink2,
                    modifier = Modifier.size(17.dp),
                )
            }
        },
        trailingSpacing = 8.dp,
        trailing = trailingContent,
        minHeight = 52.dp,
        horizontalPadding = 14.dp,
        onClick = onClick,
    )
}
