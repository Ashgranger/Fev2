package com.ashgranger.fevro.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NetworkConnectivityState(
    val isOnline: Boolean = true,
    val transportLabel: String = "Online"
)

/**
 * Observes real-time device network connectivity via Android's ConnectivityManager.
 * Emits online/offline transitions and active transport type so the browser can
 * show subtle offline indicators and automatically reload queued tabs on reconnect.
 */
class NetworkConnectivityMonitor(context: Context) {

    private val connectivityManager: ConnectivityManager? =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _state = MutableStateFlow(computeCurrentState())
    val state: StateFlow<NetworkConnectivityState> = _state.asStateFlow()

    private var isRegistered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshNow()
        }

        override fun onLost(network: Network) {
            refreshNow()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            refreshNow()
        }

        override fun onUnavailable() {
            _state.value = NetworkConnectivityState(isOnline = false, transportLabel = "Offline")
        }
    }

    init {
        register()
    }

    private fun register() {
        val cm = connectivityManager ?: return
        if (isRegistered) return
        runCatching {
            cm.registerDefaultNetworkCallback(networkCallback)
            isRegistered = true
        }
    }

    fun isOnlineNow(): Boolean {
        val current = computeCurrentState()
        _state.value = current
        return current.isOnline
    }

    fun hasAnyNetworkInterface(): Boolean {
        return runCatching {
            val cm = connectivityManager ?: return true
            val activeNetwork = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    fun refreshNow(): NetworkConnectivityState {
        val updated = computeCurrentState()
        _state.value = updated
        return updated
    }

    fun release() {
        val cm = connectivityManager ?: return
        if (!isRegistered) return
        runCatching { cm.unregisterNetworkCallback(networkCallback) }
        isRegistered = false
    }

    private fun computeCurrentState(): NetworkConnectivityState {
        return runCatching {
            val cm = connectivityManager ?: return NetworkConnectivityState(isOnline = true, transportLabel = "Online")
            val activeNetwork = cm.activeNetwork
                ?: return NetworkConnectivityState(isOnline = false, transportLabel = "Offline")
            val caps = cm.getNetworkCapabilities(activeNetwork)
                ?: return NetworkConnectivityState(isOnline = false, transportLabel = "Offline")

            val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val isValidated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            } else {
                true
            }
            // Treat as online when the network has internet capability and either validated
            // or not explicitly blocked by a captive/unvalidated offline state with no transport.
            val hasTransport = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)

            val online = hasInternet && hasTransport && isValidated

            val label = when {
                !online -> "Offline"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                else -> "Online"
            }
            NetworkConnectivityState(isOnline = online, transportLabel = label)
        }.getOrDefault(NetworkConnectivityState(isOnline = true, transportLabel = "Online"))
    }

    companion object {
        private val OFFLINE_ERROR_CODES = setOf(
            android.webkit.WebViewClient.ERROR_HOST_LOOKUP,
            android.webkit.WebViewClient.ERROR_CONNECT,
            android.webkit.WebViewClient.ERROR_TIMEOUT,
            android.webkit.WebViewClient.ERROR_IO
        )

        private val OFFLINE_ERROR_TOKENS = listOf(
            "ERR_INTERNET_DISCONNECTED",
            "ERR_NETWORK_CHANGED",
            "ERR_ADDRESS_UNREACHABLE",
            "ERR_NAME_NOT_RESOLVED",
            "ERR_CONNECTION_TIMED_OUT",
            "ERR_CONNECTION_ABORTED",
            "ERR_NETWORK_ACCESS_DENIED",
            "ERR_PROXY_CONNECTION_FAILED"
        )

        /**
         * Determines whether a WebView page load error is caused by lack of internet connectivity.
         */
        fun isOfflinePageError(
            isDeviceOnline: Boolean,
            errorCode: Int,
            description: String
        ): Boolean {
            if (!isDeviceOnline) return true
            val upper = description.uppercase()
            if (upper.contains("ERR_INTERNET_DISCONNECTED") || upper.contains("ERR_NETWORK_CHANGED")) {
                return true
            }
            if (errorCode in OFFLINE_ERROR_CODES && OFFLINE_ERROR_TOKENS.any { upper.contains(it) }) {
                return !isDeviceOnline || upper.contains("ERR_INTERNET_DISCONNECTED") || upper.contains("ERR_ADDRESS_UNREACHABLE")
            }
            return false
        }
    }
}
