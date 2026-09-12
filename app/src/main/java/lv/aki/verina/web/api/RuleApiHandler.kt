package lv.aki.verina.web.api

import com.google.gson.JsonParseException
import lv.aki.verina.web.http.HttpRequest
import lv.aki.verina.web.http.HttpResponse
import lv.aki.verina.web.http.RequestHandler

class RuleApiHandler(
    private val store: RuleStore,
    private val codec: RuleJsonCodec = RuleJsonCodec(),
    private val validator: RuleValidator = RuleValidator()
) : RequestHandler {
    override suspend fun handle(request: HttpRequest): HttpResponse {
        return try {
            route(request)
        } catch (_: JsonParseException) {
            error(400, "invalid_json", "请求体必须是有效的 JSON")
        } catch (_: IllegalStateException) {
            error(400, "invalid_json", "请求体必须是有效的 JSON")
        }
    }

    private suspend fun route(request: HttpRequest): HttpResponse {
        if (request.path == "/api/rules") {
            return when (request.method) {
                "GET" -> json(200, store.list())
                "POST" -> mutate(request) { rule -> json(201, store.create(rule)) }
                else -> methodNotAllowed("GET, POST")
            }
        }

        val enabledMatch = ENABLED_PATH.matchEntire(request.path)
        if (enabledMatch != null) {
            if (request.method != "PATCH") return methodNotAllowed("PATCH")
            val id = enabledMatch.groupValues[1].toLong()
            val payload = codec.decodeEnabled(request.body.toString(Charsets.UTF_8))
            return store.setEnabled(id, payload.enabled)?.let { json(200, it) }
                ?: error(404, "not_found", "规则不存在")
        }

        val ruleMatch = RULE_PATH.matchEntire(request.path)
            ?: return error(404, "not_found", "接口不存在")
        val id = ruleMatch.groupValues[1].toLong()
        return when (request.method) {
            "GET" -> store.get(id)?.let { json(200, it) }
                ?: error(404, "not_found", "规则不存在")
            "PUT" -> mutate(request) { rule ->
                store.update(id, rule)?.let { json(200, it) }
                    ?: error(404, "not_found", "规则不存在")
            }
            "DELETE" -> if (store.delete(id)) {
                HttpResponse(204, "application/json; charset=utf-8")
            } else {
                error(404, "not_found", "规则不存在")
            }
            else -> methodNotAllowed("GET, PUT, DELETE")
        }
    }

    private suspend fun mutate(
        request: HttpRequest,
        operation: suspend (RuleDto) -> HttpResponse
    ): HttpResponse {
        val rule = codec.decodeRule(request.body.toString(Charsets.UTF_8))
        val fields = validator.validate(rule)
        if (fields.isNotEmpty()) {
            return error(400, "validation_failed", "请检查规则配置", fields)
        }
        return operation(rule)
    }

    private fun json(status: Int, value: Any): HttpResponse = HttpResponse(
        status = status,
        contentType = "application/json; charset=utf-8",
        body = codec.encode(value).toByteArray()
    )

    private fun error(
        status: Int,
        code: String,
        message: String,
        fields: Map<String, String> = emptyMap()
    ) = json(status, ApiErrorEnvelope(ApiError(code, message, fields)))

    private fun methodNotAllowed(allow: String) = error(
        status = 405,
        code = "method_not_allowed",
        message = "不支持此请求方法"
    ).copy(headers = mapOf("Allow" to allow))

    companion object {
        private val RULE_PATH = Regex("^/api/rules/(\\d+)$")
        private val ENABLED_PATH = Regex("^/api/rules/(\\d+)/enabled$")
    }
}
