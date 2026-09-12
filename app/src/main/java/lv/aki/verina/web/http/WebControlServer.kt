package lv.aki.verina.web.http

import java.io.Closeable
import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

fun interface RequestHandler {
    suspend fun handle(request: HttpRequest): HttpResponse
}

class WebControlServer(
    private val handler: RequestHandler,
    startPort: Int = 3189,
    endPort: Int = 3289,
    private val parser: HttpRequestParser = HttpRequestParser(),
    private val requestTimeoutMillis: Long = 10_000,
    private val workers: ExecutorService = Executors.newFixedThreadPool(4)
) : Closeable {
    private val portSelector = PortSelector(startPort, endPort)
    private var boundPort: BoundPort? = null
    private var acceptThread: Thread? = null

    @Volatile
    var isRunning: Boolean = false
        private set

    @Synchronized
    fun start(): Int {
        boundPort?.let { return it.port }
        val selected = portSelector.select()
        boundPort = selected
        isRunning = true
        acceptThread = Thread({ acceptLoop(selected) }, "verina-web-accept").apply {
            isDaemon = true
            start()
        }
        return selected.port
    }

    private fun acceptLoop(selected: BoundPort) {
        while (isRunning) {
            try {
                val client = selected.socket.accept()
                workers.execute { handleClient(client) }
            } catch (_: SocketException) {
                if (isRunning) stop()
            }
        }
    }

    private fun handleClient(client: Socket) {
        client.use { socket ->
            socket.soTimeout = requestTimeoutMillis.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            val response = try {
                val request = parser.parse(socket.getInputStream())
                runBlocking {
                    withTimeout(requestTimeoutMillis) { handler.handle(request) }
                }
            } catch (error: HttpParseException) {
                HttpResponse.text(error.status, error.message ?: "Invalid request")
            } catch (_: SocketTimeoutException) {
                HttpResponse.text(408, "Request timeout")
            } catch (_: TimeoutCancellationException) {
                HttpResponse.text(408, "Request timeout")
            } catch (_: Exception) {
                HttpResponse.text(500, "Internal server error")
            }
            try {
                response.writeTo(socket.getOutputStream())
            } catch (_: Exception) {
                // The peer may disconnect before the response is complete.
            }
        }
    }

    @Synchronized
    fun stop() {
        if (!isRunning && boundPort == null) return
        isRunning = false
        boundPort?.close()
        boundPort = null
        acceptThread?.interrupt()
        acceptThread = null
        workers.shutdownNow()
        workers.awaitTermination(1, TimeUnit.SECONDS)
    }

    override fun close() = stop()
}
