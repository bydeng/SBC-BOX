package io.singbox.compose.data

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SubscriptionImporter {
    suspend fun fetch(url: String): List<ProxyProfile> = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 18_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "SBC-BOX/0.1")
            setRequestProperty("Accept", "*/*")
        }
        try {
            val code = connection.responseCode
            require(code in 200..299) { "订阅返回 HTTP $code" }
            val content = connection.inputStream.bufferedReader().use { it.readText() }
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
}
