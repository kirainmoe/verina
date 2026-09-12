package lv.aki.verina.web.http

import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.util.concurrent.AbstractExecutorService
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class WebControlServerTest {
    @Test
    fun `serves one request and stops cleanly`() {
        val startPort = ServerSocket(0).use { it.localPort }
        val server = WebControlServer(
            handler = RequestHandler { request ->
                if (request.path == "/api/health") {
                    HttpResponse.text(200, "ok")
                } else {
                    HttpResponse.text(404, "missing")
                }
            },
            startPort = startPort,
            endPort = startPort + 20
        )

        val port = server.start()
        val response = Socket("127.0.0.1", port).use { socket ->
            socket.getOutputStream().write("GET /api/health HTTP/1.1\r\nHost: localhost\r\n\r\n".toByteArray())
            socket.getOutputStream().flush()
            socket.getInputStream().readBytes().toString(Charsets.UTF_8)
        }

        assertTrue(response.startsWith("HTTP/1.1 200 OK"))
        assertTrue(response.endsWith("ok"))

        server.stop()

        assertFalse(server.isRunning)
    }

    @Test
    fun `closes clients rejected by a saturated worker pool`() {
        val startPort = ServerSocket(0).use { it.localPort }
        val server = WebControlServer(
            handler = RequestHandler { HttpResponse.text(200, "ok") },
            startPort = startPort,
            endPort = startPort,
            workers = RejectingExecutor()
        )

        val port = server.start()
        Socket("127.0.0.1", port).use { socket ->
            socket.soTimeout = 1_000
            socket.getOutputStream().write("GET / HTTP/1.1\r\nHost: localhost\r\n\r\n".toByteArray())
            socket.getOutputStream().flush()

            try {
                assertEquals(-1, socket.getInputStream().read())
            } catch (_: SocketTimeoutException) {
                fail("Rejected client remained open")
            } catch (_: SocketException) {
                // A reset also proves the rejected client was closed.
            }
        }
        server.stop()
    }

    @Test
    fun `enforces an absolute deadline against trickle requests`() {
        val startPort = ServerSocket(0).use { it.localPort }
        val server = WebControlServer(
            handler = RequestHandler { HttpResponse.text(200, "ok") },
            startPort = startPort,
            endPort = startPort,
            requestTimeoutMillis = 150
        )

        val port = server.start()
        Socket("127.0.0.1", port).use { socket ->
            socket.soTimeout = 500
            var closed = false
            repeat(8) {
                try {
                    socket.getOutputStream().write('G'.code)
                    socket.getOutputStream().flush()
                } catch (_: SocketException) {
                    closed = true
                }
                Thread.sleep(40)
            }
            if (!closed) {
                try {
                    closed = socket.getInputStream().read() < 0
                } catch (_: SocketTimeoutException) {
                    fail("Trickle request exceeded its absolute deadline")
                } catch (_: SocketException) {
                    closed = true
                }
            }
            assertTrue(closed)
        }
        server.stop()
    }

    private class RejectingExecutor : AbstractExecutorService() {
        private var shutdown = false

        override fun execute(command: Runnable) = throw RejectedExecutionException("saturated")
        override fun shutdown() { shutdown = true }
        override fun shutdownNow(): MutableList<Runnable> {
            shutdown = true
            return mutableListOf()
        }
        override fun isShutdown(): Boolean = shutdown
        override fun isTerminated(): Boolean = shutdown
        override fun awaitTermination(timeout: Long, unit: TimeUnit): Boolean = shutdown
    }
}
