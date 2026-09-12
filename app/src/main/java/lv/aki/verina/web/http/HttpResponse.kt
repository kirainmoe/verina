package lv.aki.verina.web.http

import java.io.OutputStream

data class HttpResponse(
    val status: Int,
    val contentType: String,
    val body: ByteArray = ByteArray(0),
    val headers: Map<String, String> = emptyMap()
) {
    fun writeTo(output: OutputStream) {
        val responseHeaders = linkedMapOf(
            "Content-Type" to contentType,
            "Content-Length" to body.size.toString(),
            "Connection" to "close",
            "Cache-Control" to "no-cache"
        ).apply { putAll(headers) }
        val head = buildString {
            append("HTTP/1.1 $status ${reasonPhrase(status)}\r\n")
            responseHeaders.forEach { (name, value) -> append("$name: $value\r\n") }
            append("\r\n")
        }
        output.write(head.toByteArray(Charsets.US_ASCII))
        output.write(body)
        output.flush()
    }

    companion object {
        fun text(status: Int, message: String) = HttpResponse(
            status = status,
            contentType = "text/plain; charset=utf-8",
            body = message.toByteArray()
        )

        private fun reasonPhrase(status: Int): String = when (status) {
            200 -> "OK"
            201 -> "Created"
            204 -> "No Content"
            400 -> "Bad Request"
            403 -> "Forbidden"
            404 -> "Not Found"
            405 -> "Method Not Allowed"
            408 -> "Request Timeout"
            413 -> "Content Too Large"
            415 -> "Unsupported Media Type"
            500 -> "Internal Server Error"
            else -> "Response"
        }
    }
}
