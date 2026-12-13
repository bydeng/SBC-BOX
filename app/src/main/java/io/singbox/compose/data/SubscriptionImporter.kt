package io.singbox.compose.data

import java.net.HttpURLConnection
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SubscriptionImporter {
    suspend fun fetch(url: String): List<ProxyProfile> = withContext(Dispatchers.IO) {
        val uri = URI(url.trim())
        require(uri.scheme.equals("https", ignoreCase = true)) {
            "为保证安全，订阅地址必须使用 HTTPS"
        }
        val connection = (uri.toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 18_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "SBC-BOX/0.1")
            setRequestProperty("Accept", "*/*")
        }
        try {
            val code = connection.responseCode
            require(code in 200..299) { "订阅返回 HTTP $code" }
            require(connection.contentLengthLong <= MAX_SUBSCRIPTION_SIZE) {
                "订阅内容超过 8 MB"
            }
            val content = connection.inputStream.bufferedReader().use { reader ->
                val buffer = CharArray(8 * 1024)
                val output = StringBuilder()
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    output.append(buffer, 0, count)
                    require(output.length <= MAX_SUBSCRIPTION_SIZE) {
                        "订阅内容超过 8 MB"
                    }
                }
                output.toString()
            }
            ShareLinkParser.parseMany(content)
        } finally {
            connection.disconnect()
        }
    }

    fun nameFromUrl(url: String): String = runCatching {
        val uri = URI(url)
        val segment = uri.path
            ?.trimEnd('/')
            ?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() }
        segment
            ?.let { URLDecoder.decode(it, StandardCharsets.UTF_8.name()) }
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: uri.host
            ?: "订阅"
    }.getOrDefault("订阅")

    private const val MAX_SUBSCRIPTION_SIZE = 8 * 1024 * 1024
}
