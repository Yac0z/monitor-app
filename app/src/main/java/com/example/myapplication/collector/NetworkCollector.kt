package com.example.myapplication.collector

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.telephony.TelephonyManager
import com.example.myapplication.data.local.NetworkMetricEntity

class NetworkCollector(private val context: Context) {

    fun collect(): NetworkMetricEntity {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        
        val activeNetwork = cm.activeNetwork
        val capabilities = cm.getNetworkCapabilities(activeNetwork)
        
        var type = "None"
        var ssid: String? = null
        var rssi: Int? = null
        var upKbps = 0.0
        var downKbps = 0.0

        if (capabilities != null) {
            when {
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                    type = "WiFi"
                    ssid = wm.connectionInfo.ssid.removeSurrounding("\"")
                    rssi = wm.connectionInfo.rssi
                }
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                    type = getCellularType(tm.networkType)
                }
            }
            downKbps = capabilities.linkDownstreamBandwidthKbps.toDouble()
            upKbps = capabilities.linkUpstreamBandwidthKbps.toDouble()
        }

        return NetworkMetricEntity(
            deviceId = "phone_mvp",
            timestamp = System.currentTimeMillis(),
            networkType = type,
            signalLevel = rssi ?: 0, // Simplified for now
            throughputUp = upKbps,
            throughputDown = downKbps,
            latencyMs = 0, // Requires active probe
            wifiSsid = ssid,
            wifiRssi = rssi
        )
    }

    private fun getCellularType(networkType: Int): String {
        return when (networkType) {
            TelephonyManager.NETWORK_TYPE_NR -> "5G"
            TelephonyManager.NETWORK_TYPE_LTE -> "4G"
            TelephonyManager.NETWORK_TYPE_HSPAP, TelephonyManager.NETWORK_TYPE_UMTS -> "3G"
            else -> "Cellular"
        }
    }
}
