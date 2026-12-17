package io.singbox.compose.data

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

object RuleDownloader {
    private const val MAX_RULE_SIZE = 32 * 1024 * 1024

    suspend fun download(
        context: Context,
        name: String,
        sourceUrl: String,
        targetProfileId: String?,
    ): CustomRouteRule = withContext(Dispatchers.IO) {
        val uri = URI(sourceUrl.trim())
        require(uri.scheme.equals("https", ignoreCase = true)) {
            "为保证安全，规则 URL 必须使用 HTTPS"
        }
        val bytes = fetch(AppNetworking.openConnection(uri.toURL()))
        val format = detectFormat(bytes)
        val id = UUID.randomUUID().toString()
        val folder = File(context.filesDir, "rules/custom").apply { mkdirs() }
        val extension = if (format == RuleSetFormat.BINARY) "srs" else "json"
        val file = File(folder, "$id.$extension")
        runCatching { file.writeBytes(bytes) }
            .onFailure {
                file.delete()
                throw it
            }
        CustomRouteRule(
            id = id,
            name = name.trim().ifBlank { "自定义规则" },
            sourceUrl = sourceUrl.trim(),
            localPath = file.absolutePath,
            format = format,
            targetProfileId = targetProfileId,
        )
    }

    suspend fun update(
        context: Context,
        rule: CustomRouteRule,
    ): CustomRouteRule = withContext(Dispatchers.IO) {
        val uri = URI(rule.sourceUrl.trim())
        require(uri.scheme.equals("https", ignoreCase = true)) {
            "为保证安全，规则 URL 必须使用 HTTPS"
        }
        val bytes = fetch(AppNetworking.openConnection(uri.toURL()))
        val format = detectFormat(bytes)
        val folder = File(context.filesDir, "rules/custom").apply { mkdirs() }
        val safeId = rule.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val extension = if (format == RuleSetFormat.BINARY) "srs" else "json"
        val target = File(folder, "$safeId.$extension")
        val temporary = File(folder, "$safeId.tmp")
        runCatching {
            temporary.writeBytes(bytes)
            try {
                Files.move(
                    temporary.toPath(),
                    target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(
                    temporary.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
        }.onFailure {
            temporary.delete()
            throw it
        }
        val previous = File(rule.localPath)
        if (previous.absolutePath != target.absolutePath) {
            previous.delete()
        }
        rule.copy(
            localPath = target.absolutePath,
            format = format,
            updatedAt = System.currentTimeMillis(),
        )
    }

    private fun fetch(connection: HttpURLConnection): ByteArray {
        connection.connectTimeout = 12_000
        connection.readTimeout = 25_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", "SBC-BOX/0.1")
        connection.setRequestProperty("Accept", "*/*")
        try {
            val code = connection.responseCode
            require(code in 200..299) { "规则下载失败：HTTP $code" }
            require(connection.contentLengthLong <= MAX_RULE_SIZE) { "规则文件超过 32 MB" }
            return connection.inputStream.use { input ->
                val initialCapacity = connection.contentLengthLong
                    .toInt()
                    .coerceIn(16 * 1024, MAX_RULE_SIZE)
                val output = java.io.ByteArrayOutputStream(initialCapacity)
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                    require(output.size() <= MAX_RULE_SIZE) { "规则文件超过 32 MB" }
                }
                output.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun detectFormat(bytes: ByteArray): RuleSetFormat {
        require(bytes.size >= 3) { "规则文件为空或格式无效" }
        if (bytes[0] == 'S'.code.toByte() &&
            bytes[1] == 'R'.code.toByte() &&
            bytes[2] == 'S'.code.toByte()
        ) {
            return RuleSetFormat.BINARY
        }
        val text = bytes.toString(Charsets.UTF_8).trimStart()
        require(text.startsWith("{")) { "仅支持 sing-box .srs 或 source JSON 规则集" }
        val root = JSONObject(text)
        require(root.has("rules")) { "JSON 规则集中缺少 rules 字段" }
        return RuleSetFormat.SOURCE
    }
}
