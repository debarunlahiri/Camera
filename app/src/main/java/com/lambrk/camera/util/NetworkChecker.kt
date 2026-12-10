package com.lambrk.camera.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.lambrk.camera.config.AppConfig
import com.lambrk.camera.data.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

enum class UploadReadiness(val message: String, val canUploadNow: Boolean) {
    READY("Your files are uploading now and will be removed from this device once they are done.", true),
    NO_NETWORK("No network connection. Will upload automatically when connected.", false),
    NEEDS_WIFI("Not connected to Wi-Fi. Will upload when Wi-Fi is available.", false),
    SERVER_UNREACHABLE("Can't reach the server. Will retry automatically.", false)
}

object NetworkChecker {
    private fun caps(context: Context): NetworkCapabilities? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return cm.getNetworkCapabilities(cm.activeNetwork ?: return null)
    }

    /** True when the device is connected to any network (Wi-Fi, mobile, ethernet). */
    fun isConnected(context: Context): Boolean = caps(context) != null

    /** True when connected to a Wi-Fi network (does not require that it has internet access). */
    fun isWifiConnected(context: Context): Boolean =
        caps(context)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

    /** True when a TCP connection to the upload server can be opened. Call off the main thread. */
    suspend fun isServerReachable(): Boolean = withContext(Dispatchers.IO) {
        try {
            val url = URL(AppConfig.uploadUrl())
            val port = if (url.port != -1) url.port else url.defaultPort
            Socket().use { it.connect(InetSocketAddress(url.host, port), 4_000) }
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Pre-flight check run before uploading: network, Wi-Fi rule, then server. */
    suspend fun readiness(context: Context): UploadReadiness = when {
        !isConnected(context) -> UploadReadiness.NO_NETWORK
        AppSettings.state.value.uploadWifiOnly && !isWifiConnected(context) -> UploadReadiness.NEEDS_WIFI
        !isServerReachable() -> UploadReadiness.SERVER_UNREACHABLE
        else -> UploadReadiness.READY
    }
}
