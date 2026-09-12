package lv.aki.verina.web.http

import java.io.Closeable
import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

fun interface RequestHandler {
    suspend fun handle(request: HttpRequest): HttpResponse
}

class WebControlServer(
    private val handler: RequestHandler,
    startPort: Int = PortSelector.DEFAULT_START_PORT,
    endPort: Int = PortSelector.DEFAULT_END_PORT,
    private val parser: HttpRequestParser = HttpRequestParser(),
    private val requestTimeoutMillis: Long = 10_000,
    private val workers: ExecutorService = defaultWorkerPool(),
    private val deadlineScheduler: ScheduledExecutorService = defaultDeadlineScheduler()
) : Closeable {
    private val portSelector = PortSelector(startPort, endPort)
    private val lifecycleLock = Any()
    private var boundPort: BoundPort? = null
    private var acceptThread: Thread? = null
    private val clients = ConcurrentHashMap.newKeySet<Socket>()
    private val deadlines = ConcurrentHashMap<Socket, ScheduledFuture<*>>()
    private var closed = false

    @Volatile
    var isRunning: Boolean = false
        private set

    fun start(): Int {
        synchronized(lifecycleLock) {
            boundPort?.let { return it.port }
            check(!closed) { "Web control server is closed" }
            check(!isRunning) { "Web control server is already starting" }
            isRunning = true
        }
        val selected = try {
            portSelector.select { isRunning }
        } catch (error: Exception) {
            synchronized(lifecycleLock) {
                if (boundPort == null) isRunning = false
            }
            throw error
        }
        synchronized(lifecycleLock) {
            if (!isRunning) {
                selected.close()
                throw PortSelectionCancelledException()
            }
            boundPort = selected
            acceptThread = Thread({ acceptLoop(selected) }, "verina-web-accept").apply {
                isDaemon = true
                start()
            }
        }
        return selected.port
    }

    private fun acceptLoop(selected: BoundPort) {
        while (isRunning) {
            try {
                val client = selected.socket.accept()
                client.soTimeout = requestTimeoutMillis.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                clients += client
                try {
                    deadlines[client] = deadlineScheduler.schedule(
                        { runCatching { client.close() } },
                        requestTimeoutMillis.coerceAtLeast(1),
                        TimeUnit.MILLISECONDS
                    )
                    workers.execute {
                        try {
                            handleClient(client)
                        } finally {
                            releaseClient(client)
                        }
                    }
                } catch (_: RejectedExecutionException) {
                    releaseClient(client)
                    runCatching { client.close() }
                }
            } catch (_: SocketException) {
                if (isRunning) stop()
            }
        }
    }

    private fun handleClient(client: Socket) {
        client.use { socket ->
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

    fun stop() {
        val (selected, thread) = synchronized(lifecycleLock) {
            if (closed) return
            closed = true
            isRunning = false
            Pair(boundPort, acceptThread).also {
                boundPort = null
                acceptThread = null
            }
        }
        selected?.let { runCatching { it.close() } }
        thread?.interrupt()
        deadlines.values.forEach { it.cancel(false) }
        deadlines.clear()
        clients.toList().forEach { runCatching { it.close() } }
        clients.clear()
        workers.shutdownNow()
        deadlineScheduler.shutdownNow()
    }

    private fun releaseClient(client: Socket) {
        deadlines.remove(client)?.cancel(false)
        clients -= client
    }

    override fun close() = stop()

    companion object {
        private const val WORKER_COUNT = 4
        private const val QUEUE_CAPACITY = 16

        private fun defaultWorkerPool(): ExecutorService = ThreadPoolExecutor(
            WORKER_COUNT,
            WORKER_COUNT,
            0,
            TimeUnit.MILLISECONDS,
            ArrayBlockingQueue(QUEUE_CAPACITY),
            { command -> Thread(command, "verina-web-worker").apply { isDaemon = true } },
            ThreadPoolExecutor.AbortPolicy()
        )

        private fun defaultDeadlineScheduler(): ScheduledExecutorService =
            java.util.concurrent.Executors.newSingleThreadScheduledExecutor { command ->
                Thread(command, "verina-web-deadline").apply { isDaemon = true }
            }
    }
}
