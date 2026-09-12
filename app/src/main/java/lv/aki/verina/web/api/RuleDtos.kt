package lv.aki.verina.web.api

data class RuleDto(
    val id: Long = 0,
    val name: String = "",
    val eventType: String = "SMS_RECEIVED",
    val enabled: Boolean = true,
    val createdAt: Long = 0,
    val eventConfig: String = "{}",
    val actions: List<ActionDto> = emptyList()
)

data class ActionDto(
    val id: Long = 0,
    val type: String = "WEBHOOK",
    val method: String = "POST",
    val url: String = "",
    val headers: String = "{}",
    val body: String? = null,
    val order: Int = 0,
    val actionConfig: String = "{}"
)

data class EnabledDto(val enabled: Boolean = false)

data class ApiErrorEnvelope(val error: ApiError)

data class ApiError(
    val code: String,
    val message: String,
    val fields: Map<String, String> = emptyMap()
)
