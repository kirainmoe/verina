package lv.aki.verina.web.api

import com.google.gson.JsonParseException
import java.net.URI
import lv.aki.verina.web.http.HttpRequest
import lv.aki.verina.web.http.HttpResponse
import lv.aki.verina.web.http.RequestHandler

class RuleApiHandler(
    private val store: RuleStore,
    private val codec: RuleJsonCodec = RuleJsonCodec(),
    private val validator: RuleValidator = RuleValidator(),
    private val testRunner: RuleTestRunner = WebhookRuleTestRunner()
) : RequestHandler {
    override suspend fun handle(request: HttpRequest): HttpResponse {
        if (!hasTrustedHost(request.headers["host"])) {
            return error(403, "untrusted_host", "请求 Host 不受信任")
        }
        if (!hasTrustedOrigin(request.headers["host"].orEmpty(), request.headers["origin"])) {
            return error(403, "untrusted_origin", "不允许跨来源访问控制接口")
        }
        if (request.method in BODY_METHODS && !request.hasJsonContentType()) {
            return error(415, "unsupported_media_type", "请求体必须使用 application/json")
        }
        return route(request)
    }

    private suspend fun route(request: HttpRequest): HttpResponse {
        if (request.path == "/api/testrun") {
            if (request.method != "POST") return methodNotAllowed("POST")
            val payload = try {
                codec.decodeTestRun(request.body.toString(Charsets.UTF_8))
            } catch (error: TestRunPayloadException) {
                return error(400, "validation_failed", "请检查测试数据", error.fields)
            } catch (_: JsonParseException) {
                return invalidJson()
            }
            val fields = validator.validate(payload.rule)
            if (fields.isNotEmpty()) {
                return error(400, "validation_failed", "请检查规则配置", fields)
            }
            return json(200, testRunner.run(payload.rule, payload.variables))
        }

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
            val payload = try {
                codec.decodeEnabled(request.body.toString(Charsets.UTF_8))
            } catch (_: JsonParseException) {
                return invalidJson()
            }
            val enabled = payload.enabled ?: return error(
                400,
                "validation_failed",
                "请检查开关配置",
                mapOf("enabled" to "enabled 是必填布尔值")
            )
            return store.setEnabled(id, enabled)?.let { json(200, it) }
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
        val rule = try {
            codec.decodeRule(request.body.toString(Charsets.UTF_8))
        } catch (_: JsonParseException) {
            return invalidJson()
        }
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

    private fun invalidJson() = error(400, "invalid_json", "请求体必须是有效的 JSON")

    private fun HttpRequest.hasJsonContentType(): Boolean =
        headers["content-type"]?.substringBefore(';')?.trim()?.equals(
            "application/json",
            ignoreCase = true
        ) == true

    private fun hasTrustedHost(authority: String?): Boolean {
        val match = HOST_PATTERN.matchEntire(authority?.trim().orEmpty()) ?: return false
        val host = match.groupValues[1].lowercase()
        val port = match.groupValues[2]
        if (port.isNotEmpty() && port.toIntOrNull()?.let { it in 1..65535 } != true) return false
        if (host == "localhost") return true
        val octets = host.split('.').map { it.toIntOrNull() ?: return false }
        if (octets.size != 4 || octets.any { it !in 0..255 }) return false
        return true
    }

    private fun hasTrustedOrigin(authority: String, origin: String?): Boolean {
        if (origin == null) return true
        val uri = runCatching { URI(origin) }.getOrNull() ?: return false
        return uri.scheme.equals("http", ignoreCase = true) &&
            uri.rawAuthority.equals(authority, ignoreCase = true) &&
            uri.path.isNullOrEmpty() &&
            uri.query == null &&
            uri.fragment == null
    }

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
        private val BODY_METHODS = setOf("POST", "PUT", "PATCH")
        private val HOST_PATTERN = Regex("^([^:]+)(?::(\\d{1,5}))?$")
        private val RULE_PATH = Regex("^/api/rules/(\\d+)$")
        private val ENABLED_PATH = Regex("^/api/rules/(\\d+)/enabled$")
    }
}
