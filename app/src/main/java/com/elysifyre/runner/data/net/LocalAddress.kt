package com.elysifyre.runner.data.net

import java.net.NetworkInterface

/** The device's own addresses, for the settings page's connection info. */
object LocalAddress {
    /** The first site-local IPv4 address (Wi-Fi / hotspot), or null when there is none. */
    fun lanIpv4(): String? =
        runCatching {
            NetworkInterface
                .getNetworkInterfaces()
                .asSequence()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.asSequence() }
                .filter { !it.isLoopbackAddress && it.address.size == 4 }
                .map { it.hostAddress }
                .firstOrNull()
        }.getOrNull()
}
