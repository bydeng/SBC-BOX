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
import io.singbox.compose.data.AppNetworking
import java.io.File
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class AppUpdate(
    val version: String,
    val tag: String,
    val releaseNotes: String,
    val apkUrl: String,
    val apkSize: Long,
)

data class AppUpdateCheck(
    val update: AppUpdate?,
    val endpoints: List<UpdateEndpointResult>,
    val error: String? = null,
)

private data class EndpointFetchOutcome(
    val update: AppUpdate? = null,
    val failure: Exception? = null,
)

class AppUpdater(private val context: Context) {
    suspend fun findLatestUpdate(
        accelerators: List<UpdateAccelerator>,
        selectedEndpointId: String? = null,
    ): AppUpdateCheck = withContext(Dispatchers.IO) {
        val endpoints = probeEndpointsInternal(LATEST_RELEASE_URL, accelerators)
        val available = endpoints.filter { it.available }
        if (available.isEmpty()) {
            error("无法访问 GitHub 更新服务，请检查网络或添加可用的加速地址")
        }
        val fetchOrder = updateEndpointFetchOrder(endpoints, selectedEndpointId)
        if (selectedEndpointId != null && fetchOrder.isEmpty()) {
            val selectedName = endpoints
                .firstOrNull { it.accelerator.id == selectedEndpointId }
                ?.accelerator
                ?.name
                ?: "所选线路"
            return@withContext AppUpdateCheck(
                update = null,
                endpoints = endpoints,
                error = "$selectedName 当前不可用，请改选其他线路或切换自动选择",
            )
        }

        val outcomes = coroutineScope {
            fetchOrder.map { accelerator ->
                async(Dispatchers.IO) {
                    try {
                        EndpointFetchOutcome(update = fetchLatestUpdate(accelerator))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        EndpointFetchOutcome(failure = failure)
                    }
                }
            }.awaitAll()
        }
        val newest = outcomes
            .mapNotNull { it.update }
            .maxWithOrNull { first, second ->
                VersionComparator.compare(first.version, second.version)
            }
        if (newest != null) {
            return@withContext AppUpdateCheck(newest, endpoints)
        }
        if (outcomes.any { it.failure == null }) {
            return@withContext AppUpdateCheck(null, endpoints)
        }
        val lastFailure = outcomes.mapNotNull { it.failure }.firstOrNull()
        if (selectedEndpointId != null) {
            return@withContext AppUpdateCheck(
                update = null,
                endpoints = endpoints,
                error = "所选线路检查更新失败：${lastFailure?.message ?: "未知错误"}",
            )
        }
        error("检查更新失败：${lastFailure?.message ?: "所有线路均不可用"}")
    }

    suspend fun probeEndpoints(
        targetUrl: String,
        accelerators: List<UpdateAccelerator>,
    ): List<UpdateEndpointResult> = probeEndpointsInternal(targetUrl, accelerators)

    private fun fetchLatestUpdate(accelerator: UpdateAccelerator): AppUpdate? {
        val connection = openConnection(buildAcceleratedUrl(LATEST_RELEASE_URL, accelerator))
        try {
            if (connection.responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                error("无法访问公开的 GitHub Release，请确认仓库可公开访问")
            }
            if (connection.responseCode !in 200..299) {
                error("检查更新失败（HTTP ${connection.responseCode}）")
            }
            val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val tag = release.optString("tag_name").trim()
            if (tag.isBlank()) error("更新接口返回内容无效")
            val version = tag.removePrefix("v").trim()
            if (!VersionComparator.isNewer(version, BuildConfig.VERSION_NAME)) {
                return null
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
            val apkUrl = apkAsset.getString("browser_download_url").trim()
            if (!apkUrl.startsWith("https://", ignoreCase = true)) {
                error("更新接口返回了不安全的下载地址")
            }

            return AppUpdate(
                version = version,
                tag = tag,
                releaseNotes = release.opt("body")
                    ?.takeUnless { it == JSONObject.NULL }
                    ?.toString()
                    ?.trim()
                    .orEmpty(),
                apkUrl = apkUrl,
                apkSize = apkAsset.optLong("size"),
            )
        } finally {
            connection.disconnect()
        }
    }

    suspend fun download(
        update: AppUpdate,
        accelerators: List<UpdateAccelerator>,
        onEndpoint: suspend (UpdateAccelerator) -> Unit,
        onProgress: suspend (Int?) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        if (accelerators.isEmpty()) {
            error("没有可用的下载线路，请先重新检测延迟")
        }
        val directory = File(context.cacheDir, UPDATE_DIRECTORY).apply { mkdirs() }
        val target = File(directory, "SBC-BOX-${update.version}.apk")
        val partial = File(directory, "${target.name}.part")
        var lastFailure: Exception? = null

        for (accelerator in accelerators) {
            partial.delete()
            target.delete()
            try {
                onEndpoint(accelerator)
                onProgress(null)
                return@withContext downloadFromEndpoint(
                    update = update,
                    accelerator = accelerator,
                    target = target,
                    partial = partial,
                    onProgress = onProgress,
                )
            } catch (cancelled: CancellationException) {
                partial.delete()
                target.delete()
                throw cancelled
            } catch (failure: Exception) {
                partial.delete()
                target.delete()
                lastFailure = failure
            }
        }
        error("所有下载线路均失败：${lastFailure?.message ?: "未知错误"}")
    }

    private suspend fun downloadFromEndpoint(
        update: AppUpdate,
        accelerator: UpdateAccelerator,
        target: File,
        partial: File,
        onProgress: suspend (Int?) -> Unit,
    ): File {
        val connection = openConnection(
            rawUrl = buildAcceleratedUrl(update.apkUrl, accelerator),
            configure = { request ->
                request.setRequestProperty("Accept", "application/octet-stream, */*;q=0.8")
                request.setRequestProperty("Accept-Encoding", "identity")
                request.useCaches = false
            },
        )
        try {
            if (connection.responseCode !in 200..299) {
                error("下载 APK 失败（HTTP ${connection.responseCode}）")
            }
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: update.apkSize
            var copied = 0L
            var lastProgress = -1
            val coroutineContext = currentCoroutineContext()
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        coroutineContext.ensureActive()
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
            return target
        } finally {
            connection.disconnect()
            partial.delete()
        }
    }

    private suspend fun probeEndpointsInternal(
        targetUrl: String,
        accelerators: List<UpdateAccelerator>,
    ): List<UpdateEndpointResult> = coroutineScope {
        accelerators.map { accelerator ->
            async(Dispatchers.IO) {
                probeEndpoint(targetUrl, accelerator)
            }
        }.awaitAll().let(::sortUpdateEndpointResults)
    }

    private fun probeEndpoint(
        targetUrl: String,
        accelerator: UpdateAccelerator,
    ): UpdateEndpointResult {
        val startedAt = System.nanoTime()
        var connection: HttpURLConnection? = null
        return try {
            val activeConnection = openConnection(
                rawUrl = buildAcceleratedUrl(targetUrl, accelerator),
                connectTimeoutMs = PROBE_TIMEOUT_MS,
                readTimeoutMs = PROBE_TIMEOUT_MS,
                configure = { request ->
                    request.setRequestProperty("Range", "bytes=0-1023")
                    request.setRequestProperty("Accept-Encoding", "identity")
                    request.useCaches = false
                },
            )
            connection = activeConnection
            val responseCode = activeConnection.responseCode
            if (responseCode !in 200..299) error("HTTP $responseCode")
            val buffer = ByteArray(PROBE_BYTES)
            var received = 0
            activeConnection.inputStream.use { input ->
                while (received < buffer.size) {
                    val count = input.read(buffer, received, buffer.size - received)
                    if (count < 0) break
                    received += count
                }
            }
            if (received == 0) error("返回内容为空")
            when {
                targetUrl.substringBefore('?').endsWith(".apk", ignoreCase = true) -> {
                    if (received < 2 ||
                        buffer[0] != 'P'.code.toByte() ||
                        buffer[1] != 'K'.code.toByte()
                    ) {
                        error("返回内容不是有效的 APK")
                    }
                }
                targetUrl.contains("api.github.com/repos/") -> {
                    val firstContent = buffer.take(received)
                        .firstOrNull { !it.toInt().toChar().isWhitespace() }
                    if (firstContent != '{'.code.toByte()) {
                        error("返回内容不是有效的 JSON")
                    }
                }
            }
            val latencyMs = ((System.nanoTime() - startedAt) / 1_000_000L)
                .coerceAtLeast(1L)
            UpdateEndpointResult(
                accelerator = accelerator,
                latencyMs = latencyMs,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            UpdateEndpointResult(
                accelerator = accelerator,
                latencyMs = null,
                error = when (failure) {
                    is SocketTimeoutException -> "连接超时"
                    else -> failure.message?.takeIf { it.isNotBlank() } ?: "连接失败"
                },
            )
        } finally {
            connection?.disconnect()
        }
    }

    fun canInstallPackages(): Boolean =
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

    private fun openConnection(
        rawUrl: String,
        connectTimeoutMs: Int = CONNECT_TIMEOUT_MS,
        readTimeoutMs: Int = READ_TIMEOUT_MS,
        configure: ((HttpURLConnection) -> Unit)? = null,
    ): HttpURLConnection {
        var url = URL(rawUrl)
        repeat(MAX_REDIRECTS + 1) { redirect ->
            val connection = AppNetworking.openConnection(url)
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.setRequestProperty(
                "Accept",
                "application/vnd.github+json, application/octet-stream;q=0.9, */*;q=0.8",
            )
            connection.setRequestProperty(
                "User-Agent",
                "SBC-BOX/${BuildConfig.VERSION_NAME}",
            )
            configure?.invoke(connection)
            val responseCode = try {
                connection.responseCode
            } catch (failure: Throwable) {
                connection.disconnect()
                throw failure
            }
            when (responseCode) {
                HttpURLConnection.HTTP_MOVED_PERM,
                HttpURLConnection.HTTP_MOVED_TEMP,
                HttpURLConnection.HTTP_SEE_OTHER,
                307,
                308,
                -> {
                    val location = connection.getHeaderField("Location")
                    connection.disconnect()
                    if (location.isNullOrBlank()) error("更新服务器返回了无效跳转")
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

    companion object {
        const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/bydeng/SBC-BOX/releases/latest"
        private const val UPDATE_DIRECTORY = "updates"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val PROBE_TIMEOUT_MS = 8_000
        private const val PROBE_BYTES = 1_024
        private const val MAX_REDIRECTS = 5
        private const val MIN_APK_SIZE = 1_000_000L
    }
}
