package io.singbox.compose.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.nekohasekai.libbox.Libbox
import io.singbox.compose.BuildConfig
import io.singbox.compose.core.WifiSsidReader
import io.singbox.compose.data.AppNetworking
import io.singbox.compose.data.AppProxyMode
import io.singbox.compose.data.RuntimeMode
import io.singbox.compose.data.ThemeMode
import io.singbox.compose.data.TunImplementation
import io.singbox.compose.data.UiSnapshot
import io.singbox.compose.update.AppUpdate
import io.singbox.compose.update.AppUpdater
import io.singbox.compose.update.KernelRelease
import io.singbox.compose.update.KernelUpdater
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    snapshot: UiSnapshot,
    onTheme: (ThemeMode) -> Unit,
    onAppProxy: (AppProxyMode, Set<String>) -> Unit,
    onConfirmAppListAccess: () -> Unit,
    onBlockedWifi: (Set<String>) -> Unit,
    onDnsSettings: (String, String) -> Unit,
    onRuntimeMode: (RuntimeMode) -> Unit,
    onTunMode: (TunImplementation) -> Unit,
    onIpv6: (Boolean) -> Unit,
    onAllowLan: (Boolean) -> Unit,
    onProxyPort: (Int) -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appVersion = BuildConfig.VERSION_NAME
    var showApps by remember { mutableStateOf(false) }
    var appListPermissionDenied by remember { mutableStateOf(false) }
    var showDns by remember { mutableStateOf(false) }
    var showRuntime by remember { mutableStateOf(false) }
    var showProxyPort by remember { mutableStateOf(false) }
    var showTun by remember { mutableStateOf(false) }
    var showWifi by remember { mutableStateOf(false) }
    var showKernel by remember { mutableStateOf(false) }
    var showClearCache by remember { mutableStateOf(false) }
    var showUpdate by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    val appListPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted || hasInstalledAppsPermission(context)) {
            appListPermissionDenied = false
            onConfirmAppListAccess()
            showApps = true
        } else {
            appListPermissionDenied = true
            showApps = true
        }
    }

    fun requestAppListAccess() {
        if (!requiresVendorInstalledAppsPermission() ||
            hasInstalledAppsPermission(context)
        ) {
            appListPermissionDenied = false
            onConfirmAppListAccess()
            showApps = true
        } else {
            runCatching {
                appListPermissionLauncher.launch(INSTALLED_APPS_PERMISSION)
            }.onFailure {
                appListPermissionDenied = true
                showApps = true
            }
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        BrandHeader(
            title = "设置",
            eyebrow = "PREFERENCES",
        )
        Spacer(Modifier.height(18.dp))
        ThemeSelector(snapshot.settings.themeMode, onTheme)
        Spacer(Modifier.height(15.dp))
        SectionHeading("连接与隐私", AppSemanticColors.blue)
        Spacer(Modifier.height(8.dp))
        SectionCard {
            SettingsRow(
                title = "运行模式",
                subtitle = runtimeModeSummary(
                    snapshot.settings.runtimeMode,
                    snapshot.settings.proxyPort,
                ),
                leading = {
                    Icon(
                        Icons.Rounded.GridView,
                        contentDescription = null,
                        tint = AppSemanticColors.blue,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailing = {
                    Icon(
                        Icons.Rounded.ArrowForwardIos,
                        contentDescription = null,
                        tint = AppSemanticColors.subtle,
                        modifier = Modifier.size(15.dp),
                    )
                },
                onClick = { showRuntime = true },
            )
            SettingsDivider()
            SettingsRow(
                title = "代理端口",
                subtitle = "Mixed 代理 ${snapshot.settings.proxyPort}",
                leading = {
                    Icon(
                        Icons.Rounded.Public,
                        contentDescription = null,
                        tint = AppSemanticColors.sand,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailing = {
                    Icon(
                        Icons.Rounded.ArrowForwardIos,
                        contentDescription = null,
                        tint = AppSemanticColors.subtle,
                        modifier = Modifier.size(15.dp),
                    )
                },
                onClick = { showProxyPort = true },
            )
            SettingsDivider()
            SettingsRow(
                title = "应用代理",
                subtitle = appProxySummary(snapshot),
                leading = {
                    Icon(
                        Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = AppSemanticColors.sage,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailing = {
                    Icon(
                        Icons.Rounded.ArrowForwardIos,
                        contentDescription = null,
                        tint = AppSemanticColors.subtle,
                        modifier = Modifier.size(15.dp),
                    )
                },
                onClick = {
                    if (snapshot.settings.appListAccessConfirmed &&
                        (!requiresVendorInstalledAppsPermission() ||
                            hasInstalledAppsPermission(context))
                    ) {
                        showApps = true
                    } else {
                        appListPermissionDenied = false
                        requestAppListAccess()
                    }
                },
            )
            SettingsDivider()
            SettingsRow(
                title = "DNS 设置",
                subtitle = dnsSummary(snapshot),
                leading = {
                    Icon(
                        Icons.Rounded.Public,
                        contentDescription = null,
                        tint = AppSemanticColors.blue,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailing = {
                    Icon(
                        Icons.Rounded.ArrowForwardIos,
                        contentDescription = null,
                        tint = AppSemanticColors.subtle,
                        modifier = Modifier.size(15.dp),
                    )
                },
                onClick = { showDns = true },
            )
            SettingsDivider()
            SettingsRow(
                title = "TUN 实现",
                subtitle = if (snapshot.settings.runtimeMode == RuntimeMode.VPN) {
                    tunModeSummary(snapshot.settings.tunImplementation)
                } else {
                    "仅 VPN 运行模式生效"
                },
                leading = {
                    Icon(
                        Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = AppSemanticColors.sand,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailing = {
                    Icon(
                        Icons.Rounded.ArrowForwardIos,
                        contentDescription = null,
                        tint = AppSemanticColors.subtle,
                        modifier = Modifier.size(15.dp),
                    )
                },
                onClick = { showTun = true },
            )
            SettingsDivider()
            SettingsRow(
                title = "IPv6",
                subtitle = if (snapshot.settings.ipv6Enabled) {
                    "兼容 IPv6，允许 IPv4/IPv6 双栈"
                } else {
                    "仅使用 IPv4"
                },
                leading = {
                    Icon(
                        Icons.Rounded.Language,
                        contentDescription = null,
                        tint = AppSemanticColors.blue,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailing = {
                    MorandiSwitch(
                        checked = snapshot.settings.ipv6Enabled,
                        onCheckedChange = onIpv6,
                    )
                },
            )
            SettingsDivider()
            SettingsRow(
                title = "允许局域网访问",
                subtitle = if (snapshot.settings.allowLan) {
                    "其他设备可通过 0.0.0.0:${snapshot.settings.proxyPort} 使用代理"
                } else {
                    "仅本机 127.0.0.1:${snapshot.settings.proxyPort} 可访问"
                },
                leading = {
                    Icon(
                        Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = AppSemanticColors.sage,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailing = {
                    MorandiSwitch(
                        checked = snapshot.settings.allowLan,
                        onCheckedChange = onAllowLan,
                    )
                },
            )
            SettingsDivider()
            SettingsRow(
                title = "Wi-Fi 自动断开",
                subtitle = if (snapshot.settings.blockedWifiSsids.isEmpty()) {
                    "未设置，连接指定 Wi-Fi 时自动停止 VPN"
                } else {
                    "已设置 ${snapshot.settings.blockedWifiSsids.size} 个 Wi-Fi"
                },
                leading = {
                    Icon(
                        Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = AppSemanticColors.blue,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailing = {
                    Icon(
                        Icons.Rounded.ArrowForwardIos,
                        contentDescription = null,
                        tint = AppSemanticColors.subtle,
                        modifier = Modifier.size(15.dp),
                    )
                },
                onClick = { showWifi = true },
            )
        }
        Spacer(Modifier.height(15.dp))
        SectionHeading("内核", AppSemanticColors.sand)
        Spacer(Modifier.height(8.dp))
        SectionCard {
            SettingsRow(
                title = "官方 sing-box 内核",
                subtitle = "libbox ${coreVersion()} · arm64",
                leading = {
                    Icon(
                        Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = AppSemanticColors.sage,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailing = {
                    Icon(
                        Icons.Rounded.ArrowForwardIos,
                        contentDescription = null,
                        tint = AppSemanticColors.subtle,
                        modifier = Modifier.size(15.dp),
                    )
                },
                onClick = { showKernel = true },
            )
            SettingsDivider()
            SettingsRow(
                title = "清理缓存",
                subtitle = "DNS、FakeIP 与内核临时缓存",
                leading = {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = AppSemanticColors.rose,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailing = {
                    Icon(
                        Icons.Rounded.ArrowForwardIos,
                        contentDescription = null,
                        tint = AppSemanticColors.subtle,
                        modifier = Modifier.size(15.dp),
                    )
                },
                onClick = { showClearCache = true },
            )
            SettingsDivider()
            SettingsRow(
                title = "关于 SBC-BOX",
                subtitle = "应用版本 $appVersion",
                leading = {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = null,
                        tint = AppSemanticColors.sage,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailing = {
                    Icon(
                        Icons.Rounded.ArrowForwardIos,
                        contentDescription = null,
                        tint = AppSemanticColors.subtle,
                        modifier = Modifier.size(15.dp),
                    )
                },
                onClick = { showAbout = true },
            )
        }
        Spacer(Modifier.height(15.dp))
        SectionHeading("应用更新", AppSemanticColors.blue)
        Spacer(Modifier.height(8.dp))
        SectionCard {
            SettingsRow(
                title = "检查更新",
                subtitle = "当前 $appVersion · 从 GitHub 获取最新版本",
                leading = {
                    Icon(
                        Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = AppSemanticColors.blue,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailing = {
                    Icon(
                        Icons.Rounded.ArrowForwardIos,
                        contentDescription = null,
                        tint = AppSemanticColors.subtle,
                        modifier = Modifier.size(15.dp),
                    )
                },
                onClick = { showUpdate = true },
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "SBC-BOX · $appVersion",
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelSmall,
            color = AppSemanticColors.subtle,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }

    if (showApps) {
        AppProxyDialog(
            initialMode = snapshot.settings.appProxyMode,
            initialPackages = snapshot.settings.appPackages,
            permissionDenied = appListPermissionDenied,
            onOpenAppSettings = { openApplicationSettings(context) },
            onDismiss = { showApps = false },
            onApply = { mode, packages ->
                onAppProxy(mode, packages)
                showApps = false
            },
        )
    }

    if (showDns) {
        DnsSettingsDialog(
            initialDirectDns = snapshot.settings.directDns,
            initialRemoteDns = snapshot.settings.remoteDns,
            onDismiss = { showDns = false },
            onApply = { direct, remote ->
                onDnsSettings(direct, remote)
                showDns = false
            },
        )
    }

    if (showRuntime) {
        RuntimeModeDialog(
            selected = snapshot.settings.runtimeMode,
            proxyPort = snapshot.settings.proxyPort,
            onDismiss = { showRuntime = false },
            onApply = {
                onRuntimeMode(it)
                showRuntime = false
            },
        )
    }

    if (showProxyPort) {
        ProxyPortDialog(
            initialPort = snapshot.settings.proxyPort,
            onDismiss = { showProxyPort = false },
            onApply = {
                onProxyPort(it)
                showProxyPort = false
            },
        )
    }

    if (showClearCache) {
        UnifiedDialog(
            title = "清理缓存",
            onDismissRequest = { showClearCache = false },
            confirmText = "立即清理",
            onConfirm = {
                onClearCache()
                showClearCache = false
            },
        ) {
            Text(
                "将清除 DNS 查询缓存、FakeIP 地址映射和内核临时文件。VPN 正在运行时会自动重启连接。",
                style = MaterialTheme.typography.bodyMedium,
                color = AppSemanticColors.muted,
            )
        }
    }

    if (showTun) {
        TunModeDialog(
            selected = snapshot.settings.tunImplementation,
            onDismiss = { showTun = false },
            onApply = {
                onTunMode(it)
                showTun = false
            },
        )
    }

    if (showWifi) {
        WifiFilterDialog(
            initialNetworks = snapshot.settings.blockedWifiSsids,
            onDismiss = { showWifi = false },
            onApply = {
                onBlockedWifi(it)
                showWifi = false
            },
        )
    }

    if (showUpdate) {
        UpdateDialog(
            currentVersion = appVersion,
            onDismiss = { showUpdate = false },
        )
    }

    if (showKernel) {
        KernelDialog(
            currentVersion = coreVersion(),
            onOpenAppUpdate = {
                showKernel = false
                showUpdate = true
            },
            onDismiss = { showKernel = false },
        )
    }

    if (showAbout) {
        UnifiedDialog(
            title = "关于 SBC-BOX",
            onDismissRequest = { showAbout = false },
            confirmText = "知道了",
            onConfirm = { showAbout = false },
        ) {
            InfoLine("应用版本", appVersion)
            InfoLine("内核版本", coreVersion())
            InfoLine("内核架构", "arm64-v8a")
            InfoLine("内核提交", BuildConfig.CORE_COMMIT.take(12))
            InfoLine("内核 SHA-256", BuildConfig.CORE_SHA256.take(16) + "…")
            Text(
                "本应用直接绑定 Sagernet 官方 libbox，并使用独立的应用包名与数据目录。",
                modifier = Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = AppSemanticColors.muted,
            )
        }
    }
}

@Composable
private fun ThemeSelector(selected: ThemeMode, onSelected: (ThemeMode) -> Unit) {
    val themes = listOf(
        Triple(ThemeMode.SYSTEM, "跟随系统", Icons.Rounded.Contrast),
        Triple(ThemeMode.LIGHT, "浅色", Icons.Rounded.LightMode),
        Triple(ThemeMode.DARK, "深色", Icons.Rounded.DarkMode),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        themes.forEach { (mode, label, icon) ->
            val active = selected == mode
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { onSelected(mode) },
                shape = MaterialTheme.shapes.medium,
                color = if (active) AppSemanticColors.sageSoft else MaterialTheme.colorScheme.surface,
                border = if (active) {
                    androidx.compose.foundation.BorderStroke(
                        1.dp,
                        AppSemanticColors.sage.copy(alpha = 0.55f),
                    )
                } else {
                    null
                },
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (active) AppSemanticColors.sage else AppSemanticColors.muted,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        label,
                        modifier = Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) AppSemanticColors.sage else AppSemanticColors.muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppProxyDialog(
    initialMode: AppProxyMode,
    initialPackages: Set<String>,
    permissionDenied: Boolean,
    onOpenAppSettings: () -> Unit,
    onDismiss: () -> Unit,
    onApply: (AppProxyMode, Set<String>) -> Unit,
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(initialMode) }
    var selected by remember { mutableStateOf(initialPackages) }
    var search by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        try {
            apps = withContext(Dispatchers.IO) { loadInstalledApps(context) }
        } finally {
            loading = false
        }
    }
    val filtered = remember(apps, search) {
        apps.filter {
            search.isBlank() ||
                it.label.contains(search, ignoreCase = true) ||
                it.packageName.contains(search, ignoreCase = true)
        }
    }

    UnifiedDialog(
        title = "应用代理",
        onDismissRequest = onDismiss,
        confirmText = "应用",
        confirmEnabled = mode != AppProxyMode.INCLUDE || selected.isNotEmpty(),
        onConfirm = { onApply(mode, selected) },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf(
                AppProxyMode.ALL to "全部",
                AppProxyMode.INCLUDE to "白名单",
                AppProxyMode.EXCLUDE to "黑名单",
            ).forEach { (value, label) ->
                FilterChip(
                    selected = mode == value,
                    onClick = { mode = value },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AppSemanticColors.sageSoft,
                        selectedLabelColor = AppSemanticColors.sage,
                    ),
                )
            }
        }
        Text(
            when (mode) {
                AppProxyMode.ALL -> "所有应用都经过 VPN。"
                AppProxyMode.INCLUDE -> "仅勾选的应用进入 VPN；未勾选的应用直接使用系统网络。应用后会立即重建当前 VPN。"
                AppProxyMode.EXCLUDE -> "勾选的应用不经过 VPN，其余应用正常代理。"
            },
            modifier = Modifier.padding(top = 8.dp, bottom = 9.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = AppSemanticColors.muted,
        )
        if (permissionDenied) {
            Surface(
                modifier = Modifier.padding(bottom = 9.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                    Text(
                        "未获得应用列表权限，暂时无法读取已安装应用。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    TextButton(onClick = onOpenAppSettings) {
                        Text("打开 SBC-BOX 应用权限")
                    }
                }
            }
        }
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("搜索应用") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        Spacer(Modifier.height(8.dp))
        when {
            loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
            apps.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "没有读取到应用列表。请在系统应用设置中允许 SBC-BOX 读取应用列表后重试。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppSemanticColors.muted,
                    )
                    TextButton(onClick = { openApplicationSettings(context) }) {
                        Text("打开系统应用设置")
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 330.dp),
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                "没有匹配的应用",
                                modifier = Modifier.padding(vertical = 18.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppSemanticColors.subtle,
                            )
                        }
                    }
                    items(filtered, key = { it.packageName }) { app ->
                        val checked = app.packageName in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = if (checked) {
                                        selected - app.packageName
                                    } else {
                                        selected + app.packageName
                                    }
                                }
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(
                                bitmap = app.icon,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 10.dp),
                            ) {
                                Text(
                                    app.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                )
                                Text(
                                    app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppSemanticColors.subtle,
                                    maxLines = 1,
                                )
                            }
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { value ->
                                    selected = if (value) {
                                        selected + app.packageName
                                    } else {
                                        selected - app.packageName
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KernelDialog(
    currentVersion: String,
    onOpenAppUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val updater = remember { KernelUpdater() }
    var checkRequest by remember { mutableStateOf(0) }
    var checking by remember { mutableStateOf(true) }
    var release by remember { mutableStateOf<KernelRelease?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(checkRequest) {
        checking = true
        error = null
        release = null
        runCatching { updater.check(currentVersion) }
            .onSuccess { release = it }
            .onFailure { error = it.message ?: "检查官方内核失败" }
        checking = false
    }

    val confirmText = when {
        checking -> "检测中"
        release?.updateAvailable == true -> "检查应用更新"
        else -> "重新检测"
    }
    UnifiedDialog(
        title = "官方 sing-box 内核",
        onDismissRequest = onDismiss,
        confirmText = confirmText,
        confirmEnabled = !checking,
        onConfirm = {
            if (release?.updateAvailable == true) {
                onOpenAppUpdate()
            } else {
                checkRequest += 1
            }
        },
    ) {
        Text(
            "当前内核 $currentVersion",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            "arm64-v8a · ${BuildConfig.CORE_COMMIT.take(12)}",
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = AppSemanticColors.subtle,
        )
        Spacer(Modifier.height(14.dp))
        when {
            checking -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(9.dp))
                Text(
                    "正在检查 Sagernet 官方最新稳定版…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppSemanticColors.muted,
                )
            }
            release != null -> {
                val latest = release!!
                Text(
                    if (latest.updateAvailable) {
                        "发现官方新内核 ${latest.version}"
                    } else {
                        "官方最新稳定版 ${latest.version}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (latest.updateAvailable) {
                        AppSemanticColors.blue
                    } else {
                        AppSemanticColors.sage
                    },
                )
                if (latest.publishedAt.isNotBlank()) {
                    Text(
                        "发布时间 ${latest.publishedAt.take(10)}",
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppSemanticColors.subtle,
                    )
                }
                Text(
                    if (latest.updateAvailable) {
                        "GitHub 会自动从官方源码编译新内核并生成新版 APK。通常几分钟后即可在应用更新中安装。"
                    } else {
                        "当前 APP 已包含官方最新稳定内核。"
                    },
                    modifier = Modifier.padding(top = 10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppSemanticColors.muted,
                )
                if (latest.releaseNotes.isNotBlank()) {
                    Text(
                        latest.releaseNotes,
                        modifier = Modifier.padding(top = 10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppSemanticColors.subtle,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (error != null) {
            Surface(
                modifier = Modifier.padding(top = 12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    error.orEmpty(),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
private fun UpdateDialog(
    currentVersion: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val updater = remember(context.applicationContext) {
        AppUpdater(context.applicationContext)
    }
    val scope = rememberCoroutineScope()
    var checkRequest by remember { mutableStateOf(0) }
    var checking by remember { mutableStateOf(true) }
    var downloading by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<AppUpdate?>(null) }
    var progress by remember { mutableStateOf<Int?>(null) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var pendingInstall by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val installPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        val apk = pendingInstall
        pendingInstall = null
        if (apk != null && updater.canInstallPackages()) {
            context.startActivity(updater.installIntent(apk))
        } else {
            error = "请允许 SBC-BOX 安装未知应用后再试"
        }
    }

    fun install(apk: File) {
        error = null
        if (updater.canInstallPackages()) {
            context.startActivity(updater.installIntent(apk))
        } else {
            pendingInstall = apk
            installPermissionLauncher.launch(updater.installPermissionIntent())
        }
    }

    LaunchedEffect(checkRequest) {
        checking = true
        error = null
        update = null
        downloadedApk = null
        runCatching { updater.findLatestUpdate() }
            .onSuccess { update = it }
            .onFailure { error = it.message ?: "检查更新失败" }
        checking = false
    }

    val confirmText = when {
        checking -> "检查中"
        downloading -> "下载中"
        downloadedApk != null -> "安装更新"
        update != null -> "下载并安装"
        else -> "重新检查"
    }
    val confirmEnabled = !checking && !downloading

    UnifiedDialog(
        title = "应用更新",
        onDismissRequest = {
            if (!downloading) onDismiss()
        },
        confirmText = confirmText,
        confirmEnabled = confirmEnabled,
        onConfirm = {
            val available = update
            val downloaded = downloadedApk
            when {
                downloaded != null -> install(downloaded)
                available != null -> scope.launch {
                    downloading = true
                    progress = null
                    error = null
                    runCatching {
                        updater.download(available) { value ->
                            withContext(Dispatchers.Main) { progress = value }
                        }
                    }.onSuccess {
                        downloadedApk = it
                        progress = 100
                        install(it)
                    }.onFailure {
                        error = it.message ?: "下载更新失败"
                    }
                    downloading = false
                }
                else -> checkRequest += 1
            }
        },
    ) {
        Text(
            "当前版本 $currentVersion",
            style = MaterialTheme.typography.bodyMedium,
            color = AppSemanticColors.muted,
        )
        Spacer(Modifier.height(12.dp))
        when {
            checking -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(9.dp))
                Text(
                    "正在检查 GitHub 最新版本…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppSemanticColors.muted,
                )
            }
            downloading -> {
                LinearProgressIndicator(
                    progress = { (progress ?: 0) / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(9.dp))
                Text(
                    "正在下载 APK ${progress ?: 0}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppSemanticColors.muted,
                )
            }
            update != null -> {
                val available = update!!
                Text(
                    "发现新版本 ${available.version}",
                    style = MaterialTheme.typography.titleMedium,
                    color = AppSemanticColors.blue,
                )
                Text(
                    buildString {
                        append(available.tag)
                        if (available.apkSize > 0) {
                            append(" · ")
                            append(formatTraffic(available.apkSize))
                        }
                    },
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppSemanticColors.subtle,
                )
                if (available.releaseNotes.isNotBlank()) {
                    Text(
                        available.releaseNotes,
                        modifier = Modifier.padding(top = 10.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppSemanticColors.muted,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    "下载后会校验包名、版本和签名，再打开系统安装界面。",
                    modifier = Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppSemanticColors.subtle,
                )
            }
            error == null -> {
                Text(
                    "当前已是最新版本。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppSemanticColors.muted,
                )
            }
        }
        if (error != null) {
            Surface(
                modifier = Modifier.padding(top = 12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    error.orEmpty(),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
private fun WifiFilterDialog(
    initialNetworks: Set<String>,
    onDismiss: () -> Unit,
    onApply: (Set<String>) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var networks by remember { mutableStateOf(initialNetworks) }
    var input by remember { mutableStateOf("") }
    var currentSsid by remember { mutableStateOf<String?>(null) }
    var scanning by remember { mutableStateOf(true) }
    var permissionDenied by remember { mutableStateOf(false) }
    var locationDisabled by remember { mutableStateOf(false) }
    var pendingNetworks by remember { mutableStateOf<Set<String>?>(null) }
    val wifiPermissions = requiredWifiPermissions()
    val wifiPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants.values.all { it } || hasWifiPermissions(context)
        val pending = pendingNetworks
        pendingNetworks = null
        if (pending != null) {
            if (granted) {
                onApply(pending)
            } else {
                permissionDenied = true
            }
        } else if (granted) {
            permissionDenied = false
            scanning = true
            scope.launch {
                locationDisabled = !isLocationServiceEnabled(context)
                currentSsid = withContext(Dispatchers.IO) {
                    WifiSsidReader.currentSsid(context)
                }
                scanning = false
            }
        } else {
            scanning = false
            permissionDenied = true
        }
    }

    fun scanCurrentWifiOnce() {
        if (!hasWifiPermissions(context)) {
            permissionDenied = false
            wifiPermissionLauncher.launch(wifiPermissions)
            return
        }
        scanning = true
        scope.launch {
            locationDisabled = !isLocationServiceEnabled(context)
            currentSsid = withContext(Dispatchers.IO) {
                WifiSsidReader.currentSsid(context)
            }
            scanning = false
        }
    }

    fun save() {
        val newSsid = input.trim()
        val merged = if (newSsid.isBlank()) networks else networks + newSsid
        permissionDenied = false
        if (merged.isEmpty() || hasWifiPermissions(context)) {
            onApply(merged)
        } else {
            pendingNetworks = merged
            wifiPermissionLauncher.launch(wifiPermissions)
        }
    }

    LaunchedEffect(Unit) {
        scanCurrentWifiOnce()
    }

    UnifiedDialog(
        title = "Wi-Fi 自动断开",
        onDismissRequest = onDismiss,
        confirmText = "保存",
        onConfirm = ::save,
    ) {
        Text(
            "VPN 已连接时，只要检测到列表中的 Wi-Fi，就会自动停止连接。打开此页面时只读取一次当前 Wi-Fi。",
            style = MaterialTheme.typography.bodyMedium,
            color = AppSemanticColors.muted,
        )
        if (permissionDenied) {
            Spacer(Modifier.height(9.dp))
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    "未获得 Wi-Fi 读取权限，规则暂时无法生效。请重新保存，并允许“附近的设备”；Android 12 及以下需允许位置信息。",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
        Spacer(Modifier.height(11.dp))
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.Wifi,
                    contentDescription = null,
                    tint = AppSemanticColors.blue,
                    modifier = Modifier.size(18.dp),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
                ) {
                    Text(
                        "当前 Wi-Fi",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppSemanticColors.subtle,
                    )
                    Text(
                        when {
                            scanning -> "正在读取…"
                            currentSsid != null -> currentSsid.orEmpty()
                            else -> "系统未返回当前 Wi-Fi"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val ssid = currentSsid
                if (!scanning && ssid != null) {
                    TextButton(
                        onClick = { networks = networks + ssid },
                        enabled = ssid !in networks,
                    ) {
                        Text(if (ssid in networks) "已加入" else "加入")
                    }
                }
            }
        }
        if (!scanning && currentSsid == null) {
            Text(
                if (locationDisabled) {
                    "定位服务当前关闭。一加/Oppo 等系统需要开启定位服务才能返回 Wi-Fi 名称。"
                } else {
                    "系统仍未返回 Wi-Fi 名称，请确认已允许“附近的设备”和精确定位权限。"
                },
                modifier = Modifier.padding(top = 7.dp),
                style = MaterialTheme.typography.labelSmall,
                color = AppSemanticColors.subtle,
            )
            if (locationDisabled) {
                TextButton(onClick = { openLocationSettings(context) }) {
                    Text("打开定位设置")
                }
            }
        }
        Spacer(Modifier.height(11.dp))
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("输入 Wi-Fi 名称（SSID）") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        Button(
            onClick = {
                val value = input.trim()
                if (value.isNotBlank()) {
                    networks = networks + value
                    input = ""
                }
            },
            enabled = input.isNotBlank(),
        ) {
            Text("添加")
        }
        Spacer(Modifier.height(9.dp))
        if (networks.isEmpty()) {
            Text(
                "尚未添加 Wi-Fi。",
                style = MaterialTheme.typography.bodyMedium,
                color = AppSemanticColors.subtle,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                networks.forEach { ssid ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(start = 12.dp, top = 7.dp, bottom = 7.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Wifi,
                            contentDescription = null,
                            tint = AppSemanticColors.blue,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            ssid,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 8.dp),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                        )
                        IconButton(onClick = { networks = networks - ssid }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "删除",
                                tint = AppSemanticColors.rose,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun requiredWifiPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.NEARBY_WIFI_DEVICES,
            Manifest.permission.ACCESS_FINE_LOCATION,
        )
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

private fun hasWifiPermissions(context: Context): Boolean =
    requiredWifiPermissions().all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

private fun isLocationServiceEnabled(context: Context): Boolean {
    val manager = context.getSystemService(LocationManager::class.java) ?: return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        manager.isLocationEnabled
    } else {
        @Suppress("DEPRECATION")
        manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }
}

private fun openLocationSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }.onFailure {
        Toast.makeText(context, "无法打开系统定位设置", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = AppSemanticColors.muted)
        Text(value, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun SettingsDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(AppSemanticColors.line.copy(alpha = 0.7f)),
    )
}

private data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.ImageBitmap,
)

private fun openApplicationSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }.onFailure {
        Toast.makeText(context, "无法打开系统应用设置", Toast.LENGTH_SHORT).show()
    }
}

private const val INSTALLED_APPS_PERMISSION = "com.android.permission.GET_INSTALLED_APPS"

private fun hasInstalledAppsPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context,
        INSTALLED_APPS_PERMISSION,
    ) == PackageManager.PERMISSION_GRANTED

private fun requiresVendorInstalledAppsPermission(): Boolean {
    val identity = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
    return listOf(
        "oneplus",
        "oppo",
        "oplus",
        "realme",
        "vivo",
        "iqoo",
        "xiaomi",
        "redmi",
        "poco",
        "honor",
        "huawei",
        "meizu",
        "nubia",
        "zte",
        "lenovo",
        "blackshark",
        "coolpad",
        "gionee",
        "smartisan",
        "hisense",
        "tcl",
        "transsion",
        "tecno",
        "infinix",
        "itel",
    ).any(identity::contains)
}

private fun loadInstalledApps(context: Context): List<InstalledApp> {
    return context.packageManager
        .getInstalledApplications(PackageManager.GET_META_DATA)
        .asSequence()
        .filter { it.packageName != context.packageName }
        .distinctBy { it.packageName }
        .map {
            InstalledApp(
                it.packageName,
                it.loadLabel(context.packageManager).toString(),
                drawableToImageBitmap(it.loadIcon(context.packageManager)),
            )
        }
        .sortedBy { it.label.lowercase() }
        .toList()
}

private fun drawableToImageBitmap(drawable: android.graphics.drawable.Drawable): androidx.compose.ui.graphics.ImageBitmap {
    val size = 72
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    drawable.setBounds(0, 0, size, size)
    drawable.draw(canvas)
    return bitmap.asImageBitmap()
}

private fun appProxySummary(snapshot: UiSnapshot): String {
    val mode = when (snapshot.settings.appProxyMode) {
        AppProxyMode.ALL -> "全部应用"
        AppProxyMode.INCLUDE -> "白名单"
        AppProxyMode.EXCLUDE -> "黑名单"
    }
    val count = snapshot.settings.appPackages.size
    return if (snapshot.settings.appProxyMode == AppProxyMode.ALL) mode else "$mode · $count 个应用"
}

@Composable
private fun DnsSettingsDialog(
    initialDirectDns: String,
    initialRemoteDns: String,
    onDismiss: () -> Unit,
    onApply: (String, String) -> Unit,
) {
    var directDns by remember { mutableStateOf(initialDirectDns) }
    var remoteDns by remember { mutableStateOf(initialRemoteDns) }
    UnifiedDialog(
        title = "DNS 设置",
        onDismissRequest = onDismiss,
        confirmEnabled = remoteDns.isNotBlank(),
        onConfirm = { onApply(directDns, remoteDns) },
    ) {
        Text(
            "采用默认智能 DNS 逻辑：远程 DNS 作为默认解析，直连域名和绕过内核的流量使用直连 DNS，并启用 FakeDNS。",
            style = MaterialTheme.typography.bodyMedium,
            color = AppSemanticColors.muted,
        )
        Spacer(Modifier.height(11.dp))
        OutlinedTextField(
            value = directDns,
            onValueChange = { directDns = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("直连 DNS") },
            placeholder = { Text("local 或 https://…/dns-query") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        Spacer(Modifier.height(9.dp))
        OutlinedTextField(
            value = remoteDns,
            onValueChange = { remoteDns = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("远程 DNS") },
            placeholder = { Text("https://1.1.1.1/dns-query") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        Text(
            "直连 DNS 默认 local；远程 DNS 默认使用 Cloudflare DoH。",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.labelSmall,
            color = AppSemanticColors.subtle,
        )
    }
}

@Composable
private fun ProxyPortDialog(
    initialPort: Int,
    onDismiss: () -> Unit,
    onApply: (Int) -> Unit,
) {
    var input by remember(initialPort) { mutableStateOf(initialPort.toString()) }
    val parsedPort = input.toIntOrNull()
    val valid = parsedPort != null &&
        parsedPort in AppNetworking.MIN_PROXY_PORT..AppNetworking.MAX_PROXY_PORT

    UnifiedDialog(
        title = "代理端口",
        onDismissRequest = onDismiss,
        confirmText = "保存",
        confirmEnabled = valid,
        onConfirm = {
            parsedPort?.let(onApply)
        },
    ) {
        Text(
            "Mixed 代理使用此端口，应用更新、订阅和规则下载会自动跟随修改。修改后当前连接将重新启动。",
            style = MaterialTheme.typography.bodyMedium,
            color = AppSemanticColors.muted,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = input,
            onValueChange = { value ->
                if (value.length <= 5 && value.all(Char::isDigit)) {
                    input = value
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("端口") },
            supportingText = {
                Text("允许范围 ${AppNetworking.MIN_PROXY_PORT}–${AppNetworking.MAX_PROXY_PORT}")
            },
            isError = input.isNotBlank() && !valid,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(16.dp),
        )
    }
}

@Composable
private fun RuntimeModeDialog(
    selected: RuntimeMode,
    proxyPort: Int,
    onDismiss: () -> Unit,
    onApply: (RuntimeMode) -> Unit,
) {
    ChoiceDialog(
        title = "运行模式",
        selected = selected,
        options = listOf(
            Choice(
                RuntimeMode.VPN,
                "VPN",
                "通过系统 VPN 接管流量，可使用应用代理、分流规则和 TUN。",
            ),
            Choice(
                RuntimeMode.PROXY,
                "仅代理",
                "不使用系统 VPN；启动本地 Mixed 代理 127.0.0.1:$proxyPort，由应用手动连接。",
            ),
        ),
        onDismiss = onDismiss,
        onApply = onApply,
    )
}

@Composable
private fun TunModeDialog(
    selected: TunImplementation,
    onDismiss: () -> Unit,
    onApply: (TunImplementation) -> Unit,
) {
    ChoiceDialog(
        title = "TUN 实现",
        selected = selected,
        options = listOf(
            Choice(
                TunImplementation.GVISOR,
                "gVisor",
                "用户态网络栈，兼容性和默认体验最好。",
            ),
            Choice(
                TunImplementation.SYSTEM,
                "System",
                "使用系统网络栈，资源占用更低，部分设备兼容性不同。",
            ),
            Choice(
                TunImplementation.MIXED,
                "Mixed",
                "混合系统与用户态处理，在性能和兼容性之间折中。",
            ),
        ),
        onDismiss = onDismiss,
        onApply = onApply,
    )
}

private data class Choice<T>(
    val value: T,
    val title: String,
    val description: String,
)

@Composable
private fun <T> ChoiceDialog(
    title: String,
    selected: T,
    options: List<Choice<T>>,
    onDismiss: () -> Unit,
    onApply: (T) -> Unit,
) {
    var value by remember(selected) { mutableStateOf(selected) }
    UnifiedDialog(
        title = title,
        onDismissRequest = onDismiss,
        onConfirm = { onApply(value) },
    ) {
        options.forEach { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { value = option.value }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = value == option.value,
                    onClick = { value = option.value },
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 5.dp),
                ) {
                    Text(option.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        option.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppSemanticColors.muted,
                    )
                }
            }
        }
    }
}

private fun dnsSummary(snapshot: UiSnapshot): String {
    val remote = if (snapshot.settings.remoteDns.contains("1.1.1.1")) {
        "Cloudflare DoH"
    } else {
        snapshot.settings.remoteDns
    }
    return "直连 ${snapshot.settings.directDns} · 远程 $remote"
}

private fun runtimeModeSummary(mode: RuntimeMode, proxyPort: Int): String = when (mode) {
    RuntimeMode.VPN -> "VPN · 接管系统流量"
    RuntimeMode.PROXY -> "仅代理 · 127.0.0.1:$proxyPort"
}

private fun tunModeSummary(mode: TunImplementation): String = when (mode) {
    TunImplementation.GVISOR -> "gVisor · 用户态网络栈"
    TunImplementation.SYSTEM -> "System · 系统网络栈"
    TunImplementation.MIXED -> "Mixed · 混合网络栈"
}

private fun coreVersion(): String = runCatching { Libbox.version() }
    .getOrNull()
    ?.takeUnless { it.isBlank() || it.equals("unknown", ignoreCase = true) }
    ?: "1.14.7"
