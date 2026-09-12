package lv.aki.verina.web.api

import lv.aki.verina.data.db.ActionEntity
import lv.aki.verina.service.action.WebhookExecutor
import lv.aki.verina.service.action.WebhookTestResult

fun interface RuleTestRunner {
    suspend fun run(rule: RuleDto, variables: Map<String, String>): List<TestRunActionResultDto>
}

class WebhookRuleTestRunner(
    private val execute: suspend (ActionEntity, Map<String, String>) -> WebhookTestResult =
        WebhookExecutor::executeForTest
) : RuleTestRunner {
    override suspend fun run(
        rule: RuleDto,
        variables: Map<String, String>
    ): List<TestRunActionResultDto> = rule.actions
        .sortedBy { it.order }
        .mapIndexed { index, action ->
            val result = execute(
                ActionEntity(
                    id = action.id,
                    ruleId = 0,
                    actionType = action.type,
                    httpMethod = action.method,
                    url = action.url,
                    headers = action.headers,
                    body = action.body,
                    order = index,
                    actionConfig = action.actionConfig
                ),
                variables
            )
            result.toDto(index, action.method)
        }

    private fun WebhookTestResult.toDto(
        actionIndex: Int,
        method: String
    ) = TestRunActionResultDto(
        actionIndex = actionIndex,
        method = method,
        requestUrl = requestUrl,
        statusCode = statusCode,
        responseHeaders = responseHeaders,
        responseBody = responseBody,
        error = error
    )
}
