package lv.aki.verina.web.http

import java.net.ServerSocket
import java.net.Socket
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
}
