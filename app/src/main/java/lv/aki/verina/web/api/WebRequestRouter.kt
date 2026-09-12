package lv.aki.verina.web.api

import lv.aki.verina.web.http.HttpRequest
import lv.aki.verina.web.http.HttpResponse
import lv.aki.verina.web.http.RequestHandler
import lv.aki.verina.web.http.StaticAssetHandler

class WebRequestRouter(
    private val api: RuleApiHandler,
    private val assets: StaticAssetHandler
) : RequestHandler {
    override suspend fun handle(request: HttpRequest): HttpResponse = when {
        request.path == "/api/health" && request.method == "GET" ->
            HttpResponse.text(200, "ok")
        request.path == "/api/health" ->
            HttpResponse.text(405, "Method not allowed").copy(headers = mapOf("Allow" to "GET"))
        request.path.startsWith("/api/") -> api.handle(request)
        request.method != "GET" ->
            HttpResponse.text(405, "Method not allowed").copy(headers = mapOf("Allow" to "GET"))
        else -> assets.handle(request.path)
    }
}
