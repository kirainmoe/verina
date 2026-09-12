package lv.aki.verina.web.api

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParseException
import com.google.gson.JsonParser

class RuleJsonCodec(
    private val gson: Gson = GsonBuilder().serializeNulls().create()
) {
    fun encode(value: Any): String = gson.toJson(value)

    fun decodeRule(json: String): RuleDto =
        gson.fromJson<RuleDto>(json, RuleDto::class.java) ?: throw JsonParseException("Expected a rule object")

    fun decodeEnabled(json: String): EnabledDto {
        val root = JsonParser.parseString(json)
        if (!root.isJsonObject) throw JsonParseException("Expected an enabled object")
        val enabled = root.asJsonObject.get("enabled") ?: return EnabledDto()
        if (!enabled.isJsonPrimitive || !enabled.asJsonPrimitive.isBoolean) {
            throw JsonParseException("Expected enabled to be a boolean")
        }
        return EnabledDto(enabled.asBoolean)
    }
}
