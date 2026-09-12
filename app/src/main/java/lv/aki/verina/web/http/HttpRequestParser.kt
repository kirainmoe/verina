package lv.aki.verina.web.http

import java.io.ByteArrayOutputStream
import java.io.InputStream

class HttpParseException(val status: Int, message: String) : Exception(message)

class HttpRequestParser(
    private val maxHeaderBytes: Int = 16 * 1024,
    private val maxBodyBytes: Int = 1024 * 1024
) {
    fun parse(input: InputStream): HttpRequest {
        val headerText = readHeaders(input).toString(Charsets.ISO_8859_1)
        val lines = headerText.split("\r\n")
        val requestLine = lines.firstOrNull().orEmpty().split(' ')
        if (requestLine.size != 3 || !requestLine[2].startsWith("HTTP/1.")) {
            throw HttpParseException(400, "Malformed request line")
        }

        val headers = linkedMapOf<String, String>()
        lines.drop(1).filter { it.isNotEmpty() }.forEach { line ->
            val separator = line.indexOf(':')
            if (separator <= 0) throw HttpParseException(400, "Malformed header")
            headers[line.substring(0, separator).trim().lowercase()] =
                line.substring(separator + 1).trim()
        }

        if (headers["transfer-encoding"] != null) {
            throw HttpParseException(400, "Transfer-Encoding is not supported")
        }
        val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
        if (contentLength < 0) throw HttpParseException(400, "Invalid Content-Length")
        if (contentLength > maxBodyBytes) throw HttpParseException(413, "Request body is too large")

        val body = ByteArray(contentLength)
        var offset = 0
        while (offset < body.size) {
            val count = input.read(body, offset, body.size - offset)
            if (count < 0) throw HttpParseException(400, "Incomplete request body")
            offset += count
        }

        return HttpRequest(
            method = requestLine[0].uppercase(),
            path = requestLine[1].substringBefore('?').ifEmpty { "/" },
            headers = headers,
            body = body
        )
    }

    private fun readHeaders(input: InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        var matched = 0
        val delimiter = byteArrayOf(13, 10, 13, 10)
        while (output.size() < maxHeaderBytes) {
            val value = input.read()
            if (value < 0) throw HttpParseException(400, "Incomplete request headers")
            output.write(value)
            matched = if (value.toByte() == delimiter[matched]) matched + 1
            else if (value.toByte() == delimiter[0]) 1 else 0
            if (matched == delimiter.size) {
                val bytes = output.toByteArray()
                return bytes.copyOf(bytes.size - delimiter.size)
            }
        }
        throw HttpParseException(413, "Request headers are too large")
    }
}
