package lv.aki.verina.web.http

import java.io.Closeable
import java.io.IOException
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
    private val binder: (Int) -> ServerSocket = ::bindSocket
) {
    fun select(shouldContinue: () -> Boolean = { true }): BoundPort {
        for (port in startPort..endPort) {
            if (!shouldContinue()) throw PortSelectionCancelledException()
            try {
                return BoundPort(port, binder(port))
            } catch (error: BindException) {
                if (!error.isAddressInUse()) throw error
            }
        }
        throw PortRangeExhaustedException(startPort, endPort)
    }

    companion object {
        const val DEFAULT_START_PORT = 3189
        const val DEFAULT_END_PORT = 65535
    }
}

class PortSelectionCancelledException : IOException("Port selection was cancelled")

private fun bindSocket(port: Int): ServerSocket {
    val socket = ServerSocket()
    return try {
        socket.reuseAddress = true
        socket.bind(InetSocketAddress("0.0.0.0", port))
        socket
    } catch (error: Exception) {
        runCatching { socket.close() }
        throw error
    }
}

private fun BindException.isAddressInUse(): Boolean =
    generateSequence(this as Throwable?) { it.cause }
        .map { "${it.javaClass.name} ${it.message}".lowercase() }
        .any { "eaddrinuse" in it || "address already in use" in it }
