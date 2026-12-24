package io.singbox.compose.data

import android.content.Context
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.zip.InflaterInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

object RuleDownloader {
    private const val MAX_RULE_SIZE = 32 * 1024 * 1024
    private const val MAX_SOURCE_RULE_SIZE = 8 * 1024 * 1024
    private const val MAX_DECOMPRESSED_RULE_SIZE = 64 * 1024 * 1024
    private const val SRS_MIN_VERSION = 1
    private const val SRS_MAX_VERSION = 5
    private val network = HttpFetcher.create()
    private val fileMutex = Mutex()

    suspend fun download(
        context: Context,
        name: String,
        sourceUrl: String,
        targetProfileId: String?,
    ): CustomRouteRule = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            val id = UUID.randomUUID().toString()
            val folder = File(context.filesDir, "rules/custom").apply { mkdirs() }
            val downloaded = downloadAndValidate(
                folder = folder,
                safeId = id,
                sourceUrl = sourceUrl,
            )
            CustomRouteRule(
                id = id,
                name = name.trim().ifBlank { "自定义规则" },
                sourceUrl = sourceUrl.trim(),
                localPath = downloaded.first.absolutePath,
                format = downloaded.second,
                targetProfileId = targetProfileId,
            )
        }
    }

    suspend fun update(
        context: Context,
        rule: CustomRouteRule,
    ): CustomRouteRule = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            val folder = File(context.filesDir, "rules/custom").apply { mkdirs() }
            val safeId = rule.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val downloaded = downloadAndValidate(
                folder = folder,
                safeId = safeId,
                sourceUrl = rule.sourceUrl,
            )
            val target = downloaded.first
            val format = downloaded.second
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
    }

    data class UpdateOutcome(
        val updatedRules: List<CustomRouteRule>,
        val failedCount: Int,
        val firstError: String,
    )

    /**
     * Shared sequential rule-set refresh used by both UI shells and the
     * built-in rule refresher. Cancellation is rethrown so a disposed screen
     * never records bogus failures or applies partial results.
     */
    suspend fun updateEach(
        context: Context,
        rules: List<CustomRouteRule>,
        onProgress: (index: Int, rule: CustomRouteRule) -> Unit = { _, _ -> },
    ): UpdateOutcome {
        val updated = mutableListOf<CustomRouteRule>()
        var failures = 0
        var firstError = ""
        rules.forEachIndexed { index, rule ->
            onProgress(index, rule)
            val result = try {
                update(context, rule)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                failures++
                if (firstError.isBlank()) firstError = error.message.orEmpty()
                null
            } ?: return@forEachIndexed
            updated += result
        }
        return UpdateOutcome(updated, failures, firstError)
    }

    private suspend fun downloadAndValidate(
        folder: File,
        safeId: String,
        sourceUrl: String,
    ): Pair<File, RuleSetFormat> {
        val raw = File(folder, "$safeId.download")
        val temporary = File(folder, "$safeId.part")
        try {
            network.download(
                request = HttpRequestSpec(
                    url = sourceUrl.trim(),
                    connectTimeoutMs = 12_000,
                    readTimeoutMs = 25_000,
                    maxResponseBytes = MAX_RULE_SIZE.toLong(),
                    accept = "*/*",
                    userAgent = "SBC-BOX/0.1",
                ),
                temporaryFile = temporary,
                targetFile = raw,
            )
            val format = detectFormat(raw)
            val extension = if (format == RuleSetFormat.BINARY) "srs" else "json"
            val target = File(folder, "$safeId.$extension")
            replaceAtomically(raw, target)
            return target to format
        } finally {
            raw.delete()
            temporary.delete()
        }
    }

    private fun replaceAtomically(source: File, target: File) {
        try {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }

    internal fun detectFormat(file: File): RuleSetFormat {
        val header = readHeader(file, 4)
        require(header.size == 4) { "规则文件为空或格式无效" }
        if (header[0] == 'S'.code.toByte() &&
            header[1] == 'R'.code.toByte() &&
            header[2] == 'S'.code.toByte()
        ) {
            validateBinaryRuleSet(file, header[3].toInt() and 0xFF)
            return RuleSetFormat.BINARY
        }
        require(file.length() <= MAX_SOURCE_RULE_SIZE) {
            "JSON 规则集超过大小限制（${MAX_SOURCE_RULE_SIZE / (1024 * 1024)}MB）"
        }
        val text = file.readText(Charsets.UTF_8).trimStart()
        require(text.startsWith("{")) { "仅支持 sing-box .srs 或 source JSON 规则集" }
        val root = try {
            JSONObject(text)
        } catch (error: Exception) {
            throw IllegalArgumentException("JSON 规则集格式无效", error)
        }
        require(root.has("rules")) { "JSON 规则集中缺少 rules 字段" }
        return RuleSetFormat.SOURCE
    }

    private fun readHeader(file: File, count: Int): ByteArray {
        val header = ByteArray(count)
        var offset = 0
        FileInputStream(file).use { input ->
            while (offset < count) {
                val read = input.read(header, offset, count - offset)
                if (read < 0) break
                offset += read
            }
        }
        return if (offset == count) header else header.copyOf(offset)
    }

    private fun validateBinaryRuleSet(file: File, version: Int) {
        require(version in SRS_MIN_VERSION..SRS_MAX_VERSION) {
            "不支持的 SRS 版本：$version"
        }
        var totalBytes = 0L
        try {
            FileInputStream(file).use { raw ->
                val header = ByteArray(4)
                var offset = 0
                while (offset < header.size) {
                    val read = raw.read(header, offset, header.size - offset)
                    if (read < 0) break
                    offset += read
                }
                require(offset == header.size) { "SRS 规则文件不完整" }
                InflaterInputStream(raw).use { inflater ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        val count = inflater.read(buffer)
                        if (count < 0) break
                        totalBytes += count
                        require(totalBytes <= MAX_DECOMPRESSED_RULE_SIZE) {
                            "SRS 规则文件解压后过大"
                        }
                    }
                }
            }
        } catch (error: IOException) {
            throw IllegalArgumentException("SRS 规则文件损坏或不完整", error)
        }
        require(totalBytes > 0) { "SRS 规则文件内容为空" }
    }
}
