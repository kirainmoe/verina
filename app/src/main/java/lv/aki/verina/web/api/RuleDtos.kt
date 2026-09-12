package lv.aki.verina.web.api

import com.google.gson.annotations.SerializedName

data class RuleDto(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("eventType") val eventType: String = "SMS_RECEIVED",
    @SerializedName("enabled") val enabled: Boolean = true,
    @SerializedName("createdAt") val createdAt: Long = 0,
    @SerializedName("eventConfig") val eventConfig: String = "{}",
    @SerializedName("actions") val actions: List<ActionDto> = emptyList()
)

data class ActionDto(
    @SerializedName("id") val id: Long = 0,
    @SerializedName("type") val type: String = "WEBHOOK",
    @SerializedName("method") val method: String = "POST",
    @SerializedName("url") val url: String = "",
    @SerializedName("headers") val headers: String = "{}",
    @SerializedName("body") val body: String? = null,
    @SerializedName("orderIndex") val order: Int = 0,
    @SerializedName("actionConfig") val actionConfig: String = "{}"
)

data class EnabledDto(@SerializedName("enabled") val enabled: Boolean? = null)

data class TestRunRequestDto(
    @SerializedName("rule") val rule: RuleDto,
    @SerializedName("variables") val variables: Map<String, String>
)

data class TestRunActionResultDto(
    @SerializedName("actionIndex") val actionIndex: Int,
    @SerializedName("method") val method: String,
    @SerializedName("requestUrl") val requestUrl: String,
    @SerializedName("statusCode") val statusCode: Int,
    @SerializedName("responseHeaders") val responseHeaders: Map<String, String>,
    @SerializedName("responseBody") val responseBody: String,
    @SerializedName("error") val error: String? = null
)

data class ApiErrorEnvelope(@SerializedName("error") val error: ApiError)

data class ApiError(
    @SerializedName("code") val code: String,
    @SerializedName("message") val message: String,
    @SerializedName("fields") val fields: Map<String, String> = emptyMap()
)
