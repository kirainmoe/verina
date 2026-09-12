package lv.aki.verina.web.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleValidatorTest {
    private val validator = RuleValidator()

    @Test
    fun `accepts a complete webhook rule`() {
        assertTrue(validator.validate(validRule()).isEmpty())
    }

    @Test
    fun `reports all invalid rule and action fields`() {
        val errors = validator.validate(
            validRule().copy(
                name = " ",
                eventType = "UNKNOWN",
                eventConfig = "[]",
                actions = listOf(
                    validRule().actions.single().copy(
                        type = "EMAIL",
                        method = "PATCH",
                        url = " ",
                        headers = "[]",
                        actionConfig = "nope"
                    )
                )
            )
        )

        assertEquals(
            setOf(
                "name", "eventType", "eventConfig", "actions[0].type",
                "actions[0].method", "actions[0].url", "actions[0].headers",
                "actions[0].actionConfig"
            ),
            errors.keys
        )
    }

    @Test
    fun `requires at least one action`() {
        val errors = validator.validate(validRule().copy(actions = emptyList()))

        assertEquals("至少添加一个动作", errors["actions"])
    }

    private fun validRule() = RuleDto(
        name = "Forward messages",
        eventType = "SMS_RECEIVED",
        eventConfig = "{}",
        actions = listOf(
            ActionDto(
                type = "WEBHOOK",
                method = "POST",
                url = "https://example.test/hook",
                headers = "{}",
                actionConfig = "{}"
            )
        )
    )
}
