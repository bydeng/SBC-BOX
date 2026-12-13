package io.singbox.compose.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import io.singbox.compose.BuildConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class AppUpdate(
    val version: String,
    val tag: String,
    val releaseNotes: String,
    val apkUrl: String,
    val apkSize: Long,
)

class AppUpdater(private val context: Context) {
    suspend fun findLatestUpdate(): AppUpdate? = withContext(Dispatchers.IO) {
        val connection = openConnection(LATEST_RELEASE_URL)
        try {
            if (connection.responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                error("无法访问公开的 GitHub Release，请确认仓库可公开访问")
            }
            if (connection.responseCode !in 200..299) {
                error("检查更新失败（HTTP ${connection.responseCode}）")
            }
            val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val tag = release.optString("tag_name").trim()
            val version = tag.removePrefix("v").trim()
            if (!isNewerVersion(version, BuildConfig.VERSION_NAME)) {
                return@withContext null
            }
            val assets = release.optJSONArray("assets")
                ?: error("最新版本没有可下载的文件")
            val apkAsset = buildList {
                for (index in 0 until assets.length()) {
                    add(assets.getJSONObject(index))
                }
            }.firstOrNull {
                it.optString("name").endsWith(".apk", ignoreCase = true)
            } ?: error("最新版本没有 APK 文件")

            AppUpdate(
                version = version,
                tag = tag,
                releaseNotes = release.opt("body")
                    ?.takeUnless { it == JSONObject.NULL }
                    ?.toString()
                    ?.trim()
                    .orEmpty(),
                apkUrl = apkAsset.getString("browser_download_url"),
                apkSize = apkAsset.optLong("size"),
            )
        } finally {
            connection.disconnect()
        }
    }

    suspend fun download(
        update: AppUpdate,
        onProgress: suspend (Int?) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, UPDATE_DIRECTORY).apply { mkdirs() }
        val target = File(directory, "SBC-BOX-${update.version}.apk")
        val partial = File(directory, "${target.name}.part")
        partial.delete()

        val connection = openConnection(update.apkUrl)
        try {
            if (connection.responseCode !in 200..299) {
                error("下载 APK 失败（HTTP ${connection.responseCode}）")
            }
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: update.apkSize
            var copied = 0L
            var lastProgress = -1
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        copied += count
                        if (total > 0) {
                            val progress = ((copied * 100L) / total).toInt().coerceIn(0, 100)
                            if (progress != lastProgress) {
                                lastProgress = progress
                                onProgress(progress)
                            }
                        }
                    }
                }
            }
            if (copied < MIN_APK_SIZE) error("下载的 APK 文件不完整")
            if (target.exists()) target.delete()
            if (!partial.renameTo(target)) {
                partial.copyTo(target, overwrite = true)
                partial.delete()
            }
            validateDownloadedApk(target)
            target
        } finally {
            connection.disconnect()
            partial.delete()
        }
    }

    fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    fun installPermissionIntent(): Intent {
        val packageUri = Uri.parse("package:${context.packageName}")
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, packageUri)
        return intent.takeIf {
            it.resolveActivity(context.packageManager) != null
        } ?: Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
    }

    fun installIntent(apk: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun validateDownloadedApk(apk: File) {
        val packageManager = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archive = packageManager.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: error("无法读取下载的 APK")
        if (archive.packageName != context.packageName) {
            error("下载文件的包名不匹配")
        }
        val installed = packageManager.getPackageInfo(context.packageName, flags)
        if (versionCode(archive) <= versionCode(installed)) {
            error("下载的 APK 版本不高于当前版本")
        }
        val installedSigners = signerHashes(installed)
        val archiveSigners = signerHashes(archive)
        if (installedSigners.isEmpty() || installedSigners != archiveSigners) {
            error("APK 签名与当前版本不一致，无法覆盖安装")
        }
    }

    private fun versionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }

    private fun signerHashes(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners.orEmpty()
        } else {
            @Suppress("DEPRECATION")
            info.signatures.orEmpty()
        }
        return signatures.mapTo(mutableSetOf()) { signature ->
            MessageDigest.getInstance("SHA-256")
                .digest(signature.toByteArray())
                .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
        }
    }

    private fun openConnection(rawUrl: String): HttpURLConnection {
        var url = URL(rawUrl)
        repeat(MAX_REDIRECTS + 1) { redirect ->
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty(
                "User-Agent",
                "SBC-BOX/${BuildConfig.VERSION_NAME}",
            )
            when (connection.responseCode) {
                HttpURLConnection.HTTP_MOVED_PERM,
                HttpURLConnection.HTTP_MOVED_TEMP,
                HttpURLConnection.HTTP_SEE_OTHER,
                307,
                308,
                -> {
                    val location = connection.getHeaderField("Location")
                        ?: error("更新服务器返回了无效跳转")
                    connection.disconnect()
                    url = URL(url, location)
                }
                else -> return connection
            }
            if (redirect == MAX_REDIRECTS) {
                error("更新服务器跳转次数过多")
            }
        }
        error("无法连接更新服务器")
    }

    private fun isNewerVersion(candidate: String, current: String): Boolean {
        val candidateParts = candidate.versionParts()
        val currentParts = current.versionParts()
        val length = maxOf(candidateParts.size, currentParts.size)
        for (index in 0 until length) {
            val candidatePart = candidateParts.getOrElse(index) { 0 }
            val currentPart = currentParts.getOrElse(index) { 0 }
            if (candidatePart != currentPart) return candidatePart > currentPart
        }
        return false
    }

    private fun String.versionParts(): List<Int> =
        substringBefore('-')
            .split('.')
            .mapNotNull { it.toIntOrNull() }

    private companion object {
        const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/bydeng/SBC-BOX/releases/latest"
        const val UPDATE_DIRECTORY = "updates"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
        const val MAX_REDIRECTS = 5
        const val MIN_APK_SIZE = 1_000_000L
    }
}
