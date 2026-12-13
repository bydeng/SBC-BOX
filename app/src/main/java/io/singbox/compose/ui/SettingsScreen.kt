package io.singbox.compose.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.wifi.WifiManager
import android.os.Build
import android.app.StatusBarManager
import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.nekohasekai.libbox.Libbox
import io.singbox.compose.core.QuickToggleTileService
import io.singbox.compose.data.AppProxyMode
import io.singbox.compose.data.ProxyProfile
import io.singbox.compose.data.ThemeMode
import io.singbox.compose.data.UiSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    snapshot: UiSnapshot,
    onTheme: (ThemeMode) -> Unit,
    onAppProxy: (AppProxyMode, Set<String>) -> Unit,
    onBlockedWifi: (Set<String>) -> Unit,
    onOpenNodes: () -> Unit,
    onRequestWifiPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showApps by remember { mutableStateOf(false) }
    var showWifi by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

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
        ProfileSummary(
            profile = snapshot.selectedProfile,
            onClick = onOpenNodes,
        )
        Spacer(Modifier.height(15.dp))
        SectionHeading("莫兰迪主题", AppSemanticColors.sage)
        Spacer(Modifier.height(8.dp))
        ThemeSelector(snapshot.settings.themeMode, onTheme)
        Spacer(Modifier.height(15.dp))
        SectionHeading("连接与隐私", AppSemanticColors.blue)
        Spacer(Modifier.height(8.dp))
        SectionCard {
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
                onClick = { showApps = true },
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
            SettingsDivider()
            SettingsRow(
                title = "快捷设置磁贴",
                subtitle = "在控制中心一键连接或断开",
                leading = {
                    Icon(
                        Icons.Rounded.GridView,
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
                onClick = { requestQuickTile(context) },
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
                        Icons.Rounded.Info,
                        contentDescription = null,
                        tint = AppSemanticColors.subtle,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = { showAbout = true },
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "SingBox Compose · 0.1.0\n独立客户端，不影响原 NekoBox 安装",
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
            onDismiss = { showApps = false },
            onApply = { mode, packages ->
                onAppProxy(mode, packages)
                showApps = false
            },
        )
    }

    if (showWifi) {
        WifiFilterDialog(
            initialNetworks = snapshot.settings.blockedWifiSsids,
            onDismiss = { showWifi = false },
            onRequestPermission = onRequestWifiPermission,
            onApply = {
                onBlockedWifi(it)
                showWifi = false
            },
        )
    }

    if (showAbout) {
        UnifiedDialog(
            title = "关于 SingBox",
            onDismissRequest = { showAbout = false },
            confirmText = "知道了",
            onConfirm = { showAbout = false },
        ) {
            InfoLine("应用版本", "0.1.0")
            InfoLine("内核版本", coreVersion())
            InfoLine("内核架构", "arm64-v8a")
            InfoLine("内核提交", "36c518d82feb")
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
private fun ProfileSummary(profile: ProxyProfile?, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(AppSemanticColors.sageSoft),
                contentAlignment = Alignment.Center,
            ) {
                SingBoxPackageMark(Modifier.size(29.dp), AppSemanticColors.sage)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            ) {
                Text(
                    profile?.name ?: "本地配置",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    profile?.let { "${it.type.label} · ${it.host}" } ?: "尚未导入节点",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppSemanticColors.muted,
                    maxLines = 1,
                )
            }
            Icon(
                Icons.Rounded.ArrowForwardIos,
                contentDescription = null,
                tint = AppSemanticColors.subtle,
                modifier = Modifier.size(15.dp),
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
    onDismiss: () -> Unit,
    onApply: (AppProxyMode, Set<String>) -> Unit,
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(initialMode) }
    var selected by remember { mutableStateOf(initialPackages) }
    var search by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { loadLaunchableApps(context) }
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
                AppProxyMode.INCLUDE -> "仅勾选的应用经过 VPN。未选择应用时按“全部”处理。"
                AppProxyMode.EXCLUDE -> "勾选的应用不经过 VPN，其余应用正常代理。"
            },
            modifier = Modifier.padding(top = 8.dp, bottom = 9.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = AppSemanticColors.muted,
        )
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("搜索应用") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 330.dp),
        ) {
            items(filtered, key = { it.packageName }) { app ->
                val checked = app.packageName in selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selected = if (checked) selected - app.packageName else selected + app.packageName
                        }
                        .padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            app.label.take(1).uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = AppSemanticColors.blue,
                        )
                    }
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
                            selected = if (value) selected + app.packageName else selected - app.packageName
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun WifiFilterDialog(
    initialNetworks: Set<String>,
    onDismiss: () -> Unit,
    onRequestPermission: () -> Unit,
    onApply: (Set<String>) -> Unit,
) {
    val context = LocalContext.current
    var networks by remember { mutableStateOf(initialNetworks) }
    var input by remember { mutableStateOf("") }
    var currentSsid by remember { mutableStateOf<String?>(null) }
    var permissionHint by remember { mutableStateOf(false) }

    UnifiedDialog(
        title = "Wi-Fi 自动断开",
        onDismissRequest = onDismiss,
        confirmText = "保存",
        onConfirm = { onApply(networks) },
    ) {
        Text(
            "VPN 已连接时，只要检测到列表中的 Wi-Fi，就会自动停止连接。手动添加可避开位置权限。",
            style = MaterialTheme.typography.bodyMedium,
            color = AppSemanticColors.muted,
        )
        Spacer(Modifier.height(11.dp))
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("输入 Wi-Fi 名称（SSID）") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
            TextButton(
                onClick = {
                    val ssid = readCurrentSsid(context)
                    currentSsid = ssid
                    if (ssid == null) {
                        permissionHint = true
                        onRequestPermission()
                    } else {
                        networks = networks + ssid
                    }
                },
            ) {
                Text(if (currentSsid == null) "使用当前 Wi-Fi" else "添加 $currentSsid")
            }
        }
        if (permissionHint) {
            Text(
                "读取 Wi-Fi 名称需要附近设备/位置权限。授权后再次点击“使用当前 Wi-Fi”。",
                style = MaterialTheme.typography.labelSmall,
                color = AppSemanticColors.sand,
            )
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

private data class InstalledApp(val packageName: String, val label: String)

private fun loadLaunchableApps(context: Context): List<InstalledApp> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return context.packageManager
        .queryIntentActivities(intent, PackageManager.MATCH_ALL)
        .asSequence()
        .filter { it.activityInfo.packageName != context.packageName }
        .distinctBy { it.activityInfo.packageName }
        .map {
            InstalledApp(
                it.activityInfo.packageName,
                it.loadLabel(context.packageManager).toString(),
            )
        }
        .sortedBy { it.label.lowercase() }
        .toList()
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

@SuppressLint("MissingPermission")
private fun readCurrentSsid(context: Context): String? {
    val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    if (!granted) return null
    val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        ?: return null
    val raw = runCatching { wifi.connectionInfo.ssid }.getOrNull() ?: return null
    return raw.trim('"').takeIf { it.isNotBlank() && it != "<unknown ssid>" }
}

private fun requestQuickTile(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val manager = context.getSystemService(StatusBarManager::class.java)
        manager.requestAddTileService(
            ComponentName(context, QuickToggleTileService::class.java),
            "SingBox",
            Icon.createWithResource(context, io.singbox.compose.R.drawable.ic_notification),
            context.mainExecutor,
        ) { result ->
            val message = when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "已添加快捷磁贴"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "快捷磁贴已存在"
                else -> "未添加快捷磁贴"
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    } else {
        Toast.makeText(context, "请从系统控制中心编辑快捷开关", Toast.LENGTH_LONG).show()
    }
}

private fun coreVersion(): String = runCatching { Libbox.version() }
    .getOrNull()
    ?.takeUnless { it.isBlank() || it.equals("unknown", ignoreCase = true) }
    ?: "1.14.7"
