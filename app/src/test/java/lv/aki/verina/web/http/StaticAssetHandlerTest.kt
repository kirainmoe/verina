package lv.aki.verina.web.http

import org.junit.Assert.assertEquals
import org.junit.Test

class StaticAssetHandlerTest {
    private val source = AssetSource { path ->
        mapOf(
            "index.html" to "<html>Verina</html>".toByteArray(),
            "static/app.js" to "console.log('ok')".toByteArray()
        )[path]
    }
    private val handler = StaticAssetHandler(source)

    @Test
    fun `serves index at root`() {
        val response = handler.handle("/")

        assertEquals(200, response.status)
        assertEquals("text/html; charset=utf-8", response.contentType)
    }

    @Test
    fun `falls back to index for a client route`() {
        val response = handler.handle("/rules/12")

        assertEquals(200, response.status)
        assertEquals("<html>Verina</html>", response.body.toString(Charsets.UTF_8))
    }

    @Test
    fun `serves existing static assets with mime type`() {
        val response = handler.handle("/static/app.js")

        assertEquals(200, response.status)
        assertEquals("text/javascript; charset=utf-8", response.contentType)
    }

    @Test
    fun `does not hide a missing file behind the spa fallback`() {
        val response = handler.handle("/static/missing.js")

        assertEquals(404, response.status)
    }

    @Test
    fun `rejects plain and encoded traversal`() {
        assertEquals(400, handler.handle("/../secret").status)
        assertEquals(400, handler.handle("/%2e%2e/secret").status)
        assertEquals(400, handler.handle("/..%2fsecret").status)
    }
}
