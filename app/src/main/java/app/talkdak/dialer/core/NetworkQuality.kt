package app.talkdak.dialer.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.TelephonyManager

/** Network type without location/phone-state permission: transport +
 *  link bandwidth estimate; cellular generation via dataNetworkType
 *  when the OS allows it, else bandwidth-based guess, labelled honestly. */
object NetworkQuality {
    fun detect(context: Context): NetworkKind {
        val cm = context.getSystemService(ConnectivityManager::class.java)
            ?: return NetworkKind.UNKNOWN
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            ?: return NetworkKind.OFFLINE
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return NetworkKind.OFFLINE
        }
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkKind.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ->
                NetworkKind.ETHERNET
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                val type = runCatching {
                    context.getSystemService(TelephonyManager::class.java)
                        ?.dataNetworkType ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
                }.getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)
                when (type) {
                    TelephonyManager.NETWORK_TYPE_NR -> NetworkKind.CELL_5G
                    TelephonyManager.NETWORK_TYPE_LTE -> NetworkKind.CELL_4G
                    TelephonyManager.NETWORK_TYPE_UMTS,
                    TelephonyManager.NETWORK_TYPE_HSDPA,
                    TelephonyManager.NETWORK_TYPE_HSUPA,
                    TelephonyManager.NETWORK_TYPE_HSPA,
                    TelephonyManager.NETWORK_TYPE_EVDO_0,
                    TelephonyManager.NETWORK_TYPE_EVDO_A,
                    TelephonyManager.NETWORK_TYPE_EVDO_B,
                    TelephonyManager.NETWORK_TYPE_HSPAP,
                    TelephonyManager.NETWORK_TYPE_TD_SCDMA -> NetworkKind.CELL_3G
                    TelephonyManager.NETWORK_TYPE_GPRS,
                    TelephonyManager.NETWORK_TYPE_EDGE,
                    TelephonyManager.NETWORK_TYPE_CDMA,
                    TelephonyManager.NETWORK_TYPE_1xRTT,
                    TelephonyManager.NETWORK_TYPE_IDEN,
                    TelephonyManager.NETWORK_TYPE_GSM -> NetworkKind.CELL_2G
                    else -> when {
                        caps.linkDownstreamBandwidthKbps in 1..500 ->
                            NetworkKind.CELL_2G
                        caps.linkDownstreamBandwidthKbps in 501..5000 ->
                            NetworkKind.CELL_3G
                        else -> NetworkKind.CELL_4G
                    }
                }
            }
            else -> NetworkKind.UNKNOWN
        }
    }
}
