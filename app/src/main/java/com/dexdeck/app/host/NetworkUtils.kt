package com.dexdeck.app.host

import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections

object NetworkUtils {

    /**
     * Returns the first non-loopback, non-cellular IPv4 address suitable for local Wi-Fi.
     */
    fun getLocalWifiIpv4(): String? {
        return try {
            val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                val name = intf.name.lowercase()
                // Skip typical cellular / VPN interfaces
                if (name.startsWith("rmnet") || name.startsWith("ccmni") ||
                    name.startsWith("tun") || name.startsWith("ppp") ||
                    name.contains("mobile") || name.contains("cellular")
                ) continue

                val addrs = Collections.list(intf.inetAddresses)
                for (addr in addrs) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val host = addr.hostAddress ?: continue
                        if (host.startsWith("169.254.")) continue // link-local
                        return host
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }
}
