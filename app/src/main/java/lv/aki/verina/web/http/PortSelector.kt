package lv.aki.verina.web.http

import java.io.Closeable
import java.net.BindException
import java.net.InetSocketAddress
import java.net.ServerSocket

class PortRangeExhaustedException(
    val startPort: Int,
    val endPort: Int
) : Exception("No available port between $startPort and $endPort")

data class BoundPort(val port: Int, val socket: ServerSocket) : Closeable {
    override fun close() = socket.close()
}

class PortSelector(
    private val startPort: Int = DEFAULT_START_PORT,
    private val endPort: Int = DEFAULT_END_PORT,
    private val binder: (Int) -> ServerSocket = { port ->
        ServerSocket().apply {
            reuseAddress = true
            bind(InetSocketAddress("0.0.0.0", port))
        }
    }
) {
    fun select(): BoundPort {
        for (port in startPort..endPort) {
            try {
                return BoundPort(port, binder(port))
            } catch (_: BindException) {
                // Continue to the next candidate only when the address is already occupied.
            }
        }
        throw PortRangeExhaustedException(startPort, endPort)
    }

    companion object {
        const val DEFAULT_START_PORT = 3189
        const val DEFAULT_END_PORT = 65535
    }
}
