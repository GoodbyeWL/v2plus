package com.v2plus.app.service

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.v2plus.app.AppConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tracks the physical upstream network while VPN is up. On Wi‑Fi ↔ cellular handover,
 * triggers a core reload so outbounds are rebuilt against DNS on the new network.
 */
class CoreNetworkMonitor(
    private val connectivity: ConnectivityManager,
    private val onUnderlyingNetworksChanged: (Array<Network>?) -> Unit,
    private val onHandover: () -> Unit,
    private val onUpstreamLost: () -> Unit = {},
) {
    private companion object {
        const val HANDOVER_DEBOUNCE_MS = 1000L
    }

    private var upstream: Network? = null
    private var handoverJob: Job? = null
    private var registered = false
    private var handoverPendingAfterReconnect = false

    private val request by lazy {
        NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
            .build()
    }

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val previous = upstream
            upstream = network
            onUnderlyingNetworksChanged(arrayOf(network))
            when {
                previous != null && previous != network -> scheduleHandover()
                previous == null && handoverPendingAfterReconnect -> {
                    handoverPendingAfterReconnect = false
                    scheduleHandover()
                }
            }
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            onUnderlyingNetworksChanged(arrayOf(network))
        }

        override fun onLost(network: Network) {
            if (upstream == network) {
                upstream = null
                handoverPendingAfterReconnect = true
                onUnderlyingNetworksChanged(null)
                onUpstreamLost()
            } else {
                onUnderlyingNetworksChanged(null)
            }
        }
    }

    fun register() {
        if (registered) return
        try {
            connectivity.requestNetwork(request, callback)
            registered = true
        } catch (e: Exception) {
            Log.e(AppConfig.TAG, "CoreNetworkMonitor: requestNetwork failed", e)
        }
    }

    fun unregister() {
        handoverJob?.cancel()
        handoverJob = null
        upstream = null
        handoverPendingAfterReconnect = false
        if (!registered) return
        registered = false
        try {
            connectivity.unregisterNetworkCallback(callback)
        } catch (e: Exception) {
            Log.w(AppConfig.TAG, "CoreNetworkMonitor: unregister failed", e)
        }
    }

    private fun scheduleHandover() {
        Log.i(AppConfig.TAG, "CoreNetworkMonitor: upstream changed, scheduling core reload")
        handoverJob?.cancel()
        handoverJob = CoroutineScope(Dispatchers.IO).launch {
            try {
                delay(HANDOVER_DEBOUNCE_MS)
                onHandover()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AppConfig.TAG, "CoreNetworkMonitor: handover handler failed", e)
            }
        }
    }
}