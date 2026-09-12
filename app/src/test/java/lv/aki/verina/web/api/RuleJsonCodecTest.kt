package lv.aki.verina.web.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RuleJsonCodecTest {
    private val codec = RuleJsonCodec()

    @Test
    fun `round trips all rule and action fields`() {
        val rule = RuleDto(
            id = 7,
            name = "Forward messages",
            eventType = "SMS_RECEIVED",
            enabled = false,
            createdAt = 1234,
            eventConfig = "{\"sender\":\"10086\"}",
            actions = listOf(
                ActionDto(
                    id = 9,
                    type = "WEBHOOK",
                    method = "POST",
                    url = "https://example.test/hook",
                    headers = "{\"Authorization\":\"secret\"}",
                    body = "{\"message\":\"{{message}}\"}",
                    order = 0,
                    actionConfig = "{}"
                )
            )
        )

        assertEquals(rule, codec.decodeRule(codec.encode(rule)))
    }

    @Test
    fun `preserves a null request body`() {
        val action = ActionDto(url = "https://example.test", body = null)

        val decoded = codec.decodeRule(codec.encode(RuleDto(name = "A", actions = listOf(action))))

        assertNull(decoded.actions.single().body)
    }
}
