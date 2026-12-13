package io.singbox.compose.core

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build

data class CurrentWifi(
    val ssid: String,
    val bssid: String = "",
)

object WifiSsidReader {
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun current(context: Context): CurrentWifi? {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val connectivity = context.applicationContext
                    .getSystemService(ConnectivityManager::class.java)
                connectivity?.allNetworks?.forEach { network ->
                    val capabilities = connectivity.getNetworkCapabilities(network)
                    if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                        (capabilities.transportInfo as? WifiInfo)?.let { add(it.toCurrentWifi()) }
                    }
                }
            }
            val manager = context.applicationContext
                .getSystemService(Context.WIFI_SERVICE) as? WifiManager
            runCatching { manager?.connectionInfo }
                .getOrNull()
                ?.let { add(it.toCurrentWifi()) }
        }
        return candidates.firstOrNull { it.ssid.isNotBlank() }
    }

    fun currentSsid(context: Context): String? = current(context)?.ssid

    private fun WifiInfo.toCurrentWifi(): CurrentWifi = CurrentWifi(
        ssid = normalizeSsid(ssid).orEmpty(),
        bssid = bssid
            ?.takeUnless {
                it.isBlank() ||
                    it.equals("02:00:00:00:00:00", ignoreCase = true)
            }
            .orEmpty(),
    )

    private fun normalizeSsid(raw: String?): String? {
        val candidate = raw
            ?.trim()
            ?.trim('"')
            ?.takeIf { it.isNotBlank() }
            ?: return null
        return candidate.takeUnless {
            it.equals("<unknown ssid>", ignoreCase = true) ||
                it.equals("unknown ssid", ignoreCase = true) ||
                it == "0x"
        }
    }
}
