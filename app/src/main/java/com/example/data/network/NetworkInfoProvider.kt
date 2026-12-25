package com.example.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.data.model.NetworkConnectionInfo
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

class NetworkInfoProvider(context: Context) {

    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun currentInfo(): NetworkConnectionInfo {
        val network = connectivityManager.activeNetwork ?: return NetworkConnectionInfo()
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return NetworkConnectionInfo()
        return parseCapabilities(caps)
    }

    fun observeNetworkInfo(): Flow<NetworkConnectionInfo> = callbackFlow {
        trySend(currentInfo())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(currentInfo())
            }

            override fun onLost(network: Network) {
                trySend(currentInfo())
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                trySend(parseCapabilities(networkCapabilities))
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        runCatching {
            connectivityManager.registerNetworkCallback(request, callback)
        }

        awaitClose {
            runCatching {
                connectivityManager.unregisterNetworkCallback(callback)
            }
        }
    }.distinctUntilChanged()

    private fun parseCapabilities(caps: NetworkCapabilities): NetworkConnectionInfo {
        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val isCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        val isEthernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        val isVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

        val baseLabel = when {
            isWifi -> "Wi-Fi"
            isCellular -> "Seluler"
            isEthernet -> "Ethernet"
            hasInternet -> "Terhubung"
            else -> "Offline"
        }
        val transportLabel = if (isVpn && hasInternet) "$baseLabel • VPN" else baseLabel

        return NetworkConnectionInfo(
            isConnected = hasInternet,
            isValidated = isValidated,
            transportLabel = transportLabel,
            isWifi = isWifi,
            isCellular = isCellular,
            linkDownstreamKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0),
            linkUpstreamKbps = caps.linkUpstreamBandwidthKbps.coerceAtLeast(0)
        )
    }
}
