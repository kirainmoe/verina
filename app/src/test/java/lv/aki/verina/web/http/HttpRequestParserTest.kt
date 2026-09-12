package lv.aki.verina.web.http

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class HttpRequestParserTest {
    @Test
    fun `parses get request and normalizes header names`() {
        val request = parse("GET /api/rules?all=true HTTP/1.1\r\nHost: phone\r\nX-Test: yes\r\n\r\n")

        assertEquals("GET", request.method)
        assertEquals("/api/rules", request.path)
        assertEquals("phone", request.headers["host"])
        assertEquals("yes", request.headers["x-test"])
        assertEquals(0, request.body.size)
    }

    @Test
    fun `reads exactly the declared json body`() {
        val body = "{\"enabled\":true}"
        val request = parse(
            "PATCH /api/rules/8/enabled HTTP/1.1\r\nContent-Length: ${body.toByteArray().size}\r\n\r\n$body"
        )

        assertEquals(body, request.body.toString(Charsets.UTF_8))
    }

    @Test
    fun `rejects a body over the configured limit`() {
        val parser = HttpRequestParser(maxBodyBytes = 4)

        val error = assertThrows(HttpParseException::class.java) {
            parser.parse(ByteArrayInputStream("POST / HTTP/1.1\r\nContent-Length: 5\r\n\r\n12345".toByteArray()))
        }

        assertEquals(413, error.status)
    }

    @Test
    fun `rejects malformed request line`() {
        val error = assertThrows(HttpParseException::class.java) {
            parse("GET /missing-version\r\n\r\n")
        }

        assertEquals(400, error.status)
    }

    private fun parse(raw: String): HttpRequest =
        HttpRequestParser().parse(ByteArrayInputStream(raw.toByteArray()))
}
