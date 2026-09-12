package lv.aki.verina.web.service

import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.Collections

object NetworkAddressProvider {
    fun currentAddress(): Inet4Address? {
        val addresses = Collections.list(NetworkInterface.getNetworkInterfaces())
            .filter { network -> runCatching { network.isUp }.getOrDefault(false) }
            .flatMap { network -> Collections.list(network.inetAddresses) }
        return selectAddress(addresses)
    }

    fun selectAddress(addresses: List<InetAddress>): Inet4Address? =
        addresses.asSequence()
            .filterIsInstance<Inet4Address>()
            .filterNot { it.isLoopbackAddress || it.isLinkLocalAddress || it.isAnyLocalAddress }
            .sortedByDescending { it.isSiteLocalAddress }
            .firstOrNull()

    fun formatUrl(address: Inet4Address, port: Int): String =
        "http://${address.hostAddress}:$port"
}
