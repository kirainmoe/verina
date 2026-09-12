package lv.aki.verina.web.api

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParseException

class RuleJsonCodec(
    private val gson: Gson = GsonBuilder().serializeNulls().create()
) {
    fun encode(value: Any): String = gson.toJson(value)

    fun decodeRule(json: String): RuleDto =
        gson.fromJson<RuleDto>(json, RuleDto::class.java) ?: throw JsonParseException("Expected a rule object")

    fun decodeEnabled(json: String): EnabledDto =
        gson.fromJson<EnabledDto>(json, EnabledDto::class.java) ?: throw JsonParseException("Expected an enabled object")
}
