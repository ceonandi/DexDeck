package com.dexdeck.app.host

import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections

object NetworkUtils {

    data class LocalAddress(
        val ip: String,
        val interfaceName: String
    )

    /**
     * Best single IPv4 for LAN pairing (prefer wlan*, then other non-cellular).
     */
    fun getLocalWifiIpv4(): String? {
        val all = listLocalIpv4()
        if (all.isEmpty()) return null
        val preferred = all.firstOrNull {
            val n = it.interfaceName.lowercase()
            n.startsWith("wlan") || n.startsWith("wifi") || n.contains("wlan")
        }
        return (preferred ?: all.first()).ip
    }

    /**
     * All usable LAN IPv4 addresses (for UI fallback if the primary is wrong).
     */
    fun listLocalIpv4(): List<LocalAddress> {
        return try {
            val result = mutableListOf<LocalAddress>()
            val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                val name = intf.name.lowercase()
                if (name.startsWith("rmnet") || name.startsWith("ccmni") ||
                    name.startsWith("tun") || name.startsWith("ppp") ||
                    name.startsWith("dummy") || name.startsWith("lo") ||
                    name.contains("mobile") || name.contains("cellular") ||
                    name.contains("vpn")
                ) continue

                val addrs = Collections.list(intf.inetAddresses)
                for (addr in addrs) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val host = addr.hostAddress ?: continue
                        if (host.startsWith("169.254.")) continue
                        result.add(LocalAddress(ip = host, interfaceName = intf.name))
                    }
                }
            }
            // Prefer private ranges first
            result.sortedWith(
                compareBy(
                    { !it.ip.startsWith("192.168.") },
                    { !it.ip.startsWith("10.") },
                    { !it.ip.startsWith("172.") },
                    { it.interfaceName }
                )
            )
        } catch (_: Exception) {
            emptyList()
        }
    }
}
