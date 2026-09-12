package lv.aki.verina.web.http

import java.net.URLDecoder

fun interface AssetSource {
    fun read(path: String): ByteArray?
}

class StaticAssetHandler(private val source: AssetSource) {
    fun handle(rawPath: String): HttpResponse {
        val path = normalize(rawPath) ?: return HttpResponse.text(400, "Invalid path")
        val requested = path.ifEmpty { "index.html" }
        val content = source.read(requested)
        if (content != null) return assetResponse(requested, content)

        val isFileRequest = requested.substringAfterLast('/').contains('.')
        if (isFileRequest) return HttpResponse.text(404, "Not found")

        val index = source.read("index.html") ?: return HttpResponse.text(500, "Web assets unavailable")
        return assetResponse("index.html", index)
    }

    private fun normalize(rawPath: String): String? {
        val decoded = try {
            URLDecoder.decode(rawPath.replace("+", "%2B"), Charsets.UTF_8.name())
        } catch (_: IllegalArgumentException) {
            return null
        }
        if ('\\' in decoded || '\u0000' in decoded) return null
        val segments = decoded.substringBefore('?').split('/')
        if (segments.any { it == ".." }) return null
        return segments.filter { it.isNotEmpty() && it != "." }.joinToString("/")
    }

    private fun assetResponse(path: String, body: ByteArray) = HttpResponse(
        status = 200,
        contentType = mimeType(path),
        body = body,
        headers = if (path == "index.html") emptyMap() else mapOf("Cache-Control" to "public, max-age=31536000, immutable")
    )

    private fun mimeType(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "html" -> "text/html; charset=utf-8"
        "js", "mjs" -> "text/javascript; charset=utf-8"
        "css" -> "text/css; charset=utf-8"
        "json", "map" -> "application/json; charset=utf-8"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "ico" -> "image/x-icon"
        "woff2" -> "font/woff2"
        else -> "application/octet-stream"
    }
}
