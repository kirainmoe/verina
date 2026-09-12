package lv.aki.verina.web.api

import com.google.gson.JsonParser
import lv.aki.verina.data.model.ActionType
import lv.aki.verina.data.model.EventType
import lv.aki.verina.data.model.HttpMethod

class RuleValidator {
    fun validate(rule: RuleDto): Map<String, String> = buildMap {
        if (rule.name.isBlank()) put("name", "请输入规则名称")
        if (EventType.entries.none { it.name == rule.eventType }) {
            put("eventType", "请选择有效的事件类型")
        }
        if (!isJsonObject(rule.eventConfig)) put("eventConfig", "事件配置必须是 JSON 对象")
        if (rule.actions.isEmpty()) put("actions", "至少添加一个动作")

        rule.actions.forEachIndexed { index, action ->
            val prefix = "actions[$index]"
            if (ActionType.entries.none { it.name == action.type }) {
                put("$prefix.type", "请选择有效的动作类型")
            }
            if (HttpMethod.entries.none { it.name == action.method }) {
                put("$prefix.method", "请选择有效的 HTTP 方法")
            }
            if (action.url.isBlank()) put("$prefix.url", "请输入 Webhook URL")
            if (!isJsonObject(action.headers)) put("$prefix.headers", "请求头必须是 JSON 对象")
            if (!isJsonObject(action.actionConfig)) put("$prefix.actionConfig", "动作配置必须是 JSON 对象")
        }
    }

    private fun isJsonObject(value: String): Boolean = try {
        JsonParser.parseString(value).isJsonObject
    } catch (_: Exception) {
        false
    }
}
