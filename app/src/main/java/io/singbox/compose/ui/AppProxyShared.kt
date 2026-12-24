package io.singbox.compose.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import io.singbox.compose.data.AppProxyMode
import io.singbox.compose.data.ProxyAppDefaults
import io.singbox.compose.data.UiSnapshot

internal const val INSTALLED_APPS_PERMISSION = "com.android.permission.GET_INSTALLED_APPS"

internal data class InstalledAppEntry(
    val packageName: String,
    val label: String,
    val categoryLabels: List<String>,
    val icon: ImageBitmap? = null,
)

internal fun hasInstalledAppsPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context,
        INSTALLED_APPS_PERMISSION,
    ) == PackageManager.PERMISSION_GRANTED

internal fun requiresVendorInstalledAppsPermission(): Boolean {
    val identity = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
    return listOf(
        "oneplus", "oppo", "oplus", "realme", "vivo", "iqoo", "xiaomi",
        "redmi", "poco", "honor", "huawei", "meizu", "nubia", "zte",
        "lenovo", "blackshark", "coolpad", "gionee", "smartisan", "hisense",
        "tcl", "transsion", "tecno", "infinix", "itel",
    ).any(identity::contains)
}

internal fun openApplicationSettings(context: Context) {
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

internal fun loadInstalledApps(
    context: Context,
    includeIcons: Boolean,
): List<InstalledAppEntry> {
    val packageManager = context.packageManager
    val browserPackages = ProxyAppDefaults.browserCategoryPackages(packageManager)
    return packageManager
        .getInstalledApplications(PackageManager.GET_META_DATA)
        .asSequence()
        .filter { it.packageName != context.packageName }
        .distinctBy { it.packageName }
        .map { app ->
            InstalledAppEntry(
                packageName = app.packageName,
                label = app.loadLabel(packageManager).toString(),
                categoryLabels = ProxyAppDefaults.recommendationLabels(
                    packageName = app.packageName,
                    browserCategory = app.packageName in browserPackages,
                ),
                icon = if (includeIcons) {
                    drawableToImageBitmap(app.loadIcon(packageManager))
                } else {
                    null
                },
            )
        }
        .sortedBy { it.label.lowercase() }
        .toList()
}

internal fun filterInstalledApps(
    apps: List<InstalledAppEntry>,
    query: String,
    selected: Set<String>,
): List<InstalledAppEntry> = apps.asSequence()
    .filter {
        query.isBlank() ||
            it.label.contains(query, ignoreCase = true) ||
            it.packageName.contains(query, ignoreCase = true)
    }
    .sortedWith(
        compareByDescending<InstalledAppEntry> { it.packageName in selected }
            .thenBy { it.label.lowercase() }
            .thenBy { it.packageName },
    )
    .toList()

internal fun appProxySummary(snapshot: UiSnapshot): String {
    val mode = when (snapshot.settings.appProxyMode) {
        AppProxyMode.ALL -> "全部应用"
        AppProxyMode.INCLUDE -> "白名单"
        AppProxyMode.EXCLUDE -> "黑名单"
    }
    val count = snapshot.settings.appPackages.size
    return if (snapshot.settings.appProxyMode == AppProxyMode.ALL) mode else "$mode · $count 个应用"
}

private fun drawableToImageBitmap(drawable: android.graphics.drawable.Drawable): ImageBitmap {
    val size = 72
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    drawable.setBounds(0, 0, size, size)
    drawable.draw(canvas)
    return bitmap.asImageBitmap()
}
