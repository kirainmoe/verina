package lv.aki.verina.web.api

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParseException
import com.google.gson.JsonParser

class TestRunPayloadException(val fields: Map<String, String>) :
    Exception("Invalid test run payload")

class RuleJsonCodec(
    private val gson: Gson = GsonBuilder().serializeNulls().create()
) {
    fun encode(value: Any): String = gson.toJson(value)

    fun decodeRule(json: String): RuleDto {
        val root = JsonParser.parseString(json)
        if (!root.isJsonObject) throw JsonParseException("Expected a rule object")
        val rule = root.asJsonObject
        rejectExplicitNulls(rule, RULE_FIELDS)
        rule.get("actions")?.takeUnless { it.isJsonNull }?.let { actions ->
            if (!actions.isJsonArray) throw JsonParseException("Expected actions to be an array")
            actions.asJsonArray.forEach { action ->
                if (!action.isJsonObject) throw JsonParseException("Expected an action object")
                rejectExplicitNulls(action.asJsonObject, ACTION_FIELDS)
            }
        }
        return gson.fromJson<RuleDto>(rule, RuleDto::class.java)
            ?: throw JsonParseException("Expected a rule object")
    }

    fun decodeEnabled(json: String): EnabledDto {
        val root = JsonParser.parseString(json)
        if (!root.isJsonObject) throw JsonParseException("Expected an enabled object")
        val enabled = root.asJsonObject.get("enabled") ?: return EnabledDto()
        if (!enabled.isJsonPrimitive || !enabled.asJsonPrimitive.isBoolean) {
            throw JsonParseException("Expected enabled to be a boolean")
        }
        return EnabledDto(enabled.asBoolean)
    }

    fun decodeTestRun(json: String): TestRunRequestDto {
        val root = JsonParser.parseString(json)
        if (!root.isJsonObject) throw JsonParseException("Expected a test run object")
        val body = root.asJsonObject
        val ruleJson = body.get("rule")
            ?: throw TestRunPayloadException(mapOf("rule" to "规则是必填项"))
        if (!ruleJson.isJsonObject) {
            throw TestRunPayloadException(mapOf("rule" to "规则必须是 JSON 对象"))
        }
        val variablesJson = body.get("variables")
            ?: throw TestRunPayloadException(mapOf("variables" to "测试变量是必填项"))
        if (!variablesJson.isJsonObject) {
            throw TestRunPayloadException(mapOf("variables" to "测试变量必须是 JSON 对象"))
        }
        val variableErrors = linkedMapOf<String, String>()
        val variables = linkedMapOf<String, String>()
        variablesJson.asJsonObject.entrySet().forEach { (key, value) ->
            if (!value.isJsonPrimitive || !value.asJsonPrimitive.isString) {
                variableErrors["variables.$key"] = "测试变量值必须是字符串"
            } else {
                variables[key] = value.asString
            }
        }
        if (variableErrors.isNotEmpty()) throw TestRunPayloadException(variableErrors)
        return TestRunRequestDto(
            rule = decodeRule(ruleJson.toString()),
            variables = variables
        )
    }

    private fun rejectExplicitNulls(
        value: com.google.gson.JsonObject,
        fields: Set<String>
    ) {
        fields.forEach { field ->
            if (value.has(field) && value.get(field).isJsonNull) {
                throw JsonParseException("$field cannot be null")
            }
        }
    }

    companion object {
        private val RULE_FIELDS = setOf(
            "id", "name", "eventType", "enabled", "createdAt", "eventConfig", "actions"
        )
        private val ACTION_FIELDS = setOf(
            "id", "type", "method", "url", "headers", "orderIndex", "actionConfig"
        )
    }
}
