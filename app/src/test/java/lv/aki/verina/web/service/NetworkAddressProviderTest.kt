package lv.aki.verina.web.service

import java.net.Inet4Address
import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NetworkAddressProviderTest {
    @Test
    fun `chooses a private ipv4 address over unusable addresses`() {
        val selected = NetworkAddressProvider.selectAddress(
            listOf(
                InetAddress.getByName("127.0.0.1"),
                InetAddress.getByName("169.254.4.2"),
                InetAddress.getByName("192.168.1.42"),
                InetAddress.getByName("2001:db8::1")
            )
        )

        assertEquals("192.168.1.42", selected?.hostAddress)
    }

    @Test
    fun `returns null without a usable ipv4 address`() {
        val selected = NetworkAddressProvider.selectAddress(
            listOf(InetAddress.getByName("127.0.0.1"), InetAddress.getByName("::1"))
        )

        assertNull(selected)
    }

    @Test
    fun `formats the control panel url`() {
        val address = InetAddress.getByName("10.0.0.8") as Inet4Address

        assertEquals("http://10.0.0.8:3191", NetworkAddressProvider.formatUrl(address, 3191))
    }
}
