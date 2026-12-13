package io.singbox.compose.update

import io.singbox.compose.BuildConfig
import io.singbox.compose.data.AppNetworking
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class KernelRelease(
    val version: String,
    val releaseUrl: String,
    val publishedAt: String,
    val releaseNotes: String,
    val updateAvailable: Boolean,
)

class KernelUpdater {
    suspend fun check(currentVersion: String): KernelRelease = withContext(Dispatchers.IO) {
        val connection = AppNetworking.openConnection(URL(LATEST_RELEASE_URL))
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty(
                "User-Agent",
                "SBC-BOX/${BuildConfig.VERSION_NAME}",
            )
            if (connection.responseCode !in 200..299) {
                error("检查官方内核失败（HTTP ${connection.responseCode}）")
            }
            val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val version = release.optString("tag_name").removePrefix("v").trim()
            KernelRelease(
                version = version,
                releaseUrl = release.optString("html_url"),
                publishedAt = release.optString("published_at"),
                releaseNotes = release.opt("body")
                    ?.takeUnless { it == JSONObject.NULL }
                    ?.toString()
                    ?.trim()
                    .orEmpty(),
                updateAvailable = VersionComparator.isNewer(version, currentVersion),
            )
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/SagerNet/sing-box/releases/latest"
    }
}
