package lv.aki.verina.web.api

import kotlinx.coroutines.runBlocking
import lv.aki.verina.service.action.WebhookTestResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WebhookRuleTestRunnerTest {
    @Test
    fun `runs every action in order and keeps partial failures`() = runBlocking {
        val visited = mutableListOf<String>()
        val runner = WebhookRuleTestRunner { action, _ ->
            visited += action.url
            if (action.url.endsWith("fail")) {
                WebhookTestResult(requestUrl = action.url, error = "offline")
            } else {
                WebhookTestResult(requestUrl = action.url, statusCode = 204)
            }
        }
        val rule = RuleDto(
            name = "Draft",
            actions = listOf(
                ActionDto(url = "https://example.test/fail", order = 1),
                ActionDto(url = "https://example.test/ok", order = 0)
            )
        )

        val results = runner.run(rule, mapOf("message" to "hello"))

        assertEquals(listOf("https://example.test/ok", "https://example.test/fail"), visited)
        assertEquals(listOf(0, 1), results.map { it.actionIndex })
        assertEquals(204, results[0].statusCode)
        assertNull(results[0].error)
        assertNotNull(results[1].error)
    }
}
